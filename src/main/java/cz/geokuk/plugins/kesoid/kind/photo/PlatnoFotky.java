package cz.geokuk.plugins.kesoid.kind.photo;

import java.awt.*;
import java.awt.geom.AffineTransform;

import javax.swing.JComponent;

/** Velká fotka v okénku fotek z nálezu: přizpůsobí se velikosti plátna se zachovaným poměrem stran. */
final class PlatnoFotky extends JComponent {

	private static final long serialVersionUID = 1L;

	private transient Image obrazek;
	private boolean zvetsovat;

	PlatnoFotky() {
		setPreferredSize(new Dimension(NahledyFotek.STRANA + 8, NahledyFotek.STRANA + 8));
		setMinimumSize(new Dimension(100, 100));
	}

	/**
	 * @param zvetsovat
	 *            jen zástupný náhled se smí zvětšit nad svou velikost; velká fotka se nezvětšuje nad body obrazovky
	 */
	void setObrazek(final Image novy, final boolean zvetsovat) {
		obrazek = novy;
		this.zvetsovat = zvetsovat;
		repaint();
	}

	Image getObrazek() {
		return obrazek;
	}

	/** Ukazuje fotku ve velikosti plátna, ne zástupný náhled. */
	boolean maVelkou() {
		return obrazek != null && !zvetsovat;
	}

	/** Kolik bodů obrazovky připadá na jeden bod Swingu, při měřítku 150 % je to 1,5. */
	double meritkoObrazovky() {
		final GraphicsConfiguration gc = getGraphicsConfiguration();
		if (gc == null) {
			return 1;
		}
		final AffineTransform t = gc.getDefaultTransform();
		return Math.max(1, Math.max(t.getScaleX(), t.getScaleY()));
	}

	@Override
	protected void paintComponent(final Graphics g) {
		final Image o = obrazek;
		if (o == null) {
			return;
		}
		final int w = o.getWidth(null);
		final int h = o.getHeight(null);
		if (w <= 0 || h <= 0) {
			return;
		}
		final Insets okraje = getInsets();
		final Rectangle kam = obdelnik(w, h, getWidth() - okraje.left - okraje.right, getHeight() - okraje.top - okraje.bottom, zvetsovat ? Double.MAX_VALUE : 1 / meritkoObrazovky());
		final Graphics2D g2 = (Graphics2D) g.create();
		try {
			g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
			g2.drawImage(o, okraje.left + kam.x, okraje.top + kam.y, kam.width, kam.height, null);
		} finally {
			g2.dispose();
		}
	}

	/**
	 * Kam nakreslit obrázek {@code w × h}, aby se celý vešel do plochy {@code sirka × vyska} se zachovaným poměrem stran, uprostřed.
	 *
	 * @param nejvic
	 *            nejvyšší měřítko, kolik bodů Swingu smí připadnout na bod obrázku
	 */
	static Rectangle obdelnik(final int w, final int h, final int sirka, final int vyska, final double nejvic) {
		final double meritko = Math.min(nejvic, Math.min((double) Math.max(0, sirka) / w, (double) Math.max(0, vyska) / h));
		final int kw = (int) Math.round(w * meritko);
		final int kh = (int) Math.round(h * meritko);
		return new Rectangle((sirka - kw) / 2, (vyska - kh) / 2, kw, kh);
	}
}
