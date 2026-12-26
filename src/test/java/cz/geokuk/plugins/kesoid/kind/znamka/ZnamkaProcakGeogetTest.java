package cz.geokuk.plugins.kesoid.kind.znamka;

import static com.google.common.truth.Truth.assertThat;
import static org.mockito.Mockito.mock;

import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

import cz.geokuk.core.coordinates.Wgs;
import cz.geokuk.plugins.kesoid.importek.GeogetKes;
import cz.geokuk.plugins.kesoid.sestaveni.BodZdroje;
import cz.geokuk.plugins.kesoid.sestaveni.KesoidyBuilder;
import cz.geokuk.plugins.kesoid.sestaveni.Vyska;
import cz.geokuk.util.procak.EProcakResult;

/** Známka v databázi GeoGetu zapne známky stejně jako soubor sbírky, i když v GeoGetu žádnou nalezenou nemám; keš z GeoGetu procák známek nebere. */
public class ZnamkaProcakGeogetTest {

	private static GeogetKes kes(final String kod, final long nalezeno) {
		return GeogetKes.builder().bod(new BodZdroje(kod, false, new Wgs(50, 15), kod, Vyska.NEUVEDENA, null, null)).nalezeno(nalezeno).build();
	}

	@Test
	public void znamkaVGeogetuZapneZnamky() {
		final List<ZnamkaProcak.Vysledek> hlaseni = new ArrayList<>();
		final ZnamkaProcak procak = new ZnamkaProcak(mock(KesoidyBuilder.class), hlaseni::add);
		assertThat(procak.process(kes("TA0001aa", 0))).isEqualTo(EProcakResult.DONE);
		assertThat(procak.process(kes("PA2000aa", 20200101))).isEqualTo(EProcakResult.DONE);
		assertThat(procak.process(kes("GC12345", 20200101))).isEqualTo(EProcakResult.NEVER);
		procak.allDone();
		assertThat(hlaseni).containsExactly(new ZnamkaProcak.Vysledek(true, false, 0, 0));
	}

	@Test
	public void kesiZGeogetuZnamkyNezapnou() {
		final List<ZnamkaProcak.Vysledek> hlaseni = new ArrayList<>();
		final ZnamkaProcak procak = new ZnamkaProcak(mock(KesoidyBuilder.class), hlaseni::add);
		assertThat(procak.process(kes("GC12345", 0))).isEqualTo(EProcakResult.NEVER);
		procak.allDone();
		assertThat(hlaseni).isEmpty();
	}
}
