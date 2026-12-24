package cz.geokuk.core.render;

import static com.google.common.truth.Truth.assertThat;

import java.awt.Dimension;

import org.junit.*;

import cz.geokuk.core.coord.Coord;
import cz.geokuk.core.coord.VyrezChangedEvent;
import cz.geokuk.core.coordinates.Wgs;
import cz.geokuk.core.program.FPref;
import cz.geokuk.framework.MyPreferences;

/** Nejmenší velikost dlaždice KMZ z dialogu i menší uložená v nastavení musí jít spočítat. */
public class NejmensiDlazdiceKmzTest {

	private final MyPreferences pref = MyPreferences.current().node("test-nejmensi-dlazdice");
	private RenderModel model;

	@Before
	public void setUp() {
		model = new RenderModel() {
			@Override
			protected MyPreferences currPrefe() {
				return pref;
			}
		};
		model.inject(event -> {});
		model.initAndFire();
		model.onEvent(new VyrezChangedEvent(new Coord(12, new Wgs(50, 14).toMou(), new Dimension(800, 600), 0)));
	}

	@After
	public void uklid() throws Exception {
		pref.removeNode();
	}

	private void zkontroluj() {
		final DlazdicovaMetrikaXY metrika = model.spoctiDlazdicovouMetriku();
		for (final DlazdicovaMetrika smer : new DlazdicovaMetrika[] { metrika.xx, metrika.yy }) {
			assertThat(smer.dlaRoztec).isGreaterThan(0);
			assertThat(smer.dlaSize).isAtMost(smer.maxDlazdice);
			assertThat((smer.dlaPocet - 1) * smer.dlaRoztec + smer.dlaSize).isAtLeast(smer.sizeCele);
		}
	}

	@Test
	public void nejmensiHodnotaZDialogu() {
		final int nejmensi = (Integer) new JNastavovacVelikostiDlazdic("vodorovném").iModel.getMinimum();
		final RenderSettings nastaveni = model.getRenderSettings();
		nastaveni.setKmzMaxDlazdiceX(nejmensi);
		nastaveni.setKmzMaxDlazdiceY(nejmensi);
		model.setRenderSettings(nastaveni);
		assertThat(model.getRenderSettings().getKmzMaxDlazdiceX()).isEqualTo(nejmensi);
		assertThat(model.getRenderSettings().getKmzMaxDlazdiceY()).isEqualTo(nejmensi);
		zkontroluj();
	}

	@Test
	public void ulozenaHodnotaPodNejmensi() {
		final MyPreferences ulozene = pref.node(FPref.RENDER_structure_node);
		ulozene.putInt("kmzMaxDlazdiceX", 10);
		ulozene.putInt("kmzMaxDlazdiceY", 10);
		model.initAndFire();
		zkontroluj();
	}
}
