package cz.geokuk.plugins.kesoid.importek;

import org.junit.Assert;
import org.junit.Test;

import cz.geokuk.plugins.kesoid.EKesVztah;
import cz.geokuk.plugins.kesoid.KesBag;
import cz.geokuk.plugins.kesoid.Kesoid;
import cz.geokuk.plugins.kesoid.kind.munzee.Munzee;

/** Nález munzee z prohrané kopie (duplicity) se přiloží stejně jako u keše (zlepšení Z3 v #932). */
public class NalezDuplicityMunzeeTest {

	private static String munzee(final String kod, final String sym, final String autor) {
		return "<wpt lat=\"50.1\" lon=\"14.4\"><name>" + kod + "</name><sym>" + sym + "</sym><type>Geocache|Munzee</type>"
				+ "<groundspeak:cache xmlns:groundspeak=\"http://www.groundspeak.com/cache/1/0/1\"><groundspeak:name>Munzee " + kod + "</groundspeak:name>"
				+ "<groundspeak:placed_by>" + autor + "</groundspeak:placed_by><groundspeak:type>Munzee</groundspeak:type></groundspeak:cache></wpt>\n";
	}

	private static Kesoid jediny(final KesBag bag) {
		Assert.assertEquals(1, bag.getKesoidy().size());
		return bag.getKesoidy().iterator().next();
	}

	@Test
	public void nenalezenaSNalezenouKopiiJeNalezena() throws Exception {
		final Kesoid mz = jediny(ImportKesiTest.importuj(ImportKesiTest.gpx(munzee("MU1234", "Geocache", "Cizí"), munzee("MU1234", "Geocache Found", "Cizí"))));
		Assert.assertTrue(mz instanceof Munzee);
		Assert.assertEquals(EKesVztah.FOUND, mz.getVztah());
	}

	@Test
	public void vlastniZustaneVlastni() throws Exception {
		final Kesoid mz = jediny(ImportKesiTest.importuj(ImportKesiTest.gpx(munzee("MU1234", "Geocache", "Ja"), munzee("MU1234", "Geocache Found", "Ja"))));
		Assert.assertEquals(EKesVztah.OWN, mz.getVztah());
	}

	@Test
	public void bezNalezeneKopieZustaneNenalezena() throws Exception {
		final Kesoid mz = jediny(ImportKesiTest.importuj(ImportKesiTest.gpx(munzee("MU1234", "Geocache", "Cizí"), munzee("MU1234", "Geocache", "Cizí"))));
		Assert.assertEquals(EKesVztah.NORMAL, mz.getVztah());
	}
}
