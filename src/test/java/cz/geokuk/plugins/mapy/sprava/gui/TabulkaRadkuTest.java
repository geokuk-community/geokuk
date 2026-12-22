package cz.geokuk.plugins.mapy.sprava.gui;

import static org.junit.Assert.*;

import java.awt.*;
import java.awt.image.BufferedImage;

import javax.swing.Box;

import org.junit.Test;

/** Podbarvení řádků a čárky sloupců popupu Mapy. */
public class TabulkaRadkuTest {

	private static final int VYSKA = 10;
	private static final int SIRKA = 20;
	private static final int REZERVA = 5;

	private static BufferedImage nakresli(final TabulkaRadku t) {
		final Dimension d = t.getPreferredSize();
		t.setSize(d);
		t.doLayout();
		final BufferedImage img = new BufferedImage(d.width, d.height, BufferedImage.TYPE_INT_ARGB);
		final Graphics g = img.createGraphics();
		t.paintComponent(g);
		g.dispose();
		return img;
	}

	private static void pridej(final TabulkaRadku t, final int radek, final int sloupec, final int vyska) {
		final GridBagConstraints c = new GridBagConstraints();
		c.gridx = sloupec;
		c.gridy = radek;
		t.add(Box.createRigidArea(new Dimension(SIRKA, vyska)), c);
	}

	private static int kryti(final BufferedImage img, final int x, final int y) {
		return img.getRGB(x, y) >>> 24;
	}

	@Test
	public void podbarveniStridaJenViditelneRadkyACarkyOdSloupceVrstev() {
		final TabulkaRadku t = new TabulkaRadku(1, REZERVA);
		final int[] vysky = { VYSKA, 0, VYSKA, VYSKA };
		for (int r = 0; r < vysky.length; r++) {
			for (int s = 0; s < 3; s++) {
				pridej(t, r, s, vysky[r]);
			}
		}
		final BufferedImage img = nakresli(t);
		assertEquals(3 * SIRKA + REZERVA, img.getWidth());
		final int x = SIRKA / 2;
		assertEquals("první řádek", 0, kryti(img, x, VYSKA / 2));
		assertTrue("druhý viditelný řádek, skrytý se nepočítá", kryti(img, x, VYSKA + VYSKA / 2) > 0);
		assertEquals("třetí řádek", 0, kryti(img, x, 2 * VYSKA + VYSKA / 2));
		assertEquals("rezerva vpravo zůstává prázdná", 0, kryti(img, 3 * SIRKA + 2, VYSKA + VYSKA / 2));
		assertEquals("před prvním sloupcem čárka není", 0, kryti(img, 0, VYSKA / 2));
		assertTrue(kryti(img, SIRKA, VYSKA / 2) > 0);
		assertTrue(kryti(img, 2 * SIRKA, 2 * VYSKA + VYSKA / 2) > 0);
	}

	@Test
	public void bezRezervyAPrazdna() {
		final TabulkaRadku t = new TabulkaRadku(1, REZERVA);
		pridej(t, 0, 0, VYSKA);
		t.bezRezervyVpravo();
		assertEquals(SIRKA, t.getPreferredSize().width);
		final TabulkaRadku prazdna = new TabulkaRadku(0, REZERVA);
		prazdna.setSize(REZERVA, VYSKA);
		final BufferedImage img = new BufferedImage(REZERVA, VYSKA, BufferedImage.TYPE_INT_ARGB);
		prazdna.paintComponent(img.createGraphics());
		assertEquals("prázdná tabulka nekreslí nic", 0, kryti(img, 0, 0));
	}
}
