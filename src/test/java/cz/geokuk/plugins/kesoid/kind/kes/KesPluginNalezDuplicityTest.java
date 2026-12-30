package cz.geokuk.plugins.kesoid.kind.kes;

import static com.google.common.truth.Truth.assertThat;

import org.junit.Test;

import cz.geokuk.plugins.kesoid.EKesVztah;
import cz.geokuk.plugins.kesoid.sestaveni.Nalez;

/** Nález z prohrané kopie keše: čas nálezu z GeoGetu se neztratí, když vítězná kopie zná jen den. */
public class KesPluginNalezDuplicityTest {

	private static Kes nalezena(final String nalezeno) {
		final Kes kes = new Kes();
		kes.setVztahx(EKesVztah.FOUND);
		kes.setFoundTime(nalezeno);
		return kes;
	}

	@Test
	public void casZProhraneKopieStejnehoDne() {
		final Kes kes = nalezena("20090913");
		new KesPlugin().prijmiNalezDuplicity(kes, new Nalez("2009-09-13T12:21"));
		assertThat(kes.getFountTime()).isEqualTo("2009-09-13T12:21");
		assertThat(DatumyKese.casNalezu(kes.getFountTime())).isNotNull();
	}

	@Test
	public void vitezSCasemSiHoNecha() {
		final Kes kes = nalezena("2009-09-13T12:21");
		new KesPlugin().prijmiNalezDuplicity(kes, new Nalez("20090913"));
		assertThat(kes.getFountTime()).isEqualTo("2009-09-13T12:21");
	}

	@Test
	public void starsiDenVyhrajeIBezCasu() {
		final Kes kes = nalezena("2009-09-13T12:21");
		new KesPlugin().prijmiNalezDuplicity(kes, new Nalez("20090912"));
		assertThat(kes.getFountTime()).isEqualTo("20090912");
	}
}
