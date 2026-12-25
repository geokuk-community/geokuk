package cz.geokuk.core.napoveda;

import java.io.*;
import java.math.BigInteger;
import java.net.URL;
import java.net.URLConnection;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.PublicKey;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.jar.JarFile;
import java.util.jar.Manifest;

import javax.swing.JOptionPane;

import cz.geokuk.core.program.FConst;
import cz.geokuk.core.program.UmisteniProgramu;
import cz.geokuk.framework.Dlg;
import cz.geokuk.framework.MySwingWorker0;
import cz.geokuk.start.Start;
import cz.geokuk.util.net.Urls;
import lombok.extern.slf4j.Slf4j;

/**
 * Stáhne novou verzi. V přenosné verzi ji uloží jako geokuk.jar.new, kterou při příštím spuštění vymění spouštěč start.jar, a rovnou nahradí i
 * start.jar. Jinde než ve Windows jde běžící jar nahradit hned, starý zůstane jako .bak.
 */
@Slf4j
public class StahnoutAktualizaciSwingWorker extends MySwingWorker0<Void, Void> {

	static final String JAR = "geokuk.jar";
	static final String START = "start.jar";

	/** Nová verze potřebuje novější Javu, než ve které program běží. */
	static class YNovaJava extends IOException {
		private static final long serialVersionUID = 1L;

		final String minimalni;

		YNovaJava(final String minimalni) {
			super("Nová verze potřebuje Javu " + minimalni + ", program běží v Javě " + VerzeJavy.aktualni() + ".");
			this.minimalni = minimalni;
		}
	}

	private static final AtomicBoolean STAHUJE_SE = new AtomicBoolean();

	private final String verze;

	StahnoutAktualizaciSwingWorker(final String verze) {
		this.verze = verze;
	}

	/** Spustí stažení, když zrovna neběží jiné; vrátí false, když už se stahuje. */
	public static boolean spust(final String verze) {
		if (!zacni()) {
			return false;
		}
		new StahnoutAktualizaciSwingWorker(verze).execute();
		return true;
	}

	static boolean zacni() {
		return STAHUJE_SE.compareAndSet(false, true);
	}

	static void skoncilo() {
		STAHUJE_SE.set(false);
	}

	/** Jméno jaru, z kterého program běží, když leží v {@code adresar}; jinak {@code geokuk.jar}. */
	static String jmenoJaru(final File spusteny, final File adresar) {
		if (spusteny != null && spusteny.isFile() && spusteny.getName().endsWith(".jar") && adresar.equals(spusteny.getParentFile())) {
			return spusteny.getName();
		}
		return JAR;
	}

	private static File spustenyJar() {
		try {
			return new File(StahnoutAktualizaciSwingWorker.class.getProtectionDomain().getCodeSource().getLocation().toURI());
		} catch (final Exception e) {
			return null;
		}
	}

	static boolean prenosna(final File adresar) {
		return new File(adresar, START).isFile();
	}

	private static boolean windows() {
		return System.getProperty("os.name", "").startsWith("Windows");
	}

	/**
	 * Ve Windows jar vymění jen spouštěč přenosné verze. Do nezapisovatelné složky (GeoKuk.app v Aplikacích u uživatele bez práv správce) se nainstalovat nedá, pak se
	 * nabídne stránka ke stažení.
	 */
	static boolean lzeInstalovat() {
		return FConst.JAR_DIR_EXISTUJE && lzeInstalovat(FConst.JAR_DIR, windows());
	}

	static boolean lzeInstalovat(final File adresar, final boolean windows) {
		return (prenosna(adresar) || !windows) && Start.lzeZapsat(adresar);
	}

	/**
	 * Stáhne verzi {@code verze} ze složky vydání {@code zakladUrl}. Součty souborů bere z podepsaného {@code SHA256SUMS}. Bez spouštěče nahradí jar se
	 * jménem {@code spusteny}, z kterého program běží.
	 */
	static void stahni(final String zakladUrl, final String verze, final File adresar, final String spusteny) throws IOException {
		stahni(zakladUrl, verze, adresar, spusteny, PodpisVydani.znameKlice());
	}

	static void stahni(final String zakladUrl, final String verze, final File adresar, final String spusteny, final Map<String, PublicKey> klice) throws IOException {
		final Map<String, String> soucty = overeneSoucty(zakladUrl, verze, klice);
		ocekavanySoucet(soucty, JAR);
		if (prenosna(adresar)) {
			ocekavanySoucet(soucty, START);
		}
		final String minimalni = minimalniJava(zakladUrl, soucty);
		if (VerzeJavy.jeStarsi(VerzeJavy.aktualni(), minimalni)) {
			throw new YNovaJava(minimalni);
		}
		uklidPart(adresar);
		final Stazeny jar = stahniOverene(zakladUrl, JAR, adresar, soucty);
		if (prenosna(adresar)) {
			Stazeny start = null;
			try {
				start = stahniOverene(zakladUrl, START, adresar, soucty);
				instalujPrenosnou(jar, start, adresar, PRESUN);
			} finally {
				Files.deleteIfExists(jar.soubor);
				if (start != null) {
					Files.deleteIfExists(start.soubor);
				}
			}
		} else {
			final File stary = new File(adresar, spusteny);
			presun(jar, stary, new File(adresar, spusteny + ".bak"), PRESUN, true);
		}
	}

	/**
	 * Oba soubory jsou stažené a ověřené. Nejdřív se vymění spouštěč a jako poslední vznikne {@code geokuk.jar.new}: spouštěč instaluje jen to, co
	 * v {@code .new} je, takže přerušení mezi přesuny nenechá novou verzi čekat se starým spouštěčem.
	 */
	static void instalujPrenosnou(final Stazeny jar, final Stazeny start, final File adresar, final Presun presun) throws IOException {
		presun(start, new File(adresar, START), new File(adresar, START + ".bak"), presun, false);
		// Záloha spouštěče je jen na dobu výměny.
		Files.deleteIfExists(new File(adresar, START + ".bak").toPath());
		presun(jar, new File(adresar, JAR + ".new"));
	}

	/** Verzi, kterou už čeká {@code geokuk.jar.new} na výměnu spouštěčem, není třeba stahovat znovu. */
	static boolean uzStazena(final File adresar, final String verze) {
		return prenosna(adresar) && verze.equals(stazenaVerze(adresar));
	}

	/** Verze v manifestu {@code geokuk.jar.new}, nebo null, když tam žádná stažená verze není. */
	static String stazenaVerze(final File adresar) {
		final File nova = new File(adresar, JAR + ".new");
		if (!nova.isFile()) {
			return null;
		}
		try (JarFile jf = new JarFile(nova)) {
			final Manifest manifest = jf.getManifest();
			return manifest == null ? null : manifest.getMainAttributes().getValue("Geokuk-Version");
		} catch (final IOException | RuntimeException e) {
			return null;
		}
	}

	/** Smaže dočasné soubory, které zůstaly po přerušeném stahování. */
	private static void uklidPart(final File adresar) {
		final long hodinaZpet = System.currentTimeMillis() - 60L * 60 * 1000;
		final File[] parts = adresar.listFiles((d, n) -> (n.startsWith(JAR + ".") || n.startsWith(START + ".")) && n.endsWith(".part"));
		if (parts != null) {
			for (final File f : parts) {
				if (f.lastModified() < hodinaZpet && !f.delete()) {
					log.warn("Nepodařilo se smazat {}", f);
				}
			}
		}
	}

	/** Stažený a ověřený dočasný soubor. */
	static class Stazeny {
		final Path soubor;
		final String soucet;

		Stazeny(final Path soubor, final String soucet) {
			this.soubor = soubor;
			this.soucet = soucet;
		}
	}

	/**
	 * Ověří součet a přesune soubor na místo, pak ověří, co na místě opravdu je. Při nesouhlasu smaže jen vlastní dočasný soubor nebo .new,
	 * stávající program nechá.
	 */
	static void presun(final Stazeny stazeny, final File cil) throws IOException {
		presun(stazeny, cil, null, PRESUN, false);
	}

	interface Presun {
		void presun(Path odkud, Path kam) throws IOException;
	}

	private static final Presun PRESUN = (odkud, kam) -> Files.move(odkud, kam, StandardCopyOption.REPLACE_EXISTING);

	/**
	 * Jako {@link #presun(Stazeny, File)}; je-li {@code zaloha}, existující cíl se do ní nejdřív zkopíruje (a nechá tam, když {@code zalohuNechat})
	 * a při nesouhlasu součtu po přesunu se cíl z ní vrátí.
	 */
	static void presun(final Stazeny stazeny, final File cil, final File zaloha, final Presun presun, final boolean zalohuNechat) throws IOException {
		if (!soucet(stazeny.soubor).equalsIgnoreCase(stazeny.soucet)) {
			Files.deleteIfExists(stazeny.soubor);
			throw new IOException("Soubor " + cil.getName() + " se po stažení změnil.");
		}
		final boolean zalohovano = zaloha != null && cil.isFile();
		if (zalohovano) {
			Files.copy(cil.toPath(), zaloha.toPath(), StandardCopyOption.REPLACE_EXISTING);
		}
		presun.presun(stazeny.soubor, cil.toPath());
		if (!soucet(cil.toPath()).equalsIgnoreCase(stazeny.soucet)) {
			if (cil.getName().endsWith(".new")) {
				Files.deleteIfExists(cil.toPath());
			} else if (zalohovano) {
				Files.copy(zaloha.toPath(), cil.toPath(), StandardCopyOption.REPLACE_EXISTING);
				if (!zalohuNechat) {
					Files.deleteIfExists(zaloha.toPath());
				}
			}
			throw new IOException("Soubor " + cil.getName() + " se po stažení změnil.");
		}
	}

	/** Stáhne {@code SHA256SUMS} a jeho podpis ze složky vydání a vrátí ověřené součty. */
	private static Map<String, String> overeneSoucty(final String zakladUrl, final String verze, final Map<String, PublicKey> klice) throws IOException {
		final byte[] soucty;
		final byte[] podpis;
		try {
			soucty = stahniData(zakladUrl + PodpisVydani.SOUCTY);
			podpis = stahniData(zakladUrl + PodpisVydani.PODPIS);
		} catch (final FileNotFoundException e) {
			throw new PodpisVydani.YNeplatnyPodpis("Ve vydání chybí " + PodpisVydani.SOUCTY + " nebo " + PodpisVydani.PODPIS + ".", e);
		}
		return PodpisVydani.over(soucty, podpis, verze, klice);
	}

	private static String ocekavanySoucet(final Map<String, String> soucty, final String jmeno) throws IOException {
		final String soucet = soucty.get(jmeno);
		if (soucet == null) {
			throw new PodpisVydani.YNeplatnyPodpis("Soubor " + jmeno + " není v " + PodpisVydani.SOUCTY + ".");
		}
		return soucet;
	}

	/** Nejnižší Java nové verze. Když ji nejde zjistit, nová verze se neinstaluje. */
	private static String minimalniJava(final String zakladUrl, final Map<String, String> soucty) throws IOException {
		final String ocekavany = ocekavanySoucet(soucty, VerzeJavy.SOUBOR);
		final byte[] data;
		try {
			data = stahniData(zakladUrl + VerzeJavy.SOUBOR);
		} catch (final IOException e) {
			throw new IOException("Nepodařilo se zjistit, jakou Javu nová verze potřebuje: " + e.getMessage(), e);
		}
		if (!soucet(data).equalsIgnoreCase(ocekavany)) {
			throw new IOException("Kontrolní součet staženého souboru " + VerzeJavy.SOUBOR + " nesouhlasí.");
		}
		try (Reader rdr = new InputStreamReader(new ByteArrayInputStream(data), StandardCharsets.UTF_8)) {
			final Properties p = new Properties();
			p.load(rdr);
			final String minimalni = p.getProperty("minimalni");
			if (minimalni == null || minimalni.trim().isEmpty()) {
				throw new IOException("v souboru " + VerzeJavy.SOUBOR + " chybí nejnižší Java");
			}
			return minimalni;
		} catch (final IOException e) {
			throw new IOException("Nepodařilo se zjistit, jakou Javu nová verze potřebuje: " + e.getMessage(), e);
		}
	}

	/** Stáhne soubor do vlastního dočasného souboru, zapíše ho na disk a ověří kontrolní součet. */
	private static Stazeny stahniOverene(final String zakladUrl, final String jmeno, final File adresar, final Map<String, String> soucty) throws IOException {
		final String ocekavanySoucet = ocekavanySoucet(soucty, jmeno);
		// File.createTempFile dá běžná práva podle umask, aby jar mohli spustit i ostatní uživatelé.
		final Path docasny = File.createTempFile(jmeno + ".", ".part", adresar).toPath();
		try {
			try (InputStream in = otevri(zakladUrl + jmeno); FileOutputStream out = new FileOutputStream(docasny.toFile())) {
				final byte[] buf = new byte[64 * 1024];
				int n;
				while ((n = in.read(buf)) >= 0) {
					out.write(buf, 0, n);
				}
				out.getFD().sync();
			}
			if (!soucet(docasny).equalsIgnoreCase(ocekavanySoucet)) {
				throw new IOException("Kontrolní součet staženého souboru " + jmeno + " nesouhlasí.");
			}
			return new Stazeny(docasny, ocekavanySoucet);
		} catch (final IOException | RuntimeException e) {
			Files.deleteIfExists(docasny);
			throw e;
		}
	}

	static String soucet(final Path soubor) throws IOException {
		final MessageDigest md;
		try {
			md = MessageDigest.getInstance("SHA-256");
		} catch (final NoSuchAlgorithmException e) {
			throw new IllegalStateException(e);
		}
		try (InputStream in = new DigestInputStream(Files.newInputStream(soubor), md)) {
			final byte[] buf = new byte[64 * 1024];
			while (in.read(buf) >= 0) {
				// jen čte kvůli součtu
			}
		}
		return String.format("%064x", new BigInteger(1, md.digest()));
	}

	static String soucet(final byte[] data) {
		try {
			return String.format("%064x", new BigInteger(1, MessageDigest.getInstance("SHA-256").digest(data)));
		} catch (final NoSuchAlgorithmException e) {
			throw new IllegalStateException(e);
		}
	}

	private static InputStream otevri(final String url) throws IOException {
		final URLConnection connection = Urls.of(url).openConnection();
		connection.setRequestProperty("User-Agent", "Geokuk/" + FConst.VERSION + " (" + FConst.WEB_PAGE_URL + ")");
		connection.setConnectTimeout(60000);
		connection.setReadTimeout(60000);
		return connection.getInputStream();
	}

	private static byte[] stahniData(final String url) throws IOException {
		try (InputStream in = otevri(url)) {
			return PodpisVydani.precti(in);
		}
	}

	@Override
	protected Void doInBackground() throws Exception {
		if (uzStazena(FConst.JAR_DIR, verze)) {
			log.info("Verze {} je už stažená a čeká na instalaci při příštím spuštění.", verze);
			return null;
		}
		stahni(FConst.RELEASE_DOWNLOAD_URL + "v" + verze + "/", verze, FConst.JAR_DIR, jmenoJaru(spustenyJar(), FConst.JAR_DIR));
		return null;
	}

	@Override
	protected void donex() throws Exception {
		try {
			ukazVysledek();
		} finally {
			skoncilo();
		}
	}

	void ukazVysledek() throws Exception {
		try {
			get();
			Diagnostika.zaznamenej("Stažena verze " + verze);
			if (!Restart.lze()) {
				Dlg.info("Verze " + verze + " je stažená. Nainstaluje se, až GeoKuk ukončíte a spustíte znovu.", "Aktualizace");
				return;
			}
			final Object[] volby = { "Restartovat", "Později" };
			final int volba = JOptionPane.showOptionDialog(Dlg.parentFrame(), "Verze " + verze + " je stažená a nainstaluje se při příštím spuštění.\nRestartovat GeoKuk teď?",
					"Aktualizace", JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE, null, volby, volby[0]);
			if (volba == 0) {
				Diagnostika.zaznamenej("Restart po aktualizaci");
				Restart.restartuj();
			}
		} catch (final ExecutionException e) {
			if (e.getCause() instanceof YNovaJava) {
				Diagnostika.zaznamenej("Verze " + verze + " potřebuje novější Javu");
				Dlg.info(radaNovaJava((YNovaJava) e.getCause(), verze, VerzeJavy.jePribalena()), "Aktualizace");
				return;
			}
			log.error("Stažení aktualizace selhalo.", e.getCause());
			Diagnostika.zaznamenej("Stažení verze " + verze + " selhalo: " + e.getCause());
			Dlg.error("Novou verzi se nepodařilo stáhnout: " + e.getCause().getMessage() + "\nStáhněte ji ručně z " + FConst.RELEASE_TAG_URL + verze);
		}
	}

	/**
	 * Co dělat, když nová verze potřebuje novější Javu. S přibalenou Javou pomůže nový balík s programem, s vlastní Javou (Linux, macOS s {@code geokuk.jar})
	 * je potřeba nainstalovat novější Javu.
	 */
	static String radaNovaJava(final YNovaJava chyba, final String verze, final boolean pribalenaJava) {
		if (pribalenaJava) {
			return chyba.getMessage() + "\nStáhněte nový " + UmisteniProgramu.balik() + " s programem GeoKuk z " + FConst.RELEASE_TAG_URL + verze + "\na "
					+ UmisteniProgramu.jakNovyBalik() + ", data a nastavení zůstanou.";
		}
		return chyba.getMessage() + "\nNainstalujte Javu " + chyba.minimalni + " nebo novější a GeoKuk aktualizujte znovu, data a nastavení zůstanou.";
	}
}
