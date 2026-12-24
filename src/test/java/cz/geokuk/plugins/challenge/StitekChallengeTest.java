package cz.geokuk.plugins.challenge;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.awt.Color;

import org.junit.Test;

/** Barva štítku „jen kandidáti“: čitelná na světlém i tmavém pozadí. */
public class StitekChallengeTest {

	private static final Color ORANZOVA = new Color(200, 100, 0);

	@Test
	public void jasAKontrastPodleWcag() {
		assertEquals(0, StitekChallenge.jas(Color.BLACK), 1e-12);
		assertEquals(1, StitekChallenge.jas(Color.WHITE), 1e-9);
		assertEquals("čistá červená", 0.2126, StitekChallenge.jas(new Color(255, 0, 0)), 1e-9);
		assertEquals("čistá zelená", 0.7152, StitekChallenge.jas(new Color(0, 255, 0)), 1e-9);
		assertEquals("čistá modrá", 0.0722, StitekChallenge.jas(new Color(0, 0, 255)), 1e-9);
		assertEquals("lineární část křivky", 10 / 255.0 / 12.92, StitekChallenge.jas(new Color(10, 10, 10)), 1e-12);
		assertEquals("mocninná část křivky", Math.pow((128 / 255.0 + 0.055) / 1.055, 2.4), StitekChallenge.jas(new Color(128, 128, 128)), 1e-12);
		assertEquals(21, StitekChallenge.kontrast(Color.BLACK, Color.WHITE), 1e-9);
		assertEquals(21, StitekChallenge.kontrast(Color.WHITE, Color.BLACK), 1e-9);
	}

	@Test
	public void bezPozadiANaKontrastnimPozadiZustaneOranzova() {
		assertEquals(ORANZOVA, StitekChallenge.barva(null));
		assertTrue(StitekChallenge.kontrast(ORANZOVA, Color.BLACK) >= 4.5);
		assertEquals(ORANZOVA, StitekChallenge.barva(Color.BLACK));
	}

	@Test
	public void naSvetlemPozadiSeZtmaviJenNaPotrebnyKontrast() {
		final Color pozadi = new Color(238, 238, 238);
		final Color c = StitekChallenge.barva(pozadi);
		assertTrue(StitekChallenge.kontrast(c, pozadi) >= 4.5);
		assertTrue("tmavší než výchozí oranžová", StitekChallenge.jas(c) < StitekChallenge.jas(ORANZOVA));
		assertTrue("o krok světlejší by už nestačila", StitekChallenge.kontrast(oKrokZpet(c, Color.BLACK), pozadi) < 4.5);
		assertTrue("zůstává oranžová, ne černá", c.getRed() > c.getGreen() && c.getGreen() > c.getBlue());
	}

	@Test
	public void naStredneTmavemPozadiSeZesvetli() {
		final Color pozadi = new Color(120, 60, 60);
		assertTrue(StitekChallenge.kontrast(ORANZOVA, pozadi) < 4.5);
		final Color c = StitekChallenge.barva(pozadi);
		assertTrue(StitekChallenge.kontrast(c, pozadi) >= 4.5);
		assertTrue("světlejší než výchozí oranžová", StitekChallenge.jas(c) > StitekChallenge.jas(ORANZOVA));
	}

	/** Barva o jeden krok (1/20) blíž k oranžové na cestě k cíli. */
	private static Color oKrokZpet(final Color c, final Color cil) {
		for (int i = 1; i <= 20; i++) {
			if (smichej(i / 20.0, cil).equals(c)) {
				return smichej((i - 1) / 20.0, cil);
			}
		}
		throw new AssertionError("barva " + c + " neleží na cestě od oranžové");
	}

	private static Color smichej(final double t, final Color cil) {
		return new Color((int) Math.round(200 + (cil.getRed() - 200) * t), (int) Math.round(100 + (cil.getGreen() - 100) * t), (int) Math.round(0 + (cil.getBlue() - 0) * t));
	}
}
