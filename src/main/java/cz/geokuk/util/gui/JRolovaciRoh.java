package cz.geokuk.util.gui;

import java.awt.*;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.MouseWheelEvent;

import javax.swing.*;

/**
 * Obal panelu v rohu {@link CornerLayoutManager}, který panel svisle posouvá, když se do přidělené výšky nevejde. Šířka obsahu se drží šířky obalu (vodorovně se nic neposouvá), do preferované šířky
 * se přičte šířka posuvníku, jen když posuvník v rohu bude potřeba, takže se kvůli němu obsah nezúží. Obal je vidět, jen když je vidět obsah.
 */
public class JRolovaciRoh extends JScrollPane {

	private static final long serialVersionUID = 1L;

	private final Component obsah;

	public JRolovaciRoh(final Component obsah) {
		super(VERTICAL_SCROLLBAR_AS_NEEDED, HORIZONTAL_SCROLLBAR_NEVER);
		this.obsah = obsah;
		setViewportView(new Pohled(obsah));
		setViewportBorder(null);
		getVerticalScrollBar().setUnitIncrement(16);
		setVisible(obsah.isVisible());
		obsah.addComponentListener(new ComponentAdapter() {
			@Override
			public void componentShown(final ComponentEvent e) {
				zmenViditelnost(true);
			}

			@Override
			public void componentHidden(final ComponentEvent e) {
				zmenViditelnost(false);
			}
		});
	}

	/**
	 * Vnořený posuvný panel (seznam na kartě) spolkne kolečko myši, i když nemá co posouvat, a karta se pak kolečkem nad ním neposune. Tady kolečko předá nejbližšímu
	 * posuvnému předkovi, když vnořený panel v daném směru posouvat nemůže.
	 */
	public static void predavejKolecko(final JScrollPane vnoreny) {
		vnoreny.addMouseWheelListener(e -> {
			if (e.getWheelRotation() == 0 || muzePosunout(vnoreny.getVerticalScrollBar(), e.getWheelRotation())) {
				return;
			}
			final JScrollPane predek = (JScrollPane) SwingUtilities.getAncestorOfClass(JScrollPane.class, vnoreny);
			if (predek != null) {
				final MouseWheelEvent p = (MouseWheelEvent) SwingUtilities.convertMouseEvent(vnoreny, e, predek);
				predek.dispatchEvent(p);
			}
		});
	}

	/** Zda posuvník může posunout daným směrem (záporný nahoru, kladný dolů); skrytý posuvník nemůže. */
	static boolean muzePosunout(final JScrollBar posuvnik, final int smer) {
		if (!posuvnik.isVisible()) {
			return false;
		}
		final BoundedRangeModel m = posuvnik.getModel();
		return smer < 0 ? m.getValue() > m.getMinimum() : m.getValue() + m.getExtent() < m.getMaximum();
	}

	private void zmenViditelnost(final boolean viditelny) {
		if (isVisible() != viditelny) {
			setVisible(viditelny);
			final Container rodic = getParent();
			if (rodic != null) {
				rodic.revalidate();
				rodic.repaint();
			}
		}
	}

	/**
	 * JScrollPane je kořen validace, takže by změna obsahu (jiný kešoid na kartě) přepočítala jen obal a rozměr v rohu by zůstal podle předchozího obsahu. Obal proto
	 * validaci předá rodiči.
	 */
	@Override
	public boolean isValidateRoot() {
		return false;
	}

	/** Obsah v plné preferované výšce s okrajem obalu; bez posuvníku. */
	private Dimension celyObsah() {
		final Dimension d = obsah.getPreferredSize();
		final Insets in = getInsets();
		return new Dimension(d.width + in.left + in.right, d.height + in.top + in.bottom);
	}

	@Override
	public Dimension getPreferredSize() {
		if (isPreferredSizeSet()) {
			return super.getPreferredSize();
		}
		final Dimension d = celyObsah();
		if (bylPosuvnikPotreba(d)) {
			d.width += getVerticalScrollBar().getPreferredSize().width;
		}
		return d;
	}

	/** Zda se obsah nevejde do výšky, kterou obalu přidělí rodič s {@link CornerLayoutManager}; bez takového rodiče podle současné výšky obalu. */
	private boolean bylPosuvnikPotreba(final Dimension cely) {
		final Container rodic = getParent();
		final int vyska;
		if (rodic != null && rodic.getLayout() instanceof CornerLayoutManager && rodic.getHeight() > 0) {
			final Insets in = rodic.getInsets();
			final Dimension prostor = new Dimension(rodic.getWidth() - in.left - in.right, rodic.getHeight() - in.top - in.bottom);
			vyska = CornerLayoutManager.rozmerRohu(prostor, cely, getMinimumSize(), getMaximumSize()).height;
		} else if (getHeight() > 0) {
			vyska = getHeight();
		} else {
			return false;
		}
		return vyska < cely.height;
	}

	/**
	 * Nejvýš jak široký obsah se do rohu vejde celý: šířka, kterou obalu nejvýš přidělí rodič s {@link CornerLayoutManager} (podíl šířky mapy), bez okraje obalu a
	 * bez posuvníku. Posuvník se odečte vždy, i když zrovna není potřeba: obsah zalomený do užší šířky je vyšší a posuvník by se mohl objevit a obsah zase zúžit.
	 * Nezávisí na obsahu, obsah se tak může zalomit podle ní bez zacyklení. Bez takového rodiče (nebo před prvním rozvržením) {@link Integer#MAX_VALUE}.
	 */
	public int nejvetsiSirkaObsahu() {
		final Container rodic = getParent();
		if (rodic == null || !(rodic.getLayout() instanceof CornerLayoutManager) || rodic.getWidth() <= 0) {
			return Integer.MAX_VALUE;
		}
		final Insets ri = rodic.getInsets();
		final Dimension prostor = new Dimension(rodic.getWidth() - ri.left - ri.right, rodic.getHeight() - ri.top - ri.bottom);
		final Dimension neomezene = new Dimension(Integer.MAX_VALUE, Integer.MAX_VALUE);
		final int sirkaRohu = CornerLayoutManager.rozmerRohu(prostor, neomezene, getMinimumSize(), getMaximumSize()).width;
		final Insets in = getInsets();
		return Math.max(0, sirkaRohu - in.left - in.right - getVerticalScrollBar().getPreferredSize().width);
	}

	@Override
	public Dimension getMinimumSize() {
		if (isMinimumSizeSet()) {
			return super.getMinimumSize();
		}
		final Insets in = getInsets();
		return new Dimension(in.left + in.right, in.top + in.bottom);
	}

	/** Pohled obalu: obsah na šířku výřezu a v plné výšce. */
	private static final class Pohled extends JPanel implements Scrollable {

		private static final long serialVersionUID = 1L;

		Pohled(final Component obsah) {
			super(new BorderLayout());
			setOpaque(false);
			add(obsah);
		}

		@Override
		public Dimension getPreferredScrollableViewportSize() {
			return getPreferredSize();
		}

		@Override
		public int getScrollableUnitIncrement(final Rectangle visibleRect, final int orientation, final int direction) {
			return 16;
		}

		@Override
		public int getScrollableBlockIncrement(final Rectangle visibleRect, final int orientation, final int direction) {
			return Math.max(16, (orientation == SwingConstants.VERTICAL ? visibleRect.height : visibleRect.width) - 16);
		}

		@Override
		public boolean getScrollableTracksViewportWidth() {
			return true;
		}

		@Override
		public boolean getScrollableTracksViewportHeight() {
			// Na výšku výřezu jen tehdy, když je výřez vyšší než obsah (obsah se pak nepřiřízne nahoru).
			final Container rodic = getParent();
			return rodic instanceof JViewport && rodic.getHeight() > getPreferredSize().height;
		}
	}
}
