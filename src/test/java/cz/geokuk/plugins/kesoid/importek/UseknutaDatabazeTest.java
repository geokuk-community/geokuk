package cz.geokuk.plugins.kesoid.importek;

import java.io.File;
import java.nio.file.Files;
import java.util.*;

import org.junit.*;
import org.junit.rules.TemporaryFolder;

import cz.geokuk.framework.ProgressModel;
import cz.geokuk.plugins.kesoid.mvc.GsakParametryNacitani;
import cz.geokuk.smoke.SyntetickaDatabazeGeogetu;
import cz.geokuk.smoke.SyntetickaDatabazeGsaku;

/** Databáze useknutá nedokončeným kopírováním: buď se načte celá, nebo se ohlásí chyba; neúplné keše se nesmí tvářit jako úplné. */
public class UseknutaDatabazeTest {

	private static final int KESI = 300;

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private static String nacti(final Nacitac0 nacitac, final File db, final Map<String, Zaznam> nactene) {
		final ProgressModel progress = new ProgressModel();
		progress.inject(udalost -> {});
		return nacitac.nactiBezVyjimky(db, new OpensakDbLoaderTest.Builder(nactene), null, progress);
	}

	private void zkontroluj(final Nacitac0 nacitac, final File db) throws Exception {
		final Map<String, Zaznam> cele = new LinkedHashMap<>();
		Assert.assertNull("celá databáze", nacti(nacitac, db, cele));
		Assert.assertTrue("celá databáze: " + cele.size(), cele.size() >= KESI);
		final byte[] obsah = Files.readAllBytes(db.toPath());
		final File useknuta = new File(tmp.getRoot(), "useknuta-" + db.getName());
		// Desetiny souboru, konec uvnitř stránky, jen hlavička a kus hlavičky.
		final List<Integer> delky = new ArrayList<>(Arrays.asList(16, 50, 100, 1000, obsah.length - 1, obsah.length - 5000));
		for (int i = 1; i < 10; i++) {
			delky.add((int) ((long) obsah.length * i / 10));
			delky.add(obsah.length / 4096 * i / 10 * 4096);
		}
		for (final int delka : delky) {
			Files.write(useknuta.toPath(), Arrays.copyOf(obsah, delka));
			// Čerstvý soubor by se bral jako rozepsaný a zkusil by se znovu.
			Assert.assertTrue(useknuta.setLastModified(System.currentTimeMillis() - 600_000));
			final Map<String, Zaznam> nactene = new LinkedHashMap<>();
			final String chyba = nacti(nacitac, useknuta, nactene);
			final String kde = delka + " z " + obsah.length + " bajtů, načteno " + nactene.size() + " z " + cele.size() + ", chyba " + chyba;
			Assert.assertTrue(kde, chyba != null && !chyba.isEmpty() || nactene.keySet().equals(cele.keySet()));
			Assert.assertTrue(kde + ": nic navíc", cele.keySet().containsAll(nactene.keySet()));
		}
	}

	@Test
	public void geoget() throws Exception {
		final File db = new File(tmp.getRoot(), "geoget.db3");
		SyntetickaDatabazeGeogetu.zapis(db, KESI, 100);
		zkontroluj(new GeogetLoader(), db);
	}

	@Test
	public void gsak() throws Exception {
		final File db = new File(tmp.getRoot(), "sqlite.db3");
		SyntetickaDatabazeGsaku.zapis(db, KESI, 100);
		zkontroluj(new GsakDbLoader(GsakParametryNacitani::new), db);
	}

	@Test
	public void opensak() throws Exception {
		final File db = new File(tmp.getRoot(), "Default.db");
		OpensakTestDb.zaloz(db, OpensakTestDb.verze());
		for (int i = 1; i <= KESI; i++) {
			OpensakTestDb.vlozKes(db, i, "GC" + (1000 + i), "Traditional Cache", 50 + i / 1000.0, 14.4);
		}
		zkontroluj(new OpensakDbLoader(), db);
	}
}
