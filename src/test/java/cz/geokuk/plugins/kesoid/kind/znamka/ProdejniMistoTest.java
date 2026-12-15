package cz.geokuk.plugins.kesoid.kind.znamka;

import static com.google.common.truth.Truth.assertThat;

import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

import cz.geokuk.plugins.kesoid.EKesVztah;
import cz.geokuk.plugins.kesoid.Wpt;
import cz.geokuk.plugins.kesoid.genetika.Genom;

public class ProdejniMistoTest {

	private static Znamka znamka(final int pocetPodob, final boolean byl) {
		final Znamka z = new Znamka();
		z.setPocetPodob(pocetPodob);
		z.setBylJsemZde(byl);
		return z;
	}

	private static String souhrn(final int znamek, final int nemam) {
		final ProdejniMisto m = new ProdejniMisto();
		m.setPocetZnamek(znamek);
		m.setPocetNemam(nemam);
		return m.souhrn();
	}

	@Test
	public void spocitejZ() {
		final ProdejniMisto m = new ProdejniMisto();
		m.spocitejZ(List.of(znamka(1, false), znamka(0, true), znamka(0, false)));
		assertThat(m.getPocetZnamek()).isEqualTo(3);
		assertThat(m.getPocetNemam()).isEqualTo(2);
	}

	@Test
	public void souhrn() {
		assertThat(souhrn(1, 1)).isEqualTo("Prodává 1 známku (nemám ji)");
		assertThat(souhrn(1, 0)).isEqualTo("Prodává 1 známku (mám ji)");
		assertThat(souhrn(2, 0)).isEqualTo("Prodává 2 známky (mám všechny)");
		assertThat(souhrn(4, 4)).isEqualTo("Prodává 4 známky (nemám žádnou)");
		assertThat(souhrn(5, 2)).isEqualTo("Prodává 5 známek (nemám 2)");
		assertThat(souhrn(11, 0)).isEqualTo("Prodává 11 známek (mám všechny)");
		assertThat(souhrn(12, 0)).isEqualTo("Prodává 12 známek (mám všechny)");
		assertThat(souhrn(21, 0)).isEqualTo("Prodává 21 známek (mám všechny)");
		assertThat(souhrn(22, 0)).isEqualTo("Prodává 22 známky (mám všechny)");
		assertThat(souhrn(25, 0)).isEqualTo("Prodává 25 známek (mám všechny)");
	}

	@Test
	public void genotypPodleVztahu() {
		final Genom genom = new Genom();
		for (final EKesVztah vztah : new EKesVztah[] { EKesVztah.FOUND, EKesVztah.NORMAL }) {
			final ProdejniMisto m = new ProdejniMisto();
			m.setVztahx(vztah);
			final Wpt wpt = new Wpt();
			m.addWpt(wpt);
			wpt.computeGenotypIfNotExistsForAllRing(genom);
			assertThat(wpt.getGenotyp().getAlely().contains(genom.ALELA_tzp)).isTrue();
			assertThat(wpt.getGenotyp().getAlely().contains(vztah == EKesVztah.FOUND ? genom.ALELA_fnd : genom.ALELA_hnf)).isTrue();
		}
	}

	@Test
	public void tooltipEscapujeHtml() {
		final ProdejniMisto m = new ProdejniMisto();
		m.setPocetZnamek(1);
		m.setPocetNemam(1);
		final Wpt wpt = new Wpt();
		wpt.setNazev("Kiosek <b>");
		m.addWpt(wpt);
		final StringBuilder sb = new StringBuilder();
		m.prispejDoTooltipu(sb, wpt);
		assertThat(sb.toString()).contains("Kiosek &lt;b&gt;");
		assertThat(sb.toString()).contains("Prodává 1 známku (nemám ji)");
	}

	@Test(expected = UnsupportedOperationException.class)
	public void znamkyJsouNemenne() {
		final ProdejniMisto m = new ProdejniMisto();
		final List<Znamka> seznam = new ArrayList<>(List.of(znamka(0, false)));
		m.setZnamky(seznam);
		seznam.clear();
		assertThat(m.getZnamky()).hasSize(1);
		m.getZnamky().add(znamka(1, false));
	}
}
