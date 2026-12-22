package cz.geokuk.plugins.kesoid.kind.znamka;

import static com.google.common.truth.Truth.assertThat;

import java.util.List;

import javax.swing.SwingUtilities;

import org.junit.Test;

import cz.geokuk.plugins.kesoid.Wpt;

/** Karta prodejního místa bez zobrazení okna: web a souhrn, seznam známek je v oddílu Souvisí. */
public class JProdejniMistoDetailTest {

	private static Znamka znamka(final int cislo, final int pocetPodob) {
		final Znamka z = new Znamka();
		z.setId(300 + cislo);
		z.setCislo(cislo);
		z.setPocetPodob(pocetPodob);
		return z;
	}

	private static Wpt misto(final String web, final List<Znamka> znamky) {
		final ProdejniMisto m = new ProdejniMisto();
		m.setWeb(web);
		m.spocitejZ(znamky);
		final Wpt wpt = new Wpt();
		wpt.setNazev("Kiosek");
		m.addWpt(wpt);
		return wpt;
	}

	@Test
	public void kartaBezWebuProNehttpOdkaz() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			final JProdejniMistoDetail karta = new JProdejniMistoDetail();
			karta.napln(misto("ftp://example.test/kiosek", List.of(znamka(1, 0))));
			assertThat(karta.getJWeb().isVisible()).isFalse();
			karta.napln(misto("https://example.test/kiosek", List.of(znamka(1, 0))));
			assertThat(karta.getJWeb().isVisible()).isTrue();
		});
	}

	@Test
	public void souhrnBezSeznamuZnamek() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			final JProdejniMistoDetail karta = new JProdejniMistoDetail();
			karta.napln(misto(null, List.of(znamka(1, 0), znamka(2, 1), znamka(3, 0))));
			assertThat(karta.getJSouhrn().getText()).isEqualTo("Prodává 3 známky (nemám 2)");
			assertThat(karta.getComponentCount()).isEqualTo(3);
		});
	}
}
