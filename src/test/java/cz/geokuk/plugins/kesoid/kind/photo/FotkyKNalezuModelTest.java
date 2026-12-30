package cz.geokuk.plugins.kesoid.kind.photo;

import static com.google.common.truth.Truth.assertThat;
import static cz.geokuk.plugins.kesoid.kind.photo.FotkyUNalezuTest.naEdt;

import java.util.ArrayList;
import java.util.List;

import org.junit.*;

import cz.geokuk.core.program.FPref;
import cz.geokuk.framework.*;

/** Nastavení fotek z nálezu a odznaku fotek: výchozí hodnoty, uložení a obnova, neplatný interval, panel volby. */
public class FotkyKNalezuModelTest {

	private final List<FotkyKNalezuEvent> udalosti = new ArrayList<>();

	@Before
	@After
	public void smazNastaveni() throws Exception {
		MyPreferences.current().node(FPref.FOTKY_K_NALEZU_node).removeNode();
	}

	private FotkyKNalezuModel model() {
		final FotkyKNalezuModel model = new FotkyKNalezuModel() {
			@Override
			public void fire(final Event0<?> udalost) {
				udalosti.add((FotkyKNalezuEvent) udalost);
			}
		};
		model.inject(new Prefe());
		model.initAfterInject();
		return model;
	}

	@Test
	public void vychoziPodleCasuDveHodinyAOdznakZapnuty() {
		final FotkyKNalezuModel m = model();
		assertThat(m.getNastaveni()).isEqualTo(new NastaveniFotekKNalezu(true, 2));
		assertThat(m.isOdznak()).isTrue();
		assertThat(udalosti).hasSize(1);
	}

	@Test
	public void nastaveniSeObnovi() {
		final FotkyKNalezuModel m = model();
		m.setNastaveni(new NastaveniFotekKNalezu(false, 8));
		m.setOdznak(false);
		assertThat(udalosti).hasSize(3);
		assertThat(udalosti.get(2).isOdznak()).isFalse();

		final FotkyKNalezuModel poStartu = model();
		assertThat(poStartu.getNastaveni()).isEqualTo(new NastaveniFotekKNalezu(false, 8));
		assertThat(poStartu.isOdznak()).isFalse();
	}

	@Test
	public void stranaBublinySeUloziAOmezi() {
		assertThat(model().getStranaBubliny()).isEqualTo(IkonaPruhuFotek.VYCHOZI_STRANA);
		model().setStranaBubliny(160);
		assertThat(model().getStranaBubliny()).isEqualTo(160);
		MyPreferences.current().node(FPref.FOTKY_K_NALEZU_node).putInt(FPref.BUBLINA_FOTEK_NAHLED_value, 5000);
		assertThat(model().getStranaBubliny()).isEqualTo(IkonaPruhuFotek.NEJVETSI_STRANA);
	}

	@Test
	public void neplatnyIntervalJeVychozi() {
		MyPreferences.current().node(FPref.FOTKY_K_NALEZU_node).putInt(FPref.FOTKY_K_NALEZU_HODIN_value, 3);
		assertThat(model().getNastaveni().hodin()).isEqualTo(2);
	}

	@Test
	public void stejneNastaveniNevysila() {
		final FotkyKNalezuModel m = model();
		m.setNastaveni(NastaveniFotekKNalezu.VYCHOZI);
		m.setOdznak(true);
		assertThat(udalosti).hasSize(1);
	}

	@Test
	public void panelVolby() throws Exception {
		naEdt(() -> {
			final JFotkyKNalezu p = new JFotkyKNalezu();
			assertThat(p.hodnota()).isEqualTo(NastaveniFotekKNalezu.VYCHOZI);
			p.nastav(new NastaveniFotekKNalezu(true, 4));
			assertThat(p.hodnota()).isEqualTo(new NastaveniFotekKNalezu(true, 4));
			p.jenDen().setSelected(true);
			assertThat(p.hodnota().podleCasu()).isFalse();
			assertThat(p.interval().isEnabled()).isFalse();
			p.nastav(new NastaveniFotekKNalezu(false, 8));
			assertThat(p.interval().getSelectedItem()).isEqualTo("8 h");
		});
	}

	/** Umístění okénka fotek se uloží a po novém načtení nastavení obnoví; dokud uložené není, je null. */
	@Test
	public void umisteniProhlizeceSeUloziAObnovi() {
		final FotkyKNalezuModel m = model();
		assertThat(m.getUmisteniProhlizece()).isNull();
		m.setUmisteniProhlizece(new java.awt.Rectangle(-1500, 40, 1100, 800));
		assertThat(model().getUmisteniProhlizece()).isEqualTo(new java.awt.Rectangle(-1500, 40, 1100, 800));
	}
}
