package cz.geokuk.plugins.kesoid.importek;

import static com.google.common.truth.Truth.assertThat;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.io.File;
import java.nio.file.Files;
import java.util.*;
import java.util.stream.Collectors;

import javax.swing.SwingUtilities;

import org.junit.*;
import org.junit.rules.TemporaryFolder;

import cz.geokuk.plugins.kesoid.KesBag;
import cz.geokuk.plugins.kesoid.Wpt;
import cz.geokuk.plugins.kesoid.genetika.Genom;
import cz.geokuk.plugins.kesoid.mvc.KesoidModel;
import cz.geokuk.plugins.kesoid.mvc.KesoidUmisteniSouboru;
import cz.geokuk.util.file.Filex;

public class MultiNacitacLoaderManagerTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	/**
	 * Po startu se nejdřív načtou keše bez zdroje Fotky a hned po nich (příštím tikem časovače, ne až kontrolou disku po 10 s) i fotky.
	 */
	@Test
	public void poStartuKeseAHnedPotomFotky() throws Exception {
		final File kese = tmp.newFolder("kese");
		final File fotky = tmp.newFolder("fotky");
		Files.writeString(new File(kese, "a.gpx").toPath(),
				"<?xml version=\"1.0\"?><gpx version=\"1.0\" creator=\"t\" xmlns=\"http://www.topografix.com/GPX/1/0\"><wpt lat=\"50\" lon=\"15\"><name>B1</name></wpt></gpx>");
		Files.write(new File(fotky, "a.nef").toPath(), VzorkyFotek.tiff(100));
		final KesoidUmisteniSouboru u = new KesoidUmisteniSouboru();
		u.setKesDir(new Filex(kese, false, true));
		u.setGeogetDataDir(new Filex(tmp.newFolder("geoget"), false, false));
		u.setGsakDataDir(new Filex(tmp.newFolder("gsak"), false, false));
		u.setOpensakDataDir(new Filex(tmp.newFolder("opensak"), false, false));
		u.setZdrojeFotek(List.of(ZdrojFotek.novy("f1", "Fotky", new Filex(fotky, false, true))));
		u.setCestyDir(new Filex(tmp.newFolder("cesty"), false, true));
		u.setImageMyDir(new Filex(tmp.newFolder("moje"), false, true));
		u.setImage3rdPartyDir(new Filex(tmp.newFolder("ostatni"), false, true));

		final List<List<String>> nactene = Collections.synchronizedList(new ArrayList<>());
		final KesoidModel model = spy(ZapojeniIndexuFotekTest.model());
		doReturn(u).when(model).getUmisteniSouboru();
		doAnswer(i -> {
			final KesBag bag = i.getArgument(0);
			nactene.add(bag.getWpts().stream().map((final Wpt w) -> new File(w.getName()).getName()).sorted().collect(Collectors.toList()));
			return null;
		}).when(model).setVsechnyKesoidy(any());

		final MultiNacitacLoaderManager manazer = new MultiNacitacLoaderManager(model);
		try {
			SwingUtilities.invokeAndWait(() -> manazer.startLoad(false, new Genom()));
			// Kontrola disku přijde až po 10 s; fotky musí přijít dřív.
			final long konec = System.currentTimeMillis() + 7000;
			while (nactene.size() < 2 && System.currentTimeMillis() < konec) {
				Thread.sleep(50);
			}
			assertThat(nactene.size()).isAtLeast(2);
			assertThat(nactene.get(0)).containsExactly("B1");
			assertThat(nactene.get(1)).containsExactly("B1", "a.nef");
		} finally {
			SwingUtilities.invokeAndWait(manazer::zastav);
		}
	}

	/** Změněné databáze se zkontrolují hned po konci okna poslední z nich, ne až při dalším průchodu diskem. */
	@Test
	public void kontrolaZmenyVTerminu() {
		final RegistrStavuZdroju registr = new RegistrStavuZdroju();
		Assert.assertFalse(MultiNacitacLoaderManager.kontrolaVTerminu(registr.getSnimek(), 100_000));
		final Map<File, Long> zmeny = new HashMap<>();
		zmeny.put(new File("a.db3"), 115_000L);
		zmeny.put(new File("b.db3"), 175_000L);
		zmeny.put(new File("c.db3"), StavZdroju.ZMENA_ZAPIS);
		registr.setZmeny(zmeny);
		Assert.assertFalse("do jedné se zapisuje", MultiNacitacLoaderManager.kontrolaVTerminu(registr.getSnimek(), 1_000_000));
		zmeny.remove(new File("c.db3"));
		registr.setZmeny(zmeny);
		Assert.assertEquals(175_000L, registr.getSnimek().kontrolaZmenenych());
		Assert.assertFalse("jedné okno uplynulo, druhé ne", MultiNacitacLoaderManager.kontrolaVTerminu(registr.getSnimek(), 174_999));
		Assert.assertTrue(MultiNacitacLoaderManager.kontrolaVTerminu(registr.getSnimek(), 175_000));
		registr.setZmeny(Collections.singletonMap(new File("c.db3"), StavZdroju.ZMENA_ZAPIS));
		Assert.assertFalse("při zápisu se nečeká na termín", MultiNacitacLoaderManager.kontrolaVTerminu(registr.getSnimek(), 1_000_000));
		registr.setZmeny(Collections.singletonMap(new File("a.db3"), StavZdroju.ZMENA_KONTROLA));
		Assert.assertFalse(MultiNacitacLoaderManager.kontrolaVTerminu(registr.getSnimek(), 1_000_000));
	}

	/** Uložená neplatná cesta ke složce cest nebo ikon nesmí zastavit načítání keší. */
	@Test
	public void neplatnaVynechanaSlozkaSePreskoci() {
		final File platna = new File("cesty").getAbsoluteFile();
		assertThat((Iterable<File>) MultiNacitacLoaderManager.vynechane(new Filex(new File("a\0b").getAbsoluteFile(), false, true), new Filex(platna, false, true)))
				.containsExactly(platna.toPath().normalize().toFile());
	}
}
