package cz.geokuk.start;

import java.io.*;
import java.lang.management.ManagementFactory;
import java.lang.management.OperatingSystemMXBean;
import java.lang.reflect.Method;
import java.net.URISyntaxException;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.channels.OverlappingFileLockException;
import java.nio.file.*;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.jar.Attributes;
import java.util.jar.JarFile;
import java.util.jar.Manifest;

import javax.swing.JOptionPane;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;

import org.w3c.dom.*;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;

/**
 * Spouštěč přenosného GeoKuku ({@code start.jar}). Vymění staženou novou verzi {@code geokuk.jar}, zvolí paměť a spustí GeoKuk stejnou Javou,
 * jakou byl spuštěn sám, pak skončí. Běžící {@code geokuk.jar} by Windows přepsat nedovolily.
 *
 * Nesmí používat nic z ostatních tříd programu, do {@code start.jar} se dávají jen třídy tohoto balíčku.
 */
public final class Start {

	static final String JAR = "geokuk.jar";
	/** Podsložka přenosného GeoKuku s programem a Javou, vedle ní je složka data. */
	public static final String SLOZKA_PROGRAMU = "program";
	/** Složka s daty GeoKuku pro macOS nainstalovaného do Aplikací, v domovské složce uživatele. */
	public static final String SLOZKA_V_DOMOVE = "GeoKuk";
	static final long MB = 1024L * 1024;
	static final int MIN_PAMET_MB = 1024;
	static final int MAX_PAMET_MB = 3072;
	/** Od této fyzické paměti dostane program 4 GB; počítače s 16 GB hlásí systém o něco méně (Windows třeba 16 379 MB, notebooky s grafikou v paměti i 15,7 GB). */
	static final int PRAH_VELKA_PAMET_MB = 15 * 1024;
	static final int VELKA_PAMET_MB = 4096;
	/** Spustit GeoKuk, až skončí ten, který spouštěč pustil (restart po aktualizaci). */
	public static final String PO_UKONCENI = "--po-ukonceni";
	/** Zámek, který běžící GeoKuk drží ve složce data. */
	public static final String ZAMEK = "bezi.lock";
	static final long CEKANI_NA_UKONCENI_MS = 60_000;
	/** Zámek ve složce data, který drží spouštěč při výměně jaru. */
	static final String ZAMEK_VYMENY = "vymena.lock";
	static final long CEKANI_NA_VYMENU_MS = 10_000;
	/** Klíč nastavení v uzlu {@code geokuk/current/vseobecne}, 0 = zvolí spouštěč. */
	public static final String PAMET_KLIC = "pametMb";
	/** Klíč nastavení, false = bez zvětšení podle systému (Java zobrazí v 100 %). */
	public static final String ZVETSENI_KLIC = "zvetseniPodleSystemu";
	/** Klíč nastavení, false = vykreslování bez Direct3D. */
	public static final String DIRECT3D_KLIC = "direct3d";
	/** Klíč nastavení: střed vedlejšího monitoru „x,y“, na kterém leželo okno; na hlavním monitoru je prázdný. */
	public static final String UVOD_KLIC = "uvodniObrazekStred";
	/** Systémová vlastnost, kterou spouštěč předá programu polohu vlastního úvodního obrázku. */
	public static final String UVOD = "geokuk.uvod";
	/** Systémová vlastnost, kterou spouštěč řekne GeoKuku, proč běží záloha {@code geokuk.jar.bak}. */
	public static final String ZALOHA = "geokuk.zaloha";
	public static final String ZALOHA_POSKOZENY = "poskozeny";
	public static final String ZALOHA_CHYBI = "chybi";
	/** Nová verze skončila při prvním startu s chybou, spouštěč vrátil předchozí na místo {@code geokuk.jar}. */
	public static final String ZALOHA_PADLA = "padla";
	/** Systémová vlastnost při prvním startu nové verze: soubor, který GeoKuk smaže, až otevře okno. */
	static final String PRVNI_START = "geokuk.prvniStart";
	/** Déle spouštěč na okno nové verze nečeká. */
	static final long CEKANI_NA_OKNO_MS = 5 * 60_000;
	/** Značka ve složce data: návrat předchozí verze po pádu nové se nepovedl a zkusí se při dalším startu znovu. */
	static final String NEDOKONCENY_NAVRAT = "navrat-predchozi.tmp";

	/** Výsledek opakovaného návratu předchozí verze. */
	enum Navrat {
		/** Nebylo co vracet. */
		ZADNY,
		VRACENO,
		SELHAL
	}

	/** Systémová vlastnost, podle které GeoKuk pozná, že ho pustil spouštěč. */
	public static final String SPOUSTEC = "geokuk.spoustec";

	public static void main(final String[] args) {
		try {
			final File adresar = adresarSpoustece();
			final List<String> parametry = new ArrayList<>(Arrays.asList(args));
			if (parametry.remove(PO_UKONCENI) && !pockejNaUkonceni(new File(new File(koren(adresar), "data"), ZAMEK), CEKANI_NA_UKONCENI_MS)) {
				chyba("GeoKuk se neukončil, novou verzi nejde spustit.\nUkončete GeoKuk a spusťte ho znovu.");
				return;
			}
			if (aplikaceMac(adresar) != null && !lzeZapsat(new File(koren(adresar), "data"))) {
				chyba(NELZE_ZAPSAT_MAC);
				return;
			}
			final boolean novaVerze = new File(adresar, JAR + ".new").isFile();
			if (spustPoNavratu(adresar, novaVerze, parametry, CEKANI_NA_VYMENU_MS, Files::move)) {
				return;
			}
			final File jar;
			try {
				jar = vyberJar(adresar, Start::vymenJar);
			} catch (final ProbihaVymena e) {
				chyba("GeoKuk se právě aktualizuje.\nChvíli počkejte a spusťte ho znovu.");
				return;
			}
			if (jar == null) {
				chyba(new File(adresar, JAR + ".new").isFile()
						? "Novou verzi GeoKuku se nepodařilo nainstalovat.\nZavřete GeoKuk, pokud ještě běží, a spusťte ho znovu."
						: "Ve složce " + adresar + " chybí soubor " + JAR + ".\n"
								+ (aplikaceMac(adresar) != null ? "Přetáhněte znovu GeoKuk.app z dmg s programem GeoKuk." : "Rozbalte znovu celý zip s programem GeoKuk."));
				return;
			}
			if (novaVerze && jar.getName().equals(JAR) && !new File(adresar, JAR + ".new").isFile()) {
				spustNovouVerzi(adresar, jar, parametry, CEKANI_NA_OKNO_MS);
			} else {
				final List<String> navic = new ArrayList<>();
				pridejZalohu(navic, adresar, jar);
				spust(adresar, jar, navic, parametry);
			}
		} catch (final Exception e) {
			chyba("GeoKuk se nepodařilo spustit:\n" + e);
		}
	}

	/** @param navic
	 *            další přepínače Javy */
	private static Process spust(final File adresar, final File jar, final List<String> navic, final List<String> parametry) throws IOException {
		final List<String> prikaz = new ArrayList<>();
		prikaz.add(java().getPath());
		final File data = new File(koren(adresar), "data");
		final int pametMb = pametMb(new File(data, "nastaveni.xml"), fyzickaPametMb());
		prikaz.add("-Xmx" + pametMb + "m");
		pridejVelikostBloku(prikaz, pametMb);
		prikaz.add("-Djava.net.useSystemProxies=true");
		prikaz.add("-D" + SPOUSTEC + "=true");
		pridejGrafiku(prikaz, new File(data, "nastaveni.xml"));
		pridejUvod(prikaz, new File(data, "nastaveni.xml"));
		pridejDocasnouSlozku(prikaz, data);
		prikaz.add("-XX:-UsePerfData");
		pridejMac(prikaz, adresar);
		pridejVraceniPameti(prikaz, System.getProperty("java.specification.version"));
		prikaz.addAll(navic);
		prikaz.addAll(Cds.prepinace(System.getProperty("java.specification.version"), new File(System.getProperty("java.home")), System.getProperty("java.runtime.version", "java"), data, jar,
				new File(data, ZAMEK), Cds.overeniJavou(java(), jar, adresar, new File(data, "log")), System.currentTimeMillis()));
		prikaz.add("-jar");
		prikaz.add(jar.getPath());
		prikaz.addAll(parametry);
		final File nic = new File(System.getProperty("os.name", "").startsWith("Windows") ? "NUL" : "/dev/null");
		return new ProcessBuilder(prikaz).directory(adresar).redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.appendTo(nic)).start();
	}

	/** První start po výměně jaru: když nová verze skončí s chybou dřív, než otevře okno, vrátí se a spustí předchozí. */
	static void spustNovouVerzi(final File adresar, final File jar, final List<String> parametry, final long cekaniMs) throws IOException, InterruptedException {
		final File data = new File(koren(adresar), "data");
		final File znacka = new File(data, "prvni-start.tmp");
		if (!lzeZapsat(data) || !znacka.isFile() && !znacka.createNewFile()) {
			spust(adresar, jar, new ArrayList<>(), parametry);
			return;
		}
		try {
			final Process nova = spust(adresar, jar, new ArrayList<>(Arrays.asList("-D" + PRVNI_START + "=" + znacka.getPath())), parametry);
			if (!padlaPredOknem(nova, znacka, cekaniMs)) {
				return;
			}
			zapisDoLogu(adresar, "Nová verze skončila při startu s kódem " + nova.exitValue());
			if (vratPredchozi(adresar, CEKANI_NA_VYMENU_MS)) {
				spust(adresar, jar, new ArrayList<>(Arrays.asList("-D" + ZALOHA + "=" + ZALOHA_PADLA)), parametry);
			} else {
				zapamatujNavrat(adresar);
				chyba(navratSelhal(adresar));
			}
		} finally {
			Files.deleteIfExists(znacka.toPath());
		}
	}

	/** Po neúspěšném návratu: při dalším startu se návrat zkusí znovu. */
	static void zapamatujNavrat(final File adresar) {
		try {
			Files.createDirectories(new File(koren(adresar), "data").toPath());
			Files.write(new File(new File(koren(adresar), "data"), NEDOKONCENY_NAVRAT).toPath(), new byte[0]);
		} catch (final IOException | RuntimeException e) {
			zapisDoLogu(adresar, "Značku návratu nejde zapsat: " + e);
		}
	}

	/**
	 * Dokončí návrat předchozí verze, který se po pádu nové verze nepovedl. Stažená novější verze ({@code novaVerze}) nebo chybějící záloha značku zruší, vadná verze by
	 * jinak zůstala bez okna a bez hlášky.
	 */
	static Navrat dokonciNavrat(final File adresar, final boolean novaVerze, final long cekaniMs, final Presun presun) throws IOException {
		final Path znacka = new File(new File(koren(adresar), "data"), NEDOKONCENY_NAVRAT).toPath();
		if (!Files.isRegularFile(znacka)) {
			return Navrat.ZADNY;
		}
		if (novaVerze || !jeSpustitelny(new File(adresar, JAR + ".bak"))) {
			Files.deleteIfExists(znacka);
			return Navrat.ZADNY;
		}
		if (!vratPredchozi(adresar, cekaniMs, presun)) {
			return Navrat.SELHAL;
		}
		Files.deleteIfExists(znacka);
		zapisDoLogu(adresar, "Předchozí verze vrácena při dalším startu");
		return Navrat.VRACENO;
	}

	/** Dokončí nedokončený návrat a spustí předchozí verzi, nebo ohlásí, že ani teď nejde. Vrátí false, když nebylo co vracet. */
	static boolean spustPoNavratu(final File adresar, final boolean novaVerze, final List<String> parametry, final long cekaniMs, final Presun presun) throws IOException {
		switch (dokonciNavrat(adresar, novaVerze, cekaniMs, presun)) {
		case VRACENO:
			spust(adresar, new File(adresar, JAR), new ArrayList<>(Arrays.asList("-D" + ZALOHA + "=" + ZALOHA_PADLA)), parametry);
			return true;
		case SELHAL:
			chyba(navratSelhal(adresar));
			return true;
		default:
			return false;
		}
	}

	static String navratSelhal(final File adresar) {
		return "Nová verze GeoKuku se při startu ukončila s chybou\na předchozí verzi se nepodařilo vrátit, soubor " + JAR + " je asi otevřený v jiném programu.\n\n"
				+ "Spusťte GeoKuk znovu, návrat se zkusí ještě jednou.\nKdyž to nepomůže, ukončete GeoKuk a ve složce\n" + adresar + "\nsmažte " + JAR
				+ " a soubor " + JAR + ".bak přejmenujte na " + JAR + ".";
	}

	static boolean padlaPredOknem(final Process nova, final File znacka, final long maxMs) throws InterruptedException {
		final long konec = System.nanoTime() + maxMs * 1_000_000;
		while (znacka.isFile() && System.nanoTime() < konec) {
			if (nova.waitFor(200, TimeUnit.MILLISECONDS)) {
				return nova.exitValue() != 0 && znacka.isFile();
			}
		}
		return false;
	}

	/** GeoKuk běží poprvé po výměně jaru a okno ještě neotevřel. */
	public static boolean jePrvniStart() {
		final String znacka = System.getProperty(PRVNI_START);
		return znacka != null && new File(znacka).isFile();
	}

	/** GeoKuk otevřel okno, spouštěč ho přestane hlídat. */
	public static void oknoOtevreno() {
		final String znacka = System.getProperty(PRVNI_START);
		if (znacka != null) {
			try {
				Files.deleteIfExists(Paths.get(znacka));
			} catch (final IOException e) {
				// spouštěč přestane čekat sám
			}
		}
	}

	/** Vadná nová verze se odloží jako {@code geokuk.jar.vadny} a na její místo přijde záloha. Vrátí false, když záloha není nebo výměna nejde. */
	static boolean vratPredchozi(final File adresar, final long cekaniMs) {
		return vratPredchozi(adresar, cekaniMs, Files::move);
	}

	/** Přesun souboru, v testu nahraditelný. */
	interface Presun {
		void presun(Path z, Path na, CopyOption... volby) throws IOException;
	}

	static boolean vratPredchozi(final File adresar, final long cekaniMs, final Presun presun) {
		final File bak = new File(adresar, JAR + ".bak");
		final Path jar = new File(adresar, JAR).toPath();
		final Path vadny = new File(adresar, JAR + ".vadny").toPath();
		try (FileChannel kanal = otevriZamekVymeny(new File(koren(adresar), "data"))) {
			if (kanal != null) {
				pockejNaZamek(kanal, cekaniMs);
			}
			if (!jeSpustitelny(bak)) {
				return false;
			}
			final long konec = System.nanoTime() + cekaniMs * 1_000_000;
			presunAzBudeVolny(presun, jar, vadny, konec, StandardCopyOption.REPLACE_EXISTING);
			try {
				presunAzBudeVolny(presun, bak.toPath(), jar, konec);
			} catch (final IOException e) {
				Files.move(vadny, jar);
				throw e;
			}
			return true;
		} catch (final IOException e) {
			zapisDoLogu(adresar, "Návrat předchozí verze selhal: " + e);
			return false;
		}
	}

	/** Ve Windows drží jar ještě chvíli po skončení procesu, který ho četl, jiný proces (třeba antivir); přesun se proto zkouší znovu až do konce čekání. */
	private static void presunAzBudeVolny(final Presun presun, final Path z, final Path na, final long konec, final CopyOption... volby) throws IOException {
		while (true) {
			try {
				presun.presun(z, na, volby);
				return;
			} catch (final NoSuchFileException | FileAlreadyExistsException e) {
				throw e;
			} catch (final FileSystemException e) {
				if (System.nanoTime() > konec) {
					throw e;
				}
			}
			try {
				Thread.sleep(50);
			} catch (final InterruptedException e) {
				Thread.currentThread().interrupt();
				throw new InterruptedIOException("čekání na uvolnění jaru bylo přerušeno");
			}
		}
	}

	/** Spuštění z dmg nebo z dočasné kopie, kterou macOS pouští nepřesunutou nepodepsanou aplikaci (App Translocation). */
	static final String NELZE_ZAPSAT_MAC = "GeoKuk běží z místa, kam nejde zapisovat: přímo z dmg,\n"
			+ "nebo ho macOS spustil z dočasné kopie, protože aplikace ještě nebyla přesunuta.\n\n"
			+ "Přetáhněte GeoKuk.app ve Finderu do složky Aplikace (data budou v ~/GeoKuk/data),\n"
			+ "nebo do vlastní složky, třeba ~/GeoKuk (přenosná verze, data budou vedle aplikace).\n"
			+ "Pak ho spusťte odtud.";

	/** GeoKuk z balíku pro macOS: v Docku jméno a ikona aplikace místo „java“, spouštěč totiž pouští GeoKuk jako další proces. */
	static void pridejMac(final List<String> prikaz, final File adresar) {
		if (aplikaceMac(adresar) == null) {
			return;
		}
		prikaz.add("-Xdock:name=GeoKuk");
		prikaz.add("-Dapple.awt.application.name=GeoKuk");
		final File ikona = new File(adresar.getParentFile(), "geokuk.icns");
		if (ikona.isFile()) {
			prikaz.add("-Xdock:icon=" + ikona.getPath());
		}
	}

	/**
	 * Dlaždice offline mapy má na displeji s 200 % těsně přes 1 MB. Kus větší než půl bloku haldy zabere v G1 celé bloky, takže s výchozími 1 až 2 MB by dlaždice brala
	 * dvojnásobek. Při větší paměti volí Java bloky aspoň 4 MB sama.
	 */
	static void pridejVelikostBloku(final List<String> prikaz, final int pametMb) {
		if (pametMb <= 8192) {
			prikaz.add("-XX:G1HeapRegionSize=4m");
		}
	}

	/**
	 * Bez dalšího sběru odpadu by si Java paměť uvolněnou po vypnutí zdroje nechala; pravidelný sběr ji v klidu vrátí systému. Starší Java než 12 přepínač nezná a s ním by
	 * se nespustila.
	 */
	static void pridejVraceniPameti(final List<String> prikaz, final String verzeJavy) {
		try {
			final String[] casti = verzeJavy.split("\\.");
			final int hlavni = Integer.parseInt("1".equals(casti[0]) && casti.length > 1 ? casti[1] : casti[0]);
			if (hlavni >= 12) {
				prikaz.add("-XX:G1PeriodicGCInterval=60000");
				// Po sběru odpadu se nevyužitá halda vrátí systému.
				prikaz.add("-XX:MinHeapFreeRatio=10");
				prikaz.add("-XX:MaxHeapFreeRatio=30");
			}
		} catch (final RuntimeException e) {
			// neznámá verze: raději bez přepínače
		}
	}

	/** Mimo složku programu nic: dočasné soubory do data/tmp, bez hsperfdata v systémovém TEMP. */
	static void pridejDocasnouSlozku(final List<String> prikaz, final File data) {
		final File docasne = new File(data, "tmp");
		// Do nezapisovatelné data/tmp by sqlite-jdbc nerozbalil knihovnu, pak zůstane systémový TEMP.
		if (lzeZapsat(docasne)) {
			prikaz.add("-Djava.io.tmpdir=" + docasne.getPath());
		}
	}

	/** Složku vytvoří, když chybí, a zkusí do ní zapsat soubor. */
	public static boolean lzeZapsat(final File slozka) {
		try {
			Files.createDirectories(slozka.toPath());
			final File zkouska = File.createTempFile("zapis", ".tmp", slozka);
			return zkouska.delete();
		} catch (final IOException | RuntimeException e) {
			return false;
		}
	}

	static File adresarSpoustece() throws URISyntaxException {
		final File umisteni = new File(Start.class.getProtectionDomain().getCodeSource().getLocation().toURI());
		return umisteni.isFile() ? umisteni.getParentFile() : new File("").getAbsoluteFile();
	}

	/**
	 * Složka, kterou uživatel vidí: nad podsložkou program přenosného GeoKuku, jinak složka programu. U balíku pro macOS složka s {@code GeoKuk.app}, v Aplikacích
	 * {@code ~/GeoKuk}.
	 */
	public static File koren(final File adresarProgramu) {
		return koren(adresarProgramu, new File(System.getProperty("user.home", "")));
	}

	static File koren(final File adresarProgramu, final File domov) {
		final File aplikace = aplikaceMac(adresarProgramu);
		if (aplikace != null) {
			final File slozka = aplikace.getParentFile();
			return slozka == null || vAplikacich(slozka, domov) ? new File(domov, SLOZKA_V_DOMOVE) : slozka;
		}
		final File nad = adresarProgramu.getParentFile();
		return nad != null && SLOZKA_PROGRAMU.equalsIgnoreCase(adresarProgramu.getName()) && new File(adresarProgramu, "start.jar").isFile() ? nad : adresarProgramu;
	}

	/** Balík {@code *.app}, když program běží z jeho {@code Contents/Resources/program}, jinak null. */
	public static File aplikaceMac(final File adresarProgramu) {
		if (!SLOZKA_PROGRAMU.equals(adresarProgramu.getName()) || !new File(adresarProgramu, "start.jar").isFile()) {
			return null;
		}
		final File resources = adresarProgramu.getParentFile();
		final File contents = resources == null ? null : resources.getParentFile();
		final File aplikace = contents == null ? null : contents.getParentFile();
		return aplikace != null && "Resources".equals(resources.getName()) && "Contents".equals(contents.getName()) && aplikace.getName().endsWith(".app") ? aplikace : null;
	}

	/** Složka Aplikace systému nebo uživatele, i její podsložky. Souborový systém Macu nerozlišuje velikost písmen. */
	static boolean vAplikacich(final File slozka, final File domov) {
		final String cesta = proPorovnani(slozka);
		return cesta.startsWith("/applications/") || cesta.startsWith(proPorovnani(new File(domov, "Applications")));
	}

	/** Absolutní cesta malými písmeny s oddělovačem {@code /} a lomítkem na konci (testy běží i ve Windows). */
	private static String proPorovnani(final File slozka) {
		return slozka.getAbsolutePath().replace(File.separatorChar, '/').toLowerCase(java.util.Locale.ROOT) + "/";
	}

	/** Zamkne zámek běžícího programu na celou dobu běhu, nebo vrátí null, když ho drží jiná instance. */
	public static FileLock zamkni(final File zamek) {
		try {
			// Na Javě 8–12 createDirectories hlásí chybu u existující složky, která je symbolickým odkazem.
			if (!zamek.getParentFile().isDirectory()) {
				Files.createDirectories(zamek.getParentFile().toPath());
			}
			@SuppressWarnings("resource") // kanál musí zůstat otevřený, dokud program běží
			final FileChannel kanal = new RandomAccessFile(zamek, "rw").getChannel();
			final FileLock lock = kanal.tryLock();
			if (lock == null) {
				kanal.close();
			}
			return lock;
		} catch (final IOException | OverlappingFileLockException e) {
			return null;
		}
	}

	/** Počká, až zámek nikdo nedrží. */
	static boolean pockejNaUkonceni(final File zamek, final long maxMs) throws InterruptedException {
		final long konec = System.currentTimeMillis() + maxMs;
		do {
			if (!jeZamceno(zamek)) {
				return true;
			}
			Thread.sleep(200);
		} while (System.currentTimeMillis() < konec);
		return false;
	}

	/** Zámek drží jiná instance. Zámek, který nejde ani vytvořit (nezapisovatelná složka), nikdo nedrží. */
	public static boolean jeZamceno(final File zamek) {
		try (FileChannel kanal = new RandomAccessFile(zamek, "rw").getChannel()) {
			final FileLock lock = kanal.tryLock();
			if (lock == null) {
				return true;
			}
			lock.release();
			return false;
		} catch (final OverlappingFileLockException e) {
			return true;
		} catch (final IOException e) {
			return false;
		}
	}

	interface Vymena {
		void vymen(File adresar) throws IOException;
	}

	/** Novou verzi právě instaluje jiný spouštěč. */
	static final class ProbihaVymena extends IOException {
		private static final long serialVersionUID = 1L;

		ProbihaVymena() {
			super("novou verzi instaluje jiný spouštěč");
		}
	}

	/**
	 * Vymění staženou novou verzi a vrátí jar ke spuštění. Když výměna selže (soubor drží jiný program), spustí se stávající verze, a když
	 * chybí, předchozí verze z .bak; nová verze se zkusí nainstalovat při dalším spuštění. Vrátí null, když není co spustit.
	 *
	 * @throws ProbihaVymena
	 *             jiný spouštěč je uprostřed výměny a jar zrovna není na místě; záloha se nespouští, instalace se nepokazila
	 */
	static File vyberJar(final File adresar, final Vymena vymena) throws ProbihaVymena {
		ProbihaVymena probiha = null;
		try {
			vymena.vymen(adresar);
		} catch (final IOException e) {
			probiha = e instanceof ProbihaVymena ? (ProbihaVymena) e : null;
			System.err.println("Výměna " + JAR + " selhala: " + e);
			zapisDoLogu(adresar, "Výměna " + JAR + " selhala: " + e);
		}
		final File jar = new File(adresar, JAR);
		final File bak = new File(adresar, JAR + ".bak");
		if (probiha != null && !jeSpustitelny(jar)) {
			throw probiha;
		}
		if (jar.isFile()) {
			// Poškozený jar (třeba přerušený zápis po aktualizaci) by se nespustil a uživatel by nic neviděl.
			if (!jeSpustitelny(jar) && bak.isFile() && jeSpustitelny(bak)) {
				System.err.println(JAR + " nejde spustit, spouštím předchozí verzi " + bak);
				return bak;
			}
			return jar;
		}
		return bak.isFile() ? bak : null;
	}

	/** Spouštěč nemá logování programu, chyby výměny se zapíšou do data/log/start.log; selhání zápisu nevadí. */
	static void zapisDoLogu(final File adresar, final String text) {
		try {
			final File log = new File(new File(koren(adresar), "data"), "log");
			Files.createDirectories(log.toPath());
			Files.write(new File(log, "start.log").toPath(), (java.time.LocalDateTime.now() + " " + text + System.lineSeparator()).getBytes(java.nio.charset.StandardCharsets.UTF_8),
					StandardOpenOption.CREATE, StandardOpenOption.APPEND);
		} catch (final IOException | RuntimeException e) {
			// bez logu se spustí dál
		}
	}

	/** Když se spouští záloha místo geokuk.jar, GeoKuk se dozví proč. */
	static void pridejZalohu(final List<String> prikaz, final File adresar, final File jar) {
		if (jar.getName().equals(JAR + ".bak")) {
			prikaz.add("-D" + ZALOHA + "=" + (new File(adresar, JAR).isFile() ? ZALOHA_POSKOZENY : ZALOHA_CHYBI));
		}
	}

	/** Jar s manifestem, který říká, co spustit. */
	static boolean jeSpustitelny(final File jar) {
		try (JarFile jf = new JarFile(jar)) {
			final Manifest manifest = jf.getManifest();
			return manifest != null && manifest.getMainAttributes().getValue(Attributes.Name.MAIN_CLASS) != null;
		} catch (final IOException | RuntimeException e) {
			return false;
		}
	}

	/** Stažená nová verze nahradí starou. Při dvojím spuštění mění jar jen jeden spouštěč, druhý na něj počká. */
	static void vymenJar(final File adresar) throws IOException {
		vymenJar(adresar, CEKANI_NA_VYMENU_MS);
	}

	static void vymenJar(final File adresar, final long cekaniMs) throws IOException {
		if (!new File(adresar, JAR + ".new").isFile()) {
			return;
		}
		final File data = new File(koren(adresar), "data");
		if (!lzeZapsat(data)) {
			// Bez zapisovatelné složky data není kam dát zámek.
			vymenJarBezZamku(adresar);
			return;
		}
		try (FileChannel kanal = otevriZamekVymeny(data)) {
			if (kanal != null) {
				pockejNaZamek(kanal, cekaniMs);
			}
			vymenJarBezZamku(adresar);
		}
	}

	/** Null, když zámek nejde otevřít (třeba patří jinému uživateli); nová verze se pak nainstaluje bez něj. */
	private static FileChannel otevriZamekVymeny(final File data) {
		try {
			return new RandomAccessFile(new File(data, ZAMEK_VYMENY), "rw").getChannel();
		} catch (final IOException e) {
			return null;
		}
	}

	/** Zámek drží až do zavření kanálu. */
	private static void pockejNaZamek(final FileChannel kanal, final long maxMs) throws IOException {
		final long konec = System.nanoTime() + maxMs * 1_000_000;
		while (!zkusZamknout(kanal)) {
			if (System.nanoTime() > konec) {
				throw new ProbihaVymena();
			}
			try {
				Thread.sleep(50);
			} catch (final InterruptedException e) {
				Thread.currentThread().interrupt();
				throw new InterruptedIOException("čekání na jiný spouštěč bylo přerušeno");
			}
		}
	}

	/** Když souborový systém zamykat neumí, nikdo jiný zámek nedrží. */
	static boolean zkusZamknout(final FileChannel kanal) {
		try {
			return kanal.tryLock() != null;
		} catch (final OverlappingFileLockException e) {
			return false;
		} catch (final IOException e) {
			return true;
		}
	}

	/** Stará verze zůstane jako .bak, když jde spustit. */
	private static void vymenJarBezZamku(final File adresar) throws IOException {
		final Path nova = new File(adresar, JAR + ".new").toPath();
		if (!Files.isRegularFile(nova)) {
			return;
		}
		final Path jar = new File(adresar, JAR).toPath();
		if (Files.exists(jar)) {
			// Poškozený jar nesmí přepsat funkční zálohu.
			if (jeSpustitelny(jar.toFile())) {
				Files.move(jar, new File(adresar, JAR + ".bak").toPath(), StandardCopyOption.REPLACE_EXISTING);
			} else {
				Files.delete(jar);
			}
		}
		Files.move(nova, jar);
	}

	private static File java() {
		final File bin = new File(System.getProperty("java.home"), "bin");
		final File javaw = new File(bin, "javaw.exe");
		if (javaw.isFile()) {
			return javaw;
		}
		final File javaExe = new File(bin, "java.exe");
		return javaExe.isFile() ? javaExe : new File(bin, "java");
	}

	/** Paměť z nastavení, jinak polovina fyzické paměti, nejméně 1 GB a nejvýš 3 GB, od 16 GB počítače (15 GB hlášené paměti) 4 GB. */
	static int pametMb(final File nastaveni, final long fyzickaMb) {
		final int zNastaveni = pametZNastaveni(nastaveni);
		if (zNastaveni >= 256) {
			return zNastaveni;
		}
		return automatickaPametMb(fyzickaMb);
	}

	/** Paměť, kterou spouštěč dá programu bez nastavení. */
	public static int automatickaPametMb(final long fyzickaMb) {
		if (fyzickaMb >= PRAH_VELKA_PAMET_MB) {
			return VELKA_PAMET_MB;
		}
		return (int) Math.max(MIN_PAMET_MB, Math.min(MAX_PAMET_MB, fyzickaMb / 2));
	}

	/** Volby zobrazení z nastavení; výchozí je zvětšení podle systému i Direct3D. */
	static void pridejGrafiku(final List<String> prikaz, final File nastaveni) {
		if ("false".equals(hodnotaZNastaveni(nastaveni, ZVETSENI_KLIC))) {
			prikaz.add("-Dsun.java2d.uiScale=1");
		}
		if ("false".equals(hodnotaZNastaveni(nastaveni, DIRECT3D_KLIC))) {
			prikaz.add("-Dsun.java2d.d3d=false");
			prikaz.add("-Dsun.java2d.noddraw=true");
		}
	}

	/** Obrázek z manifestu kreslí Java jen na hlavním monitoru; u okna na vedlejším se vypne a program ukáže vlastní. */
	static void pridejUvod(final List<String> prikaz, final File nastaveni) {
		final String stred = hodnotaZNastaveni(nastaveni, UVOD_KLIC);
		if (stred != null && stred.matches("-?\\d{1,6},-?\\d{1,6}")) {
			prikaz.add("-splash:");
			prikaz.add("-D" + UVOD + "=" + stred);
		}
	}

	static int pametZNastaveni(final File nastaveni) {
		try {
			final String hodnota = hodnotaZNastaveni(nastaveni, PAMET_KLIC);
			return hodnota == null ? 0 : Integer.parseInt(hodnota.trim());
		} catch (final NumberFormatException e) {
			return 0;
		}
	}

	/** Hodnota z uzlu {@code geokuk/current/vseobecne}, nebo null. */
	static String hodnotaZNastaveni(final File nastaveni, final String klic) {
		if (!nastaveni.isFile()) {
			return null;
		}
		try (InputStream in = new FileInputStream(nastaveni)) {
			final DocumentBuilder db = DocumentBuilderFactory.newInstance().newDocumentBuilder();
			db.setEntityResolver((publicId, systemId) -> new InputSource(new StringReader("")));
			db.setErrorHandler(null);
			Element uzel = (Element) db.parse(in).getDocumentElement().getElementsByTagName("root").item(0);
			for (final String jmeno : new String[] { "geokuk", "current", "vseobecne" }) {
				uzel = dite(uzel, "node", jmeno);
				if (uzel == null) {
					return null;
				}
			}
			for (Node map = uzel.getFirstChild(); map != null; map = map.getNextSibling()) {
				if (map instanceof Element && "map".equals(((Element) map).getTagName())) {
					for (Node e = map.getFirstChild(); e != null; e = e.getNextSibling()) {
						if (e instanceof Element && klic.equals(((Element) e).getAttribute("key"))) {
							return ((Element) e).getAttribute("value");
						}
					}
				}
			}
		} catch (final IOException | ParserConfigurationException | SAXException | RuntimeException e) {
			// poškozené nastavení ohlásí GeoKuk, spouštěč použije výchozí hodnoty
		}
		return null;
	}

	private static Element dite(final Element rodic, final String tag, final String jmeno) {
		if (rodic == null) {
			return null;
		}
		for (Node n = rodic.getFirstChild(); n != null; n = n.getNextSibling()) {
			if (n instanceof Element && tag.equals(((Element) n).getTagName()) && jmeno.equals(((Element) n).getAttribute("name"))) {
				return (Element) n;
			}
		}
		return null;
	}

	public static long fyzickaPametMb() {
		final OperatingSystemMXBean os = ManagementFactory.getOperatingSystemMXBean();
		for (final String metoda : new String[] { "getTotalMemorySize", "getTotalPhysicalMemorySize" }) {
			try {
				final Method m = Class.forName("com.sun.management.OperatingSystemMXBean").getMethod(metoda);
				return ((Long) m.invoke(os)) / MB;
			} catch (final Exception | LinkageError e) {
				// zkusí se další
			}
		}
		return 2L * MIN_PAMET_MB;
	}

	/** Jak spouštěč ohlásí chybu; test ji zachytí bez okna. */
	static java.util.function.Consumer<String> hlaseni = Start::ukazChybu;

	private static void chyba(final String text) {
		hlaseni.accept(text);
	}

	private static void ukazChybu(final String text) {
		try {
			JOptionPane.showMessageDialog(null, text, "GeoKuk", JOptionPane.ERROR_MESSAGE);
		} catch (final Throwable t) {
			System.err.println(text);
		}
	}

	private Start() {}
}
