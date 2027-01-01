package cz.geokuk.plugins.kesoid.importek;

import cz.geokuk.core.coordinates.Wgs;
import cz.geokuk.plugins.kesoid.sestaveni.BodZdroje;
import cz.geokuk.plugins.kesoid.sestaveni.Nalez;
import cz.geokuk.plugins.kesoid.sestaveni.Vyska;
import java.io.*;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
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
	/** Chyby částí souboru, který se právě čte ve vlákně; null mimo {@link #nactiBezVyjimky(File, IImportBuilder, Future, ProgressModel)}. */
	private static final ThreadLocal<List<String>> CHYBY_CASTI = new ThreadLocal<>();
	/** Chyby souborů, které volající ohlásí jedním souhrnem; null = každá do logu zvlášť. */
	private static final ThreadLocal<List<Throwable>> SOUHRN_CHYB = new ThreadLocal<>();

	/** Chyby souborů čtených ve vlákně se místo do logu přidají do {@code chyby}; null to vrátí. */
	static void sbirejChyby(final List<Throwable> chyby) {
		if (chyby == null) {
			SOUHRN_CHYB.remove();
		} else {
			SOUHRN_CHYB.set(chyby);
		}
	}

	/** Chyby souborů čtených ve vlákně sbírá volající do souhrnu (zdroj fotek). */
	static boolean sbirajiSeChyby() {
		return SOUHRN_CHYB.get() != null;
	}

	private static void ohlasChybuSouboru(final Throwable chyba, final String okolnost) {
		final List<Throwable> souhrn = SOUHRN_CHYB.get();
		if (souhrn != null) {
			souhrn.add(chyba);
		} else {
			FExceptionDumper.dump(chyba, EExceptionSeverity.CATCHE, okolnost);
		}
	}

	/**
	 * Část souboru nejde přečíst (třeba vlastní hodnoty nebo většina keší databáze), zbytek se načte. Okno se neotevírá: soubor bude v přehledu zdrojů chybný s
	 * tímto popisem, výjimka jde do logu a do informací pro hlášení chyby.
	 *
	 * @param popis
	 *            věta pro uživatele bez cesty k souboru, tu přehled zdrojů ukazuje sám
	 * @param soubor
	 *            čtený soubor, do logu
	 */
	protected static void ohlasChybuCasti(final String popis, final File soubor, final Throwable chyba) {
		FExceptionDumper.dump(chyba, EExceptionSeverity.CATCHE, popis + " (" + soubor + ")");
		final List<String> chyby = CHYBY_CASTI.get();
		if (chyby != null && !chyby.contains(popis)) {
			chyby.add(popis);
		}
	}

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

	/**
	 * Načte soubor; chyba čtení neukončí načítání ostatních souborů a neotevře okno, vrátí se jako popis pro přehled zdrojů. Co se do chyby přečetlo, zůstane.
	 *
	 * @return krátký popis chyby pro uživatele, null když se soubor přečetl celý
	 */
	protected final String nactiBezVyjimky(final File file, final IImportBuilder builder, final Future<?> future, final ProgressModel aProgressModel) {
		final List<String> chybyCasti = new ArrayList<>();
		CHYBY_CASTI.set(chybyCasti);
		try {
			try {
				nacti(file, builder, future, aProgressModel);
				prectenCely(file);
				return chybyCasti.isEmpty() ? null : String.join(" ", chybyCasti);
			} catch (final IOException e) {
				final String popis = DatabazeJinehoProgramu.popisChyby(file, e);
				throw new RuntimeException(popis != null ? popis : "Chyba při čtení souboru", e);
			}
		} catch (final Exception e) {
			if (DatabazeJinehoProgramu.jeZamcena(e) || jeDrzenyJinymProgramem(e, file)) {
				throw new DatabazeJinehoProgramu.Zamcena(file, e);
			}
			if (RozepsanySoubor.jeRozepsany(file)) {
				throw new RozepsanySoubor.Rozepsany(file, e);
			}
			ohlasChybuSouboru(e, "Problém při načítání souboru \"" + file + "\", ostatní soubory se načtou");
			return sChybamiCasti(popisChyby(e), chybyCasti);
		} catch (final StackOverflowError | OutOfMemoryError e) {
			// Poškozený soubor (třeba EXIF fotky) nesmí ukončit načítání ostatních.
			if (e instanceof OutOfMemoryError && jeMaloPameti()) {
				throw e;
			}
			ohlasChybuSouboru(e, "Soubor \"" + file + "\" je asi poškozený, ostatní soubory se načtou");
			return sChybamiCasti(POSKOZENY, chybyCasti);
		} finally {
			CHYBY_CASTI.remove();
		}
	}

	private static String sChybamiCasti(final String chyba, final List<String> chybyCasti) {
		return chybyCasti.isEmpty() ? chyba : String.join(" ", chybyCasti) + " " + chyba;
	}

	static final String POSKOZENY = "Soubor je asi poškozený, nejde přečíst.";

	/** Nejdelší popis chyby; delší zprávy (třeba výpis SQL) se zkrátí. */
	static final int MAX_POPIS = 300;

	/**
	 * Krátký popis chyby čtení pro uživatele: zprávy výjimky a jejích příčin oddělené dvojtečkou, bez opakování, každá jen do konce prvního řádku. Samotná zpráva
	 * výjimky často neřekne, proč čtení selhalo; to bývá až v příčině.
	 */
	static String popisChyby(final Throwable chyba) {
		final List<String> casti = new ArrayList<>();
		final Set<Throwable> projite = Collections.newSetFromMap(new IdentityHashMap<>());
		for (Throwable t = chyba; t != null && projite.add(t); t = t.getCause()) {
			String zprava = t.getMessage();
			if (zprava == null || zprava.equals(String.valueOf(t.getCause()))) {
				continue;
			}
			final int konec = zprava.indexOf('\n');
			zprava = (konec < 0 ? zprava : zprava.substring(0, konec)).trim();
			final String z = zprava;
			if (!z.isEmpty() && casti.stream().noneMatch(c -> c.contains(z))) {
				casti.add(z);
			}
		}
		if (casti.isEmpty()) {
			return "Soubor se nepodařilo přečíst" + (chyba == null ? "." : " (" + chyba.getClass().getSimpleName() + ").");
		}
		final String popis = String.join(": ", casti);
		return popis.length() <= MAX_POPIS ? popis : popis.substring(0, MAX_POPIS - 1) + "…";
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

	/**
	 * Načte položku zipu; chyba neukončí načítání ostatních položek ani souborů a neotevře okno.
	 *
	 * @return krátký popis chyby pro uživatele, null když se položka přečetla celá
	 */
	protected final String nactiBezVyjimky(final ZipFile zipFile, final ZipEntry zipEntry, final IImportBuilder builder, final Future<?> future, final ProgressModel aProgressModel) {
		try {
			try {
				nacti(zipFile, zipEntry, builder, future, aProgressModel);
				return null;
			} catch (final IOException e) {
				throw new RuntimeException("Chyba při čtení souboru", e);
			}
		} catch (final Exception e) {
			FExceptionDumper.dump(e, EExceptionSeverity.CATCHE, "Problém při načítání \"" + zipEntry + "\" ze zipu \"" + zipFile.getName() + "\", ostatní soubory se načtou");
			return zipEntry.getName() + ": " + popisChyby(e);
		} catch (final StackOverflowError | OutOfMemoryError e) {
			if (e instanceof OutOfMemoryError && jeMaloPameti()) {
				throw e;
			}
			FExceptionDumper.dump(e, EExceptionSeverity.CATCHE, "Soubor \"" + zipEntry + "\" ze zipu \"" + zipFile.getName() + "\" je asi poškozený, ostatní soubory se načtou");
			return zipEntry.getName() + ": " + POSKOZENY;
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
			// Jen do logu: okno při načítání by se opakovalo u každé keše.
			FExceptionDumper.dump(e, EExceptionSeverity.CATCHE, "Neplatné číslo \"" + s + "\" v hodnocení nebo BestOf");
			return 0; // je to španě, vrátíme nuli
		}
	}

	/** Proud s průběhem čtení; bez modelu průběhu ({@code null}) jen s vyrovnávací pamětí. */
	protected InputStream wrapByProgressor(final InputStream istm, final String sourceName, final ProgressModel aProgressModel) {
		if (aProgressModel == null) {
			return new BufferedInputStream(istm);
		}
		return new BufferedInputStream(new ProgressorInputStream(aProgressModel, popisPrubehu(sourceName), sourceName, istm));
	}

	abstract boolean umiNacist(File file);

	/** Jména waypointů zdroje bez čtení ostatních údajů, aby šel předem poznat překryv s jinými zdroji; null, když to načítač neumí. */
	Collection<String> jmenaPredem(final File file) throws SQLException {
		return null;
	}

	abstract boolean umiNacist(ZipEntry zipEntry);

	/**
	 * Načtení se povedlo; načítač zapomene, co si uložil o souborech, které už nejsou.
	 *
	 * @param soubory
	 *            soubory nalezené ve složkách zdrojů
	 * @param nedostupne
	 *            složky, které nešlo přečíst; co v nich je, se neví
	 * @param oblast
	 *            složky zdrojů pro úklid, null = neznámé
	 */
	void uklid(final Collection<File> soubory, final Set<File> nedostupne, final OblastUklidu oblast) {}

	/** Načítání skončilo, i zrušené nebo s chybou; načítač uvolní, co si během něj drží. */
	void poNacteni() {}
}
