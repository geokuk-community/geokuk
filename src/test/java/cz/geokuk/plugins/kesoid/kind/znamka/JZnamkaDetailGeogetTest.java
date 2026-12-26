package cz.geokuk.plugins.kesoid.kind.znamka;

import static com.google.common.truth.Truth.assertThat;

import java.util.List;

import javax.swing.SwingUtilities;

import org.junit.Test;

import cz.geokuk.plugins.kesoid.Wpt;

/** Karta známky ukazuje nález z GeoGetu: datum (nebo že je neznámé) a podobu podle k8; bez nálezu v GeoGetu řádek není. */
public class JZnamkaDetailGeogetTest {

	private static Znamka znamka(final List<NalezVGeogetu> nalezy) {
		final Znamka z = new Znamka();
		z.setNalezyVGeogetu(nalezy);
		final Wpt wpt = new Wpt();
		wpt.setNazev("No. 1 Rozhledna Vymyšlená");
		z.addWpt(wpt);
		return z;
	}

	@Test
	public void popisNalezu() {
		assertThat(znamka(List.of()).popisNalezuVGeogetu()).isNull();
		assertThat(znamka(List.of(new NalezVGeogetu("ab", 20200105))).popisNalezuVGeogetu()).isEqualTo("GeoGet: nalezeno 5. 1. 2020, podoba ab");
		assertThat(znamka(List.of(new NalezVGeogetu("aa", NalezVGeogetu.DATUM_NEZNAME))).popisNalezuVGeogetu())
				.isEqualTo("GeoGet: nalezeno (datum neznámé), podoba aa");
		assertThat(znamka(List.of(new NalezVGeogetu("aa", 20191231), new NalezVGeogetu("ac", NalezVGeogetu.DATUM_NEZNAME))).popisNalezuVGeogetu())
				.isEqualTo("GeoGet: nalezeny podoby aa 31. 12. 2019, ac (datum neznámé)");
	}

	@Test
	public void kartaUkazeNalezJenSNalezem() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			final JZnamkaDetail karta = new JZnamkaDetail();
			karta.napln(znamka(List.of(new NalezVGeogetu("ab", 20200105))).getFirstWpt());
			assertThat(karta.getJGeoget().isVisible()).isTrue();
			assertThat(karta.getJGeoget().getToolTipText()).isEqualTo("GeoGet: nalezeno 5. 1. 2020, podoba ab");
			karta.napln(znamka(List.of()).getFirstWpt());
			assertThat(karta.getJGeoget().isVisible()).isFalse();
		});
	}
}
