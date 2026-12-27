package cz.geokuk.plugins.kesoid.kind.photo;

import java.awt.*;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.ResolverStyle;
import java.util.*;
import java.util.List;

import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.tree.*;

import cz.geokuk.core.coord.VyrezModel;
import cz.geokuk.core.coordinates.MouRect;
import cz.geokuk.plugins.kesoid.Tecky;
import cz.geokuk.plugins.kesoid.VzhledZdroje;
import cz.geokuk.plugins.kesoid.filtr.FilterDefinitionChangedEvent;
import cz.geokuk.plugins.kesoid.mvc.KeskyNactenyEvent;
import cz.geokuk.plugins.kesoid.mvc.KesoidModel;

/** Výběr zobrazených fotek podle data pořízení a složek; změna se na mapě projeví hned. */
public class JFiltrFotek extends JPanel {

	private static final long serialVersionUID = 1L;
	private static final DateTimeFormatter DATUM = DateTimeFormatter.ofPattern("d.M.uuuu").withResolverStyle(ResolverStyle.STRICT);
	private static final DateTimeFormatter DATUM_UI = DateTimeFormatter.ofPattern("d. M. uuuu");

	final JTextField jOd = new JTextField(10);
	final JTextField jDo = new JTextField(10);
	final JTree jSlozky = new JTree(new DefaultMutableTreeNode());
	final JLabel jStav = new JLabel(" ");
	final JButton jVse = new JButton("Všechny fotky");
	final JButton jNaMape = new JButton("Ukázat na mapě");

	private KesoidModel kesoidModel;
	private VyrezModel vyrezModel;
	private List<Photo> fotky = List.of();
	/** Fotky podle složky, ve které přímo leží; čtvereček složky má jejich vzhled na mapě. */
	private Map<String, List<Photo>> poSlozkach = Map.of();
	/** Pole se plní z filtru, ne od uživatele. */
	private boolean plnim;

	JFiltrFotek() {
		super(new BorderLayout(5, 5));
		setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));

		final JPanel datum = new JPanel(new FlowLayout(FlowLayout.LEADING, 5, 0));
		pridejPole(datum, "Pořízeno od:", jOd);
		pridejPole(datum, "do:", jDo);
		add(datum, BorderLayout.NORTH);

		jSlozky.setCellRenderer(new Vzhled());
		jSlozky.getSelectionModel().setSelectionMode(TreeSelectionModel.DISCONTIGUOUS_TREE_SELECTION);
		jSlozky.setToolTipText("Zobrazí fotky z vybraných složek i jejich podsložek. Víc složek vyberete s klávesou Ctrl.");
		jSlozky.getSelectionModel().addTreeSelectionListener(e -> pouzij());
		final JScrollPane posuv = new JScrollPane(jSlozky);
		posuv.setPreferredSize(new Dimension(420, 320));
		add(posuv, BorderLayout.CENTER);

		final JPanel dole = new JPanel(new BorderLayout(5, 5));
		dole.add(jStav, BorderLayout.NORTH);
		final JPanel tlacitka = new JPanel(new FlowLayout(FlowLayout.LEADING, 5, 0));
		tlacitka.add(jVse);
		tlacitka.add(jNaMape);
		dole.add(tlacitka, BorderLayout.CENTER);
		add(dole, BorderLayout.SOUTH);

		jVse.setToolTipText("Zruší omezení data i složek.");
		jVse.addActionListener(e -> kesoidModel.setFiltrFotek(null));
		jNaMape.setToolTipText("Zobrazí měřítko a výřez mapy tak, aby na mapě byly všechny vyhovující fotky.");
		jNaMape.addActionListener(e -> ukazNaMape());
	}

	/** Složka s vlastními fotkami má před názvem barvu, kterou mají její ikony na mapě. */
	private class Vzhled extends DefaultTreeCellRenderer {
		private static final long serialVersionUID = 1L;

		Vzhled() {
			setLeafIcon(getDefaultClosedIcon());
		}

		@Override
		public Component getTreeCellRendererComponent(final JTree strom, final Object uzel, final boolean vybrany, final boolean rozbaleny, final boolean list, final int radek,
				final boolean fokus) {
			super.getTreeCellRendererComponent(strom, uzel, vybrany, rozbaleny, list, radek, fokus);
			final VzhledZdroje vzhled = ((DefaultMutableTreeNode) uzel).getUserObject() instanceof final SlozkaVeStromu s ? vzhledSlozky(s.cesta()) : null;
			if (vzhled != null) {
				setIcon(new Ctverecek(vzhled));
			}
			return this;
		}
	}

	/** Vzhled, který mají na mapě všechny fotky přímo ve složce; null, když ho nemají nebo se liší. Čte se při kreslení, vzhled se mění i bez nového načtení. */
	VzhledZdroje vzhledSlozky(final String slozka) {
		final List<Photo> vSlozce = poSlozkach.getOrDefault(slozka, List.of());
		if (vSlozce.isEmpty()) {
			return null;
		}
		final VzhledZdroje vzhled = vSlozce.get(0).getVzhledSkupiny();
		return vSlozce.stream().allMatch(f -> Objects.equals(vzhled, f.getVzhledSkupiny())) ? vzhled : null;
	}

	/** Stejný čtvereček jako fotky složky na mapě v režimu teček. */
	record Ctverecek(VzhledZdroje vzhled) implements Icon {
		private static final int STRANA = 14;

		@Override
		public void paintIcon(final Component c, final Graphics g, final int x, final int y) {
			Tecky.kresliCtverecek(g, vzhled, new Point(x + STRANA / 2, y + STRANA / 2), STRANA - 2);
		}

		@Override
		public int getIconWidth() {
			return STRANA;
		}

		@Override
		public int getIconHeight() {
			return STRANA;
		}
	}

	private void pridejPole(final JPanel panel, final String popis, final JTextField pole) {
		final JLabel label = new JLabel(popis);
		label.setLabelFor(pole);
		pole.setToolTipText("Datum, například 24. 12. 2026. Prázdné pole neomezuje.");
		pole.getDocument().addDocumentListener(new DocumentListener() {
			@Override
			public void insertUpdate(final DocumentEvent e) {
				pouzij();
			}

			@Override
			public void removeUpdate(final DocumentEvent e) {
				pouzij();
			}

			@Override
			public void changedUpdate(final DocumentEvent e) {}
		});
		panel.add(label);
		panel.add(pole);
	}

	public void inject(final KesoidModel kesoidModel) {
		this.kesoidModel = kesoidModel;
		vyplnDatum(filtr());
	}

	public void inject(final VyrezModel vyrezModel) {
		this.vyrezModel = vyrezModel;
	}

	public void onEvent(final KeskyNactenyEvent event) {
		fotky = BarvySlozek.fotky(event.getVsechny());
		poSlozkach = fotky.stream().collect(java.util.stream.Collectors.groupingBy(Photo::slozka));
		final DefaultMutableTreeNode koren = new DefaultMutableTreeNode("Všechny fotky (" + fotky.size() + ")");
		SlozkaVeStromu.strom(fotky).forEach(s -> koren.add(uzel(s)));
		plnim = true;
		try {
			jSlozky.setModel(new DefaultTreeModel(koren));
			rozbalHorni(koren);
			vyberSlozky(filtr().slozky());
		} finally {
			plnim = false;
		}
		// Vybraná složka už nemusí existovat.
		pouzij();
	}

	public void onEvent(final FilterDefinitionChangedEvent event) {
		final FiltrFotek filtr = filtr();
		if (filtr.equals(zPoli())) {
			return;
		}
		plnim = true;
		try {
			vyberSlozky(filtr.slozky());
		} finally {
			plnim = false;
		}
		vyplnDatum(filtr);
		ukazStav(filtr);
	}

	private void vyplnDatum(final FiltrFotek filtr) {
		plnim = true;
		try {
			jOd.setText(text(filtr.odDne()));
			jDo.setText(text(filtr.doDne()));
		} finally {
			plnim = false;
		}
	}

	private FiltrFotek filtr() {
		return kesoidModel.getFiltrFotek() instanceof final FiltrFotek f ? f : FiltrFotek.VSE;
	}

	private void pouzij() {
		if (plnim || kesoidModel == null) {
			return;
		}
		final FiltrFotek filtr = zPoli();
		if (filtr == null) {
			jStav.setText("Datum zapište jako 24. 12. 2026.");
			return;
		}
		if (!filtr.equals(filtr())) {
			kesoidModel.setFiltrFotek(filtr.equals(FiltrFotek.VSE) ? null : filtr);
		}
		ukazStav(filtr);
	}

	/** Filtr podle polí a výběru složek, null = datum nejde přečíst. */
	private FiltrFotek zPoli() {
		try {
			return new FiltrFotek(datum(jOd.getText()), datum(jDo.getText()), vybraneSlozky());
		} catch (final DateTimeException e) {
			return null;
		}
	}

	private static LocalDate datum(final String text) {
		final String bezMezer = text.replaceAll("\\s", "");
		return bezMezer.isEmpty() ? null : LocalDate.parse(bezMezer, DATUM);
	}

	private static String text(final LocalDate datum) {
		return datum == null ? "" : DATUM_UI.format(datum);
	}

	private void ukazStav(final FiltrFotek filtr) {
		final long vyhovuje = fotky.stream().filter(filtr).count();
		final long bezData = filtr.omezujeDatum() ? fotky.stream().filter(f -> f.denPorizeni() == null).count() : 0;
		jStav.setText("Vyhovuje " + vyhovuje + " z " + fotky.size() + " fotek" + (bezData == 0 ? "" : ", bez data pořízení " + bezData));
		jNaMape.setEnabled(vyhovuje > 0);
	}

	private void ukazNaMape() {
		final MouRect oblast = new MouRect();
		fotky.stream().filter(filtr()).forEach(f -> oblast.add(f.getMainWpt().getWgs().toMou()));
		oblast.resize(1.2);
		vyrezModel.zoomTo(oblast);
	}

	private static DefaultMutableTreeNode uzel(final SlozkaVeStromu slozka) {
		final DefaultMutableTreeNode uzel = new DefaultMutableTreeNode(slozka);
		slozka.podslozky().forEach(s -> uzel.add(uzel(s)));
		return uzel;
	}

	private void rozbalHorni(final DefaultMutableTreeNode koren) {
		Collections.list(koren.children()).forEach(u -> jSlozky.expandPath(new TreePath(((DefaultMutableTreeNode) u).getPath())));
	}

	/** Vybraný kořen znamená všechny složky, tedy bez omezení. */
	private Set<String> vybraneSlozky() {
		final Set<String> slozky = new HashSet<>();
		final TreePath[] vyber = jSlozky.getSelectionPaths();
		for (final TreePath p : vyber == null ? new TreePath[0] : vyber) {
			if (!(((DefaultMutableTreeNode) p.getLastPathComponent()).getUserObject() instanceof final SlozkaVeStromu s)) {
				return Set.of();
			}
			slozky.add(s.cesta());
		}
		return Set.copyOf(slozky);
	}

	private void vyberSlozky(final Set<String> slozky) {
		final List<TreePath> vyber = new ArrayList<>();
		for (final TreeNode u : Collections.list(((DefaultMutableTreeNode) jSlozky.getModel().getRoot()).preorderEnumeration())) {
			if (((DefaultMutableTreeNode) u).getUserObject() instanceof final SlozkaVeStromu s && slozky.contains(s.cesta())) {
				vyber.add(new TreePath(((DefaultMutableTreeNode) u).getPath()));
			}
		}
		jSlozky.setSelectionPaths(vyber.toArray(new TreePath[0]));
	}
}
