package cz.geokuk.plugins.kesoid.importek;

import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.Function;
import java.util.function.LongSupplier;

import cz.geokuk.util.file.CloudFile;
import lombok.extern.slf4j.Slf4j;

/** Stahuje na pozadí zdroje, které jsou jen v cloudu (OneDrive, iCloud), aby na ně načítání ostatních zdrojů nečekalo. */
@Slf4j
class StahovaniZCloudu {

	/** Když ze souboru tak dlouho nic nepřijde, ohlásí se, že se nestahuje; zkouší se dál. */
	static final long NESTAHUJE_SE_MS = 120_000;

	static final String NESTAHUJE_SE = "Soubor je jen v cloudu a nestahuje se. Zkontrolujte, jestli běží OneDrive nebo iCloud a jestli je počítač připojený k internetu. "
			+ "Až se soubor stáhne, načte se sám.";

	/** Zdroj je jen v cloudu; načte se, až se stáhne. */
	static final class JenVCloudu extends DatabazeJinehoProgramu.Zamcena {
		private static final long serialVersionUID = 1L;

		final boolean nestahujeSe;

		JenVCloudu(final File soubor, final boolean nestahujeSe) {
			super("Soubor \"" + DatabazeJinehoProgramu.jmeno(soubor) + "\" je jen v cloudu, načte se po stažení.", null);
			this.nestahujeSe = nestahujeSe;
		}
	}

	private static final class Stahovani {
		/** Soubory zdroje, které jsou jen v cloudu; u souborového zdroje on sám. */
		final List<File> soubory;
		/** Kdy ze souboru naposledy něco přišlo; 0, dokud se nezačal číst. */
		volatile long postup;
		volatile boolean bezi = true;
		volatile boolean ohlaseno;
		/** Soubor se přečetl celý; příznak cloudu může mít trvale (archivní úložiště). */
		volatile boolean precteno;

		Stahovani(final List<File> soubory) {
			this.soubory = soubory;
		}
	}

	private final Map<File, Stahovani> stahovane = new ConcurrentHashMap<>();
	/** Soubory zdrojů jen v cloudu z posledního dotazu. */
	private final Map<File, List<File>> vClouduPoZdrojich = new ConcurrentHashMap<>();
	private final Function<Collection<File>, Set<File>> jenVCloudu;
	private final LongSupplier hodiny;
	private final Executor vlakna;

	StahovaniZCloudu() {
		this(CloudFile::onlineOnly, System::currentTimeMillis, vlakna());
	}

	StahovaniZCloudu(final Function<Collection<File>, Set<File>> jenVCloudu, final LongSupplier hodiny, final Executor vlakna) {
		this.jenVCloudu = jenVCloudu;
		this.hodiny = hodiny;
		this.vlakna = vlakna;
	}

	private static Executor vlakna() {
		final ThreadPoolExecutor vysledek = new ThreadPoolExecutor(3, 3, 30, TimeUnit.SECONDS, new LinkedBlockingQueue<>(), r -> {
			final Thread t = new Thread(r, "Stahování z cloudu");
			t.setDaemon(true);
			return t;
		});
		vysledek.allowCoreThreadTimeOut(true);
		return vysledek;
	}

	/** Které ze zapnutých zdrojů jsou jen v cloudu; stahování ostatních (vypnutých, stažených) skončí. */
	Set<File> jenVCloudu(final Collection<File> zapnute) {
		return jenVCloudu(zapnute, List::of);
	}

	/**
	 * @param souboryZdroje
	 *            soubory, které se při čtení zdroje otevřou; složka zdroje Fotky se jako soubor neotevírá ani nestahuje
	 */
	Set<File> jenVCloudu(final Collection<File> zapnute, final Function<File, Collection<File>> souboryZdroje) {
		final Map<File, Collection<File>> soubory = new HashMap<>();
		final List<File> vse = new ArrayList<>();
		for (final File zdroj : zapnute) {
			final Collection<File> s = souboryZdroje.apply(zdroj);
			soubory.put(zdroj, s);
			vse.addAll(s);
		}
		final Set<File> vCloudu = vse.isEmpty() ? Collections.emptySet() : jenVCloudu.apply(vse);
		final Set<File> vysledek = new HashSet<>();
		vClouduPoZdrojich.clear();
		for (final Map.Entry<File, Collection<File>> e : soubory.entrySet()) {
			final List<File> cloudove = e.getValue().stream().filter(vCloudu::contains).toList();
			if (!cloudove.isEmpty()) {
				vysledek.add(e.getKey());
				vClouduPoZdrojich.put(e.getKey(), cloudove);
				final Stahovani s = stahovane.get(e.getKey());
				// Ve zdroji přibyl soubor jen v cloudu, stahování by ho vynechalo; stažené a smazané soubory stahování nevadí.
				if (s != null && !s.soubory.containsAll(cloudove)) {
					stahovane.remove(e.getKey(), s);
				}
			}
		}
		stahovane.keySet().retainAll(vysledek);
		vysledek.removeIf(this::jePrecteny);
		return vysledek;
	}

	/** Které ze souborů jsou jen v cloudu; nic se nestahuje. */
	Set<File> souboryJenVCloudu(final Collection<File> soubory) {
		return soubory.isEmpty() ? Set.of() : jenVCloudu.apply(soubory);
	}

	/** Spustí stahování, pokud už neběží, a vrátí, proč se zdroj teď nečte. */
	JenVCloudu stahni(final File soubor) {
		final Stahovani s = stahovane.computeIfAbsent(soubor, z -> spust(z, vClouduPoZdrojich.getOrDefault(z, List.of(z))));
		final boolean nestahujeSe = s.ohlaseno || stoji(s);
		s.ohlaseno = nestahujeSe;
		return new JenVCloudu(soubor, nestahujeSe);
	}

	private boolean jePrecteny(final File soubor) {
		final Stahovani s = stahovane.get(soubor);
		return s != null && s.precteno;
	}

	boolean sleduje(final File soubor) {
		return stahovane.containsKey(soubor);
	}

	/** Zdroj je pořád jen v cloudu a není o něm co nového ohlásit. Nezdařené stahování zkusí znovu. */
	boolean poradCeka(final File soubor) {
		final Stahovani s = stahovane.get(soubor);
		if (s == null || s.precteno || jenVCloudu.apply(s.soubory).isEmpty()) {
			return false;
		}
		if (stoji(s) && !s.ohlaseno) {
			return false;
		}
		if (!s.bezi) {
			s.bezi = true;
			vlakna.execute(() -> precti(soubor, s));
		}
		return true;
	}

	private boolean stoji(final Stahovani s) {
		return s.postup != 0 && hodiny.getAsLong() - s.postup >= NESTAHUJE_SE_MS;
	}

	private Stahovani spust(final File soubor, final List<File> soubory) {
		final Stahovani s = new Stahovani(soubory);
		log.info("Zdroj {} je jen v cloudu, stahuje se.", soubor);
		vlakna.execute(() -> precti(soubor, s));
		return s;
	}

	/** Čtením se soubory zdroje stáhnou. */
	private void precti(final File zdroj, final Stahovani s) {
		if (s.postup == 0) {
			s.postup = hodiny.getAsLong();
		}
		final byte[] buf = new byte[1 << 16];
		try {
			for (final File soubor : s.soubory) {
				final InputStream otevreny;
				try {
					otevreny = new FileInputStream(soubor);
				} catch (final FileNotFoundException e) {
					// Smazaná fotka se přeskočí; FileNotFoundException hlásí i jiné chyby otevření, ty stahování ukončí.
					if (soubor.equals(zdroj) || soubor.exists()) {
						throw e;
					}
					continue;
				}
				try (InputStream in = otevreny) {
					while (true) {
						if (stahovane.get(zdroj) != s) {
							return;
						}
						if (in.read(buf) < 0) {
							break;
						}
						s.postup = hodiny.getAsLong();
					}
				}
			}
			s.precteno = true;
		} catch (final IOException e) {
			log.info("Zdroj {} se z cloudu zatím nestáhl: {}", zdroj, e.toString());
		} finally {
			s.bezi = false;
		}
	}
}
