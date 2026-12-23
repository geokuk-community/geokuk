package cz.geokuk.util.exception;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import javax.swing.SwingUtilities;

import org.junit.*;
import org.junit.rules.TemporaryFolder;

import cz.geokuk.core.coordinates.Wgs;
import cz.geokuk.core.program.Akce;
import cz.geokuk.core.program.Inicializator;
import cz.geokuk.framework.BeanBag;
import cz.geokuk.plugins.cesty.CestyModel;

/** Složený program zachrání neuložené cesty, když mu dojde paměť. Běží v samostatném procesu, aby jeho vlákna nerušila ostatní testy. */
public class ZapojeniZachranyCestTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	/** Model cest ze složeného programu. */
	public static class Cesty {
		private CestyModel model;

		public void inject(final CestyModel cestyModel) {
			model = cestyModel;
		}
	}

	/** Složí program, nakreslí cestu a ohlásí došlou paměť. */
	public static void main(final String[] args) throws Exception {
		final Cesty cesty = new Cesty();
		SwingUtilities.invokeAndWait(() -> {
			new Inicializator() {
				@Override
				public void intMapAkce(final BeanBag bb, final Akce akce) {
					super.intMapAkce(bb, akce);
					bb.registerSigleton(cesty);
				}
			}.inicializace();
			cesty.model.pridejBodNaMisto(new Wgs(50, 14).toMou());
			cesty.model.pridejBodNaMisto(new Wgs(50.01, 14).toMou());
		});
		new MyExceptionHandler() {
			@Override
			void ukonci(final String zprava) {
				System.exit(0);
			}
		}.uncaughtException(Thread.currentThread(), new OutOfMemoryError("Java heap space"));
	}

	@Test
	public void slozenyProgramCestyZachrani() throws Exception {
		final File data = tmp.newFolder("data");
		final File vystup = tmp.newFile("vystup.txt");
		final Process proces = new ProcessBuilder(Paths.get(System.getProperty("java.home"), "bin", "java").toString(), "-Djava.awt.headless=true", "-Dgeokuk.data=" + data, "-cp",
		        System.getProperty("java.class.path"), ZapojeniZachranyCestTest.class.getName()).redirectErrorStream(true).redirectOutput(vystup).start();
		try {
			Assert.assertTrue("proces neskončil", proces.waitFor(120, TimeUnit.SECONDS));
		} finally {
			proces.destroyForcibly();
		}
		final List<Path> zachranene;
		try (Stream<Path> soubory = Files.walk(data.toPath())) {
			zachranene = soubory.filter(p -> p.getFileName().toString().matches("zachrana-cest-.*\\.gpx")).collect(Collectors.toList());
		}
		Assert.assertEquals(new String(Files.readAllBytes(vystup.toPath()), StandardCharsets.UTF_8), 1, zachranene.size());
		final String gpx = new String(Files.readAllBytes(zachranene.get(0)), StandardCharsets.UTF_8);
		Assert.assertEquals(gpx, 2, gpx.split("<trkpt").length - 1);
	}
}
