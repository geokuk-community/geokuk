package cz.geokuk.core.render;

import static com.google.common.truth.Truth.assertThat;
import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** Nejmenší formát papíru řady A, na který se mapa vejde, a jeho orientace. */
public class PapirovaMetrikaTest {

	private static PapirovaMetrika mm(final double sirka, final double vyska, final double okraj) {
		return new PapirovaMetrika(sirka / 1000, vyska / 1000, okraj / 1000);
	}

	private static void zkontroluj(final PapirovaMetrika metrika, final int format, final boolean naSirku, final boolean naVysku) {
		assertThat(metrika.format).isEqualTo(format);
		assertThat(metrika.naSirku).isEqualTo(naSirku);
		assertThat(metrika.naVysku).isEqualTo(naVysku);
	}

	@Test
	public void sirokaMapaJdeNaSirku() {
		zkontroluj(mm(290, 200, 0), 4, true, false);
	}

	@Test
	public void vysokaMapaJdeNaVysku() {
		zkontroluj(mm(200, 290, 0), 4, false, true);
	}

	@Test
	public void ctverecJdeObojim() {
		zkontroluj(mm(200, 200, 0), 4, true, true);
	}

	@Test
	public void kousekPresA4ChceA3() {
		zkontroluj(mm(299, 200, 0), 3, true, false);
		zkontroluj(mm(290, 212, 0), 3, true, true);
	}

	@Test
	public void okrajJeNaObouStranach() {
		zkontroluj(mm(270, 190, 8), 4, true, false);
		zkontroluj(mm(270, 190, 12), 3, true, true);
	}

	@Test
	public void rozmeryPapiru() {
		final PapirovaMetrika a4 = mm(290, 200, 0);
		assertEquals(0.297, a4.getDelsiStrana(), 0.001);
		assertEquals(0.210, a4.getKratsiStrana(), 0.001);
		final PapirovaMetrika a0 = mm(1180, 830, 0);
		assertThat(a0.format).isEqualTo(0);
		assertEquals(1.189, a0.getDelsiStrana(), 0.001);
		assertEquals(0.841, a0.getKratsiStrana(), 0.001);
	}
}
