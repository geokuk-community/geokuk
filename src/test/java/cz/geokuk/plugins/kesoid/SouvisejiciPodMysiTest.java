package cz.geokuk.plugins.kesoid;

import static com.google.common.truth.Truth.assertThat;

import java.awt.Dimension;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

import cz.geokuk.core.coord.Coord;
import cz.geokuk.core.coordinates.Mou;
import cz.geokuk.core.coordinates.Wgs;
import cz.geokuk.plugins.kesoid.kind.znamka.ProdejniMisto;
import cz.geokuk.plugins.kesoid.kind.znamka.Znamka;

/** Kroužky souvisejících pod myší s pevným zobrazením, bez okna. */
public class SouvisejiciPodMysiTest {

	private final Znamka z1 = SouvislostiProTesty.znamka("TZ301", "No. 301", 0, 50.00, 15.00);
	private final Znamka z2 = SouvislostiProTesty.znamka("TZ302", "No. 302", 0, 50.01, 15.02);
	private final Znamka z3 = SouvislostiProTesty.znamka("TZ303", "No. 303", 0, 49.99, 15.03);
	private final ProdejniMisto m = SouvislostiProTesty.misto("TZP31", "Chata", 50.005, 15.01);
	private final Coord soord = new Coord(16, new Wgs(50.0, 15.01).toMou(), new Dimension(1000, 800), 0);

	private Souvislosti prodej() {
		return Souvislosti.z(List.of(SouvislostiProTesty.prodej(m, z1), SouvislostiProTesty.prodej(m, z2)));
	}

	@Test
	public void obdelnikObsahujeKrouzkyVsech() {
		final SouvisejiciPodMysi pm = new SouvisejiciPodMysi();
		final Rectangle r = pm.nastav(m, prodej(), k -> true, soord, 1);
		assertThat(r).isNotNull();
		for (final Kesoid k : List.of(z1, z2)) {
			final Point p = soord.transform(k.getMainWpt().getMou());
			assertThat(r.contains(new Rectangle(p.x - SouvisejiciPodMysi.POLOMER, p.y - SouvisejiciPodMysi.POLOMER, 2 * SouvisejiciPodMysi.POLOMER,
					2 * SouvisejiciPodMysi.POLOMER))).isTrue();
		}
		assertThat(pm.krouzky()).hasSize(2);
		assertThat(pm.cary()).isEmpty();
	}

	@Test
	public void bezSouvislostiAOpakovaneNic() {
		final SouvisejiciPodMysi pm = new SouvisejiciPodMysi();
		assertThat(pm.nastav(z3, prodej(), k -> true, soord, 1)).isNull();
		assertThat(pm.nastav(null, prodej(), k -> true, soord, 1)).isNull();
		assertThat(pm.nastav(m, prodej(), k -> true, soord, 1)).isNotNull();
		assertThat(pm.nastav(m, prodej(), k -> true, soord, 1)).isNull();
	}

	@Test
	public void zruseniVratiObdelnikStarychKrouzku() {
		final SouvisejiciPodMysi pm = new SouvisejiciPodMysi();
		final Rectangle novy = pm.nastav(m, prodej(), k -> true, soord, 1);
		final Rectangle stary = pm.nastav(null, prodej(), k -> true, soord, 1);
		assertThat(stary).isEqualTo(novy);
		assertThat(pm.krouzky()).isEmpty();
		assertThat(pm.getPodMysi()).isNull();
		// Kešoid bez souvislostí pod myší kroužky také zruší.
		pm.nastav(m, prodej(), k -> true, soord, 1);
		assertThat(pm.nastav(z3, prodej(), k -> true, soord, 1)).isEqualTo(novy);
	}

	@Test
	public void zmenaKesoiduVratiSjednocenyObdelnik() {
		final SouvisejiciPodMysi pm = new SouvisejiciPodMysi();
		final Rectangle mista = pm.nastav(m, prodej(), k -> true, soord, 1);
		final Rectangle znamky = new SouvisejiciPodMysi().nastav(z1, prodej(), k -> true, soord, 1);
		final Rectangle sjednoceny = pm.nastav(z1, prodej(), k -> true, soord, 1);
		assertThat(sjednoceny).isEqualTo(mista.union(znamky));
	}

	@Test
	public void skrytyFiltremPrazdnyKrouzek() {
		final SouvisejiciPodMysi pm = new SouvisejiciPodMysi();
		pm.nastav(m, prodej(), k -> k != z2, soord, 1);
		assertThat(pm.krouzky()).containsExactly(new SouvisejiciPodMysi.Krouzek(z1.getMainWpt().getMou(), true),
				new SouvisejiciPodMysi.Krouzek(z2.getMainWpt().getMou(), false));
	}

	/**
	 * Seřazený typ: zastávky (první konce) ohlašují dobrodružství (druhý konec), pořadí jiné než názvy. Od dobrodružství čára přes zastávky v pořadí, od zastávky
	 * celé dobrodružství; u prodeje (neseřazený) čára není.
	 */
	@Test
	public void caraJenUSerazeneSkupiny() {
		final ProdejniMisto m2 = SouvislostiProTesty.misto("TZP32", "Kiosek", 50.02, 15.04);
		final Souvislosti s = Souvislosti.z(List.of(new Souvislost(SouvislostiProTesty.SERAZENY, z1, m, 2), new Souvislost(SouvislostiProTesty.SERAZENY, z3, m, 3),
				new Souvislost(SouvislostiProTesty.SERAZENY, z2, m, 1), new Souvislost(SouvislostiProTesty.SERAZENY, z2, m2, 1),
				new Souvislost(SouvislostiProTesty.SERAZENY, z1, m2, 2)));
		final SouvisejiciPodMysi pm = new SouvisejiciPodMysi();
		final Rectangle r = pm.nastav(m, s, k -> true, soord, 1);
		final List<Mou> poradi = List.of(z2.getMainWpt().getMou(), z1.getMainWpt().getMou(), z3.getMainWpt().getMou());
		assertThat(pm.cary()).containsExactly(poradi);
		assertThat(pm.krouzky()).hasSize(3);
		for (final Mou bod : poradi) {
			assertThat(r.contains(soord.transform(bod))).isTrue();
		}
		// Od zastávky z2 obě její dobrodružství celá, každé v pořadí.
		pm.nastav(z2, s, k -> true, soord, 1);
		assertThat(pm.krouzky()).hasSize(2);
		assertThat(pm.cary()).containsExactly(poradi, List.of(z2.getMainWpt().getMou(), z1.getMainWpt().getMou()));
		// Prodej čáru nemá.
		pm.nastav(m, prodej(), k -> true, soord, 1);
		assertThat(pm.cary()).isEmpty();
	}

	@Test
	public void polomerPodleMeritkaIkon() {
		final SouvisejiciPodMysi pm = new SouvisejiciPodMysi();
		final Rectangle maly = pm.nastav(m, prodej(), k -> true, soord, 1);
		pm.nastav(null, prodej(), k -> true, soord, 1);
		final Rectangle velky = pm.nastav(m, prodej(), k -> true, soord, 2);
		assertThat(pm.polomer()).isEqualTo(2 * SouvisejiciPodMysi.POLOMER);
		assertThat(velky.width - maly.width).isEqualTo(2 * SouvisejiciPodMysi.POLOMER);
	}

	@Test
	public void nadStropemJenVeVyrezu() {
		final List<Souvislost> mnoho = new ArrayList<>();
		for (int i = 0; i <= SouvisejiciPodMysi.STROP; i++) {
			// Polovina daleko mimo výřez.
			final double lat = i % 2 == 0 ? 50.0 + i * 0.00001 : 40.0;
			mnoho.add(SouvislostiProTesty.prodej(m, SouvislostiProTesty.znamka("TZ" + (1000 + i), "No. " + (1000 + i), 0, lat, 15.01)));
		}
		final SouvisejiciPodMysi pm = new SouvisejiciPodMysi();
		pm.nastav(m, Souvislosti.z(mnoho), k -> true, soord, 1);
		assertThat(pm.krouzky()).hasSize(SouvisejiciPodMysi.STROP / 2 + 1);
		final Rectangle vyrez = new Rectangle(soord.getDim());
		for (final SouvisejiciPodMysi.Krouzek k : pm.krouzky()) {
			assertThat(vyrez.contains(soord.transform(k.mou()))).isTrue();
		}
	}

	@Test
	public void kresleniBezChyby() {
		final SouvisejiciPodMysi pm = new SouvisejiciPodMysi();
		final BufferedImage img = new BufferedImage(1000, 800, BufferedImage.TYPE_INT_ARGB);
		pm.kresli(img.createGraphics(), soord);
		assertThat(img.getRGB(500, 400)).isEqualTo(0);
		pm.nastav(m, prodej(), k -> k != z2, soord, 1);
		pm.kresli(img.createGraphics(), soord);
		final Point p = soord.transform(z1.getMainWpt().getMou());
		boolean neco = false;
		for (int dx = -SouvisejiciPodMysi.POLOMER - 1; dx <= SouvisejiciPodMysi.POLOMER + 1; dx++) {
			neco |= img.getRGB(p.x + dx, p.y) != 0;
		}
		assertThat(neco).isTrue();
	}
}
