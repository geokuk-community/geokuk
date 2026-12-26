package cz.geokuk.util.gui;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Insets;
import java.awt.KeyboardFocusManager;
import java.awt.Rectangle;
import java.awt.Window;
import java.awt.event.KeyEvent;

import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.JWindow;
import javax.swing.SwingUtilities;

import org.junit.Assert;
import org.junit.Assume;
import org.junit.Test;

/**
 * Popup nad blokem v nemaximalizovaném okně, jehož vnější obrys je větší než viditelná plocha (ve Windows neviditelný rámeček kolem okna): popup zůstane ve viditelné
 * ploše okna, a když se do ní nevejde, do pole v jeho vlastním okně jde psát a Esc ho zavře a vrátí fokus do hlavního okna.
 */
public class PopupNadBlokemOkrajOknaTest {

	/** Ve Windows 10 má okno vlevo, vpravo a dole asi 8 px neviditelného rámečku. */
	private static final int RAMECEK = 8;

	/** Okno s rámečkem: obsah okna začíná až za ním, jako ve Windows. */
	private static final class OknoSRameckem extends JFrame {
		private static final long serialVersionUID = 1L;

		@Override
		public Insets getInsets() {
			final Insets i = super.getInsets();
			return new Insets(i.top + RAMECEK, i.left + RAMECEK, i.bottom + RAMECEK, i.right + RAMECEK);
		}
	}

	@Test(timeout = 30000)
	public void popupUKotvyUPravehoOkrajeZustaneVOkne() throws Exception {
		Assume.assumeFalse("popup potřebuje zobrazené okno, bez displeje nejde", java.awt.GraphicsEnvironment.isHeadless());
		final OknoSRameckem okno = new OknoSRameckem();
		final JPanel blok = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
		final JLabel kotva = new JLabel("Mapy");
		final JPanel obsah = new JPanel();
		obsah.setPreferredSize(new Dimension(300, 200));
		final PopupNadBlokem popup = new PopupNadBlokem(blok, () -> {});
		try {
			SwingUtilities.invokeAndWait(() -> {
				blok.add(kotva);
				okno.getContentPane().add(blok, BorderLayout.SOUTH);
				okno.setBounds(100, 100, 600, 400);
				okno.setVisible(true);
			});
			cekejNaZobrazeni(okno);
			SwingUtilities.invokeAndWait(() -> {
				popup.ukaz(obsah, kotva, false);
				Assert.assertSame("popup je ve vrstvě hlavního okna, ne ve vlastním okně", okno, SwingUtilities.getWindowAncestor(obsah));
				final Rectangle plocha = new Rectangle(okno.getRootPane().getLocationOnScreen(), okno.getRootPane().getSize());
				final Rectangle r = new Rectangle(obsah.getLocationOnScreen(), obsah.getSize());
				Assert.assertTrue("popup " + r + " je ve viditelné ploše okna " + plocha, plocha.contains(r));
			});
		} finally {
			SwingUtilities.invokeAndWait(() -> {
				popup.zastav();
				okno.dispose();
			});
		}
	}

	@Test(timeout = 30000)
	public void doPopupuVeVlastnimOkneJdePsat() throws Exception {
		Assume.assumeFalse("popup potřebuje zobrazené okno, bez displeje nejde", java.awt.GraphicsEnvironment.isHeadless());
		final OknoSRameckem okno = new OknoSRameckem();
		final JPanel blok = new JPanel();
		final JTextField pole = new JTextField(10);
		// Místo mapy, která v programu drží fokus hlavního okna.
		final JButton mapa = new JButton("mapa");
		final JPanel obsah = new JPanel();
		obsah.add(pole);
		obsah.setPreferredSize(new Dimension(500, 100));
		final PopupNadBlokem popup = new PopupNadBlokem(blok, () -> {});
		try {
			SwingUtilities.invokeAndWait(() -> {
				okno.getContentPane().add(mapa, BorderLayout.CENTER);
				okno.getContentPane().add(blok, BorderLayout.SOUTH);
				okno.setBounds(100, 300, 300, 200);
				okno.setVisible(true);
				okno.toFront();
			});
			cekejNaZobrazeni(okno);
			Assume.assumeTrue("okenní systém hlavní okno neaktivoval (macOS runner bez popředí)", dockej(okno::isFocused));
			// Fokus na mapu doběhne až po aktivaci okna a mohl by přebít žádost o fokus pro pole v popupu.
			SwingUtilities.invokeAndWait(mapa::requestFocusInWindow);
			Assume.assumeTrue("mapa v hlavním okně nedostala fokus", dockej(() -> okno.isFocused() && mapa.isFocusOwner()));
			final Window[] vlastni = new Window[1];
			SwingUtilities.invokeAndWait(() -> {
				popup.ukaz(obsah, null, false);
				vlastni[0] = SwingUtilities.getWindowAncestor(obsah);
				Assert.assertTrue("širší popup než okno má vlastní okno", vlastni[0] instanceof JWindow);
				Assert.assertTrue("okno popupu přijme fokus", vlastni[0].isFocusableWindow());
				Assert.assertFalse("okno popupu si fokus samo nevezme", vlastni[0].isAutoRequestFocus());
				PopupNadBlokem.zaostri(pole);
			});
			cekejSFokusem("pole v popupu dostalo fokus", pole::isFocusOwner);
			SwingUtilities.invokeAndWait(() -> {
				pole.dispatchEvent(new KeyEvent(pole, KeyEvent.KEY_PRESSED, System.currentTimeMillis(), 0, KeyEvent.VK_ESCAPE, KeyEvent.CHAR_UNDEFINED));
				Assert.assertNull("Esc v okně popupu popup zavřel", popup.viditelny());
				Assert.assertFalse("okno popupu zmizelo", vlastni[0].isShowing());
			});
			cekejSFokusem("fokus se po zavření popupu vrátil do hlavního okna", () -> {
				final Component f = KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
				return f != null && SwingUtilities.getWindowAncestor(f) == okno;
			});
		} finally {
			SwingUtilities.invokeAndWait(() -> {
				popup.zastav();
				okno.dispose();
			});
		}
	}

	private static void cekejNaZobrazeni(final Window okno) throws Exception {
		cekej("okno je zobrazené", okno::isShowing);
	}

	/** Čeká na podmínku ve vlákně Swingu, nejdéle 10 s. */
	private static void cekej(final String co, final java.util.function.BooleanSupplier podminka) throws Exception {
		if (!dockej(podminka)) {
			Assert.fail("nedočkal jsem se: " + co);
		}
	}

	/**
	 * Čeká na podmínku o fokusu. Když se nesplní a program nemá aktivní okno, vzal fokus jiný program (testy běží souběžně na jednom displeji) a test se
	 * přeskočí.
	 */
	private static void cekejSFokusem(final String co, final java.util.function.BooleanSupplier podminka) throws Exception {
		if (dockej(podminka)) {
			return;
		}
		Assume.assumeTrue("fokus vzal jiný program", KeyboardFocusManager.getCurrentKeyboardFocusManager().getActiveWindow() != null);
		Assert.fail("nedočkal jsem se: " + co);
	}

	/** Čeká na podmínku ve vlákně Swingu nejdéle 10 s a vrátí, zda se splnila. */
	private static boolean dockej(final java.util.function.BooleanSupplier podminka) throws Exception {
		final long konec = System.currentTimeMillis() + 10_000;
		final boolean[] splneno = new boolean[1];
		while (true) {
			SwingUtilities.invokeAndWait(() -> splneno[0] = podminka.getAsBoolean());
			if (splneno[0]) {
				return true;
			}
			if (System.currentTimeMillis() > konec) {
				return false;
			}
			Thread.sleep(20);
		}
	}
}
