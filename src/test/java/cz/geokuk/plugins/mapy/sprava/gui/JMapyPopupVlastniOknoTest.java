package cz.geokuk.plugins.mapy.sprava.gui;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.KeyboardFocusManager;
import java.awt.event.KeyEvent;
import java.util.Collections;
import java.util.List;
import java.util.function.BooleanSupplier;

import javax.swing.*;

import org.junit.Assert;
import org.junit.Assume;
import org.junit.Test;

import cz.geokuk.plugins.mapy.sprava.KatalogMap;
import cz.geokuk.plugins.mapy.sprava.StavMapy;
import cz.geokuk.plugins.mapy.sprava.StavMapyProGui;
import cz.geokuk.util.gui.PopupNadBlokem;

/**
 * Správce offline map v okně užším, než je sám: ukáže se ve vlastním okně, do hledání jde psát, Tab posune fokus dál a po zavření Esc je fokus zase v hlavním
 * okně.
 */
public class JMapyPopupVlastniOknoTest {

	private static List<RadekMapy> radky() {
		return RadkyMap.sestav(KatalogMap.vestaveny(), m -> StavMapyProGui.stav(m, StavMapy.Mistni.NEMAME, StavMapy.Server.NEZNAMY, StavMapy.Faze.NIC, 0, -1, null),
				Collections.emptyList(), null);
	}

	@Test(timeout = 60000)
	public void hledaniVeVlastnimOkne() throws Exception {
		Assume.assumeFalse("bez displeje", java.awt.GraphicsEnvironment.isHeadless());
		final JFrame okno = new JFrame();
		final JPanel kotva = new JPanel();
		final JButton mapa = new JButton("mapa");
		final JMapyPopup p = new JMapyPopup();
		final PopupNadBlokem popup = new PopupNadBlokem(kotva, () -> {});
		// Popup se jinak zavře, když skutečná myš není nad ním ani nad blokem.
		popup.setDrzOtevreny(() -> true);
		try {
			SwingUtilities.invokeAndWait(() -> {
				okno.add(mapa, BorderLayout.CENTER);
				okno.add(kotva, BorderLayout.SOUTH);
				okno.setBounds(50, 50, 760, 700);
				okno.setVisible(true);
				okno.toFront();
				p.setZobrazeny(() -> popup.viditelny() == p);
				p.setOvladani(new OvladaniMap() {
					@Override
					public void otevriSlozku() {}
				});
				p.obnov(radky());
			});
			Assert.assertTrue("okno je zobrazené", dockej(okno::isShowing));
			// Fokus na mapu doběhne až po aktivaci okna a mohl by přebít žádost o fokus pro pole hledání.
			final boolean maFokus = dockej(okno::isFocused) && dockej(() -> {
				mapa.requestFocusInWindow();
				return okno.isFocused() && mapa.isFocusOwner();
			});
			naEdt(() -> {
				p.pripravKZobrazeni();
				popup.ukaz(p, kotva, false);
				Assert.assertTrue("Správce širší než okno má vlastní okno", SwingUtilities.getWindowAncestor(p) instanceof JWindow);
				Assert.assertTrue("do hledání ve vlastním okně jde psát", p.getHledat().isEnabled());
			});
			Assume.assumeTrue("okenní systém hlavní okno neaktivoval nebo mapa nedostala fokus (macOS runner bez popředí)", maFokus);
			SwingUtilities.invokeAndWait(p::zaostri);
			cekejSFokusem("pole hledání dostalo fokus", () -> p.getHledat().isFocusOwner());
			SwingUtilities.invokeAndWait(() -> {
				final JTextField h = p.getHledat();
				KeyboardFocusManager.getCurrentKeyboardFocusManager().redispatchEvent(h,
						new KeyEvent(h, KeyEvent.KEY_PRESSED, System.currentTimeMillis(), 0, KeyEvent.VK_TAB, '\t'));
			});
			cekejSFokusem("Tab posunul fokus na další prvek Správce", () -> {
				final Component f = KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
				return f != null && f != p.getHledat() && SwingUtilities.isDescendingFrom(f, p);
			});
			SwingUtilities.invokeAndWait(() -> {
				final Component f = KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
				f.dispatchEvent(new KeyEvent(f, KeyEvent.KEY_PRESSED, System.currentTimeMillis(), 0, KeyEvent.VK_ESCAPE, KeyEvent.CHAR_UNDEFINED));
			});
			Assert.assertTrue("Esc Správce zavřel", dockej(() -> popup.viditelny() == null));
			cekejSFokusem("fokus je zase v hlavním okně", () -> {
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

	/**
	 * Čeká na podmínku o fokusu. Když se nesplní a program nemá aktivní okno, vzal fokus jiný program (testy běží souběžně na jednom displeji) a test se
	 * přeskočí.
	 */
	private static void cekejSFokusem(final String co, final BooleanSupplier podminka) throws Exception {
		if (dockej(podminka)) {
			return;
		}
		Assume.assumeTrue("fokus vzal jiný program", KeyboardFocusManager.getCurrentKeyboardFocusManager().getActiveWindow() != null);
		Assert.fail("nedočkal jsem se: " + co);
	}

	/** Čeká na podmínku ve vlákně Swingu nejdéle 10 s a vrátí, zda se splnila. */
	private static boolean dockej(final BooleanSupplier podminka) throws Exception {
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

	/** Spustí na EDT a chybu v ověření předá testu. */
	private static void naEdt(final Runnable r) throws Exception {
		try {
			SwingUtilities.invokeAndWait(r);
		} catch (final java.lang.reflect.InvocationTargetException e) {
			if (e.getCause() instanceof Error) {
				throw (Error) e.getCause();
			}
			throw e;
		}
	}
}
