package cz.geokuk.plugins.kesoid.sestaveni;

import static org.junit.Assert.*;

import org.junit.Test;

/** Výběr staršího nálezu téhož bodu z více zdrojů. */
public class NalezTest {

	@Test
	public void starsiDatumVyhraje() {
		assertEquals("2019-05-01", Nalez.starsiDatum("2020-01-31", "2019-05-01"));
		assertEquals("2019-05-01", Nalez.starsiDatum("2019-05-01", "2020-01-31"));
	}

	@Test
	public void oddelovaceICasDatumNemeni() {
		assertEquals("2019-05-01T10:00:00", Nalez.starsiDatum("20190502", "2019-05-01T10:00:00"));
		assertEquals("2019/05/01", Nalez.starsiDatum("2019.05.02", "2019/05/01"));
		assertEquals("2019.05.01", Nalez.starsiDatum("2019/05/02", "2019.05.01"));
		assertEquals("číslice 0 a 9 patří do data", "20090909", Nalez.starsiDatum("20100909", "20090909"));
	}

	@Test
	public void necitelneDatumProhraje() {
		for (final String necitelne : new String[] { null, "", "včera", "2019-05", "2019 05 01", "2019:05:01" }) {
			assertEquals("2020-01-31", Nalez.starsiDatum(necitelne, "2020-01-31"));
			assertEquals("2020-01-31", Nalez.starsiDatum("2020-01-31", necitelne));
		}
	}

	@Test
	public void priShodeDneZustavaPrvni() {
		final Nalez prvni = new Nalez("2019-05-01T20:00:00");
		final Nalez druhy = new Nalez("2019-05-01T08:00:00");
		assertSame(prvni, prvni.starsi(druhy));
		assertSame(druhy, druhy.starsi(prvni));
		assertSame(druhy, new Nalez("").starsi(druhy));
	}

	@Test(expected = IllegalArgumentException.class)
	public void nullZapisNejde() {
		new Nalez(null);
	}
}
