package cz.geokuk.core.render;

import java.awt.Dimension;
import java.util.ArrayList;
import java.util.List;

import org.junit.After;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;

import cz.geokuk.core.coord.Coord;
import cz.geokuk.core.coord.VyrezChangedEvent;
import cz.geokuk.core.coordinates.Wgs;
import cz.geokuk.framework.MyPreferences;

/** Výřez celého Česka (měřítko 6) rendrovaný v měřítku 12 je obří výstup: nejdřív se potvrdí, nebo se nastaví měřítko mapy. */
public class RenderObriVystupTest {

	private final MyPreferences pref = MyPreferences.current().node("test-render-obri");
	private final List<String> spusteno = new ArrayList<>();
	private RenderModel model;

	@Before
	public void setUp() {
		model = new RenderModel() {
			@Override
			protected MyPreferences currPrefe() {
				return pref;
			}

			@Override
			public void spustRendrovani() {
				spusteno.add("rendr");
			}
		};
		model.inject(event -> {});
		model.initAndFire();
		Assert.assertEquals("výchozí měřítko rendrování", 12, model.getRenderedMoumer());
		model.onEvent(new VyrezChangedEvent(new Coord(6, new Wgs(49.8, 15.5).toMou(), new Dimension(1140, 635), 0)));
	}

	@After
	public void uklid() throws Exception {
		pref.removeNode();
	}

	@Test
	public void celeCeskoVMeritku12JeObriVystup() {
		Assert.assertTrue(model.getDim().width + " × " + model.getDim().height, model.jeObriVystup());
		Assert.assertTrue(model.varovaniObrihoVystupu(), model.varovaniObrihoVystupu().contains(model.getDim().width + " × " + model.getDim().height + " px"));
	}

	@Test
	public void zrusenoNicNespusti() {
		model.spustRendrovani(text -> RenderModel.Potvrzeni.ZRUSIT);
		Assert.assertTrue(spusteno.isEmpty());
		Assert.assertEquals(12, model.getRenderedMoumer());
	}

	@Test
	public void meritkoMapyNastaviMeritkoAVystupUzNeniObri() {
		model.spustRendrovani(text -> RenderModel.Potvrzeni.MERITKO_MAPY);
		Assert.assertTrue("nic se nespustí, uživatel vidí novou velikost", spusteno.isEmpty());
		Assert.assertEquals(6, model.getRenderedMoumer());
		Assert.assertFalse(model.jeObriVystup());
	}

	@Test
	public void potvrzeneSeSpusti() {
		model.spustRendrovani(text -> RenderModel.Potvrzeni.RENDROVAT);
		Assert.assertEquals(1, spusteno.size());
	}

	@Test
	public void beznyVystupSeNepotvrzuje() {
		model.uschovejAktualniMeritko();
		model.spustRendrovani(text -> {
			throw new AssertionError("běžný výstup se nepotvrzuje");
		});
		Assert.assertEquals(1, spusteno.size());
	}
}
