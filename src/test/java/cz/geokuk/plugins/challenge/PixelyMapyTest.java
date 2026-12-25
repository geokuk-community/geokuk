package cz.geokuk.plugins.challenge;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import cz.geokuk.core.coordinates.Wgs;

/** Převod souřadnic pro kreslení plánovače: zalomení délky a omezení šířky. */
public class PixelyMapyTest {

	@Test
	public void beznyBodSeNemeni() {
		assertEquals(new Wgs(50, 14).toMou(), PixelyMapy.mou(50, 14));
		assertEquals(new Wgs(-33.5, -70.25).toMou(), PixelyMapy.mou(-33.5, -70.25));
	}

	@Test
	public void delkaSeZalomiDoRozsahu() {
		assertEquals(new Wgs(50, 14).toMou(), PixelyMapy.mou(50, 374));
		assertEquals(new Wgs(50, 14).toMou(), PixelyMapy.mou(50, -346));
		assertEquals(new Wgs(50, -170).toMou(), PixelyMapy.mou(50, 190));
		assertEquals(new Wgs(50, 170).toMou(), PixelyMapy.mou(50, -190));
	}

	@Test
	public void sirkaSeOmeziNa85Stupnu() {
		assertEquals(new Wgs(85, 14).toMou(), PixelyMapy.mou(89.9, 14));
		assertEquals(new Wgs(-85, 14).toMou(), PixelyMapy.mou(-90, 14));
		assertEquals(new Wgs(85, 14).toMou(), PixelyMapy.mou(85, 14));
	}
}
