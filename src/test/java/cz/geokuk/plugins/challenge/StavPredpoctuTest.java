package cz.geokuk.plugins.challenge;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import cz.geokuk.plugins.challenge.StavPredpoctu.Faze;

/** Podíl hotového a textová podoba stavu předpočtu. */
public class StavPredpoctuTest {

	@Test
	public void podilJeHotovoKuCelkemNejvys1() {
		assertEquals(0.5, new StavPredpoctu(Faze.POCITA, 5, 10, null).podil(), 0);
		assertEquals(1, new StavPredpoctu(Faze.POCITA, 15, 10, null).podil(), 0);
		assertEquals("celkem ještě není známo", 0, new StavPredpoctu(Faze.POCITA, 5, 0, null).podil(), 0);
	}

	@Test
	public void hotovoMaPodil1IBezPoctu() {
		assertEquals(1, new StavPredpoctu(Faze.HOTOVO, 0, 0, null).podil(), 0);
		assertEquals(1, new StavPredpoctu(Faze.HOTOVO, 3, 10, null).podil(), 0);
		assertEquals(0, StavPredpoctu.NEBEZI.podil(), 0);
	}

	@Test
	public void textNeseFaziPoctyAChybu() {
		assertEquals("POCITA 5/10", new StavPredpoctu(Faze.POCITA, 5, 10, null).toString());
		assertEquals("CHYBA 0/0 disk je plný", new StavPredpoctu(Faze.CHYBA, 0, 0, "disk je plný").toString());
	}
}
