package cz.geokuk.core.napoveda;

import java.awt.GraphicsEnvironment;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.jar.*;
import java.util.stream.Collectors;

import javax.swing.*;

import org.junit.*;
import org.junit.rules.TemporaryFolder;

import cz.geokuk.core.program.UmisteniProgramu;
import cz.geokuk.framework.Dlg;

/** Restart běží v samostatném procesu, protože ukončuje JVM. Složka programu má místo spouštěče program, který jen zapíše, jak ho GeoKuk spustil. */
public class RestartTest {

	private static final String ZAPIS = "spusteno.txt";

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private File program;

	@Before
	public void slozkaProgramu() throws Exception {
		program = tmp.newFolder("slozka programu").getCanonicalFile();
		jar("geokuk.jar", UmisteniProgramu.class, null);
		jar("start.jar", Spoustec.class, Spoustec.class.getName());
	}

	@Test
	public void lzeJenSeSpoustecem() throws Exception {
		Assert.assertEquals("true", spust(Lze.class));
		Files.delete(program.toPath().resolve("start.jar"));
		Assert.assertEquals("false", spust(Lze.class));
	}

	/** Při běhu mimo jar je složkou programu aktuální složka, spouštěč v ní ale nemá co vyměnit. */
	@Test
	public void mimoJarNelze() throws Exception {
		Files.delete(program.toPath().resolve("geokuk.jar"));
		Assert.assertEquals("false", spust(Lze.class));
	}

	@Test
	public void poUkonceniSpustiSpoustecVeSlozceProgramu() throws Exception {
		Assume.assumeFalse("bez displeje", GraphicsEnvironment.isHeadless());
		Assert.assertEquals("restartuj() se nevrátí", "", spust(Restartuje.class, "ukoncit"));
		Assert.assertTrue("spouštěč se spustil", pockejNaSpousteni(30_000));
		Assert.assertEquals(List.of("[--po-ukonceni]", program.getPath()), Files.readAllLines(zapis(), StandardCharsets.UTF_8));
	}

	@Test
	public void zruseneUkonceniNicNespusti() throws Exception {
		Assume.assumeFalse("bez displeje", GraphicsEnvironment.isHeadless());
		Assert.assertEquals("pokračuje", spust(Restartuje.class, "zrusit"));
		// Že se nic nespustí, jde ověřit jen krátkým pozorováním.
		Assert.assertFalse("spouštěč se nespustil ani po pozdějším ukončení", pockejNaSpousteni(3_000));
	}

	private Path zapis() {
		return program.toPath().resolve(ZAPIS);
	}

	private boolean pockejNaSpousteni(final long limitMs) throws InterruptedException {
		final long konec = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(limitMs);
		while (!Files.exists(zapis())) {
			if (System.nanoTime() > konec) {
				return false;
			}
			Thread.sleep(20);
		}
		return true;
	}

	private void jar(final String jmeno, final Class<?> trida, final String hlavni) throws IOException {
		final Manifest manifest = new Manifest();
		manifest.getMainAttributes().put(Attributes.Name.MANIFEST_VERSION, "1.0");
		if (hlavni != null) {
			manifest.getMainAttributes().put(Attributes.Name.MAIN_CLASS, hlavni);
		}
		final String cesta = trida.getName().replace('.', '/') + ".class";
		try (OutputStream soubor = new FileOutputStream(new File(program, jmeno)); JarOutputStream out = new JarOutputStream(soubor, manifest);
				InputStream in = trida.getClassLoader().getResourceAsStream(cesta)) {
			out.putNextEntry(new JarEntry(cesta));
			in.transferTo(out);
		}
	}

	/** Spustí třídu tak, aby {@code geokuk.jar} v testovací složce byl programem, a vrátí, co vypsala. */
	private String spust(final Class<?> hlavni, final String... parametry) throws Exception {
		final File vystup = tmp.newFile();
		final List<String> prikaz = new ArrayList<>(List.of(new File(System.getProperty("java.home"), "bin/java").getPath(), "-Dstdout.encoding=UTF-8",
				"-Dgeokuk.data=" + new File(tmp.getRoot(), "data"), "-cp", new File(program, "geokuk.jar") + File.pathSeparator + absolutne(System.getProperty("java.class.path")), hlavni.getName()));
		prikaz.addAll(List.of(parametry));
		final Process p = new ProcessBuilder(prikaz).directory(hlavni == Lze.class ? program : null).redirectOutput(vystup).redirectError(ProcessBuilder.Redirect.INHERIT).start();
		final boolean skoncil = p.waitFor(60, TimeUnit.SECONDS);
		if (!skoncil) {
			p.destroyForcibly();
		}
		final String text = Files.readString(vystup.toPath());
		Assert.assertTrue("proces nedoběhl: " + text, skoncil);
		Assert.assertEquals(text, 0, p.exitValue());
		return text.lines().filter(r -> r.startsWith(VYSLEDEK)).map(r -> r.substring(VYSLEDEK.length())).reduce("", String::concat);
	}

	private static String absolutne(final String classpath) {
		return Arrays.stream(classpath.split(File.pathSeparator)).map(c -> new File(c).getAbsolutePath()).collect(Collectors.joining(File.pathSeparator));
	}

	private static final String VYSLEDEK = "výsledek: ";

	static final class Lze {
		public static void main(final String[] args) {
			System.out.println(VYSLEDEK + Restart.lze());
		}
	}

	/** Program s oknem, které se při zavírání ukončí, nebo zůstane otevřené. */
	static final class Restartuje {
		public static void main(final String[] args) throws Exception {
			SwingUtilities.invokeAndWait(() -> {
				final JFrame okno = new JFrame();
				okno.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
				okno.addWindowListener(new WindowAdapter() {
					@Override
					public void windowClosing(final WindowEvent e) {
						if (args[0].equals("ukoncit")) {
							System.exit(0);
						}
					}
				});
				Dlg.natavMainFrameProMaleDialogy(okno);
				Restart.restartuj();
				System.out.println(VYSLEDEK + "pokračuje");
			});
			System.exit(0);
		}
	}

	/** Zástupce spouštěče; smí používat jen Javu, v jaru je sám. */
	static final class Spoustec {
		public static void main(final String[] args) throws IOException {
			final Path slozka = Paths.get("").toAbsolutePath();
			final Path docasny = slozka.resolve(ZAPIS + ".new");
			Files.write(docasny, List.of(Arrays.toString(args), slozka.toString()), StandardCharsets.UTF_8);
			Files.move(docasny, slozka.resolve(ZAPIS), StandardCopyOption.ATOMIC_MOVE);
		}
	}
}
