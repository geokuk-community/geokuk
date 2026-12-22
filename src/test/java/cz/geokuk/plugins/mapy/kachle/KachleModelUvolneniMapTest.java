package cz.geokuk.plugins.mapy.kachle;

import java.io.File;
import java.io.IOException;

import org.junit.*;
import org.junit.rules.TemporaryFolder;

import cz.geokuk.plugins.cesty.routovani.RoutovacTestPristup;
import cz.geokuk.plugins.mapy.kachle.podklady.*;

/** Před výměnou nebo smazáním offline mapy zavře model i mapy, které má otevřené pro kreslení. */
public class KachleModelUvolneniMapTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private final File deskriptory = new File("/proc/self/fd");
	private final KachleModel model = new KachleModel();
	private final KachleZiskavac ziskavac = new KachleZiskavac();
	private File slozka;

	@Before
	public void setUp() throws IOException {
		Assume.assumeTrue("otevřené soubory procesu jdou zjistit jen v Linuxu", deskriptory.isDirectory());
		slozka = tmp.newFolder("mapy");
		RoutovacTestPristup.zkopirujMapu(slozka);
		model.inject(ziskavac);
	}

	@After
	public void tearDown() {
		ziskavac.getOfflineMapy().zavri();
		ziskavac.getOfflineTrasy().zavri();
	}

	@Test
	public void zavrePodklad() throws IOException {
		otevriAUvolni(ziskavac.getOfflineMapy(), TemaOfflineMapy.VYCHOZI);
	}

	@Test
	public void zavrePrekryvTras() throws IOException {
		otevriAUvolni(ziskavac.getOfflineTrasy(), TemaOfflineMapy.TRASY);
	}

	private void otevriAUvolni(final OfflineMapy mapy, final TemaOfflineMapy tema) throws IOException {
		mapy.nastav(slozka, tema);
		mapy.predpriprav();
		Assert.assertTrue("mapa je otevřená", jeOtevrenaMapa());
		model.uvolniOfflineMapy();
		Assert.assertFalse(jeOtevrenaMapa());
	}

	private boolean jeOtevrenaMapa() throws IOException {
		final String cesta = slozka.getCanonicalPath();
		for (final File f : deskriptory.listFiles()) {
			if (f.getCanonicalPath().startsWith(cesta)) {
				return true;
			}
		}
		return false;
	}
}
