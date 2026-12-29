package cz.geokuk.plugins.kesoid.kind.photo;

import static com.google.common.truth.Truth.assertThat;

import java.awt.Dimension;

import org.junit.Test;

import cz.geokuk.plugins.kesoid.kind.photo.IkonaPruhuFotek.Rozlozeni;

/** Bublina odznaku fotek: náhledy v řádcích podle šířky mapy, řádky přibývají jen do poloviny výšky mapy. */
public class IkonaPruhuFotekTest {

	@Test
	public void maloFotekJedenRadek() {
		assertThat(IkonaPruhuFotek.rozloz(4, 112, new Dimension(1280, 800))).isEqualTo(new Rozlozeni(4, 1, 4));
	}

	@Test
	public void coSeNevejdeDoRadkuJdeNaDalsi() {
		// 1280 b. šířky dá 10 náhledů po 112 b. v řádku, polovina výšky 800 b. dva řádky.
		assertThat(IkonaPruhuFotek.rozloz(14, 112, new Dimension(1280, 800))).isEqualTo(new Rozlozeni(10, 2, 14));
		assertThat(IkonaPruhuFotek.rozloz(30, 112, new Dimension(1280, 800))).isEqualTo(new Rozlozeni(10, 2, 20));
	}

	@Test
	public void mensiNahledyDajiViceRadku() {
		assertThat(IkonaPruhuFotek.rozloz(100, 64, new Dimension(1280, 800))).isEqualTo(new Rozlozeni(18, 4, 72));
		assertThat(IkonaPruhuFotek.rozloz(100, 200, new Dimension(1280, 800))).isEqualTo(new Rozlozeni(6, 1, 6));
	}

	@Test
	public void bublinaSeVejdeDoSirkyAPolovinyVysky() {
		for (final Dimension mapa : new Dimension[] { new Dimension(1280, 800), new Dimension(640, 640), new Dimension(1920, 1080), new Dimension(500, 400) }) {
			for (int strana = IkonaPruhuFotek.NEJMENSI_STRANA; strana <= IkonaPruhuFotek.NEJVETSI_STRANA; strana += IkonaPruhuFotek.KROK_STRANY) {
				final IkonaPruhuFotek ikona = new IkonaPruhuFotek(null, java.util.Collections.nCopies(150, FotkyUNalezuTest.seznam(1).get(0)), () -> {}, strana, mapa);
				assertThat(ikona.getIconWidth()).isAtMost(mapa.width);
				if (ikona.rozlozeni().radku() > 1) {
					assertThat(ikona.getIconHeight()).isAtMost(mapa.height / 2);
				}
				assertThat(ikona.ukazanych() + ikona.dalsich()).isEqualTo(150);
			}
		}
	}

	@Test
	public void bezVelikostiMapyVychozi() {
		assertThat(IkonaPruhuFotek.rozloz(14, 112, new Dimension(0, 0))).isEqualTo(IkonaPruhuFotek.rozloz(14, 112, new Dimension(800, 600)));
	}

	@Test
	public void stranaSeOmezi() {
		assertThat(IkonaPruhuFotek.omezStranu(10)).isEqualTo(IkonaPruhuFotek.NEJMENSI_STRANA);
		assertThat(IkonaPruhuFotek.omezStranu(1000)).isEqualTo(IkonaPruhuFotek.NEJVETSI_STRANA);
		assertThat(IkonaPruhuFotek.omezStranu(120)).isEqualTo(120);
	}
}
