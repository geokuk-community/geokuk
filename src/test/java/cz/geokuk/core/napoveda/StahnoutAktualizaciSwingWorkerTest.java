package cz.geokuk.core.napoveda;

import java.io.*;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.attribute.FileTime;
import java.nio.file.attribute.PosixFileAttributeView;
import java.security.KeyPair;
import java.security.MessageDigest;
import java.security.PublicKey;
import java.util.Arrays;
import java.util.Collections;
import java.util.Map;

import org.junit.*;
import org.junit.rules.TemporaryFolder;

public class StahnoutAktualizaciSwingWorkerTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private static final String VERZE = "6.5.1-beta.2";

	private File release;
	private File instalace;

	@Before
	public void setUp() throws Exception {
		release = tmp.newFolder("release");
		instalace = tmp.newFolder("instalace");
		vydej("geokuk.jar", "novy jar");
		vydej("start.jar", "novy start");
		zapis("java.properties", "minimalni=1.8\n");
	}

	private void vydej(final String jmeno, final String obsah) throws Exception {
		Files.write(new File(release, jmeno).toPath(), obsah.getBytes(StandardCharsets.US_ASCII));
	}

	/** Zapíše SHA256SUMS se součty souborů vydání a jeho podpis, jako job release. */
	private void podepis(final String verze, final String id, final KeyPair par) throws Exception {
		final StringBuilder sb = new StringBuilder("# verze: " + verze + "\n# klic: " + id + "\n");
		for (final String jmeno : new String[] { "geokuk.jar", "start.jar", "java.properties" }) {
			final File f = new File(release, jmeno);
			if (f.isFile()) {
				final byte[] soucet = MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(f.toPath()));
				sb.append(String.format("%064x", new BigInteger(1, soucet))).append("  ").append(jmeno).append('\n');
			}
		}
		final byte[] soucty = sb.toString().getBytes(StandardCharsets.US_ASCII);
		Files.write(new File(release, "SHA256SUMS").toPath(), soucty);
		Files.write(new File(release, "SHA256SUMS.sig").toPath(), PodpisVydaniTest.podepis(soucty, par.getPrivate()));
	}

	private static Map<String, PublicKey> klice() {
		return Collections.singletonMap("test", PodpisVydaniTest.PAR.getPublic());
	}

	/** Podepíše vydání v aktuálním stavu a stáhne ho. */
	private void stahni() throws Exception {
		stahni("geokuk.jar");
	}

	private void stahni(final String spusteny) throws Exception {
		podepis(VERZE, "test", PodpisVydaniTest.PAR);
		stahniBezPodpisu(spusteny);
	}

	private void stahniBezPodpisu(final String spusteny) throws IOException {
		StahnoutAktualizaciSwingWorker.stahni(release.toURI().toString(), VERZE, instalace, spusteny, klice());
	}

	/** Stažení musí selhat a v instalaci zůstane jen {@code zustane}. */
	private IOException nestahne(final String... zustane) {
		try {
			stahniBezPodpisu("geokuk.jar");
		} catch (final IOException e) {
			final String[] je = instalace.list();
			Arrays.sort(je);
			Assert.assertArrayEquals(zustane, je);
			return e;
		}
		throw new AssertionError("stažení mělo selhat");
	}

	private void zapis(final String jmeno, final String obsah) throws IOException {
		Files.write(new File(release, jmeno).toPath(), obsah.getBytes(StandardCharsets.US_ASCII));
	}

	private String obsah(final String jmeno) throws IOException {
		return new String(Files.readAllBytes(new File(instalace, jmeno).toPath()), StandardCharsets.US_ASCII);
	}

	private void instaluj(final String jmeno, final String obsah) throws IOException {
		Files.write(new File(instalace, jmeno).toPath(), obsah.getBytes(StandardCharsets.US_ASCII));
	}

	@Test
	public void staraVlastniJavaRadiNainstalovatJavuNeBalik() {
		final String rada = StahnoutAktualizaciSwingWorker.radaNovaJava(new StahnoutAktualizaciSwingWorker.YNovaJava("21"), "7.0.0", false);
		Assert.assertTrue(rada, rada.contains("Nainstalujte Javu 21 nebo novější"));
		Assert.assertFalse(rada, rada.contains("Stáhněte nový"));
	}

	@Test
	public void staraPribalenaJavaRadiNovyBalik() {
		final String rada = StahnoutAktualizaciSwingWorker.radaNovaJava(new StahnoutAktualizaciSwingWorker.YNovaJava("25"), "7.0.0", true);
		Assert.assertTrue(rada, rada.contains("Stáhněte nový"));
		Assert.assertTrue(rada, rada.contains("7.0.0"));
		Assert.assertFalse(rada, rada.contains("Nainstalujte Javu"));
	}

	@Test
	public void prenosnaStahneJarProSpoustecANahradiStart() throws Exception {
		instaluj("geokuk.jar", "stary jar");
		instaluj("start.jar", "stary start");
		stahni();
		Assert.assertEquals("stary jar", obsah("geokuk.jar"));
		Assert.assertEquals("novy jar", obsah("geokuk.jar.new"));
		Assert.assertEquals("novy start", obsah("start.jar"));
		Assert.assertFalse("záloha spouštěče je jen na dobu výměny", new File(instalace, "start.jar.bak").exists());
		Assert.assertFalse(new File(instalace, "geokuk.jar.part").exists());
		Assert.assertFalse(new File(instalace, "start.jar.part").exists());
	}

	@Test
	public void selhaniStazeniStartuNicNeinstaluje() throws Exception {
		instaluj("geokuk.jar", "stary jar");
		instaluj("start.jar", "stary start");
		podepis(VERZE, "test", PodpisVydaniTest.PAR);
		Files.delete(new File(release, "start.jar").toPath());
		nestahne("geokuk.jar", "start.jar");
		Assert.assertEquals("stary jar", obsah("geokuk.jar"));
		Assert.assertEquals("stary start", obsah("start.jar"));
	}

	@Test
	public void startNesediSeSouctemNicNeinstaluje() throws Exception {
		instaluj("geokuk.jar", "stary jar");
		instaluj("start.jar", "stary start");
		podepis(VERZE, "test", PodpisVydaniTest.PAR);
		vydej("start.jar", "podvrzeny start");
		final IOException e = nestahne("geokuk.jar", "start.jar");
		Assert.assertTrue(e.getMessage(), e.getMessage().contains("start.jar"));
		Assert.assertEquals("stary start", obsah("start.jar"));
	}

	/** Když se nepovede výměna spouštěče na místě, geokuk.jar.new nevznikne a starý spouštěč se vrátí. */
	@Test
	public void selhaniVymenyStartuNenechaNovouVerzi() throws Exception {
		instaluj("start.jar", "stary start");
		instaluj("jar.part", "novy jar");
		instaluj("start.part", "novy start");
		final StahnoutAktualizaciSwingWorker.Stazeny jar = new StahnoutAktualizaciSwingWorker.Stazeny(new File(instalace, "jar.part").toPath(),
				StahnoutAktualizaciSwingWorker.soucet(new File(release, "geokuk.jar").toPath()));
		final StahnoutAktualizaciSwingWorker.Stazeny start = new StahnoutAktualizaciSwingWorker.Stazeny(new File(instalace, "start.part").toPath(),
				StahnoutAktualizaciSwingWorker.soucet(new File(release, "start.jar").toPath()));
		try {
			StahnoutAktualizaciSwingWorker.instalujPrenosnou(jar, start, instalace, (odkud, kam) -> Files.write(kam, "poskozeny".getBytes(StandardCharsets.US_ASCII)));
			Assert.fail();
		} catch (final IOException e) {
			Assert.assertFalse(new File(instalace, "geokuk.jar.new").exists());
			Assert.assertEquals("stary start", obsah("start.jar"));
			Assert.assertFalse(new File(instalace, "start.jar.bak").exists());
		}
	}

	@Test
	public void bezSpoustceNahradiJarHned() throws Exception {
		instaluj("geokuk.jar", "stary jar");
		stahni();
		Assert.assertEquals("novy jar", obsah("geokuk.jar"));
		Assert.assertEquals("stary jar", obsah("geokuk.jar.bak"));
		Assert.assertFalse(new File(instalace, "start.jar").exists());
	}

	@Test
	public void bezSpoustceNahradiJarZKterehoProgramBezi() throws Exception {
		instaluj("geokuk-6.2.0.jar", "stary jar");
		stahni("geokuk-6.2.0.jar");
		Assert.assertEquals("novy jar", obsah("geokuk-6.2.0.jar"));
		Assert.assertEquals("stary jar", obsah("geokuk-6.2.0.jar.bak"));
		Assert.assertFalse(new File(instalace, "geokuk.jar").exists());
	}

	@Test
	public void jmenoJaruZKterehoProgramBezi() throws Exception {
		final File jinde = tmp.newFolder("jinde");
		instaluj("geokuk-6.2.0.jar", "stary jar");
		Files.write(new File(jinde, "geokuk-6.2.0.jar").toPath(), new byte[0]);
		Assert.assertEquals("geokuk-6.2.0.jar", StahnoutAktualizaciSwingWorker.jmenoJaru(new File(instalace, "geokuk-6.2.0.jar"), instalace));
		Assert.assertEquals("geokuk.jar", StahnoutAktualizaciSwingWorker.jmenoJaru(new File(jinde, "geokuk-6.2.0.jar"), instalace));
		Assert.assertEquals("geokuk.jar", StahnoutAktualizaciSwingWorker.jmenoJaru(instalace, instalace.getParentFile()));
		Assert.assertEquals("geokuk.jar", StahnoutAktualizaciSwingWorker.jmenoJaru(null, instalace));
	}

	@Test
	public void souborNesediSeSouctemNicNeulozi() throws Exception {
		podepis(VERZE, "test", PodpisVydaniTest.PAR);
		vydej("geokuk.jar", "podvrzeny jar");
		final IOException e = nestahne();
		Assert.assertTrue(e.getMessage(), e.getMessage().contains("nesouhlasí"));
	}

	@Test
	public void podvrzeneJavaPropertiesNicNestahne() throws Exception {
		instaluj("geokuk.jar", "stary jar");
		podepis(VERZE, "test", PodpisVydaniTest.PAR);
		zapis("java.properties", "minimalni=1.7\n");
		nestahne("geokuk.jar");
		Assert.assertEquals("stary jar", obsah("geokuk.jar"));
	}

	@Test
	public void podpisJinymKlicemNicNestahne() throws Exception {
		instaluj("geokuk.jar", "stary jar");
		podepis(VERZE, "test", PodpisVydaniTest.JINY_PAR);
		Assert.assertTrue(nestahne("geokuk.jar") instanceof PodpisVydani.YNeplatnyPodpis);
	}

	@Test
	public void zmeneneSouctyNicNestahnou() throws Exception {
		podepis(VERZE, "test", PodpisVydaniTest.PAR);
		final File soucty = new File(release, "SHA256SUMS");
		final String podvrzeny = new String(Files.readAllBytes(soucty.toPath()), StandardCharsets.US_ASCII).replaceFirst("[0-9a-f]{64}  geokuk.jar",
				StahnoutAktualizaciSwingWorker.soucet("jiny jar".getBytes(StandardCharsets.US_ASCII)) + "  geokuk.jar");
		Files.write(soucty.toPath(), podvrzeny.getBytes(StandardCharsets.US_ASCII));
		vydej("geokuk.jar", "jiny jar");
		Assert.assertTrue(nestahne() instanceof PodpisVydani.YNeplatnyPodpis);
	}

	@Test
	public void chybejiciPodpisNicNestahne() throws Exception {
		podepis(VERZE, "test", PodpisVydaniTest.PAR);
		Files.delete(new File(release, "SHA256SUMS.sig").toPath());
		final IOException e = nestahne();
		Assert.assertTrue(e instanceof PodpisVydani.YNeplatnyPodpis);
		Assert.assertEquals("Podpis vydání se nepodařilo ověřit.", e.getMessage());
	}

	@Test
	public void chybejiciSouctyNicNestahnou() throws Exception {
		Assert.assertTrue(nestahne() instanceof PodpisVydani.YNeplatnyPodpis);
	}

	@Test
	public void neznameIdKliceNicNestahne() throws Exception {
		podepis(VERZE, "jiny", PodpisVydaniTest.PAR);
		Assert.assertTrue(nestahne() instanceof PodpisVydani.YNeplatnyPodpis);
	}

	@Test
	public void souctyJineVerzeNicNestahnou() throws Exception {
		for (final String jina : new String[] { "6.5.1-beta.1", "6.5.1", "6.5.0" }) {
			podepis(jina, "test", PodpisVydaniTest.PAR);
			Assert.assertTrue(jina, nestahne() instanceof PodpisVydani.YNeplatnyPodpis);
		}
	}

	@Test
	public void stabilniVerzeStahne() throws Exception {
		podepis("6.5.1", "test", PodpisVydaniTest.PAR);
		StahnoutAktualizaciSwingWorker.stahni(release.toURI().toString(), "6.5.1", instalace, "geokuk.jar", klice());
		Assert.assertEquals("novy jar", obsah("geokuk.jar"));
	}

	@Test
	public void souborMimoSouctyNicNestahne() throws Exception {
		instaluj("start.jar", "stary start");
		Files.delete(new File(release, "start.jar").toPath());
		podepis(VERZE, "test", PodpisVydaniTest.PAR);
		vydej("start.jar", "novy start");
		Assert.assertTrue(nestahne("start.jar") instanceof PodpisVydani.YNeplatnyPodpis);
		Assert.assertEquals("stary start", obsah("start.jar"));
	}

	@Test
	public void novaJavaNicNestahne() throws Exception {
		instaluj("start.jar", "stary start");
		zapis("java.properties", "minimalni=999\n");
		try {
			stahni();
			Assert.fail();
		} catch (final StahnoutAktualizaciSwingWorker.YNovaJava e) {
			Assert.assertEquals(1, instalace.list().length);
		}
	}

	@Test
	public void dostatecnaJavaStahne() throws Exception {
		zapis("java.properties", "doporucena=999\nminimalni=1.8\n");
		stahni();
		Assert.assertEquals("novy jar", obsah("geokuk.jar"));
	}

	@Test
	public void bezJavaPropertiesNicNeinstaluje() throws Exception {
		instaluj("start.jar", "stary start");
		podepis(VERZE, "test", PodpisVydaniTest.PAR);
		Files.delete(new File(release, "java.properties").toPath());
		nestahne("start.jar");
	}

	@Test
	public void poStazeniNezustanouDocasneSoubory() throws Exception {
		instaluj("start.jar", "stary start");
		stahni();
		for (final String jmeno : instalace.list()) {
			Assert.assertFalse(jmeno, jmeno.endsWith(".part"));
		}
	}

	@Test
	public void souberneStazeniNejdeSpustit() {
		StahnoutAktualizaciSwingWorker.skoncilo();
		Assert.assertTrue(StahnoutAktualizaciSwingWorker.zacni());
		Assert.assertFalse(StahnoutAktualizaciSwingWorker.zacni());
		StahnoutAktualizaciSwingWorker.skoncilo();
		Assert.assertTrue(StahnoutAktualizaciSwingWorker.zacni());
		StahnoutAktualizaciSwingWorker.skoncilo();
	}

	@Test
	public void soucetSouboruNaDisku() throws Exception {
		final File f = new File(instalace, "x");
		Files.write(f.toPath(), "novy jar".getBytes(StandardCharsets.US_ASCII));
		final byte[] soucet = MessageDigest.getInstance("SHA-256").digest("novy jar".getBytes(StandardCharsets.US_ASCII));
		Assert.assertEquals(String.format("%064x", new BigInteger(1, soucet)), StahnoutAktualizaciSwingWorker.soucet(f.toPath()));
	}

	@Test
	public void stazenyJarMaBeznaPrava() throws Exception {
		Assume.assumeNotNull(Files.getFileAttributeView(instalace.toPath(), PosixFileAttributeView.class));
		instaluj("start.jar", "stary start");
		instaluj("bezny", "x");
		stahni();
		final Object bezna = Files.getPosixFilePermissions(new File(instalace, "bezny").toPath());
		Assert.assertEquals(bezna, Files.getPosixFilePermissions(new File(instalace, "geokuk.jar.new").toPath()));
		Assert.assertEquals(bezna, Files.getPosixFilePermissions(new File(instalace, "start.jar").toPath()));
	}

	@Test
	public void prazdneNeboChybejiciMinimalniSeNeinstaluje() throws Exception {
		instaluj("geokuk.jar", "stary jar");
		for (final String obsah : new String[] { "minimalni=\n", "doporucena=1.8\n" }) {
			zapis("java.properties", obsah);
			try {
				stahni();
				Assert.fail(obsah);
			} catch (final IOException e) {
				Assert.assertTrue(e.getMessage(), e.getMessage().contains("Javu"));
			}
			Assert.assertEquals("stary jar", obsah("geokuk.jar"));
			Assert.assertFalse(new File(instalace, "geokuk.jar.new").exists());
		}
	}

	@Test
	public void nesouhlasPredPresunemNechaProgram() throws Exception {
		instaluj("geokuk.jar", "stary jar");
		instaluj("stazeny.part", "podvrzeny");
		final StahnoutAktualizaciSwingWorker.Stazeny stazeny = new StahnoutAktualizaciSwingWorker.Stazeny(new File(instalace, "stazeny.part").toPath(),
				StahnoutAktualizaciSwingWorker.soucet(new File(release, "geokuk.jar").toPath()));
		try {
			StahnoutAktualizaciSwingWorker.presun(stazeny, new File(instalace, "geokuk.jar"));
			Assert.fail();
		} catch (final IOException e) {
			Assert.assertEquals("stary jar", obsah("geokuk.jar"));
			Assert.assertFalse(new File(instalace, "stazeny.part").exists());
		}
	}

	/** Po přesunu se součet liší (disk, antivir): původní soubor se vrátí ze zálohy. */
	@Test
	public void nesouhlasPoPresunuVratiPuvodniSoubor() throws Exception {
		instaluj("geokuk.jar", "stary jar");
		instaluj("stazeny.part", "novy jar");
		final StahnoutAktualizaciSwingWorker.Stazeny stazeny = new StahnoutAktualizaciSwingWorker.Stazeny(new File(instalace, "stazeny.part").toPath(),
				StahnoutAktualizaciSwingWorker.soucet(new File(release, "geokuk.jar").toPath()));
		try {
			StahnoutAktualizaciSwingWorker.presun(stazeny, new File(instalace, "geokuk.jar"), new File(instalace, "geokuk.jar.bak"),
					(odkud, kam) -> Files.write(kam, "poskozeny".getBytes(StandardCharsets.US_ASCII)), true);
			Assert.fail();
		} catch (final IOException e) {
			Assert.assertEquals("stary jar", obsah("geokuk.jar"));
			Assert.assertEquals("stary jar", obsah("geokuk.jar.bak"));
		}
	}

	/** Při nesouhlasu u spouštěče se vrátí i původní start.jar a záloha se neuchovává. */
	@Test
	public void nesouhlasPoPresunuVratiStartJar() throws Exception {
		instaluj("start.jar", "stary start");
		instaluj("stazeny.part", "novy start");
		final StahnoutAktualizaciSwingWorker.Stazeny stazeny = new StahnoutAktualizaciSwingWorker.Stazeny(new File(instalace, "stazeny.part").toPath(),
				StahnoutAktualizaciSwingWorker.soucet(new File(release, "start.jar").toPath()));
		try {
			StahnoutAktualizaciSwingWorker.presun(stazeny, new File(instalace, "start.jar"), new File(instalace, "start.jar.bak"),
					(odkud, kam) -> Files.write(kam, "poskozeny".getBytes(StandardCharsets.US_ASCII)), false);
			Assert.fail();
		} catch (final IOException e) {
			Assert.assertEquals("stary start", obsah("start.jar"));
			Assert.assertFalse(new File(instalace, "start.jar.bak").exists());
		}
	}

	/** Spouštěč potřebuje jen přenosná verze; jinde nevadí, že v součtech vydání není. */
	@Test
	public void soucetSpoustecePotrebujeJenPrenosnaVerze() throws Exception {
		instaluj("geokuk.jar", "stary jar");
		Files.delete(new File(release, "start.jar").toPath());
		stahni();
		Assert.assertEquals("novy jar", obsah("geokuk.jar"));
		instaluj("geokuk.jar", "stary jar");
		instaluj("start.jar", "stary start");
		nestahne("geokuk.jar", "geokuk.jar.bak", "start.jar");
		Assert.assertEquals("stary jar", obsah("geokuk.jar"));
		Assert.assertEquals("stary start", obsah("start.jar"));
	}

	@Test
	public void instalovatJdeJenDoZapisovatelneSlozkyAVeWindowsSeSpoustecem() throws Exception {
		Assert.assertTrue(StahnoutAktualizaciSwingWorker.lzeInstalovat(instalace, false));
		Assert.assertFalse("ve Windows jar vymění jen spouštěč", StahnoutAktualizaciSwingWorker.lzeInstalovat(instalace, true));
		instaluj("start.jar", "start");
		Assert.assertTrue(StahnoutAktualizaciSwingWorker.lzeInstalovat(instalace, true));
		// Soubor místo složky, zapsat do něj nejde ani jako správce.
		Assert.assertFalse(StahnoutAktualizaciSwingWorker.lzeInstalovat(tmp.newFile("soubor"), false));
	}

	@Test
	public void stazenaVerzeJarBezManifestuJeNull() throws Exception {
		try (java.util.zip.ZipOutputStream zip = new java.util.zip.ZipOutputStream(new FileOutputStream(new File(instalace, "geokuk.jar.new")))) {
			zip.putNextEntry(new java.util.zip.ZipEntry("neco.txt"));
		}
		Assert.assertNull(StahnoutAktualizaciSwingWorker.stazenaVerze(instalace));
	}

	/** Nová verze, kterou už čeká geokuk.jar.new, se nestahuje znovu. */
	@Test
	public void uzStazenaVerzeSeNestahujeZnovu() throws Exception {
		instaluj("start.jar", "start");
		Assert.assertFalse(StahnoutAktualizaciSwingWorker.uzStazena(instalace, "9.9.9"));
		final java.util.jar.Manifest manifest = new java.util.jar.Manifest();
		manifest.getMainAttributes().put(java.util.jar.Attributes.Name.MANIFEST_VERSION, "1.0");
		manifest.getMainAttributes().putValue("Geokuk-Version", "9.9.9");
		try (FileOutputStream fos = new FileOutputStream(new File(instalace, "geokuk.jar.new")); java.util.jar.JarOutputStream out = new java.util.jar.JarOutputStream(fos, manifest)) {
			out.flush();
		}
		Assert.assertTrue(StahnoutAktualizaciSwingWorker.uzStazena(instalace, "9.9.9"));
		Assert.assertFalse("jiná verze", StahnoutAktualizaciSwingWorker.uzStazena(instalace, "9.9.10"));
		instaluj("geokuk.jar.new", "neni jar");
		Assert.assertFalse("poškozený soubor", StahnoutAktualizaciSwingWorker.uzStazena(instalace, "9.9.9"));
	}

	@Test
	public void starePartSeUklidi() throws Exception {
		instaluj("geokuk.jar.123.part", "stary");
		instaluj("start.jar.456.part", "cerstvy");
		Files.setLastModifiedTime(new File(instalace, "geokuk.jar.123.part").toPath(), FileTime.fromMillis(System.currentTimeMillis() - 2L * 60 * 60 * 1000));
		stahni();
		Assert.assertFalse(new File(instalace, "geokuk.jar.123.part").exists());
		Assert.assertTrue(new File(instalace, "start.jar.456.part").exists());
	}

	@Test
	public void zamekSeUvolniIPriChybe() throws Exception {
		StahnoutAktualizaciSwingWorker.skoncilo();
		Assert.assertTrue(StahnoutAktualizaciSwingWorker.zacni());
		final StahnoutAktualizaciSwingWorker w = new StahnoutAktualizaciSwingWorker("0") {
			@Override
			void ukazVysledek() {
				throw new IllegalStateException();
			}
		};
		try {
			w.donex();
			Assert.fail();
		} catch (final IllegalStateException e) {
			Assert.assertTrue(StahnoutAktualizaciSwingWorker.zacni());
			StahnoutAktualizaciSwingWorker.skoncilo();
		}
	}

	private void zapisJar(final File soubor, final String verze) throws IOException {
		final java.util.jar.Manifest manifest = new java.util.jar.Manifest();
		manifest.getMainAttributes().put(java.util.jar.Attributes.Name.MANIFEST_VERSION, "1.0");
		if (verze != null) {
			manifest.getMainAttributes().putValue("Geokuk-Version", verze);
		}
		try (FileOutputStream f = new FileOutputStream(soubor); java.util.jar.JarOutputStream out = new java.util.jar.JarOutputStream(f, manifest)) {
			out.putNextEntry(new java.util.zip.ZipEntry("x.txt"));
			out.closeEntry();
		}
	}

	/** Verze stažené aktualizace se čte z manifestu geokuk.jar.new; bez souboru, bez verze a u poškozeného jaru je null. */
	@Test
	public void stazenaVerzeZManifestu() throws Exception {
		Assert.assertNull("nic staženo", StahnoutAktualizaciSwingWorker.stazenaVerze(instalace));
		final File nova = new File(instalace, "geokuk.jar.new");
		zapisJar(nova, "6.5.1");
		Assert.assertEquals("6.5.1", StahnoutAktualizaciSwingWorker.stazenaVerze(instalace));
		zapisJar(nova, null);
		Assert.assertNull("jar bez verze", StahnoutAktualizaciSwingWorker.stazenaVerze(instalace));
		Files.write(nova.toPath(), "nejsem jar".getBytes(StandardCharsets.UTF_8));
		Assert.assertNull("poškozený jar", StahnoutAktualizaciSwingWorker.stazenaVerze(instalace));
	}
}
