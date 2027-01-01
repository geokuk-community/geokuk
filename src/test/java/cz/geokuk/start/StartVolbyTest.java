package cz.geokuk.start;

import static org.junit.Assert.*;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.jar.*;
import java.util.stream.Stream;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/** Skutečný {@code start.jar} pustí {@code geokuk.jar} s volbami podle nastavené paměti. */
public class StartVolbyTest {

	private static final String VELIKOST_BLOKU = "-XX:G1HeapRegionSize=";

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	@Test
	public void spoustecPredaVelikostBloku() throws Exception {
		final List<String> volby = spust(2048);
		assertTrue(volby.toString(), volby.contains("-Xmx2048m"));
		assertTrue(volby.toString(), volby.contains(VELIKOST_BLOKU + "4m"));
	}

	@Test
	public void priVelkePametiVoliBlokJava() throws Exception {
		final List<String> volby = spust(8193);
		assertTrue(volby.toString(), volby.contains("-Xmx8193m"));
		assertTrue(volby.toString(), volby.stream().noneMatch(v -> v.startsWith(VELIKOST_BLOKU)));
	}

	private List<String> spust(final int pametMb) throws Exception {
		final File slozka = tmp.newFolder();
		jar(new File(slozka, "start.jar"), Start.class);
		jar(new File(slozka, Start.JAR), FalesnyProgram.class);
		final File data = new File(slozka, "data");
		assertTrue(data.mkdir());
		// Soubor místo složky: spouštěč nepřidá zápis archivu tříd, ten by ukončení zdržel.
		assertTrue(new File(data, Cds.SLOZKA).createNewFile());
		Files.write(new File(data, "nastaveni.xml").toPath(), ("<preferences><root type=\"user\"><map/><node name=\"geokuk\"><map/><node name=\"current\"><map/><node name=\"vseobecne\"><map>"
				+ "<entry key=\"" + Start.PAMET_KLIC + "\" value=\"" + pametMb + "\"/></map></node></node></node></root></preferences>").getBytes(StandardCharsets.UTF_8));
		final File vystup = new File(slozka, "vystup.txt");
		final Process p = new ProcessBuilder(new File(System.getProperty("java.home"), "bin/java").getPath(), "-Djava.awt.headless=true", "-jar", new File(slozka, "start.jar").getPath()).directory(slozka)
				.redirectErrorStream(true).redirectOutput(vystup).start();
		assertTrue("spouštěč neskončil", p.waitFor(60, TimeUnit.SECONDS));
		final Path volby = new File(slozka, FalesnyProgram.VOLBY).toPath();
		final long konec = System.nanoTime() + TimeUnit.SECONDS.toNanos(60);
		while (!Files.exists(volby)) {
			if (System.nanoTime() > konec) {
				fail("Program se nespustil: " + new String(Files.readAllBytes(vystup.toPath()), StandardCharsets.UTF_8));
			}
			Thread.sleep(50);
		}
		return Files.readAllLines(volby);
	}

	/** Jar s celým balíkem třídy, která se z něj spouští. */
	private static void jar(final File soubor, final Class<?> hlavni) throws Exception {
		final Manifest manifest = new Manifest();
		manifest.getMainAttributes().put(Attributes.Name.MANIFEST_VERSION, "1.0");
		manifest.getMainAttributes().put(Attributes.Name.MAIN_CLASS, hlavni.getName());
		final Path koren = Paths.get(hlavni.getProtectionDomain().getCodeSource().getLocation().toURI());
		try (FileOutputStream proud = new FileOutputStream(soubor); JarOutputStream out = new JarOutputStream(proud, manifest); Stream<Path> tridy = Files.list(koren.resolve(hlavni.getPackageName().replace('.', '/')))) {
			for (final Path trida : (Iterable<Path>) tridy.filter(t -> t.toString().endsWith(".class"))::iterator) {
				out.putNextEntry(new JarEntry(koren.relativize(trida).toString().replace(File.separatorChar, '/')));
				Files.copy(trida, out);
				out.closeEntry();
			}
		}
	}
}
