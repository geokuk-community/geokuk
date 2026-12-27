package cz.geokuk.util.gui;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;

import javax.swing.Icon;
import javax.swing.ImageIcon;
import javax.swing.UIManager;

import org.junit.Assert;
import org.junit.Test;

/** Ikona vyšší než nastavené maximum se zmenší se zachováním poměru stran. */
public class JIconCheckBoxTest {

	private static Icon ikona(final int sirka, final int vyska) {
		return new ImageIcon(new BufferedImage(sirka, vyska, BufferedImage.TYPE_INT_ARGB));
	}

	@Test
	public void vysokaIkonaSeZmensi() {
		final JIconCheckBox cb = new JIconCheckBox();
		cb.setMaxVyskaIkony(24);
		cb.setIcon(ikona(41, 41));
		Assert.assertEquals(24, cb.getIcon().getIconHeight());
		Assert.assertEquals(24, cb.getIcon().getIconWidth());
		Assert.assertEquals(24, cb.getSelectedIcon().getIconHeight());
	}

	@Test
	public void pomerStranZustane() {
		final Icon mensi = JIconCheckBox.zmensi(ikona(60, 30), 24);
		Assert.assertEquals(48, mensi.getIconWidth());
		Assert.assertEquals(24, mensi.getIconHeight());
	}

	@Test
	public void nizsiIkonaZustane() {
		final Icon ikona = ikona(16, 16);
		Assert.assertSame(ikona, JIconCheckBox.zmensi(ikona, 24));
		Assert.assertSame(ikona, JIconCheckBox.zmensi(ikona, 0));
	}

	private static BufferedImage nakresli(final Icon ikona, final JIconCheckBox cb) {
		final BufferedImage img = new BufferedImage(32, 32, BufferedImage.TYPE_INT_ARGB);
		final Graphics2D g = img.createGraphics();
		g.setColor(cb.getBackground());
		g.fillRect(0, 0, 32, 32);
		ikona.paintIcon(cb, g, 8, 8);
		g.dispose();
		return img;
	}

	private static Icon nepruhledna() {
		final BufferedImage img = new BufferedImage(16, 16, BufferedImage.TYPE_INT_RGB);
		final Graphics2D g = img.createGraphics();
		g.setColor(Color.BLUE);
		g.fillRect(0, 0, 16, 16);
		g.dispose();
		return new ImageIcon(img);
	}

	/** Neprůhledný obrázek ze sady podklad zakryje, stav proto musí být poznat i na něm. */
	@Test
	public void vypnutaIkonaJeVybledlaIKdyzJeNepruhledna() {
		final JIconCheckBox cb = new JIconCheckBox();
		cb.setIcon(nepruhledna());
		Assert.assertEquals(Color.BLUE.getRGB(), nakresli(cb.getSelectedIcon(), cb).getRGB(16, 16));
		final Color vypnuta = new Color(nakresli(cb.getIcon(), cb).getRGB(16, 16));
		Assert.assertTrue("vybledlá: " + vypnuta, vypnuta.getRed() > 100);
	}

	/** Podklad zapnutého přepínače je v barvě vzhledu, ne křiklavě zelený. */
	@Test
	public void podkladZapnutehoJeZBarevVzhledu() {
		final JIconCheckBox cb = new JIconCheckBox();
		cb.setIcon(ikona(16, 16));
		final int podklad = nakresli(cb.getSelectedIcon(), cb).getRGB(16, 16);
		Assert.assertNotEquals(Color.GREEN.getRGB(), podklad);
		Assert.assertEquals(JIconCheckBox.smichej(cb.getBackground(), UIManager.getColor("List.selectionBackground"), 0.45).getRGB(), podklad);
		Assert.assertEquals("vypnutý podklad nemá", cb.getBackground().getRGB(), nakresli(cb.getIcon(), cb).getRGB(16, 16));
	}
}
