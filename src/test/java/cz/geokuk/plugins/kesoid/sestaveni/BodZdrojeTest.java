package cz.geokuk.plugins.kesoid.sestaveni;

import static org.junit.Assert.*;

import org.junit.Test;

import cz.geokuk.core.coordinates.Wgs;

public class BodZdrojeTest {

	@Test
	public void sirkaJePlatnaDo85Stupnu() {
		assertTrue(BodZdroje.platneSouradnice(new Wgs(85, 14)));
		assertTrue(BodZdroje.platneSouradnice(new Wgs(-85, 14)));
		assertFalse(BodZdroje.platneSouradnice(new Wgs(85.0001, 14)));
		assertFalse(BodZdroje.platneSouradnice(new Wgs(-85.0001, 14)));
		assertFalse(BodZdroje.platneSouradnice(null));
	}
}
