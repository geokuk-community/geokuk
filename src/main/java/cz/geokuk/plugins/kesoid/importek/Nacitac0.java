package cz.geokuk.plugins.kesoid.importek;

import cz.geokuk.core.coordinates.Wgs;
import cz.geokuk.plugins.kesoid.sestaveni.BodZdroje;
import cz.geokuk.plugins.kesoid.sestaveni.Nalez;
import cz.geokuk.plugins.kesoid.sestaveni.Vyska;
import java.io.*;
import java.sql.SQLException;
import java.util.Collection;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Future;
import java.util.function.LongSupplier;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

import cz.geokuk.framework.ProgressModel;
import cz.geokuk.framework.Progressor;
import cz.geokuk.framework.ProgressorInputStream;
import cz.geokuk.util.exception.EExceptionSeverity;
import cz.geokuk.util.exception.FExceptionDumper;
import cz.geokuk.util.lang.FString;

/**
 * @author Martin Veverka
 *
 */
public abstract class Nacitac0 {

	protected static final String PREFIX_USERDEFINOANYCH_GENU = "geokuk_";
	static Pattern osetriCislo = Pattern.compile("[^0-9]");

	private static final ThreadLocal<String> POPIS_PRUBEHU = new ThreadLocal<>();

	/** Průběhy založené ve volajícím vláknu ukážou místo plné cesty krátký popis zdroje; null popis zruší. */
	static void setPopisPrubehu(final String popis) {
		if (popis == null) {
			POPIS_PRUBEHU.remove();
		} else {
			POPIS_PRUBEHU.set(popis);
		}
	}

	/** Průběh čtení zdroje: ve stavovém řádku krátký popis, plná cesta v bublině. */
	protected static Progressor zahajPrubeh(final ProgressModel aProgressModel, final int max, final String cesta) {
		return aProgressModel.start(max, popisPrubehu(cesta), cesta);
	}

	private static String popisPrubehu(final String cesta) {
		final String popis = POPIS_PRUBEHU.get();
		return popis != null ? popis : cesta;
	}

	/** Volná halda v bajtech, v testu jde podvrhnout. */
	static LongSupplier volnaPamet = () -> {
		System.gc();
		final Runtime r = Runtime.getRuntime();
		return r.maxMemory() - (r.totalMemory() - r.freeMemory());
	};

	/** Selhala jen obří alokace kvůli vadnému souboru; když je halda opravdu plná, import má selhat celý. */
	static boolean jeMaloPameti() {
		return volnaPamet.getAsLong() < Runtime.getRuntime().maxMemory() / 4;
	}

	/**
	 * Údaje bodu záznamu. Bod bez jména s platnými souřadnicemi dostane jméno od vstupu, bod s neplatnými souřadnicemi jméno nedostane a vstup ho zahodí.
	 */
	protected static BodZdroje bod(final IImportBuilder builder, final String jmeno, final Wgs wgs, final String nazev, final Vyska vyska, final Nalez nalez) {
		if (jmeno == null && BodZdroje.platneSouradnice(wgs)) {
			return new BodZdroje(builder.vygenerujJmeno(), true, wgs, nazev, vyska, nalez, builder.zdroj());
		}
		return new BodZdroje(jmeno, false, wgs, nazev, vyska, nalez, builder.zdroj());
	}

	/** Doplní waypointu z GPX zdroj a u waypointu bez jména s platnými souřadnicemi jméno od vstupu. Volá se před předáním záznamu vstupu. */
	static void doplnZdrojAJmeno(final GpxWpt wpt, final IImportBuilder builder) {
		wpt.zdroj = builder.zdroj();
		if (wpt.name == null && BodZdroje.platneSouradnice(wpt.wgs)) {
			wpt.name = builder.vygenerujJmeno();
			wpt.jmenoVygenerovane = true;
		}
	}

	protected String intern(final String aString) {
		return FString.intern(aString);
	}

	protected abstract void nacti(File file, IImportBuilder builder, Future<?> future, ProgressModel aProgressModel) throws IOException;

	protected abstract void nacti(ZipFile zipFile, ZipEntry zipEntry, IImportBuilder builder, Future<?> future, ProgressModel aProgressModel) throws IOException;

	protected final void nactiBezVyjimky(final File file, final IImportBuilder builder, final Future<?> future, final ProgressModel aProgressModel) {
		try {
			try {
				nacti(file, builder, future, aProgressModel);
				prectenCely(file);
			} catch (final IOException e) {
				final String popis = DatabazeJinehoProgramu.popisChyby(file, e);
				throw new RuntimeException(popis != null ? popis : "Chyba při čtení \"" + file + "\"", e);
			}
		} catch (final Exception e) {
			if (DatabazeJinehoProgramu.jeZamcena(e) || jeDrzenyJinymProgramem(e, file)) {
				throw new DatabazeJinehoProgramu.Zamcena(file, e);
			}
			if (RozepsanySoubor.jeRozepsany(file)) {
				throw new RozepsanySoubor.Rozepsany(file, e);
			}
			FExceptionDumper.dump(e, EExceptionSeverity.DISPLAY, "Problém při načítání keší, ostatní soubory se načtou");
		} catch (final StackOverflowError | OutOfMemoryError e) {
			// Poškozený soubor (třeba EXIF fotky) nesmí ukončit načítání ostatních.
			if (e instanceof OutOfMemoryError && jeMaloPameti()) {
				throw e;
			}
			FExceptionDumper.dump(e, EExceptionSeverity.DISPLAY, "Soubor \"" + file + "\" je asi poškozený, ostatní soubory se načtou");
		}
	}

	/** Jak dlouho se soubor držený jiným programem jen tiše zkouší znovu; pak se chyba ohlásí jako u jiných souborů. */
	static final long LIMIT_DRZENI_MS = 60_000;
	private static final Map<File, Long> prvniDrzeni = new ConcurrentHashMap<>();

	/**
	 * Čitelný soubor, který nejde otevřít, protože ho drží jiný program (ve Windows sharing violation); přečte se při dalším pokusu. Soubor bez práv
	 * ke čtení nebo držený déle než {@link #LIMIT_DRZENI_MS} se hlásí jako chyba.
	 */
	static boolean jeDrzenyJinymProgramem(final Throwable chyba, final File file) {
		return jeDrzenyJinymProgramem(chyba, file, System.currentTimeMillis());
	}

	static boolean jeDrzenyJinymProgramem(final Throwable chyba, final File file, final long ted) {
		if (!file.isFile() || !file.canRead()) {
			return false;
		}
		for (Throwable t = chyba; t != null; t = t.getCause()) {
			if (t instanceof java.nio.file.FileSystemException && !(t instanceof java.nio.file.NoSuchFileException) && !(t instanceof java.nio.file.AccessDeniedException)
					|| t instanceof java.io.FileNotFoundException) {
				final long prvni = prvniDrzeni.computeIfAbsent(file, f -> ted);
				if (ted - prvni < LIMIT_DRZENI_MS) {
					return true;
				}
				prvniDrzeni.remove(file);
				return false;
			}
		}
		return false;
	}

	/** Soubor se přečetl, příští zámek jiného programu se počítá znovu od začátku. */
	static void prectenCely(final File file) {
		prvniDrzeni.remove(file);
	}

	protected final void nactiBezVyjimky(final ZipFile zipFile, final ZipEntry zipEntry, final IImportBuilder builder, final Future<?> future, final ProgressModel aProgressModel) {
		try {
			try {
				nacti(zipFile, zipEntry, builder, future, aProgressModel);
			} catch (final IOException e) {
				throw new RuntimeException("Chyba při čtení \"" + zipEntry + "\"", e);
			}
		} catch (final Exception e) {
			FExceptionDumper.dump(e, EExceptionSeverity.DISPLAY, "Problém při načítání keší, ostatní soubory se načtou");
		} catch (final StackOverflowError | OutOfMemoryError e) {
			if (e instanceof OutOfMemoryError && jeMaloPameti()) {
				throw e;
			}
			FExceptionDumper.dump(e, EExceptionSeverity.DISPLAY, "Soubor \"" + zipEntry + "\" je asi poškozený, ostatní soubory se načtou");
		}
	}

	/**
	 * @param s
	 * @return
	 */
	protected int parseCislo(String s) {
		s = osetriCislo.matcher(s).replaceAll("").trim();
		if (s.length() == 0) {
			return 0;
		}
		try {
			return Integer.parseInt(s);
		} catch (final NumberFormatException e) {
			FExceptionDumper.dump(e, EExceptionSeverity.WORKARROUND, "Neplatné číslo \"" + s + "\" v hodnocení nebo BestOf");
			return 0; // je to španě, vrátíme nuli
		}
	}

	protected InputStream wrapByProgressor(final InputStream istm, final String sourceName, final ProgressModel aProgressModel) {
		return new BufferedInputStream(new ProgressorInputStream(aProgressModel, popisPrubehu(sourceName), sourceName, istm));
	}

	abstract boolean umiNacist(File file);

	/** Jména waypointů zdroje bez čtení ostatních údajů, aby šel předem poznat překryv s jinými zdroji; null, když to načítač neumí. */
	Collection<String> jmenaPredem(final File file) throws SQLException {
		return null;
	}

	abstract boolean umiNacist(ZipEntry zipEntry);
}
