package cz.geokuk.plugins.kesoid;

import static com.google.common.truth.Truth.assertThat;

import java.util.List;

import org.junit.Test;

import cz.geokuk.core.coordinates.Mou;

import cz.geokuk.plugins.kesoid.kind.znamka.Znamka;

/** Viditelnost kešoidu podle indexu filtrovaného bagu. */
public class ViditelnostFiltremTest {

	private final SouvislostiProTesty t = new SouvislostiProTesty();

	@Test
	public void predPrvnimFiltrovanimJeVseViditelne() {
		assertThat(new ViditelnostFiltrem().viditelny(SouvislostiProTesty.znamka("TZ1", "A", 0, 50, 15))).isTrue();
	}

	@Test
	public void vIndexuAMimoNej() {
		final Znamka a = SouvislostiProTesty.znamka("TZ1", "A", 0, 50, 15);
		final Znamka b = SouvislostiProTesty.znamka("TZ2", "B", 0, 49, 14);
		final ViditelnostFiltrem v = new ViditelnostFiltrem();
		v.nastav(t.filtrovany(List.of(a)).getIndexator());
		assertThat(v.viditelny(a)).isTrue();
		assertThat(v.viditelny(b)).isFalse();
		assertThat(v.test(a)).isTrue();
	}

	@Test
	public void dvaKesoidyVeStejnemBoduSeRozlisiIdentitou() {
		final Znamka a = SouvislostiProTesty.znamka("TZ1", "A", 0, 50, 15);
		final Znamka b = SouvislostiProTesty.znamka("TZ2", "B", 0, 50, 15);
		final ViditelnostFiltrem v = new ViditelnostFiltrem();
		v.nastav(t.filtrovany(List.of(b)).getIndexator());
		assertThat(v.viditelny(a)).isFalse();
		assertThat(v.viditelny(b)).isTrue();
	}

	/** Dotaz je na obdélník [xx, xx+1) × [yy, yy+1): najde kešoid v bodě a ne souseda o jednotku Mou dál. */
	@Test
	public void sousedOJednotkuDalNeni() {
		final Znamka a = SouvislostiProTesty.znamka("TZ1", "A", 0, 50, 15);
		final Mou m = a.getMainWpt().getMou();
		final Znamka b = SouvislostiProTesty.znamka("TZ2", "B", 0, 49, 14);
		b.getMainWpt().setWgs(new Mou(m.xx + 1, m.yy + 1).toWgs());
		final ViditelnostFiltrem v = new ViditelnostFiltrem();
		v.nastav(t.filtrovany(List.of(b)).getIndexator());
		assertThat(b.getMainWpt().getMou()).isNotEqualTo(m);
		assertThat(v.viditelny(a)).isFalse();
		assertThat(v.viditelny(b)).isTrue();
	}

	/** Filtr smí hlavní waypoint vynechat; kešoid s jiným waypointem v indexu je viditelný. */
	@Test
	public void viditelnyPodleKterehokoliWaypointu() {
		final Znamka a = SouvislostiProTesty.znamka("TZ1", "A", 0, 50, 15);
		final Wpt dalsi = new Wpt();
		dalsi.setName("TZ1-2");
		dalsi.setNazev("A druhý");
		dalsi.setWgs(new cz.geokuk.core.coordinates.Wgs(50.01, 15.01));
		dalsi.setKesoidPlugin(SouvislostiProTesty.PLUGIN);
		a.addWpt(dalsi);
		final cz.geokuk.plugins.kesoid.genetika.Genom genom = new cz.geokuk.plugins.kesoid.genetika.Genom();
		final KesBag jenDalsi = new KesBag(genom);
		jenDalsi.add(dalsi);
		jenDalsi.done();
		final ViditelnostFiltrem v = new ViditelnostFiltrem();
		v.nastav(jenDalsi.getIndexator());
		assertThat(v.viditelny(a)).isTrue();
	}
}
