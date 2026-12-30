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

	/** Při shodě dne vyhraje zápis s místním časem nálezu, aby se čas z jiné kopie keše neztratil. */
	@Test
	public void priShodeDneVyhrajeZapisSCasem() {
		assertEquals("2009-09-13T12:21", Nalez.starsiDatum("20090913", "2009-09-13T12:21"));
		assertEquals("2009-09-13T12:21", Nalez.starsiDatum("2009-09-13T12:21", "20090913"));
		assertEquals("2009-09-13 12:21:30", Nalez.starsiDatum("2009-09-13T00:00:00", "2009-09-13 12:21:30"));
		assertEquals(new Nalez("2009-09-13T12:21"), new Nalez("2009-09-13").starsi(new Nalez("2009-09-13T12:21")));
	}

	/** Čas s pásmem (gc.com) ani půlnoc nejsou místní čas nálezu, při shodě dne zůstává první. */
	@Test
	public void casSPasmemAniPulnocNejsouCasNalezu() {
		assertEquals("20090913", Nalez.starsiDatum("20090913", "2009-09-13T19:00:00Z"));
		assertEquals("20090913", Nalez.starsiDatum("20090913", "2009-09-13T00:00"));
		assertEquals("2009-09-13", Nalez.starsiDatum("2009-09-13", ""));
	}

	@Test(expected = IllegalArgumentException.class)
	public void nullZapisNejde() {
		new Nalez(null);
	}
}
