package cz.geokuk.plugins.mapy.kachle.gui;

import java.awt.Component;
import java.awt.Container;
import java.awt.Rectangle;
import java.lang.reflect.InvocationTargetException;
import java.util.ArrayList;
import java.util.List;

import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.RepaintManager;
import javax.swing.SwingUtilities;

import org.junit.Assert;
import org.junit.Test;

import cz.geokuk.plugins.mapy.kachle.podklady.StaraData;
import cz.geokuk.plugins.mapy.kachle.podklady.StavSouboruCache;

/** Po doplnění přehledu se celý přehled překreslí, i když se velikost okna nezmění, aby nezůstal vidět kus delšího starého textu. */
public class PanelOptimalizacePrekresleniTest {

	@Test
	public void doplnenyPrehledSeCelyPrekresli() throws Exception {
		try {
			SwingUtilities.invokeAndWait(PanelOptimalizacePrekresleniTest::over);
		} catch (final InvocationTargetException e) {
			if (e.getCause() instanceof Error) {
				throw (Error) e.getCause();
			}
			throw new AssertionError(e.getCause());
		}
	}

	private static void over() {
		final StavSouboruCache stav = new StavSouboruCache(400L << 20, 4096, 102_400, 1_000);
		final PanelOptimalizace panel = new PanelOptimalizace(null, () -> {});
		final JPanel prehled = panel.prehled();
		panel.naplnPrehled(OptimalizaceTexty.prehled(stav, null, 10L << 30));
		prehled.setSize(prehled.getPreferredSize());
		prehled.doLayout();
		final Rectangle puvodni = new Rectangle(prehled.getSize());

		final List<JComponent> prekreslene = new ArrayList<>();
		final RepaintManager puvodniManager = RepaintManager.currentManager(prehled);
		RepaintManager.setCurrentManager(new RepaintManager() {
			@Override
			public void addDirtyRegion(final JComponent c, final int x, final int y, final int w, final int h) {
				if (new Rectangle(x, y, w, h).contains(new Rectangle(c.getSize()))) {
					prekreslene.add(c);
				}
				super.addDirtyRegion(c, x, y, w, h);
			}
		});
		try {
			panel.naplnPrehled(OptimalizaceTexty.prehled(stav, new StaraData(10, 1L << 20, ""), 10L << 30));
		} finally {
			RepaintManager.setCurrentManager(puvodniManager);
		}

		final List<String> texty = new ArrayList<>();
		for (final Component c : prehled.getComponents()) {
			texty.add(((JLabel) c).getText());
		}
		Assert.assertTrue(texty.toString(), texty.contains("asi 1 MB"));
		Assert.assertFalse(texty.toString(), texty.contains("zjišťuje se…"));
		Assert.assertFalse("přehled bez nastavené velikosti", puvodni.isEmpty());
		Assert.assertTrue("přehled se má překreslit celý: " + prekreslene, prekreslene.stream().anyMatch(c -> obsahuje(c, prehled)));
	}

	private static boolean obsahuje(final Container predek, final Component c) {
		for (Component p = c; p != null; p = p.getParent()) {
			if (p == predek) {
				return true;
			}
		}
		return false;
	}
}
