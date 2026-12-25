package cz.geokuk.plugins.cesty;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.concurrent.TimeUnit;

import org.junit.*;
import org.junit.rules.TemporaryFolder;

import cz.geokuk.core.coordinates.Wgs;
import cz.geokuk.plugins.cesty.data.*;
import cz.geokuk.util.exception.MyExceptionHandler;

/** Cesty se zachrání i s opravdu plnou haldou; zaplní se v samostatném procesu. */
public class ZachranaCestPlnaHaldaTest {

	private static final int BODU = 2000;

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private static Object halda;

	/** Nakreslí cestu do dokumentu a zaplní haldu do posledního kousku. */
	public static void main(final String[] args) {
		final Doc doc = new Doc();
		final Updator updator = new Updator();
		final Cesta cesta = Cesta.create();
		updator.xadd(doc, cesta);
		for (int i = 0; i < BODU; i++) {
			updator.pridejNaKonec(cesta, new Wgs(50, 14 + i * 0.001).toMou());
		}
		final ZachranaCest zachrana = new ZachranaCest();
		zachrana.inject(new CestyModel() {
			@Override
			public Doc getDoc() {
				return doc;
			}

			@Override
			File slozkaCest() {
				return new File(args[0]);
			}
		});
		MyExceptionHandler.setZachrana(zachrana::zachran);
		Thread.setDefaultUncaughtExceptionHandler(new MyExceptionHandler());
		while (true) {
			halda = new Object[] { halda, null };
		}
	}

	@Test
	public void cestySeZachrani() throws Exception {
		final File slozka = tmp.newFolder("cesty");
		final File vystup = tmp.newFile("vystup.txt");
		final Process proces = new ProcessBuilder(Paths.get(System.getProperty("java.home"), "bin", "java").toString(), "-Xmx48m", "-XX:+UseSerialGC", "-Djava.awt.headless=true",
		        "-Dgeokuk.data=" + tmp.newFolder("data"), "-cp", System.getProperty("java.class.path"), ZachranaCestPlnaHaldaTest.class.getName(), slozka.getPath()).redirectErrorStream(true)
		                .redirectOutput(vystup).start();
		try {
			Assert.assertTrue("proces neskončil", proces.waitFor(60, TimeUnit.SECONDS));
		} finally {
			proces.destroyForcibly();
		}
		final File zachranene = ZachranaCest.posledni(slozka, "");
		Assert.assertNotNull(new String(Files.readAllBytes(vystup.toPath()), StandardCharsets.UTF_8), zachranene);
		final String gpx = new String(Files.readAllBytes(zachranene.toPath()), StandardCharsets.UTF_8);
		Assert.assertEquals(BODU, gpx.split("<trkpt").length - 1);
		Assert.assertTrue(gpx.trim().endsWith("</gpx>"));
	}
}
