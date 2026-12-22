package cz.geokuk.plugins.kesoid;

import static org.junit.Assert.*;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

import javax.swing.SwingUtilities;

import org.junit.Test;

/** Animace zprávy překresluje jen její oblast, ne celou vrstvu přes mapu. */
public class JToastTest {

	private static final int SIRKA = 1600;
	private static final int VYSKA = 900;

	private static class SledovanyToast extends JToast {
		private static final long serialVersionUID = 1L;
		private final transient List<Rectangle> prekresleno = new ArrayList<>();

		@Override
		public void repaint(final long tm, final int x, final int y, final int width, final int height) {
			if (prekresleno != null) {
				prekresleno.add(new Rectangle(x, y, width, height));
			}
		}
	}

	private static Rectangle nakreslenaOblast(final JToast toast) {
		final BufferedImage img = new BufferedImage(SIRKA, VYSKA, BufferedImage.TYPE_INT_ARGB);
		final Graphics2D g = img.createGraphics();
		toast.paint(g);
		g.dispose();
		Rectangle r = null;
		for (int y = 0; y < VYSKA; y++) {
			for (int x = 0; x < SIRKA; x++) {
				if (img.getRGB(x, y) >>> 24 != 0) {
					final Rectangle bod = new Rectangle(x, y, 1, 1);
					r = r == null ? bod : r.union(bod);
				}
			}
		}
		return r;
	}

	@Test
	public void animacePrekreslujeJenOblastZpravy() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			final SledovanyToast toast = new SledovanyToast();
			toast.setSize(SIRKA, VYSKA);
			try {
				toast.prekresleno.clear();
				toast.onEvent(new ToastEvent("Dlouhá zpráva o zapnutí obsazenosti"));
				final long konec = System.nanoTime() + 5_000_000_000L;
				while (nakreslenaOblast(toast) == null && System.nanoTime() < konec) {
					Thread.onSpinWait();
				}
				final Rectangle dlouha = nakreslenaOblast(toast);
				assertNotNull("zpráva se kreslí", dlouha);
				toast.onEvent(new ToastEvent("Krátká"));
				assertEquals(2, toast.prekresleno.size());
				final Rectangle prvni = toast.prekresleno.get(0);
				assertTrue(prvni + " obsahuje " + dlouha, prvni.contains(dlouha));
				assertTrue("nová zpráva smaže i zbytek delší předchozí", toast.prekresleno.get(1).contains(dlouha));
				for (final Rectangle r : toast.prekresleno) {
					assertTrue("jen malá část vrstvy: " + r, (long) r.width * r.height < (long) SIRKA * VYSKA / 10);
				}
			} finally {
				toast.setVisible(false);
			}
		});
	}
}
