package cz.geokuk.util.gui;

import java.awt.*;
import java.awt.event.MouseWheelEvent;
import java.awt.event.MouseWheelListener;

import javax.swing.*;
import javax.swing.border.EtchedBorder;

import org.junit.Assert;
import org.junit.Test;

/** Karta v pravém dolním rohu mapy se v nízkém okně posouvá a nic z ní se neuřízne (okno 1280 × 800). */
public class JRolovaciRohTest {

	private final JPanel mapa = new JPanel();
	private final JPanel rohy = new JPanel(new CornerLayoutManager());

	private static JPanel karta(final int sirka, final int vyska) {
		final JPanel k = new JPanel();
		k.setPreferredSize(new Dimension(sirka, vyska));
		return k;
	}

	private JRolovaciRoh doRohu(final JComponent karta) {
		final JRolovaciRoh roh = new JRolovaciRoh(karta);
		roh.setBorder(BorderFactory.createEtchedBorder(EtchedBorder.RAISED));
		rohy.add(mapa, null);
		rohy.add(roh, ERoh.JV);
		return roh;
	}

	/** Rozvrhne mapu dané výšky; dvakrát, jako při revalidaci po prvním zobrazení. */
	private void rozvrhni(final JRolovaciRoh roh, final int vyska) {
		rohy.setSize(1280, vyska);
		for (int i = 0; i < 2; i++) {
			rohy.doLayout();
			roh.doLayout();
			roh.getViewport().doLayout();
			((Container) roh.getViewport().getView()).doLayout();
		}
	}

	/** Zobrazení a skrytí komponenty se oznamuje událostí ve frontě Swingu. */
	private static void dobehniUdalosti() throws Exception {
		SwingUtilities.invokeAndWait(() -> {});
	}

	private static int okraje(final JComponent c) {
		final Insets in = c.getInsets();
		return in.left + in.right;
	}

	@Test
	public void vysokaKartaSePosouvaANicSeNeurizne() {
		final JPanel karta = karta(250, 600);
		final JRolovaciRoh roh = doRohu(karta);
		rozvrhni(roh, 800);

		// Obal v rohu má nejvýš třetinu výšky mapy a stojí u pravého dolního okraje.
		Assert.assertEquals((int) (800 * 0.33f), roh.getHeight());
		Assert.assertEquals(800, roh.getY() + roh.getHeight());
		Assert.assertEquals(1280, roh.getX() + roh.getWidth());
		// Karta má celou svou výšku, spodek je dosažitelný posuvníkem.
		Assert.assertEquals(600, karta.getHeight());
		Assert.assertTrue(roh.getVerticalScrollBar().isVisible());
		// Posuvník kartu nezúží: je navíc v šířce obalu.
		Assert.assertEquals(250, karta.getWidth());
		Assert.assertEquals(250 + okraje(roh) + roh.getVerticalScrollBar().getPreferredSize().width, roh.getWidth());

		final JViewport vyrez = roh.getViewport();
		vyrez.setViewPosition(new Point(0, karta.getHeight() - vyrez.getExtentSize().height));
		Assert.assertEquals(karta.getHeight(), vyrez.getViewRect().y + vyrez.getViewRect().height);
	}

	@Test
	public void nizkaKartaJeBezPosuvniku() {
		final JPanel karta = karta(250, 150);
		final JRolovaciRoh roh = doRohu(karta);
		rozvrhni(roh, 800);

		Assert.assertEquals(150, karta.getHeight());
		Assert.assertEquals(150 + roh.getInsets().top + roh.getInsets().bottom, roh.getHeight());
		Assert.assertFalse(roh.getVerticalScrollBar().isVisible());
		Assert.assertEquals(250 + okraje(roh), roh.getWidth());
		Assert.assertEquals(250, karta.getWidth());
	}

	@Test
	public void vysokemOknuStaciPosuvnikJenKdyzJeKartaVyssiNezTretina() {
		final JPanel karta = karta(250, 300);
		final JRolovaciRoh roh = doRohu(karta);
		rozvrhni(roh, 1200);
		Assert.assertFalse(roh.getVerticalScrollBar().isVisible());
		Assert.assertEquals(300, karta.getHeight());

		rozvrhni(roh, 800);
		Assert.assertTrue(roh.getVerticalScrollBar().isVisible());
		Assert.assertEquals(300, karta.getHeight());
		Assert.assertEquals(250, karta.getWidth());
	}

	@Test
	public void obalJeVidetJenSKartou() throws Exception {
		final JPanel karta = karta(250, 600);
		final JRolovaciRoh roh = doRohu(karta);
		karta.setVisible(false);
		dobehniUdalosti();
		Assert.assertFalse(roh.isVisible());
		karta.setVisible(true);
		dobehniUdalosti();
		Assert.assertTrue(roh.isVisible());
	}

	@Test
	public void koleckoPosouvaKartu() {
		final JPanel karta = karta(250, 600);
		final JRolovaciRoh roh = doRohu(karta);
		rozvrhni(roh, 800);
		final MouseWheelListener[] posluchaci = roh.getMouseWheelListeners();
		Assert.assertTrue(roh.isWheelScrollingEnabled());
		Assert.assertTrue(posluchaci.length > 0);

		final MouseWheelEvent e = new MouseWheelEvent(roh, MouseWheelEvent.MOUSE_WHEEL, 0, 0, 10, 10, 0, false, MouseWheelEvent.WHEEL_UNIT_SCROLL, 3, 1);
		for (final MouseWheelListener l : posluchaci) {
			l.mouseWheelMoved(e);
		}
		Assert.assertTrue(roh.getViewport().getViewPosition().y > 0);
	}

	/** Po změně obsahu (jiný kešoid na kartě) se musí přepočítat roh, ne jen obal: revalidace obsahu proto nesmí skončit u obalu. */
	@Test
	public void zmenaKartyPrepocitaRoh() {
		final JPanel karta = karta(250, 150);
		final JRolovaciRoh roh = doRohu(karta);
		rozvrhni(roh, 800);
		Assert.assertFalse(roh.isValidateRoot());
		Assert.assertSame(rohy, nejblizsiKorenValidace(karta));
	}

	/** Komponenta, kterou Swing při {@code revalidate()} znovu rozvrhne; bez kořene validace nejvyšší předek. */
	private static Component nejblizsiKorenValidace(final Component c) {
		Component k = c;
		while (k.getParent() != null && !(k instanceof JComponent && ((JComponent) k).isValidateRoot())) {
			k = k.getParent();
		}
		return k;
	}

	/** Kolečko nad vnořeným seznamem, který nemá co posouvat (oddíl Souvisí), posune kartu. */
	@Test
	public void koleckoNadVnorenymSeznamemPosouvaKartu() {
		final JPanel karta = new JPanel(new BorderLayout());
		karta.setPreferredSize(new Dimension(250, 600));
		final JScrollPane seznam = new JScrollPane(new JList<>(new String[] { "a", "b", "c" }), ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
				ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
		JRolovaciRoh.predavejKolecko(seznam);
		karta.add(seznam, BorderLayout.SOUTH);
		final JRolovaciRoh roh = doRohu(karta);
		rozvrhni(roh, 800);
		karta.doLayout();
		seznam.doLayout();
		Assert.assertFalse(seznam.getVerticalScrollBar().isVisible());

		seznam.dispatchEvent(new MouseWheelEvent(seznam, MouseWheelEvent.MOUSE_WHEEL, 0, 0, 10, 10, 0, false, MouseWheelEvent.WHEEL_UNIT_SCROLL, 3, 1));
		Assert.assertTrue(roh.getViewport().getViewPosition().y > 0);
	}
}
