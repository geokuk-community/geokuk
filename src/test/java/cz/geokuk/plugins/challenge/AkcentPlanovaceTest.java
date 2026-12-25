package cz.geokuk.plugins.challenge;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.awt.Color;

import javax.swing.UIManager;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

/** Barvy značek plánovače se berou z tématu. */
public class AkcentPlanovaceTest {

	private static final String[] KLICE = { "Slider.foreground", "ToolTip.background", "ToolTip.foreground" };
	private final Object[] puvodni = new Object[KLICE.length];

	@Before
	public void zapamatuj() {
		for (int i = 0; i < KLICE.length; i++) {
			puvodni[i] = UIManager.getDefaults().get(KLICE[i]);
		}
	}

	@After
	public void vrat() {
		for (int i = 0; i < KLICE.length; i++) {
			UIManager.put(KLICE[i], puvodni[i]);
		}
	}

	@Test
	public void akcentJeTmavsiASytejsiNezBarvaTematu() {
		final Color tema = new Color(100, 150, 200);
		UIManager.put("Slider.foreground", tema);
		final float[] pred = Color.RGBtoHSB(tema.getRed(), tema.getGreen(), tema.getBlue(), null);
		final Color c = AkcentPlanovace.barva();
		final float[] po = Color.RGBtoHSB(c.getRed(), c.getGreen(), c.getBlue(), null);
		assertEquals("odstín zůstává", pred[0], po[0], 0.01);
		assertEquals("sytost 1,6krát a o 0,2 větší", pred[1] * 1.6f + 0.2f, po[1], 0.01);
		assertEquals("jas 45 %", pred[2] * 0.45f, po[2], 0.01);
	}

	@Test
	public void sytostNepresahne1() {
		UIManager.put("Slider.foreground", new Color(255, 0, 0));
		final Color c = AkcentPlanovace.barva();
		assertEquals(0, c.getGreen());
		assertEquals(0, c.getBlue());
		assertTrue(c.getRed() > 100 && c.getRed() < 130);
	}

	@Test
	public void stitekMaBarvyBubliny() {
		UIManager.put("ToolTip.background", new Color(1, 2, 3));
		UIManager.put("ToolTip.foreground", new Color(4, 5, 6));
		assertEquals(new Color(1, 2, 3), AkcentPlanovace.pozadiStitku());
		assertEquals(new Color(4, 5, 6), AkcentPlanovace.textStitku());
	}
}
