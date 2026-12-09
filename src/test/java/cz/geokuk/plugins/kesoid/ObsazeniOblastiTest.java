package cz.geokuk.plugins.kesoid;

import org.junit.Assert;
import org.junit.Test;

import cz.geokuk.plugins.kesoid.kind.kes.Kes;
import cz.geokuk.plugins.kesoid.kind.simplewaypoint.SimpleWaypoint;

/** Pravidlo 161 m (Obsazenost) platí pro tradiční keš geocaching.com, ne pro obecný waypoint typu tradiční keš (#932, Z4). */
public class ObsazeniOblastiTest {

	@Test
	public void tradicniKesObsazujeOblast() {
		Assert.assertTrue(hlavni(new Kes(), Wpt.TRADITIONAL_CACHE).obsazujeOblast());
	}

	@Test
	public void obecnyWaypointTypuTradicniKesOblastNeobsazuje() {
		Assert.assertFalse(hlavni(new SimpleWaypoint(), Wpt.TRADITIONAL_CACHE).obsazujeOblast());
	}

	@Test
	public void finalkaObsazujeOblastUKazdehoDruhu() {
		Assert.assertTrue(hlavni(new SimpleWaypoint(), "Final Location").obsazujeOblast());
	}

	private static Wpt hlavni(final Kesoid kesoid, final String sym) {
		final Wpt wpt = new Wpt();
		wpt.setSym(sym);
		kesoid.addWpt(wpt);
		return wpt;
	}
}
