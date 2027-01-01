package cz.geokuk.plugins.kesoid.kind.photo;

import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.awt.geom.AffineTransform;
import java.util.ArrayList;
import java.util.List;

import javax.swing.JComponent;
import javax.swing.SwingUtilities;

/**
 * Velká fotka v okénku fotek z nálezu: přizpůsobí se velikosti plátna se zachovaným poměrem stran. Jde ji dočasně otočit a zvětšit, soubor se nemění. Změnu
 * otočení nebo zvětšení oznamuje vlastností {@link #ZOBRAZENI}.
 */
final class PlatnoFotky extends JComponent {

	private static final long serialVersionUID = 1L;
	/** Vlastnost, kterou plátno oznamuje změnu otočení, zvětšení nebo posunu. */
	static final String ZOBRAZENI = "zobrazeni";
	static final double NEJVETSI_ZOOM = 8;
	/** O kolik zvětší jeden zub kolečka, klávesa + nebo tlačítko. */
	static final double KROK_ZOOMU = 1.25;

	private transient Image obrazek;
	private boolean zvetsovat;
	private int puvodniDelsi;
	/** Otočení po čtvrtotáčkách po směru hodinových ručiček, 0 až 3. */
	private int otoceni;
	/** Body obrazovky na bod fotky v souboru; null = přizpůsobit plátnu. */
	private Double zoom;
	private double posunX;
	private double posunY;
	private transient Point tazeniOd;
	/** Text uprostřed plátna, dokud není obrázek; null = prázdné plátno. */
	private String zprava;

	PlatnoFotky() {
		setPreferredSize(new Dimension(NahledyFotek.STRANA + 8, NahledyFotek.STRANA + 8));
		setMinimumSize(new Dimension(100, 100));
		setToolTipText("Kolečko zvětší, tažením se zvětšená fotka posouvá, dvojklik přepne mezi celou fotkou a 100 %. R otočí, otočení se do souboru neukládá.");
		final MouseAdapter mys = new MouseAdapter() {
			@Override
			public void mouseWheelMoved(final MouseWheelEvent e) {
				zoomKolem(Math.pow(KROK_ZOOMU, -e.getPreciseWheelRotation()), e.getPoint());
			}

			@Override
			public void mousePressed(final MouseEvent e) {
				tazeniOd = SwingUtilities.isLeftMouseButton(e) ? e.getPoint() : null;
			}

			@Override
			public void mouseDragged(final MouseEvent e) {
				if (tazeniOd != null && zoom != null) {
					posun(e.getX() - tazeniOd.x, e.getY() - tazeniOd.y);
					tazeniOd = e.getPoint();
				}
			}

			@Override
			public void mouseReleased(final MouseEvent e) {
				tazeniOd = null;
			}

			@Override
			public void mouseClicked(final MouseEvent e) {
				if (SwingUtilities.isLeftMouseButton(e) && e.getClickCount() == 2) {
					if (zoom == null) {
						zoomKolem(1 / getZoom(), e.getPoint());
					} else {
						prizpusob();
					}
				}
			}
		};
		addMouseListener(mys);
		addMouseMotionListener(mys);
		addMouseWheelListener(mys);
	}

	/**
	 * @param zvetsovat
	 *            jen zástupný náhled se smí zvětšit nad svou velikost; velká fotka se nezvětšuje nad body obrazovky
	 */
	void setObrazek(final Image novy, final boolean zvetsovat) {
		setObrazek(novy, zvetsovat, 0);
	}

	/**
	 * @param puvodniDelsi
	 *            delší strana fotky v souboru, 0 = neznámá, bere se obrázek
	 */
	void setObrazek(final Image novy, final boolean zvetsovat, final int puvodniDelsi) {
		final boolean prepocet = zoom != null && obrazek != null && novy != null;
		if (prepocet) {
			// Zvětšení nad zástupným náhledem se vztahuje k náhledu; s větší fotkou se přepočte, aby se nakreslená velikost nezměnila.
			final int nove = Math.max(1, Math.max(novy.getWidth(null), novy.getHeight(null)));
			zoom = Math.min(NEJVETSI_ZOOM, zoom * puvodni() / (puvodniDelsi > 0 ? puvodniDelsi : nove));
		}
		obrazek = novy;
		this.zvetsovat = zvetsovat;
		this.puvodniDelsi = puvodniDelsi;
		if (prepocet) {
			zmeneno();
		} else {
			repaint();
		}
	}

	Image getObrazek() {
		return obrazek;
	}

	void setZprava(final String zprava) {
		this.zprava = zprava;
		repaint();
	}

	String getZprava() {
		return zprava;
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

	/** Nová fotka: bez otočení, celá v plátně. */
	void zrusZobrazeni() {
		final boolean zmena = otoceni != 0 || zoom != null;
		otoceni = 0;
		zoom = null;
		posunX = 0;
		posunY = 0;
		if (zmena) {
			zmeneno();
		}
	}

	int getOtoceni() {
		return otoceni;
	}

	/** Otočí o čtvrt otáčky, kladně po směru hodinových ručiček. */
	void otoc(final int ctvrtotacek) {
		otoceni = Math.floorMod(otoceni + ctvrtotacek, 4);
		zmeneno();
	}

	/** Fotka je přizpůsobená plátnu, ne zvětšená. */
	boolean jePrizpusobena() {
		return zoom == null;
	}

	/** Body obrazovky na bod fotky v souboru, 1 = 100 %. */
	double getZoom() {
		return zoom != null ? zoom : meritkoPrizpusobeni() * meritkoObrazovky() * nacteneDelsi() / puvodni();
	}

	void prizpusob() {
		zoom = null;
		posunX = 0;
		posunY = 0;
		zmeneno();
	}

	/** Zvětší {@code krat}-krát kolem středu plátna. */
	void zoomKolemStredu(final double krat) {
		zoomKolem(krat, new Point(getWidth() / 2, getHeight() / 2));
	}

	/** Zvětší {@code krat}-krát tak, aby bod fotky pod {@code bod} zůstal na místě; zmenšení pod celou fotku ji přizpůsobí plátnu. */
	void zoomKolem(final double krat, final Point bod) {
		if (obrazek == null) {
			return;
		}
		final double stary = getZoom();
		final double novy = Math.min(NEJVETSI_ZOOM, stary * krat);
		if (novy <= zoomPrizpusobeni() + 1e-9) {
			prizpusob();
			return;
		}
		final double cx = bod.x - getWidth() / 2.0 - posunX;
		final double cy = bod.y - getHeight() / 2.0 - posunY;
		posunX -= cx * (novy / stary - 1);
		posunY -= cy * (novy / stary - 1);
		zoom = novy;
		zmeneno();
	}

	/** Delší strana, kterou má mít načtená fotka v bodech obrazovky, aby zvětšená nebyla rozmazaná; 0, když stačí velikost plátna. */
	int potrebnaDelsi() {
		return zoom == null ? 0 : (int) Math.ceil(zoom * puvodni() - 1e-6);
	}

	/** Pro testy: posun středu fotky od středu plátna v bodech Swingu. */
	java.awt.geom.Point2D.Double getPosun() {
		return new java.awt.geom.Point2D.Double(posunX, posunY);
	}

	private void posun(final int dx, final int dy) {
		posunX += dx;
		posunY += dy;
		zmeneno();
	}

	private void zmeneno() {
		repaint();
		firePropertyChange(ZOBRAZENI, null, this);
	}

	private int nacteneDelsi() {
		return obrazek == null ? 1 : Math.max(1, Math.max(obrazek.getWidth(null), obrazek.getHeight(null)));
	}

	private int puvodni() {
		return puvodniDelsi > 0 ? puvodniDelsi : nacteneDelsi();
	}

	private double zoomPrizpusobeni() {
		return meritkoPrizpusobeni() * meritkoObrazovky() * nacteneDelsi() / puvodni();
	}

	/** Body Swingu na bod načteného obrázku při přizpůsobení plátnu. */
	private double meritkoPrizpusobeni() {
		if (obrazek == null) {
			return 1;
		}
		final int w = obrazek.getWidth(null);
		final int h = obrazek.getHeight(null);
		if (w <= 0 || h <= 0) {
			return 1;
		}
		final Insets okraje = getInsets();
		final boolean naVysku = otoceni % 2 != 0;
		return meritko(naVysku ? h : w, naVysku ? w : h, getWidth() - okraje.left - okraje.right, getHeight() - okraje.top - okraje.bottom,
				zvetsovat ? Double.MAX_VALUE : 1 / meritkoObrazovky());
	}

	@Override
	protected void paintComponent(final Graphics g) {
		final Image o = obrazek;
		if (o == null) {
			kresliZpravu(g);
			return;
		}
		final int w = o.getWidth(null);
		final int h = o.getHeight(null);
		if (w <= 0 || h <= 0) {
			return;
		}
		final Insets okraje = getInsets();
		final double s = zoom == null ? meritkoPrizpusobeni() : zoom * puvodni() / nacteneDelsi() / meritkoObrazovky();
		final Graphics2D g2 = (Graphics2D) g.create();
		try {
			g2.clipRect(okraje.left, okraje.top, getWidth() - okraje.left - okraje.right, getHeight() - okraje.top - okraje.bottom);
			g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
			g2.translate(okraje.left + (getWidth() - okraje.left - okraje.right) / 2.0 + posunX, okraje.top + (getHeight() - okraje.top - okraje.bottom) / 2.0 + posunY);
			g2.rotate(otoceni * Math.PI / 2);
			g2.scale(s, s);
			g2.drawImage(o, -w / 2, -h / 2, null);
		} finally {
			g2.dispose();
		}
	}

	/** Zpráva uprostřed plátna, zalomená podle šířky. */
	private void kresliZpravu(final Graphics g) {
		final String z = zprava;
		if (z == null) {
			return;
		}
		final Graphics2D g2 = (Graphics2D) g.create();
		try {
			g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
			g2.setColor(getForeground());
			g2.setFont(getFont());
			final FontMetrics fm = g2.getFontMetrics();
			final Insets okraje = getInsets();
			final int sirka = Math.max(1, getWidth() - okraje.left - okraje.right - 16);
			final List<String> radky = new ArrayList<>();
			String radek = "";
			for (final String slovo : z.split(" ")) {
				final String delsi = radek.isEmpty() ? slovo : radek + " " + slovo;
				if (!radek.isEmpty() && fm.stringWidth(delsi) > sirka) {
					radky.add(radek);
					radek = slovo;
				} else {
					radek = delsi;
				}
			}
			radky.add(radek);
			int y = okraje.top + (getHeight() - okraje.top - okraje.bottom - radky.size() * fm.getHeight()) / 2 + fm.getAscent();
			for (final String r : radky) {
				g2.drawString(r, okraje.left + (getWidth() - okraje.left - okraje.right - fm.stringWidth(r)) / 2, y);
				y += fm.getHeight();
			}
		} finally {
			g2.dispose();
		}
	}

	/** Měřítko, ve kterém se obrázek {@code w × h} celý vejde do plochy {@code sirka × vyska}, nejvýš {@code nejvic}. */
	static double meritko(final int w, final int h, final int sirka, final int vyska, final double nejvic) {
		return Math.min(nejvic, Math.min((double) Math.max(0, sirka) / w, (double) Math.max(0, vyska) / h));
	}

	/**
	 * Kam nakreslit obrázek {@code w × h}, aby se celý vešel do plochy {@code sirka × vyska} se zachovaným poměrem stran, uprostřed.
	 *
	 * @param nejvic
	 *            nejvyšší měřítko, kolik bodů Swingu smí připadnout na bod obrázku
	 */
	static Rectangle obdelnik(final int w, final int h, final int sirka, final int vyska, final double nejvic) {
		final double meritko = meritko(w, h, sirka, vyska, nejvic);
		final int kw = (int) Math.round(w * meritko);
		final int kh = (int) Math.round(h * meritko);
		return new Rectangle((sirka - kw) / 2, (vyska - kh) / 2, kw, kh);
	}
}
