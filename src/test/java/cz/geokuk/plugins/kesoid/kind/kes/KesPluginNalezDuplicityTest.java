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

	/** Vlastní keš (adoptovaná po nálezu) je nalezená, když zdroj nález zná; bez data nálezu ne. */
	@Test
	public void vlastniSNalezemJeNalezena() {
		final Kes vlastni = new Kes();
		vlastni.setVztahx(EKesVztah.OWN);
		assertThat(vlastni.isNalezeny()).isFalse();
		vlastni.setFoundTime("2015-03-01T10:00");
		assertThat(vlastni.isNalezeny()).isTrue();
		assertThat(vlastni.getVztah()).isEqualTo(EKesVztah.OWN);
		final Kes nehledana = new Kes();
		nehledana.setVztahx(EKesVztah.NORMAL);
		nehledana.setFoundTime("2015-03-01T10:00");
		assertThat(nehledana.isNalezeny()).isFalse();
		assertThat(nalezena(null).isNalezeny()).isTrue();
	}

	/** Vlastní keš bez nálezu dostane datum z kopie, která nález má, a zůstane vlastní; svůj nález si nechá. */
	@Test
	public void vlastniPrevezmeNalezZKopie() {
		final Kes kes = new Kes();
		kes.setVztahx(EKesVztah.OWN);
		new KesPlugin().prijmiNalezDuplicity(kes, new Nalez(""));
		assertThat(kes.isNalezeny()).isFalse();
		new KesPlugin().prijmiNalezDuplicity(kes, new Nalez("2015-03-01T10:00"));
		assertThat(kes.getVztah()).isEqualTo(EKesVztah.OWN);
		assertThat(kes.getFountTime()).isEqualTo("2015-03-01T10:00");
		new KesPlugin().prijmiNalezDuplicity(kes, new Nalez("20150201"));
		assertThat(kes.getFountTime()).isEqualTo("2015-03-01T10:00");
	}

	@Test
	public void starsiDenVyhrajeIBezCasu() {
		final Kes kes = nalezena("2009-09-13T12:21");
		new KesPlugin().prijmiNalezDuplicity(kes, new Nalez("20090912"));
		assertThat(kes.getFountTime()).isEqualTo("20090912");
	}
}
