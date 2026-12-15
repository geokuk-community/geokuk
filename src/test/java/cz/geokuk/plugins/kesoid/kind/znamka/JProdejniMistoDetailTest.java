package cz.geokuk.plugins.kesoid.kind.znamka;

import static com.google.common.truth.Truth.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

import javax.swing.JLabel;
import javax.swing.SwingUtilities;

import org.junit.Test;

import cz.geokuk.plugins.kesoid.Wpt;

/** Karta prodejního místa bez zobrazení okna. */
public class JProdejniMistoDetailTest {

	private static Znamka znamka(final int cislo, final int pocetPodob, final boolean byl) {
		final Znamka z = new Znamka();
		z.setId(300 + cislo);
		z.setCislo(cislo);
		z.setPocetPodob(pocetPodob);
		z.setBylJsemZde(byl);
		final Wpt wpt = new Wpt();
		wpt.setNazev("No. " + cislo + " Vymyšlená");
		z.addWpt(wpt);
		return z;
	}

	private static Wpt misto(final String web, final List<Znamka> znamky) {
		final ProdejniMisto m = new ProdejniMisto();
		m.setWeb(web);
		m.spocitejZ(znamky);
		m.setZnamky(znamky);
		final Wpt wpt = new Wpt();
		wpt.setNazev("Kiosek");
		m.addWpt(wpt);
		return wpt;
	}

	@Test
	public void poradiNemamNejdriv() {
		final List<Znamka> serazene = JProdejniMistoDetail.poradi(List.of(znamka(1, 1, false), znamka(3, 0, false), znamka(2, 0, true), znamka(4, 2, false)));
		assertThat(serazene.stream().map(Znamka::getCislo).collect(Collectors.toList())).containsExactly(2, 3, 1, 4).inOrder();
	}

	@Test
	public void kartaBezWebuProNehttpOdkaz() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			final JProdejniMistoDetail karta = new JProdejniMistoDetail();
			karta.napln(misto("ftp://example.test/kiosek", List.of(znamka(1, 0, false))));
			assertThat(karta.getJWeb().isVisible()).isFalse();
			karta.napln(misto("https://example.test/kiosek", List.of(znamka(1, 0, false))));
			assertThat(karta.getJWeb().isVisible()).isTrue();
		});
	}

	@Test
	public void nadLimitemRadekADalsi() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			final List<Znamka> znamky = new ArrayList<>();
			for (int i = 1; i <= 8; i++) {
				znamky.add(znamka(i, i % 2, false));
			}
			final JProdejniMistoDetail karta = new JProdejniMistoDetail();
			karta.napln(misto(null, znamky));
			assertThat(karta.getJZnamky().getComponentCount()).isEqualTo(JProdejniMistoDetail.MAX_ZNAMEK + 1);
			final javax.swing.Box posledni = (javax.swing.Box) karta.getJZnamky().getComponent(JProdejniMistoDetail.MAX_ZNAMEK);
			final JLabel dalsi = (JLabel) posledni.getComponent(1);
			// Nemám (sudá čísla) jsou nahoře, zbylé dvě (5 a 7) mám.
			assertThat(dalsi.getText()).isEqualTo("… a další 2");
		});
	}
}
