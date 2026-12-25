package cz.geokuk.plugins.kesoid.detail;

import java.awt.*;
import java.awt.event.*;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;

import javax.swing.*;

import cz.geokuk.plugins.kesoid.*;
import cz.geokuk.plugins.kesoid.Souvislosti.Souvisejici;
import cz.geokuk.plugins.kesoid.mapicon.IkonBag;
import cz.geokuk.util.gui.JRolovaciRoh;
import cz.geokuk.util.gui.ZalomeniTextu;

/**
 * Oddíl „Souvisí“ v detailu keše: pro každou skupinu souvisejících kešoidů nadpis s počtem a seznam s ikonou, kódem, názvem a stavem. Kešoid skrytý filtrem je
 * šedý s příponou „(skryté filtrem)“. Klik levým tlačítkem na řádek přejde na kešoid. Dlouhá položka se zalomí do šířky oddílu. Seznam fokus nebere, šipky tak dál posouvají mapu. Bez souvislostí je oddíl skrytý. Oddíl kontejner nerozšiřuje, šířku si nárokuje
 * jako karty pluginů.
 */
public class JSouvisi extends JPanel {

	private static final long serialVersionUID = 1L;

	/** Nejvýš tolik řádků seznamu najednou, delší seznam se posouvá. */
	static final int MAX_RADKU = 6;
	/** Dlouhá položka seznamu (název prodejního místa s adresou) se zalomí nejvýš na tolik řádků. */
	static final int RADKU_POLOZKY = 5;
	static final String PRIPONA_SKRYTEHO = FormatKesoidu.PRIPONA_SKRYTEHO;
	/** Šířka oddílu jako násobek velikosti písma, jako karty pluginů. */
	private static final float SIRKA_V_ZNACICH = 25f;

	private final Consumer<Kesoid> prechod;
	private final JLabel jNadpis = new JLabel("Souvisí");
	private final Box jSkupiny = Box.createVerticalBox();
	/** Šířka rohu mapy, do které se oddíl má vejít. */
	private int nejvetsiSirka = Integer.MAX_VALUE;

	/** Řádek seznamu: kešoid, jeho text, ikona (null bez ikon) a tooltip, spočítané jednou při naplnění. */
	record Radek(Kesoid kesoid, String text, boolean viditelny, Icon ikona, String tooltip) {
		@Override
		public String toString() {
			return text;
		}
	}

	/** @param prechod co udělat po vybrání souvisejícího kešoidu (vystředit na něj mapu) */
	public JSouvisi(final Consumer<Kesoid> prechod) {
		this.prechod = prechod;
		setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
		setAlignmentX(Component.CENTER_ALIGNMENT);
		setOpaque(false);
		jNadpis.setFont(jNadpis.getFont().deriveFont(Font.BOLD));
		jNadpis.setAlignmentX(Component.LEFT_ALIGNMENT);
		jSkupiny.setAlignmentX(Component.LEFT_ALIGNMENT);
		add(jNadpis);
		add(jSkupiny);
		setVisible(false);
	}

	/**
	 * Naplní oddíl souvisejícími s kešoidem.
	 *
	 * @param ikony
	 *            ikony kešoidů, null bez ikon
	 * @param viditelny
	 *            zda kešoid prošel filtrem
	 */
	public void napln(final Kesoid k, final Souvislosti s, final IkonBag ikony, final Predicate<Kesoid> viditelny) {
		jSkupiny.removeAll();
		final List<Souvisejici> skupiny = k == null ? List.of() : s.souvisejici(k);
		for (final Souvisejici g : skupiny) {
			final JLabel nadpis = new JLabel(g.nadpis() + " (" + g.souvislosti().size() + "):");
			nadpis.setFont(nadpis.getFont().deriveFont(Font.PLAIN));
			nadpis.setAlignmentX(Component.LEFT_ALIGNMENT);
			jSkupiny.add(nadpis);
			jSkupiny.add(seznam(g, ikony, viditelny));
		}
		setVisible(!skupiny.isEmpty());
		revalidate();
		repaint();
	}

	private JComponent seznam(final Souvisejici g, final IkonBag ikony, final Predicate<Kesoid> viditelny) {
		final List<Radek> radky = new java.util.ArrayList<>();
		// Pořadí má seřazený typ u druhého konce (dobrodružství vypisuje zastávky), stejně jako řazení v Souvislosti.
		final boolean sPoradim = g.typ().serazena() && !g.prvniKonec();
		for (final Souvislost sv : g.souvislosti()) {
			final Kesoid p = g.prvniKonec() ? sv.druhy() : sv.prvni();
			final boolean vid = viditelny.test(p);
			final Wpt hlavni = p.getMainWpt();
			final Icon ikona = ikony == null || hlavni == null ? null : ikony.seekIkon(hlavni.getGenotyp());
			radky.add(new Radek(p, FormatKesoidu.souvisejici(p, sPoradim ? sv.poradi() : null, FormatKesoidu.popisStavu(p), vid), vid, ikona,
					hlavni == null ? null : hlavni.textToolTipu()));
		}
		final DefaultListModel<Radek> model = new DefaultListModel<>();
		final JList<Radek> list = new JList<>(model) {
			private static final long serialVersionUID = 1L;

			/**
			 * Výška podle skutečných řádků: JList počítá viditelné řádky z výšky prvního, a když je první na jeden řádek a další zalomené, seznam by se posouval
			 * i při pár položkách.
			 */
			@Override
			public Dimension getPreferredScrollableViewportSize() {
				final Dimension d = super.getPreferredScrollableViewportSize();
				final int n = Math.min(getModel().getSize(), getVisibleRowCount());
				final Rectangle r = n > 0 ? getCellBounds(0, n - 1) : null;
				if (r != null) {
					d.height = r.y + r.height + getInsets().bottom;
				}
				return d;
			}
		};
		list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
		// Seznam v detailu nebere fokus: šipky posouvají mapu (PosouvejSipkamiAction) a přechod je jen klikem.
		list.setFocusable(false);
		list.setVisibleRowCount(Math.min(radky.size(), MAX_RADKU));
		final DefaultListCellRenderer renderer = new DefaultListCellRenderer() {
			private static final long serialVersionUID = 1L;

			@Override
			public Component getListCellRendererComponent(final JList<?> l, final Object value, final int index, final boolean isSelected, final boolean cellHasFocus) {
				super.getListCellRendererComponent(l, value, index, isSelected, cellHasFocus);
				final Radek r = (Radek) value;
				setIcon(r.ikona());
				setToolTipText(r.tooltip());
				return this;
			}
		};
		list.setCellRenderer(renderer);
		final JScrollPane scroll = new JScrollPane(list, ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED, ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
		scroll.setAlignmentX(Component.LEFT_ALIGNMENT);
		// Karta detailu se posouvá v obalu; kolečko nad seznamem, který nemá co posouvat, posune ji.
		JRolovaciRoh.predavejKolecko(scroll);

		// Dlouhý řádek (prodejní místo s adresou) se zalomí do šířky oddílu, jinak by se konec usekl.
		final int sirkaTextu = sirka() - sirkaOkraju(scroll) - sirkaOkraju(list) - sirkaOkraju(renderer)
				- (radky.size() > MAX_RADKU ? scroll.getVerticalScrollBar().getPreferredSize().width : 0);
		final FontMetrics fm = list.getFontMetrics(list.getFont());
		for (final Radek r : radky) {
			final int sirka = sirkaTextu - (r.ikona() == null ? 0 : r.ikona().getIconWidth() + renderer.getIconTextGap());
			model.addElement(new Radek(r.kesoid(), ZalomeniTextu.zalomHtml(r.text(), fm, sirka, RADKU_POLOZKY), r.viditelny(), r.ikona(), r.tooltip()));
		}

		list.addMouseListener(new MouseAdapter() {
			@Override
			public void mouseClicked(final MouseEvent e) {
				if (!SwingUtilities.isLeftMouseButton(e)) {
					return;
				}
				final int i = list.locationToIndex(e.getPoint());
				// Kešoid bez hlavního waypointu nemá kam vystředit.
				if (i >= 0 && list.getCellBounds(i, i).contains(e.getPoint()) && model.get(i).kesoid().getMainWpt() != null) {
					prechod.accept(model.get(i).kesoid());
				}
			}
		});
		return scroll;
	}

	private static int sirkaOkraju(final JComponent c) {
		final Insets i = c.getInsets();
		return i.left + i.right;
	}

	/** Šířka oddílu: {@link #SIRKA_V_ZNACICH} násobků velikosti písma, v úzkém rohu mapy nejvýš šířka rohu. */
	int sirka() {
		return Math.min(Math.round(getFont().getSize2D() * SIRKA_V_ZNACICH), nejvetsiSirka);
	}

	/** Nastaví šířku, do které se oddíl má vejít; projeví se při dalším {@link #napln}. */
	public void setNejvetsiSirka(final int sirka) {
		nejvetsiSirka = sirka;
	}

	@Override
	public Dimension getPreferredSize() {
		final Dimension d = super.getPreferredSize();
		d.width = Math.min(d.width, sirka());
		return d;
	}

	@Override
	public Dimension getMinimumSize() {
		final Dimension d = super.getMinimumSize();
		d.width = Math.min(d.width, sirka());
		return d;
	}

	/** Roztáhne se na šířku kontejneru, aby byl zarovnaný vlevo s ostatními řádky. */
	@Override
	public Dimension getMaximumSize() {
		final Dimension d = super.getMaximumSize();
		d.width = Integer.MAX_VALUE;
		return d;
	}

	/** Seznamy skupin v pořadí (testy). */
	@SuppressWarnings("unchecked")
	List<JList<Radek>> seznamy() {
		final java.util.ArrayList<JList<Radek>> vysledek = new java.util.ArrayList<>();
		for (final Component c : jSkupiny.getComponents()) {
			if (c instanceof final JScrollPane sp) {
				vysledek.add((JList<Radek>) sp.getViewport().getView());
			}
		}
		return vysledek;
	}

	/** Nadpisy skupin v pořadí (testy). */
	List<String> nadpisy() {
		final java.util.ArrayList<String> vysledek = new java.util.ArrayList<>();
		for (final Component c : jSkupiny.getComponents()) {
			if (c instanceof final JLabel l) {
				vysledek.add(l.getText());
			}
		}
		return vysledek;
	}
}
