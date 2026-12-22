package cz.geokuk.plugins.kesoid;

import static com.google.common.truth.Truth.assertThat;

import org.junit.Test;

import cz.geokuk.plugins.kesoid.kind.znamka.Znamka;

/** Formátování názvu a řádku souvisejícího kešoidu. */
public class FormatKesoiduTest {

	@Test
	public void nullJakoPrazdny() {
		assertThat(FormatKesoidu.formatuj(null, EKesStatus.ACTIVE)).isEqualTo("<html>");
		assertThat(FormatKesoidu.html(null, EKesStatus.ARCHIVED)).isEqualTo("<strike><font color=\"red\"></font></strike>");
	}

	@Test
	public void souvisejiciBezWaypointuAKodu() {
		final Znamka z = new Znamka();
		assertThat(FormatKesoidu.souvisejici(z, null, null, true)).isEqualTo("<html>");
		assertThat(FormatKesoidu.souvisejici(z, null, null, true)).doesNotContain("null");
		assertThat(FormatKesoidu.popisStavu(z)).isNull();
	}
}
