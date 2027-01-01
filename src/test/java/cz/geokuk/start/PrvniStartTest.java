package cz.geokuk.start;

import static org.junit.Assert.*;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileSystemException;
import java.nio.file.Files;
import java.util.*;
import java.util.jar.*;

import org.junit.*;
import org.junit.rules.TemporaryFolder;

/** První start nové verze přes spouštěč se skutečnými procesy: po pádu před otevřením okna se vrátí předchozí verze. */
public class PrvniStartTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	/** Místo GeoKuku: zapíše, která verze běžela a s jakou zálohou, a skončí podle svého manifestu. */
	public static final class Verze {
		public static void main(final String[] args) throws Exception {
			final Properties p = new Properties();
			try (InputStream in = Verze.class.getResourceAsStream("/verze.properties")) {
				p.load(in);
			}
			final boolean hlidana = Start.jePrvniStart();
			if (Boolean.parseBoolean(p.getProperty("okno"))) {
				Start.oknoOtevreno();
			}
			Files.write(new File(p.getProperty("zaznam")).toPath(), (p.getProperty("jmeno") + " hlidana=" + hlidana + " zaloha=" + System.getProperty(Start.ZALOHA) + "\n").getBytes(StandardCharsets.UTF_8),
					java.nio.file.StandardOpenOption.CREATE, java.nio.file.StandardOpenOption.APPEND);
			System.exit(Integer.parseInt(p.getProperty("kod")));
		}
	}

	private File zaznam() {
		return new File(tmp.getRoot(), "zaznam.txt");
	}

	private File verze(final String nazev, final String jmeno, final boolean okno, final int kod) throws Exception {
		final File jar = new File(tmp.getRoot(), nazev);
		final Manifest m = new Manifest();
		m.getMainAttributes().put(Attributes.Name.MANIFEST_VERSION, "1.0");
		m.getMainAttributes().put(Attributes.Name.MAIN_CLASS, Verze.class.getName());
		try (OutputStream soubor = new FileOutputStream(jar); JarOutputStream out = new JarOutputStream(soubor, m)) {
			pridejTridy(out, Start.class);
			pridejTridy(out, Verze.class);
			out.putNextEntry(new JarEntry("verze.properties"));
			final Properties p = new Properties();
			p.setProperty("jmeno", jmeno);
			p.setProperty("okno", String.valueOf(okno));
			p.setProperty("kod", String.valueOf(kod));
			p.setProperty("zaznam", zaznam().getPath());
			p.store(out, null);
		}
		return jar;
	}

	/** Všechny třídy balíku {@code start} z téže složky jako {@code vzor}. */
	private static void pridejTridy(final JarOutputStream out, final Class<?> vzor) throws Exception {
		final File slozka = new File(vzor.getProtectionDomain().getCodeSource().getLocation().toURI());
		for (final File trida : new File(slozka, "cz/geokuk/start").listFiles((d, jmeno) -> jmeno.endsWith(".class"))) {
			out.putNextEntry(new JarEntry("cz/geokuk/start/" + trida.getName()));
			Files.copy(trida.toPath(), out);
		}
	}

	/** Celý spouštěč ve vlastním procesu: výměna jaru, pád nové verze a návrat předchozí. */
	@Test(timeout = 120_000)
	public void spoustecHlidaPrvniStartPoVymene() throws Exception {
		final byte[] predchozi = Files.readAllBytes(verze(Start.JAR, "predchozi", true, 0).toPath());
		verze(Start.JAR + ".new", "nova", false, 1);
		final File spoustec = new File(tmp.getRoot(), "start.jar");
		final Manifest m = new Manifest();
		m.getMainAttributes().put(Attributes.Name.MANIFEST_VERSION, "1.0");
		m.getMainAttributes().put(Attributes.Name.MAIN_CLASS, Start.class.getName());
		try (OutputStream soubor = new FileOutputStream(spoustec); JarOutputStream out = new JarOutputStream(soubor, m)) {
			pridejTridy(out, Start.class);
		}
		final Process p = new ProcessBuilder(new File(System.getProperty("java.home"), "bin/java").getPath(), "-Djava.awt.headless=true", "-jar", spoustec.getPath())
				.redirectErrorStream(true).redirectOutput(new File(tmp.getRoot(), "vystup.txt")).start();
		try {
			assertEquals(0, p.waitFor());
		} finally {
			p.destroyForcibly();
		}
		pockejNaRadky(2);
		assertEquals(Arrays.asList("nova hlidana=true zaloha=null", "predchozi hlidana=false zaloha=padla"), Files.readAllLines(zaznam().toPath()));
		assertArrayEquals(predchozi, Files.readAllBytes(new File(tmp.getRoot(), Start.JAR).toPath()));
		assertTrue(je(Start.JAR + ".vadny"));
		assertFalse(je(Start.JAR + ".new"));
	}

	/** Okno se otevřelo a proces skončil s chybou dřív, než se spouštěč znovu podíval. */
	@Test
	public void chybaHnedPoOtevreniOknaNeniPadPriStartu() throws Exception {
		final File znacka = tmp.newFile("znacka");
		assertFalse(Start.padlaPredOknem(new SkoncenyProces(znacka::delete), znacka, 60_000));
		assertTrue(znacka.createNewFile());
		assertTrue("okno se neotevřelo", Start.padlaPredOknem(new SkoncenyProces(() -> {}), znacka, 60_000));
	}

	/** Proces, který během čekání skončí s kódem 1. */
	private static final class SkoncenyProces extends Process {
		private final Runnable predKoncem;

		SkoncenyProces(final Runnable predKoncem) {
			this.predKoncem = predKoncem;
		}

		@Override
		public boolean waitFor(final long cas, final java.util.concurrent.TimeUnit jednotka) {
			predKoncem.run();
			return true;
		}

		@Override
		public int waitFor() {
			return 1;
		}

		@Override
		public int exitValue() {
			return 1;
		}

		@Override
		public OutputStream getOutputStream() {
			return OutputStream.nullOutputStream();
		}

		@Override
		public InputStream getInputStream() {
			return InputStream.nullInputStream();
		}

		@Override
		public InputStream getErrorStream() {
			return InputStream.nullInputStream();
		}

		@Override
		public void destroy() {}
	}

	private void spust() throws Exception {
		Start.spustNovouVerzi(tmp.getRoot(), new File(tmp.getRoot(), Start.JAR), new ArrayList<>(), 60_000);
	}

	private void pockejNaRadky(final int pocet) throws Exception {
		final long konec = System.currentTimeMillis() + 60_000;
		while (!zaznam().isFile() || Files.readAllLines(zaznam().toPath()).size() < pocet) {
			assertTrue("běhů mělo být " + pocet, System.currentTimeMillis() < konec);
			Thread.sleep(50);
		}
	}

	private boolean je(final String soubor) {
		return new File(tmp.getRoot(), soubor).exists();
	}

	@Test(timeout = 120_000)
	public void poPaduPredOknemSeVratiPredchozi() throws Exception {
		final byte[] vadna = Files.readAllBytes(verze(Start.JAR, "nova", false, 1).toPath());
		final byte[] predchozi = Files.readAllBytes(verze(Start.JAR + ".bak", "predchozi", true, 0).toPath());
		spust();
		pockejNaRadky(2);
		assertEquals(Arrays.asList("nova hlidana=true zaloha=null", "predchozi hlidana=false zaloha=padla"), Files.readAllLines(zaznam().toPath()));
		assertArrayEquals(predchozi, Files.readAllBytes(new File(tmp.getRoot(), Start.JAR).toPath()));
		assertArrayEquals(vadna, Files.readAllBytes(new File(tmp.getRoot(), Start.JAR + ".vadny").toPath()));
		assertFalse(je(Start.JAR + ".bak"));
		assertFalse("značka po sobě nezůstane", je("data/prvni-start.tmp"));
	}

	@Test(timeout = 120_000)
	public void chybaPoOtevreniOknaVerziNevraci() throws Exception {
		verze(Start.JAR, "nova", true, 1);
		verze(Start.JAR + ".bak", "predchozi", true, 0);
		spust();
		pockejNaRadky(1);
		assertEquals(Collections.singletonList("nova hlidana=true zaloha=null"), Files.readAllLines(zaznam().toPath()));
		assertTrue(je(Start.JAR + ".bak"));
		assertFalse(je(Start.JAR + ".vadny"));
	}

	/** Třeba druhá instance, která jen oznámí, že GeoKuk už běží. */
	@Test(timeout = 120_000)
	public void konecBezChybyVerziNevraci() throws Exception {
		verze(Start.JAR, "nova", false, 0);
		verze(Start.JAR + ".bak", "predchozi", true, 0);
		spust();
		assertEquals(Collections.singletonList("nova hlidana=true zaloha=null"), Files.readAllLines(zaznam().toPath()));
		assertTrue(je(Start.JAR + ".bak"));
		assertFalse(je(Start.JAR + ".vadny"));
	}

	/** Ve Windows drží jar skončené verze chvíli jiný proces (antivir): návrat na uvolnění počká. */
	@Test
	public void navratPockaNaUvolneniJaru() throws Exception {
		final byte[] vadna = Files.readAllBytes(verze(Start.JAR, "nova", false, 1).toPath());
		final byte[] predchozi = Files.readAllBytes(verze(Start.JAR + ".bak", "predchozi", true, 0).toPath());
		final int[] pokusu = new int[1];
		assertTrue(Start.vratPredchozi(tmp.getRoot(), 10_000, (z, na, volby) -> {
			if (pokusu[0]++ < 3) {
				throw new FileSystemException(z.toString(), na.toString(), "The process cannot access the file because it is being used by another process");
			}
			Files.move(z, na, volby);
		}));
		assertArrayEquals(predchozi, Files.readAllBytes(new File(tmp.getRoot(), Start.JAR).toPath()));
		assertArrayEquals(vadna, Files.readAllBytes(new File(tmp.getRoot(), Start.JAR + ".vadny").toPath()));
		assertFalse(je(Start.JAR + ".bak"));
	}

	/** Trvale držený jar: po limitu se nic nezmění, nová verze i záloha zůstanou. */
	@Test
	public void trvaleDrzenyJarPoLimituNicNezmeni() throws Exception {
		final byte[] vadna = Files.readAllBytes(verze(Start.JAR, "nova", false, 1).toPath());
		final byte[] predchozi = Files.readAllBytes(verze(Start.JAR + ".bak", "predchozi", true, 0).toPath());
		final long t = System.nanoTime();
		assertFalse(Start.vratPredchozi(tmp.getRoot(), 500, (z, na, volby) -> {
			throw new FileSystemException(z.toString(), na.toString(), "used by another process");
		}));
		final long ms = (System.nanoTime() - t) / 1_000_000;
		assertTrue("čekalo se do limitu: " + ms + " ms", ms >= 450 && ms < 3000);
		assertArrayEquals(vadna, Files.readAllBytes(new File(tmp.getRoot(), Start.JAR).toPath()));
		assertArrayEquals(predchozi, Files.readAllBytes(new File(tmp.getRoot(), Start.JAR + ".bak").toPath()));
		assertFalse(je(Start.JAR + ".vadny"));
	}

	/** Druhý přesun (záloha na místo jaru) trvale selže: nová verze se vrátí na své místo a záloha zůstane. */
	@Test
	public void selhaniDruhehoPresunuVratiNovou() throws Exception {
		final byte[] vadna = Files.readAllBytes(verze(Start.JAR, "nova", false, 1).toPath());
		final byte[] predchozi = Files.readAllBytes(verze(Start.JAR + ".bak", "predchozi", true, 0).toPath());
		final int[] pokusu = new int[1];
		assertFalse(Start.vratPredchozi(tmp.getRoot(), 300, (z, na, volby) -> {
			if (pokusu[0]++ > 0) {
				throw new FileSystemException(z.toString(), na.toString(), "used by another process");
			}
			Files.move(z, na, volby);
		}));
		assertTrue("druhý přesun se zkoušel opakovaně", pokusu[0] > 2);
		assertArrayEquals(vadna, Files.readAllBytes(new File(tmp.getRoot(), Start.JAR).toPath()));
		assertArrayEquals(predchozi, Files.readAllBytes(new File(tmp.getRoot(), Start.JAR + ".bak").toPath()));
		assertFalse(je(Start.JAR + ".vadny"));
	}

	@Test
	public void bezFunkcniZalohyZustaneNovaVerze() throws Exception {
		verze(Start.JAR, "nova", false, 1);
		Files.write(new File(tmp.getRoot(), Start.JAR + ".bak").toPath(), "useknutý".getBytes(StandardCharsets.UTF_8));
		assertFalse(Start.vratPredchozi(tmp.getRoot(), 100));
		assertTrue(je(Start.JAR));
		assertFalse(je(Start.JAR + ".vadny"));
	}

	private File znackaNavratu() {
		return new File(tmp.getRoot(), "data/" + Start.NEDOKONCENY_NAVRAT);
	}

	private static final Start.Presun DRZENY = (z, na, volby) -> {
		throw new FileSystemException(z.toString(), na.toString(), "used by another process");
	};

	/** Návrat po pádu se nepovedl (jar držený): zapamatuje se a při dalším startu se dokončí. */
	@Test(timeout = 120_000)
	public void navratPoSelhaniZkusiDalsiStart() throws Exception {
		final byte[] vadna = Files.readAllBytes(verze(Start.JAR, "nova", false, 1).toPath());
		final byte[] predchozi = Files.readAllBytes(verze(Start.JAR + ".bak", "predchozi", true, 0).toPath());
		Start.zapamatujNavrat(tmp.getRoot());
		assertEquals(Start.Navrat.SELHAL, Start.dokonciNavrat(tmp.getRoot(), false, 200, DRZENY));
		assertTrue("značka zůstane pro další start", znackaNavratu().isFile());
		assertArrayEquals(vadna, Files.readAllBytes(new File(tmp.getRoot(), Start.JAR).toPath()));

		assertEquals(Start.Navrat.VRACENO, Start.dokonciNavrat(tmp.getRoot(), false, 200, java.nio.file.Files::move));
		assertArrayEquals(predchozi, Files.readAllBytes(new File(tmp.getRoot(), Start.JAR).toPath()));
		assertArrayEquals(vadna, Files.readAllBytes(new File(tmp.getRoot(), Start.JAR + ".vadny").toPath()));
		assertFalse(je(Start.JAR + ".bak"));
		assertFalse(znackaNavratu().isFile());
		assertEquals(Start.Navrat.ZADNY, Start.dokonciNavrat(tmp.getRoot(), false, 200, java.nio.file.Files::move));
	}

	/** Skutečný proces nové verze padne a návrat nejde (místo pro vadnou verzi je obsazené): spouštěč to ohlásí a zapamatuje pro další start. */
	@Test(timeout = 120_000)
	public void selhanyNavratSeZapamatuje() throws Exception {
		final byte[] vadna = Files.readAllBytes(verze(Start.JAR, "nova", false, 1).toPath());
		verze(Start.JAR + ".bak", "predchozi", true, 0);
		final File obsazeno = new File(tmp.getRoot(), Start.JAR + ".vadny");
		assertTrue(new File(obsazeno, "soubor").mkdirs());
		final List<String> hlaseni = new ArrayList<>();
		final java.util.function.Consumer<String> puvodni = Start.hlaseni;
		Start.hlaseni = hlaseni::add;
		try {
			spust();
		} finally {
			Start.hlaseni = puvodni;
		}
		assertEquals(1, hlaseni.size());
		assertTrue(hlaseni.get(0), hlaseni.get(0).contains(Start.JAR + ".bak přejmenujte na " + Start.JAR));
		assertTrue("návrat se zkusí při dalším startu", znackaNavratu().isFile());
		assertArrayEquals(vadna, Files.readAllBytes(new File(tmp.getRoot(), Start.JAR).toPath()));
		assertTrue(je(Start.JAR + ".bak"));
	}

	/** Další start po nepovedeném návratu: jar je pořád držený a spouštěč to ohlásí, pak jde návrat a spustí se předchozí verze. */
	@Test(timeout = 120_000)
	public void dalsiStartSpustiVracenouVerzi() throws Exception {
		verze(Start.JAR, "nova", false, 1);
		verze(Start.JAR + ".bak", "predchozi", true, 0);
		Start.zapamatujNavrat(tmp.getRoot());
		final List<String> hlaseni = new ArrayList<>();
		final java.util.function.Consumer<String> puvodni = Start.hlaseni;
		Start.hlaseni = hlaseni::add;
		try {
			assertTrue(Start.spustPoNavratu(tmp.getRoot(), false, new ArrayList<>(), 200, DRZENY));
			assertEquals(1, hlaseni.size());
			assertFalse(zaznam().exists());
			assertTrue(Start.spustPoNavratu(tmp.getRoot(), false, new ArrayList<>(), 200, java.nio.file.Files::move));
			pockejNaRadky(1);
			assertEquals(Collections.singletonList("predchozi hlidana=false zaloha=padla"), Files.readAllLines(zaznam().toPath()));
			assertFalse(Start.spustPoNavratu(tmp.getRoot(), false, new ArrayList<>(), 200, java.nio.file.Files::move));
			assertEquals(1, hlaseni.size());
		} finally {
			Start.hlaseni = puvodni;
		}
	}

	/** Novější stažená verze nebo chybějící záloha značku zruší, nic se nevrací. */
	@Test
	public void znackaBezZalohyNeboSNovouVerziSeZrusi() throws Exception {
		final byte[] vadna = Files.readAllBytes(verze(Start.JAR, "nova", false, 1).toPath());
		verze(Start.JAR + ".bak", "predchozi", true, 0);
		Start.zapamatujNavrat(tmp.getRoot());
		assertEquals(Start.Navrat.ZADNY, Start.dokonciNavrat(tmp.getRoot(), true, 200, DRZENY));
		assertFalse(znackaNavratu().isFile());
		assertTrue(je(Start.JAR + ".bak"));

		Files.delete(new File(tmp.getRoot(), Start.JAR + ".bak").toPath());
		Start.zapamatujNavrat(tmp.getRoot());
		assertEquals(Start.Navrat.ZADNY, Start.dokonciNavrat(tmp.getRoot(), false, 200, DRZENY));
		assertFalse(znackaNavratu().isFile());
		assertArrayEquals(vadna, Files.readAllBytes(new File(tmp.getRoot(), Start.JAR).toPath()));
	}
}
