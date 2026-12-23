package cz.geokuk.start;

import static org.junit.Assert.*;

import java.io.*;
import java.nio.charset.StandardCharsets;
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
			for (final Class<?> c : new Class<?>[] { Verze.class, Start.class, Start.Vymena.class, Start.ProbihaVymena.class }) {
				final String cesta = c.getName().replace('.', '/') + ".class";
				out.putNextEntry(new JarEntry(cesta));
				try (InputStream in = c.getResourceAsStream("/" + cesta)) {
					in.transferTo(out);
				}
			}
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

	@Test
	public void bezFunkcniZalohyZustaneNovaVerze() throws Exception {
		verze(Start.JAR, "nova", false, 1);
		Files.write(new File(tmp.getRoot(), Start.JAR + ".bak").toPath(), "useknutý".getBytes(StandardCharsets.UTF_8));
		assertFalse(Start.vratPredchozi(tmp.getRoot(), 100));
		assertTrue(je(Start.JAR));
		assertFalse(je(Start.JAR + ".vadny"));
	}
}
