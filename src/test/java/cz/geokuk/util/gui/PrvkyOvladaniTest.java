package cz.geokuk.util.gui;

import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

import java.awt.*;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;

import javax.swing.*;

import org.junit.Test;
import org.mockito.InOrder;

/** Drobné prvky oken a kreslení přes mapu. */
public class PrvkyOvladaniTest {

	private static final int BILA = Color.WHITE.getRGB();

	private static BufferedImage obrazek() {
		final BufferedImage im = new BufferedImage(200, 60, BufferedImage.TYPE_INT_RGB);
		final Graphics2D g = im.createGraphics();
		g.setColor(Color.WHITE);
		g.fillRect(0, 0, im.getWidth(), im.getHeight());
		g.dispose();
		return im;
	}

	/** Nejmenší obdélník se vším, co v obrázku není bílé; prázdný, když je celý bílý. */
	private static Rectangle nakreslene(final BufferedImage im) {
		final Rectangle r = new Rectangle(-1, -1);
		for (int y = 0; y < im.getHeight(); y++) {
			for (int x = 0; x < im.getWidth(); x++) {
				if (im.getRGB(x, y) != BILA) {
					r.add(new Rectangle(x, y, 1, 1));
				}
			}
		}
		return r;
	}

	private static BufferedImage nakresli(final JComponent c) {
		final BufferedImage im = obrazek();
		final Graphics2D g = im.createGraphics();
		c.setSize(im.getWidth(), im.getHeight());
		c.paint(g);
		g.dispose();
		return im;
	}

	@Test
	public void vypnutiPlatiIProVnorenePrvky() {
		final JPanel vnejsi = new JPanel();
		final JPanel vnitrni = new JPanel();
		final JButton tlacitko = new JButton();
		vnejsi.add(vnitrni);
		vnitrni.add(tlacitko);
		FComponent.setEnabledChildren(vnejsi, false);
		assertTrue("samotný panel zůstane", vnejsi.isEnabled());
		assertFalse(vnitrni.isEnabled());
		assertFalse(tlacitko.isEnabled());
		FComponent.setEnabled(vnejsi, false);
		assertFalse(vnejsi.isEnabled());
		FComponent.setEnabled(vnejsi, true);
		assertTrue(vnejsi.isEnabled() && vnitrni.isEnabled() && tlacitko.isEnabled());
	}

	@Test
	public void tazeniMysiPosouvaSeznam() {
		final Rectangle[] zobrazit = new Rectangle[1];
		final JPanel seznam = new JPanel() {
			private static final long serialVersionUID = 1L;

			@Override
			public void scrollRectToVisible(final Rectangle r) {
				zobrazit[0] = r;
			}
		};
		FComponent.enableMouseSroll(seznam);
		assertTrue(seznam.getAutoscrolls());
		seznam.getMouseMotionListeners()[0].mouseDragged(new MouseEvent(seznam, MouseEvent.MOUSE_DRAGGED, 0, 0, 30, 400, 0, false));
		assertEquals(new Rectangle(30, 400, 1, 1), zobrazit[0]);
	}

	@Test
	public void napovedaJeJenVPrazdnemPoli() {
		final JPoleSNapovedou pole = new JPoleSNapovedou("Hledat", 10);
		pole.setBorder(BorderFactory.createEmptyBorder(0, 20, 0, 0));
		pole.setBackground(Color.WHITE);
		assertEquals("Hledat", pole.getNapoveda());
		assertTrue(pole.ukazujeNapovedu());
		final Rectangle napoveda = nakreslene(nakresli(pole));
		assertFalse(napoveda.isEmpty());
		assertTrue("nápověda začíná za okrajem: " + napoveda, napoveda.x >= 18 && napoveda.x < 30);
		assertEquals("nápověda je svisle uprostřed: " + napoveda, 30, napoveda.getCenterY(), 6);

		pole.setText(" ");
		assertFalse(pole.ukazujeNapovedu());
		assertTrue("po zadání textu nápověda zmizí", nakreslene(nakresli(pole)).isEmpty());
	}

	@Test
	public void popisekNaMapeKonciUPravehoOkraje() {
		final BufferedImage im = obrazek();
		final Graphics2D g = im.createGraphics();
		final Font font = new Font(Font.SANS_SERIF, Font.PLAIN, 12);
		assertNull(PopisekNaMape.nakresli(g, font, "300 m", 150, 30, 0));
		PopisekNaMape.znacka(g, 10, 20, 30, 0);
		assertTrue("neviditelný popisek se nekreslí", nakreslene(im).isEmpty());

		final Rectangle r = PopisekNaMape.nakresli(g, font, "300 m", 150, 30, 1);
		assertEquals(PopisekNaMape.hranice(g.getFontMetrics(font), "300 m", 150, 30), r);
		assertEquals(150, r.x + r.width);
		assertEquals(30, r.getCenterY(), 1);
		assertTrue(r.width > g.getFontMetrics(font).stringWidth("300 m"));
		final Rectangle skutecne = nakreslene(im);
		assertTrue(skutecne + " v " + r, r.contains(skutecne));
		assertTrue(skutecne + " v " + r, skutecne.width >= r.width - 2 && skutecne.height >= r.height - 2);
		assertTrue("tmavý podklad", new Color(im.getRGB(r.x + 5, 30)).getRed() < 120);
		g.dispose();
	}

	@Test
	public void znackaJeSvetlaCaraVTmavemObrysu() {
		final BufferedImage im = obrazek();
		final Graphics2D g = im.createGraphics();
		PopisekNaMape.znacka(g, 10, 20, 30, 1);
		g.dispose();
		assertEquals(BILA, im.getRGB(15, 30));
		assertNotEquals(BILA, im.getRGB(15, 29));
		assertNotEquals(BILA, im.getRGB(15, 31));
		assertEquals(3, nakreslene(im).height);
	}

	@Test
	public void maleTlacitkoNemaOkraje() {
		final Action akce = mock(Action.class);
		when(akce.isEnabled()).thenReturn(true);
		final Icon ikona = new ImageIcon(obrazek());
		final Insets nic = new Insets(0, 0, 0, 0);
		assertEquals(nic, new JSmallPictureButton().getMargin());
		assertEquals(nic, new JSmallPictureButton(akce).getMargin());
		assertEquals(nic, new JSmallPictureButton(ikona).getMargin());
		assertEquals("+", new JSmallPictureButton("+").getText());
		final JSmallPictureButton sIkonou = new JSmallPictureButton(akce, ikona);
		assertSame(akce, sIkonou.getAction());
		assertSame(ikona, sIkonou.getIcon());
	}

	@Test
	public void ikonizovaneOknoSeObnoviAPrijdeDoPopredi() {
		final Frame okno = mock(Frame.class);
		when(okno.getExtendedState()).thenReturn(Frame.ICONIFIED | Frame.MAXIMIZED_BOTH);
		PredniOkno.predAktivuj(okno);
		final InOrder poradi = inOrder(okno);
		poradi.verify(okno).setExtendedState(Frame.MAXIMIZED_BOTH);
		poradi.verify(okno).toFront();
		poradi.verify(okno).requestFocus();
	}

	@Test
	public void viditelneOknoStavNemeni() {
		final Frame okno = mock(Frame.class);
		when(okno.getExtendedState()).thenReturn(Frame.MAXIMIZED_BOTH);
		PredniOkno.predAktivuj(okno);
		verify(okno, never()).setExtendedState(anyInt());
		verify(okno).toFront();
	}
}
