package cz.geokuk.start;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;

import org.junit.*;
import org.junit.rules.TemporaryFolder;

public class StartTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private void zapis(final File f, final String obsah) throws Exception {
		Files.write(f.toPath(), obsah.getBytes(StandardCharsets.UTF_8));
	}

	private String cti(final File f) throws Exception {
		return new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
	}

	@Test
	public void vymeniStazenyJar() throws Exception {
		final File d = tmp.getRoot();
		spustitelnyJar(new File(d, "geokuk.jar"));
		final byte[] stary = Files.readAllBytes(new File(d, "geokuk.jar").toPath());
		zapis(new File(d, "geokuk.jar.new"), "novy");
		Start.vymenJar(d);
		Assert.assertEquals("novy", cti(new File(d, "geokuk.jar")));
		Assert.assertArrayEquals(stary, Files.readAllBytes(new File(d, "geokuk.jar.bak").toPath()));
		Assert.assertFalse(new File(d, "geokuk.jar.new").exists());
	}

	@Test
	public void kdyzMeniJarJinySpoustecNicNemeni() throws Exception {
		final File d = tmp.getRoot();
		zapis(new File(d, "geokuk.jar"), "stary");
		zapis(new File(d, "geokuk.jar.new"), "novy");
		final java.nio.channels.FileLock zamek = Start.zamkni(new File(d, "data/" + Start.ZAMEK_VYMENY));
		try {
			Assert.assertThrows(IOException.class, () -> Start.vymenJar(d, 100));
		} finally {
			zamek.channel().close();
		}
		Assert.assertEquals("stary", cti(new File(d, "geokuk.jar")));
		Assert.assertEquals("novy", cti(new File(d, "geokuk.jar.new")));
	}

	@Test
	public void kdyzZamekNejdeOtevritVymeniJarBezNej() throws Exception {
		final File d = tmp.getRoot();
		zapis(new File(d, "geokuk.jar"), "stary");
		zapis(new File(d, "geokuk.jar.new"), "novy");
		Assert.assertTrue(new File(d, "data/" + Start.ZAMEK_VYMENY).mkdirs());
		Start.vymenJar(d, 100);
		Assert.assertEquals("novy", cti(new File(d, "geokuk.jar")));
		Assert.assertFalse(new File(d, "geokuk.jar.new").exists());
	}

	@Test
	public void kdyzZamykaniSelzeNaZamekSeNeceka() throws Exception {
		final java.nio.channels.FileChannel kanal = java.nio.channels.FileChannel.open(tmp.newFile("zamek").toPath(), java.nio.file.StandardOpenOption.WRITE);
		kanal.close();
		Assert.assertTrue("zavřený kanál hlásí chybu", Start.zkusZamknout(kanal));
	}

	/** První spouštěč už odsunul starý jar do .bak a nový ještě není na místě. */
	@Test
	public void uprostredCiziVymenySeZalohaNespusti() throws Exception {
		final File d = tmp.getRoot();
		spustitelnyJar(new File(d, "geokuk.jar.bak"));
		spustitelnyJar(new File(d, "geokuk.jar.new"));
		final java.nio.channels.FileLock zamek = Start.zamkni(new File(d, "data/" + Start.ZAMEK_VYMENY));
		try {
			Assert.assertThrows(Start.ProbihaVymena.class, () -> Start.vyberJar(d, a -> Start.vymenJar(a, 100)));
			spustitelnyJar(new File(d, "geokuk.jar"));
			Assert.assertEquals("jar na místě se spustí", new File(d, "geokuk.jar"), Start.vyberJar(d, a -> Start.vymenJar(a, 100)));
		} finally {
			zamek.channel().close();
		}
	}

	@Test
	public void druhySpoustecPockaNaVymenu() throws Exception {
		final File d = tmp.getRoot();
		spustitelnyJar(new File(d, "geokuk.jar"));
		final byte[] stary = Files.readAllBytes(new File(d, "geokuk.jar").toPath());
		zapis(new File(d, "geokuk.jar.new"), "novy");
		final java.nio.channels.FileLock zamek = Start.zamkni(new File(d, "data/" + Start.ZAMEK_VYMENY));
		final java.util.concurrent.FutureTask<Void> druhy = new java.util.concurrent.FutureTask<>(() -> {
			Start.vymenJar(d, 60_000);
			return null;
		});
		new Thread(druhy).start();
		try {
			Assert.assertThrows(java.util.concurrent.TimeoutException.class, () -> druhy.get(300, java.util.concurrent.TimeUnit.MILLISECONDS));
			Files.move(new File(d, "geokuk.jar").toPath(), new File(d, "geokuk.jar.bak").toPath());
			Files.move(new File(d, "geokuk.jar.new").toPath(), new File(d, "geokuk.jar").toPath());
		} finally {
			zamek.channel().close();
		}
		druhy.get(60, java.util.concurrent.TimeUnit.SECONDS);
		Assert.assertEquals("novy", cti(new File(d, "geokuk.jar")));
		Assert.assertArrayEquals(stary, Files.readAllBytes(new File(d, "geokuk.jar.bak").toPath()));
	}

	@Test
	public void bezNovehoJaruNicNemeni() throws Exception {
		final File d = tmp.getRoot();
		zapis(new File(d, "geokuk.jar"), "stary");
		Start.vymenJar(d);
		Assert.assertEquals("stary", cti(new File(d, "geokuk.jar")));
		Assert.assertFalse(new File(d, "geokuk.jar.bak").exists());
	}

	@Test
	public void pametPolovinaRamMezi1A3GbAOd16GbRam4Gb() {
		final File nic = new File(tmp.getRoot(), "neni.xml");
		Assert.assertEquals(1024, Start.pametMb(nic, 1024));
		Assert.assertEquals(2048, Start.pametMb(nic, 4096));
		Assert.assertEquals(3072, Start.pametMb(nic, 6144));
		Assert.assertEquals(3072, Start.pametMb(nic, 8192));
		Assert.assertEquals(3072, Start.pametMb(nic, 12000));
		Assert.assertEquals(3072, Start.pametMb(nic, 15000));
		Assert.assertEquals(4096, Start.pametMb(nic, 16076));
		Assert.assertEquals(4096, Start.pametMb(nic, 16379));
		Assert.assertEquals(4096, Start.pametMb(nic, 24000));
		Assert.assertEquals(4096, Start.pametMb(nic, 32768));
	}

	@Test
	public void pametZNastaveni() throws Exception {
		final File n = tmp.newFile("nastaveni.xml");
		zapis(n, "<?xml version=\"1.0\" encoding=\"UTF-8\"?><!DOCTYPE preferences SYSTEM \"http://java.sun.com/dtd/preferences.dtd\">"
				+ "<preferences><root type=\"user\"><map/><node name=\"geokuk\"><map/><node name=\"current\"><map/><node name=\"vseobecne\"><map>"
				+ "<entry key=\"pametMb\" value=\"6000\"/></map></node></node></node></root></preferences>");
		Assert.assertEquals(6000, Start.pametMb(n, 4096));
	}

	private File nastaveni(final String polozky) throws Exception {
		final File n = tmp.newFile("nastaveni.xml");
		zapis(n, "<?xml version=\"1.0\" encoding=\"UTF-8\"?><!DOCTYPE preferences SYSTEM \"http://java.sun.com/dtd/preferences.dtd\">"
				+ "<preferences><root type=\"user\"><map/><node name=\"geokuk\"><map/><node name=\"current\"><map/><node name=\"vseobecne\"><map>" + polozky
				+ "</map></node></node></node></root></preferences>");
		return n;
	}

	@Test
	public void grafikaVychoziBezPrepinacu() throws Exception {
		final List<String> prikaz = new ArrayList<>();
		Start.pridejGrafiku(prikaz, nastaveni("<entry key=\"pametMb\" value=\"2048\"/>"));
		Start.pridejGrafiku(prikaz, new File(tmp.getRoot(), "neni.xml"));
		Assert.assertEquals(Collections.emptyList(), prikaz);
	}

	@Test
	public void grafikaZNastaveni() throws Exception {
		final List<String> prikaz = new ArrayList<>();
		Start.pridejGrafiku(prikaz, nastaveni("<entry key=\"zvetseniPodleSystemu\" value=\"false\"/><entry key=\"direct3d\" value=\"false\"/>"));
		Assert.assertEquals(Arrays.asList("-Dsun.java2d.uiScale=1", "-Dsun.java2d.d3d=false", "-Dsun.java2d.noddraw=true"), prikaz);
	}

	@Test
	public void grafikaZapnutaBezPrepinacu() throws Exception {
		final List<String> prikaz = new ArrayList<>();
		Start.pridejGrafiku(prikaz, nastaveni("<entry key=\"zvetseniPodleSystemu\" value=\"true\"/><entry key=\"direct3d\" value=\"false\"/>"));
		Assert.assertEquals(Arrays.asList("-Dsun.java2d.d3d=false", "-Dsun.java2d.noddraw=true"), prikaz);
	}

	private List<String> uvod(final String hodnota) throws Exception {
		final List<String> prikaz = new ArrayList<>();
		final File n = nastaveni("<entry key=\"uvodniObrazekStred\" value=\"" + hodnota + "\"/>");
		Start.pridejUvod(prikaz, n);
		Assert.assertTrue(n.delete());
		return prikaz;
	}

	@Test
	public void uvodniObrazekNaVedlejsimMonitoru() throws Exception {
		Assert.assertEquals(Arrays.asList("-splash:", "-Dgeokuk.uvod=-640,500"), uvod("-640,500"));
	}

	@Test
	public void uvodniObrazekJinakZManifestu() throws Exception {
		Assert.assertEquals(Collections.emptyList(), uvod(""));
		Assert.assertEquals(Collections.emptyList(), uvod("1 -Xmx1m"));
		final List<String> prikaz = new ArrayList<>();
		Start.pridejUvod(prikaz, new File(tmp.getRoot(), "neni.xml"));
		Assert.assertEquals(Collections.emptyList(), prikaz);
	}

	@Test
	public void poskozeneNastaveniNevadi() throws Exception {
		final File n = tmp.newFile("nastaveni.xml");
		zapis(n, "<preferences><root");
		Assert.assertEquals(2048, Start.pametMb(n, 4096));
	}

	@Test
	public void hodnotaZNastaveniKteraNeniJeNull() throws Exception {
		Assert.assertNull("bez souboru", Start.hodnotaZNastaveni(new File(tmp.getRoot(), "neni.xml"), "pametMb"));
		final File n = nastaveni("<entry key=\"pametMb\" value=\"2048\"/>");
		Assert.assertEquals("2048", Start.hodnotaZNastaveni(n, "pametMb"));
		Assert.assertNull("bez klíče", Start.hodnotaZNastaveni(n, "direct3d"));
		zapis(n, "<preferences><root type=\"user\"><map/></root></preferences>");
		Assert.assertNull("bez uzlu", Start.hodnotaZNastaveni(n, "pametMb"));
		zapis(n, "<preferences><root");
		Assert.assertNull("poškozený soubor", Start.hodnotaZNastaveni(n, "pametMb"));
	}

	@Test
	public void korenNadSlozkouProgram() throws Exception {
		final File program = tmp.newFolder("GeoKuk", "program");
		zapis(new File(program, "start.jar"), "start");
		Assert.assertEquals(program.getParentFile(), Start.koren(program));
	}

	@Test
	public void korenJeSlozkaJaruMimoPrenosnouVerzi() throws Exception {
		final File program = tmp.newFolder("program");
		Assert.assertEquals(program, Start.koren(program));
		final File jinde = tmp.newFolder("jinde");
		zapis(new File(jinde, "start.jar"), "start");
		Assert.assertEquals(jinde, Start.koren(jinde));
	}

	/** Složka program uvnitř {@code <slozka>/GeoKuk.app/Contents/Resources}. */
	private File aplikace(final File slozka) throws Exception {
		final File program = new File(slozka, "GeoKuk.app/Contents/Resources/program");
		Assert.assertTrue(program.mkdirs());
		zapis(new File(program, "start.jar"), "start");
		return program;
	}

	@Test
	public void korenAplikaceMacJeSlozkaSAplikaci() throws Exception {
		final File slozka = tmp.newFolder("Mapy", "GeoKuk");
		final File domov = tmp.newFolder("domov");
		final File program = aplikace(slozka);
		Assert.assertEquals(new File(slozka, "GeoKuk.app"), Start.aplikaceMac(program));
		Assert.assertEquals(slozka, Start.koren(program, domov));
	}

	@Test
	public void korenAplikaceMacVAplikacichJeVDomove() throws Exception {
		final File domov = tmp.newFolder("domov");
		Assert.assertEquals(new File(domov, "GeoKuk"), Start.koren(aplikace(new File(domov, "Applications")), domov));
		Assert.assertEquals(new File(domov, "GeoKuk"), Start.koren(aplikace(new File(domov, "Applications/Mapy")), domov));
		Assert.assertFalse(Start.vAplikacich(new File(domov, "GeoKuk"), domov));
		Assert.assertFalse(Start.vAplikacich(new File(domov, "Applications2"), domov));
	}

	@Test
	public void systemovaSlozkaAplikace() {
		// Ve Windows je z /Applications cesta C:\Applications, systémová složka Aplikace je jen v macOS.
		Assume.assumeTrue(File.separatorChar == '/');
		final File domov = new File("/Users/kacer");
		Assert.assertTrue(Start.vAplikacich(new File("/Applications"), domov));
		Assert.assertTrue(Start.vAplikacich(new File("/applications/Utilities"), domov));
		Assert.assertFalse(Start.vAplikacich(new File("/Applications2"), domov));
		Assert.assertFalse(Start.vAplikacich(new File("/Users/kacer/GeoKuk"), domov));
	}

	@Test
	public void bezBalikuNeniAplikaceMac() throws Exception {
		final File program = tmp.newFolder("GeoKuk", "program");
		zapis(new File(program, "start.jar"), "start");
		Assert.assertNull(Start.aplikaceMac(program));
		final File bezStartu = tmp.newFolder("Jiny.app", "Contents", "Resources", "program");
		Assert.assertNull(Start.aplikaceMac(bezStartu));
		final File neniApp = tmp.newFolder("Jiny", "Contents", "Resources", "program");
		zapis(new File(neniApp, "start.jar"), "start");
		Assert.assertNull(Start.aplikaceMac(neniApp));
	}

	@Test
	public void aplikaceMacMaVDockuJmenoAIkonu() throws Exception {
		final File program = aplikace(tmp.getRoot());
		zapis(new File(program.getParentFile(), "geokuk.icns"), "ikona");
		final List<String> prikaz = new ArrayList<>();
		Start.pridejMac(prikaz, program);
		Assert.assertEquals(Arrays.asList("-Xdock:name=GeoKuk", "-Dapple.awt.application.name=GeoKuk", "-Xdock:icon=" + new File(program.getParentFile(), "geokuk.icns").getPath()), prikaz);
		final List<String> windows = new ArrayList<>();
		final File prenosna = tmp.newFolder("GeoKuk", "program");
		zapis(new File(prenosna, "start.jar"), "start");
		Start.pridejMac(windows, prenosna);
		Assert.assertTrue(windows.isEmpty());
	}

	@Test
	public void cekaNaUkonceniBeziciInstance() throws Exception {
		final File zamek = new File(tmp.getRoot(), "data/" + Start.ZAMEK);
		final java.nio.channels.FileLock drzeny = Start.zamkni(zamek);
		Assert.assertNotNull(drzeny);
		Assert.assertNull("Druhá instance zámek nedostane", Start.zamkni(zamek));
		Assert.assertFalse(Start.pockejNaUkonceni(zamek, 500));
		drzeny.channel().close();
		Assert.assertTrue(Start.pockejNaUkonceni(zamek, 500));
	}

	/** Složka dat jako symbolický odkaz (Linux, macOS) zámku nevadí. */
	@Test
	public void zamekVeSlozceZaSymbolickymOdkazem() throws Exception {
		final File skutecna = tmp.newFolder("skutecna");
		final java.nio.file.Path odkaz = new File(tmp.getRoot(), "odkaz").toPath();
		try {
			java.nio.file.Files.createSymbolicLink(odkaz, skutecna.toPath());
		} catch (final UnsupportedOperationException | java.io.IOException e) {
			Assume.assumeNoException("symbolický odkaz nejde vytvořit (Windows bez oprávnění)", e);
		}
		final java.nio.channels.FileLock lock = Start.zamkni(new File(odkaz.toFile(), Start.ZAMEK));
		Assert.assertNotNull(lock);
		lock.channel().close();
	}

	@Test
	public void docasneSouboryDoData() throws Exception {
		final File data = tmp.newFolder("data");
		final List<String> prikaz = new ArrayList<>();
		Start.pridejDocasnouSlozku(prikaz, data);
		Assert.assertEquals(Collections.singletonList("-Djava.io.tmpdir=" + new File(data, "tmp").getPath()), prikaz);
		Assert.assertTrue(new File(data, "tmp").isDirectory());
	}

	@Test
	public void doNezapisovatelnychDatDocasneSouboryNe() throws Exception {
		final File data = tmp.newFile("data"); // soubor místo složky, do data/tmp nejde zapsat ani jako správce
		final List<String> prikaz = new ArrayList<>();
		Start.pridejDocasnouSlozku(prikaz, data);
		Assert.assertEquals(Collections.emptyList(), prikaz);
	}

	@Test
	public void zamekDrzenyInstanciJeZamceny() throws Exception {
		final File soubor = new File(tmp.newFolder("data-z"), Start.ZAMEK);
		final java.nio.channels.FileLock lock = Start.zamkni(soubor);
		Assert.assertNotNull(lock);
		try {
			Assert.assertTrue(Start.jeZamceno(soubor));
		} finally {
			lock.channel().close();
		}
		Assert.assertFalse(Start.jeZamceno(soubor));
	}

	@Test
	public void vNezapisovatelneSlozceNikdoNebezi() throws Exception {
		final File soubor = new File(tmp.newFile("data-soubor"), Start.ZAMEK); // soubor místo složky, nejde zapsat ani jako správce
		Assert.assertFalse(Start.jeZamceno(soubor));
		final long zacatek = System.currentTimeMillis();
		Assert.assertTrue(Start.pockejNaUkonceni(soubor, 5_000));
		Assert.assertTrue(System.currentTimeMillis() - zacatek < 2_000);
	}

	/** Drží zámek v jiném procesu, dokud se nezavře jeho standardní vstup. */
	public static class DruhaInstance {
		public static void main(final String[] args) throws IOException {
			if (Start.zamkni(new File(args[0])) == null) {
				System.exit(1);
			}
			System.out.println("zamceno");
			System.out.flush();
			while (System.in.read() >= 0) {
				// čeká na zavření vstupu
			}
		}
	}

	@Test
	public void zamekDrzenyJinymProcesemJeZamceny() throws Exception {
		final File soubor = new File(tmp.newFolder("data-p"), Start.ZAMEK);
		final Process p = new ProcessBuilder(new File(System.getProperty("java.home"), "bin/java").getPath(), "-cp", System.getProperty("java.class.path"),
				DruhaInstance.class.getName(), soubor.getPath()).redirectError(ProcessBuilder.Redirect.INHERIT).start();
		try (BufferedReader vystup = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
			Assert.assertEquals("zamceno", vystup.readLine());
			Assert.assertTrue(Start.jeZamceno(soubor));
			Assert.assertNull("Druhá instance zámek nedostane", Start.zamkni(soubor));
			Assert.assertFalse(Start.pockejNaUkonceni(soubor, 500));
			p.getOutputStream().close();
			Assert.assertTrue(p.waitFor(30, java.util.concurrent.TimeUnit.SECONDS));
			Assert.assertFalse(Start.jeZamceno(soubor));
		} finally {
			p.destroyForcibly();
		}
	}

	@Test
	public void kdyzVymenaSelzeSpustiStavajiciJar() throws Exception {
		final File d = tmp.newFolder();
		Files.write(new File(d, "geokuk.jar").toPath(), "stary".getBytes());
		Files.write(new File(d, "geokuk.jar.new").toPath(), "novy".getBytes());
		final File jar = Start.vyberJar(d, a -> {
			throw new java.nio.file.AccessDeniedException("geokuk.jar.new");
		});
		Assert.assertEquals(new File(d, "geokuk.jar"), jar);
	}

	@Test
	public void chybaVymenyJeVLogu() throws Exception {
		final File d = tmp.newFolder();
		Files.write(new File(d, "geokuk.jar").toPath(), "stary".getBytes());
		Start.vyberJar(d, a -> {
			throw new java.nio.file.AccessDeniedException("geokuk.jar.new");
		});
		final String log = new String(Files.readAllBytes(new File(d, "data/log/start.log").toPath()), java.nio.charset.StandardCharsets.UTF_8);
		Assert.assertTrue(log, log.contains("Výměna geokuk.jar selhala") && log.contains("geokuk.jar.new"));
	}

	@Test
	public void kdyzJarChybiSpustiBak() throws Exception {
		final File d = tmp.newFolder();
		Files.write(new File(d, "geokuk.jar.bak").toPath(), "predchozi".getBytes());
		Files.write(new File(d, "geokuk.jar.new").toPath(), "novy".getBytes());
		final File jar = Start.vyberJar(d, a -> {
			throw new java.nio.file.AccessDeniedException("geokuk.jar.new");
		});
		Assert.assertEquals(new File(d, "geokuk.jar.bak"), jar);
	}

	@Test
	public void bezJaruNeniCoSpustit() throws Exception {
		final File d = tmp.newFolder();
		Assert.assertNull(Start.vyberJar(d, Start::vymenJar));
	}

	@Test
	public void uspesnaVymenaSpustiNovy() throws Exception {
		final File d = tmp.newFolder();
		Files.write(new File(d, "geokuk.jar").toPath(), "stary".getBytes());
		Files.write(new File(d, "geokuk.jar.new").toPath(), "novy".getBytes());
		final File jar = Start.vyberJar(d, Start::vymenJar);
		Assert.assertEquals("novy", new String(Files.readAllBytes(jar.toPath())));
	}

	@Test
	public void poskozenyJarSpustiBak() throws Exception {
		final File d = tmp.newFolder();
		Files.write(new File(d, "geokuk.jar.new").toPath(), "useknutý".getBytes());
		spustitelnyJar(new File(d, "geokuk.jar"));
		Assert.assertEquals(new File(d, "geokuk.jar.bak"), Start.vyberJar(d, Start::vymenJar));
	}

	@Test
	public void spustitelnyJarSeSpusti() throws Exception {
		final File d = tmp.newFolder();
		spustitelnyJar(new File(d, "geokuk.jar"));
		spustitelnyJar(new File(d, "geokuk.jar.bak"));
		Assert.assertEquals(new File(d, "geokuk.jar"), Start.vyberJar(d, Start::vymenJar));
	}

	@Test
	public void poskozenyJarNeprepiseZalohu() throws Exception {
		final File d = tmp.newFolder();
		Files.write(new File(d, "geokuk.jar").toPath(), "useknutý".getBytes());
		spustitelnyJar(new File(d, "geokuk.jar.bak"));
		final byte[] zaloha = Files.readAllBytes(new File(d, "geokuk.jar.bak").toPath());
		spustitelnyJar(new File(d, "geokuk.jar.new"));
		Start.vymenJar(d);
		Assert.assertArrayEquals(zaloha, Files.readAllBytes(new File(d, "geokuk.jar.bak").toPath()));
		Assert.assertTrue(Start.jeSpustitelny(new File(d, "geokuk.jar")));
		Assert.assertFalse(new File(d, "geokuk.jar.new").exists());
	}

	@Test
	public void zalohaPoskozenehoJaruSeOhlasi() throws Exception {
		final File d = tmp.newFolder();
		Files.write(new File(d, "geokuk.jar").toPath(), "useknutý".getBytes());
		spustitelnyJar(new File(d, "geokuk.jar.bak"));
		final List<String> prikaz = new ArrayList<>();
		Start.pridejZalohu(prikaz, d, Start.vyberJar(d, Start::vymenJar));
		Assert.assertEquals(Collections.singletonList("-Dgeokuk.zaloha=poskozeny"), prikaz);
	}

	@Test
	public void zalohaChybejicihoJaruSeOhlasi() throws Exception {
		final File d = tmp.newFolder();
		spustitelnyJar(new File(d, "geokuk.jar.bak"));
		final List<String> prikaz = new ArrayList<>();
		Start.pridejZalohu(prikaz, d, Start.vyberJar(d, Start::vymenJar));
		Assert.assertEquals(Collections.singletonList("-Dgeokuk.zaloha=chybi"), prikaz);
	}

	@Test
	public void beznySpustNicNeohlasi() throws Exception {
		final File d = tmp.newFolder();
		spustitelnyJar(new File(d, "geokuk.jar"));
		spustitelnyJar(new File(d, "geokuk.jar.bak"));
		final List<String> prikaz = new ArrayList<>();
		Start.pridejZalohu(prikaz, d, Start.vyberJar(d, Start::vymenJar));
		Assert.assertTrue(prikaz.isEmpty());
	}

	private static void spustitelnyJar(final File f) throws Exception {
		final java.util.jar.Manifest m = new java.util.jar.Manifest();
		m.getMainAttributes().put(java.util.jar.Attributes.Name.MANIFEST_VERSION, "1.0");
		m.getMainAttributes().put(java.util.jar.Attributes.Name.MAIN_CLASS, "cz.geokuk.Hlavni");
		try (java.io.FileOutputStream fos = new java.io.FileOutputStream(f); java.util.jar.JarOutputStream out = new java.util.jar.JarOutputStream(fos, m)) {
			out.putNextEntry(new java.util.zip.ZipEntry("a.txt"));
			out.write(1);
		}
	}

	@Test
	public void vraceniPametiJenOdJavy12() {
		for (final String verze : new String[] { "1.8", "11", "nesmysl", "" }) {
			final List<String> prikaz = new ArrayList<>();
			Start.pridejVraceniPameti(prikaz, verze);
			Assert.assertEquals(verze, Collections.emptyList(), prikaz);
		}
		for (final String verze : new String[] { "12", "17", "21", "25" }) {
			final List<String> prikaz = new ArrayList<>();
			Start.pridejVraceniPameti(prikaz, verze);
			Assert.assertEquals(verze, Arrays.asList("-XX:G1PeriodicGCInterval=60000", "-XX:MinHeapFreeRatio=10", "-XX:MaxHeapFreeRatio=30"), prikaz);
		}
	}

	/** Java musí velikost bloku opravdu použít: dlaždice 512 × 512 bodů se vejde do půlky bloku, a ani u velké paměti nesmí být blok menší. */
	@Test
	public void dlazdiceNa200ProcentSeVejdeDoPulkyBloku() throws Exception {
		for (final int pametMb : new int[] { 256, 1024, 4096, 8192, 8193, 16384 }) {
			final List<String> prikaz = new ArrayList<>();
			prikaz.add(new File(new File(System.getProperty("java.home"), "bin"), "java").getPath());
			prikaz.add("-XX:+UseG1GC");
			prikaz.add("-Xmx" + pametMb + "m");
			Start.pridejVelikostBloku(prikaz, pametMb);
			prikaz.add("-XX:+PrintFlagsFinal");
			prikaz.add("-version");
			final Process p = new ProcessBuilder(prikaz).redirectErrorStream(true).start();
			long blok = 0;
			try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
				for (String radek = r.readLine(); radek != null; radek = r.readLine()) {
					if (radek.contains(" G1HeapRegionSize ")) {
						blok = Long.parseLong(radek.replaceAll("^.*= *(\\d+).*$", "$1"));
					}
				}
			}
			Assert.assertEquals(0, p.waitFor());
			Assert.assertTrue(pametMb + " MB: " + blok, blok / 2 > 512 * 512 * 4 + 16);
		}
	}

	/** Přepínače, které spouštěč přidá, Java, ve které testy běží, zná; neznámý -XX přepínač by program nespustil. */
	@Test
	public void javaPrepinaceVraceniPametiZna() throws Exception {
		final List<String> prikaz = new ArrayList<>();
		prikaz.add(new File(new File(System.getProperty("java.home"), "bin"), "java").getPath());
		Start.pridejVraceniPameti(prikaz, System.getProperty("java.specification.version"));
		Assume.assumeTrue("jen Java 12+", prikaz.size() > 1);
		prikaz.add("-version");
		final Process p = new ProcessBuilder(prikaz).redirectErrorStream(true).start();
		final StringBuilder vystup = new StringBuilder();
		try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
			for (String radek = r.readLine(); radek != null; radek = r.readLine()) {
				vystup.append(radek).append('\n');
			}
		}
		Assert.assertEquals(vystup.toString(), 0, p.waitFor());
	}

	/** Zápis jde jen do složky; chybějící složku vytvoří, soubor na jejím místě ne. */
	@Test
	public void lzeZapsatJenDoSlozky() throws Exception {
		final File nova = new File(tmp.getRoot(), "nova/pod");
		Assert.assertTrue(Start.lzeZapsat(nova));
		Assert.assertTrue(nova.isDirectory());
		Assert.assertEquals("zkušební soubor po sobě smaže", 0, nova.list().length);
		final File soubor = tmp.newFile("soubor");
		Assert.assertFalse(Start.lzeZapsat(soubor));
		Assert.assertFalse(Start.lzeZapsat(new File(soubor, "pod")));
	}
}
