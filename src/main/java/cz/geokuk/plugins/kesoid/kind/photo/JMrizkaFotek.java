package cz.geokuk.plugins.kesoid.kind.photo;

import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.function.IntConsumer;

import javax.swing.*;

import cz.geokuk.plugins.kesoid.importek.KatalogFotek.FotkaVKatalogu;

/**
 * Mřížka náhledů fotek v okénku fotek z nálezu. Kreslí jen viditelné buňky a náhledy čte do vlastní paměti, aby nepřebírala náhledy bubliny na mapě. Klávesy
 * řeší okénko, mřížka sama fokus nebere.
 */
final class JMrizkaFotek extends JScrollPane {

	private static final long serialVersionUID = 1L;
	/** Delší strana náhledu v mřížce. */
	static final int STRANA = 128;
	/** Náhledů v paměti mřížky; víc, než se jich vejde do okna na velké obrazovce. */
	static final int V_PAMETI = 400;
	private static final int OKRAJ = 6;
	private static final javax.swing.border.Border NEVYBRANA = BorderFactory.createEmptyBorder(OKRAJ, OKRAJ, OKRAJ, OKRAJ);
	private static final javax.swing.border.Border VYBRANA = BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(new Color(0x3D, 0x7B, 0xC8), 2),
			BorderFactory.createEmptyBorder(OKRAJ - 2, OKRAJ - 2, OKRAJ - 2, OKRAJ - 2));
	private static final DateTimeFormatter DEN = DateTimeFormatter.ofPattern("d. M.");
	private static final DateTimeFormatter CAS = DateTimeFormatter.ofPattern("H:mm");

	private final transient NahledyFotek nahledy;
	private final JList<FotkaVKatalogu> seznam = new JList<>();
	private final transient IntConsumer priVyberu;
	private final transient IntConsumer priOtevreni;
	/** Pro každou buňku stejná instance, aby se k jedné fotce přidala jen jednou. */
	private transient Runnable[] poNacteni = new Runnable[0];
	/** Výběr podle prohlížeče; jiný výběr seznamu přišel od myši. */
	private int vybrana = -1;

	/**
	 * @param priVyberu
	 *            klik na buňku
	 * @param priOtevreni
	 *            dvojklik na buňku
	 */
	JMrizkaFotek(final NahledyFotek nahledy, final IntConsumer priVyberu, final IntConsumer priOtevreni) {
		this.nahledy = nahledy;
		setViewportView(seznam);
		setBorder(BorderFactory.createEmptyBorder());
		setHorizontalScrollBarPolicy(HORIZONTAL_SCROLLBAR_NEVER);
		getVerticalScrollBar().setUnitIncrement(24);
		seznam.setLayoutOrientation(JList.HORIZONTAL_WRAP);
		seznam.setVisibleRowCount(-1);
		seznam.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
		seznam.setFixedCellWidth(STRANA + 2 * OKRAJ);
		seznam.setFixedCellHeight(STRANA + 2 * OKRAJ + 2 * 14);
		seznam.setFocusable(false);
		seznam.setCellRenderer(new Bunka());
		// Klávesy posouvá okénko, posuvník je nesmí přebírat.
		for (final String k : new String[] { "UP", "DOWN", "PAGE_UP", "PAGE_DOWN", "HOME", "END", "ctrl HOME", "ctrl END" }) {
			getInputMap(WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(KeyStroke.getKeyStroke(k), "none");
		}
		this.priVyberu = priVyberu;
		this.priOtevreni = priOtevreni;
		// Výběr myší (i klik vedle buněk a tažení, kde seznam vybere nejbližší) se předá prohlížeči, aby rámeček a vybraná fotka byly vždy tatáž.
		seznam.addListSelectionListener(e -> {
			final int i = seznam.getSelectedIndex();
			if (i >= 0 && i != vybrana) {
				vybrana = i;
				this.priVyberu.accept(i);
			}
		});
		seznam.addMouseListener(new MouseAdapter() {
			@Override
			public void mousePressed(final MouseEvent e) {
				if (SwingUtilities.isLeftMouseButton(e) && e.getClickCount() >= 2) {
					final int i = bunka(e.getPoint());
					if (i >= 0) {
						priOtevreni.accept(i);
					}
				}
			}
		});
	}

	/** Index buňky v bodě, -1 mimo buňky. */
	private int bunka(final Point p) {
		final int i = seznam.locationToIndex(p);
		return i >= 0 && seznam.getCellBounds(i, i).contains(p) ? i : -1;
	}

	void ukaz(final List<FotkaVKatalogu> fotky) {
		poNacteni = new Runnable[fotky.size()];
		for (int i = 0; i < fotky.size(); i++) {
			final int ktera = i;
			poNacteni[i] = () -> {
				final Rectangle r = ktera < seznam.getModel().getSize() ? seznam.getCellBounds(ktera, ktera) : null;
				if (r != null) {
					seznam.repaint(r);
				}
			};
		}
		vybrana = -1;
		seznam.setListData(fotky.toArray(FotkaVKatalogu[]::new));
	}

	/** Vybere buňku a posune mřížku, aby byla vidět. */
	void vyber(final int index) {
		if (index >= 0 && index < seznam.getModel().getSize()) {
			vybrana = index;
			seznam.setSelectedIndex(index);
			seznam.ensureIndexIsVisible(index);
		}
	}

	int sloupcu() {
		final int sirka = getViewport().getExtentSize().width;
		return Math.max(1, sirka / seznam.getFixedCellWidth());
	}

	/** Kolik celých řádků je vidět, aspoň jeden. */
	int radkuNaStranku() {
		return Math.max(1, getViewport().getExtentSize().height / seznam.getFixedCellHeight());
	}

	/**
	 * Kam se výběr posune o {@code radku} řádků; za první a poslední řádek se nedostane. Z posledního neúplného řádku nahoru i do neúplného dolů se jde na
	 * nejbližší fotku.
	 */
	static int oRadky(final int index, final int pocet, final int sloupcu, final int radku) {
		if (pocet == 0) {
			return 0;
		}
		final int cil = index + radku * sloupcu;
		if (cil < 0) {
			return index % sloupcu;
		}
		if (cil >= pocet) {
			// Do posledního řádku, je-li pod tímto.
			final int posledniRadek = (pocet - 1) / sloupcu;
			return index / sloupcu < posledniRadek ? Math.min(pocet - 1, posledniRadek * sloupcu + index % sloupcu) : index;
		}
		return cil;
	}

	/** Popisek pod náhledem: čas, u první fotky dne i den; fotka bez polohy má značku. */
	static String popisek(final List<FotkaVKatalogu> fotky, final int i) {
		final FotkaVKatalogu f = fotky.get(i);
		if (f.porizeno() == null) {
			return f.poloha() == null ? NahledyVPruhu.BEZ_POLOHY : new java.io.File(f.cesta()).getName();
		}
		final LocalDate den = f.porizeno().toLocalDate();
		final LocalDate predchozi = i == 0 || fotky.get(i - 1).porizeno() == null ? null : fotky.get(i - 1).porizeno().toLocalDate();
		final String cas = (den.equals(predchozi) ? "" : DEN.format(den) + " ") + CAS.format(f.porizeno());
		return f.poloha() == null ? cas + " · " + NahledyVPruhu.BEZ_POLOHY : cas;
	}

	/** Pro testy. */
	JList<FotkaVKatalogu> seznam() {
		return seznam;
	}

	private final class Bunka extends JLabel implements ListCellRenderer<FotkaVKatalogu> {
		private static final long serialVersionUID = 1L;

		Bunka() {
			setHorizontalAlignment(CENTER);
			setVerticalAlignment(TOP);
			setHorizontalTextPosition(CENTER);
			setVerticalTextPosition(BOTTOM);
			setIconTextGap(2);
			setOpaque(true);
			setFont(getFont().deriveFont(Font.PLAIN, 11f));
		}

		@Override
		public Component getListCellRendererComponent(final JList<? extends FotkaVKatalogu> list, final FotkaVKatalogu fotka, final int index, final boolean vybrana,
				final boolean fokus) {
			final Runnable r = index < poNacteni.length ? poNacteni[index] : () -> {};
			final Icon nahled = nahledy.najdi(fotka.cesta(), fotka.orientace(), r);
			setIcon(nahled == null ? PRAZDNA : vCtverci(nahled));
			final ListModel<? extends FotkaVKatalogu> m = list.getModel();
			final List<FotkaVKatalogu> fotky = new java.util.AbstractList<>() {
				@Override
				public FotkaVKatalogu get(final int i) {
					return m.getElementAt(i);
				}

				@Override
				public int size() {
					return m.getSize();
				}
			};
			final String text = popisek(fotky, index);
			final int tecka = text.indexOf(" · ");
			setText(tecka < 0 ? text : "<html><center>" + text.substring(0, tecka) + "<br>" + text.substring(tecka + 3) + "</center></html>");
			setBackground(vybrana ? list.getSelectionBackground() : list.getBackground());
			setForeground(vybrana ? list.getSelectionForeground() : list.getForeground());
			setBorder(vybrana ? VYBRANA : NEVYBRANA);
			return this;
		}
	}

	/** Náhled uprostřed čtverce o straně {@link #STRANA}, aby popisky v řádku byly na stejné výšce. */
	private static Icon vCtverci(final Icon nahled) {
		return new Icon() {
			@Override
			public void paintIcon(final Component c, final Graphics g, final int x, final int y) {
				final Graphics2D g2 = (Graphics2D) g.create();
				try {
					g2.setColor(PODKLAD);
					g2.fillRect(x, y, STRANA, STRANA);
					final double m = Math.min(1.0, (double) STRANA / Math.max(nahled.getIconWidth(), nahled.getIconHeight()));
					final int w = (int) Math.round(nahled.getIconWidth() * m);
					final int h = (int) Math.round(nahled.getIconHeight() * m);
					g2.translate(x + (STRANA - w) / 2, y + (STRANA - h) / 2);
					g2.scale(m, m);
					g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
					nahled.paintIcon(c, g2, 0, 0);
				} finally {
					g2.dispose();
				}
			}

			@Override
			public int getIconWidth() {
				return STRANA;
			}

			@Override
			public int getIconHeight() {
				return STRANA;
			}
		};
	}

	private static final Color PODKLAD = new Color(0xDD, 0xDD, 0xDD);

	/** Místo náhledu, který se ještě čte; buňka tak neposkočí. */
	private static final Icon PRAZDNA = new Icon() {
		@Override
		public void paintIcon(final Component c, final Graphics g, final int x, final int y) {
			g.setColor(PODKLAD);
			g.fillRect(x, y, STRANA, STRANA);
		}

		@Override
		public int getIconWidth() {
			return STRANA;
		}

		@Override
		public int getIconHeight() {
			return STRANA;
		}
	};
}
