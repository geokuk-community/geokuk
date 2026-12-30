package cz.geokuk.plugins.kesoid.kind.photo;

import java.awt.*;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;

import cz.geokuk.core.program.JJedenSouborPanel;
import cz.geokuk.core.program.JPrehledSouboru;
import cz.geokuk.core.program.ZalozkaUmisteniSouboru;
import cz.geokuk.plugins.kesoid.VzhledZdroje;
import cz.geokuk.plugins.kesoid.VzhledZdroje.Vzor;
import cz.geokuk.plugins.kesoid.importek.*;
import cz.geokuk.plugins.kesoid.mvc.KesoidUmisteniSouboru;
import cz.geokuk.plugins.kesoid.mvc.ZkratkyZdroju;
import cz.geokuk.util.file.Filex;

/**
 * Záložka Fotky v Umístění souborů: tabulka zdrojů fotek (až {@value ZdrojFotek#NEJVIC}) a pod ní podrobnosti vybraného zdroje. Fotka, kterou přijme víc zdrojů,
 * patří prvnímu zapnutému v pořadí tabulky.
 */
public class JZdrojeFotek extends JPanel implements ZalozkaUmisteniSouboru<KesoidUmisteniSouboru> {

	public static final ZalozkaUmisteniSouboru.Tvurce<KesoidUmisteniSouboru> TVURCE = JZdrojeFotek::new;

	/** Barvy, ze kterých se skládá vzhled zdroje; vlajky palety jsou z nich. */
	static final List<Integer> BARVY = List.of(VzhledZdroje.ORANZOVA, VzhledZdroje.PURPUROVA, VzhledZdroje.FIALOVA, VzhledZdroje.HNEDA, VzhledZdroje.RUZOVA,
			VzhledZdroje.CERNA);
	private static final String[] NAZVY_BAREV = { "oranžová", "purpurová", "fialová", "hnědá", "růžová", "černá" };
	private static final String[] NAZVY_VZORU = { "Plná barva", "Vlajka úhlopříčkou", "Vlajka svisle" };

	private static final long serialVersionUID = 1L;

	static final int SL_ZAPNUTO = 0;
	static final int SL_BARVA = 1;
	static final int SL_NAZEV = 2;
	static final int SL_SLOZKA = 3;
	static final int SL_JMENA = 4;
	static final int SL_VYLOUCENO = 5;

	/** Zdroje tak, jak je uživatel upravuje; do modelu se zapíší až uložením okna. V tabulce jde jen zapnout a vypnout, ostatní se upravuje v podrobnostech. */
	static final class Model extends AbstractTableModel {
		private static final long serialVersionUID = 1L;
		private final String[] sloupce = { "Zapnuto", "", "Název", "Složka", "Jména souborů", "Vyloučeno" };
		final List<ZdrojFotek> zdroje = new ArrayList<>();

		@Override
		public int getRowCount() {
			return zdroje.size();
		}

		@Override
		public int getColumnCount() {
			return sloupce.length;
		}

		@Override
		public String getColumnName(final int column) {
			return sloupce[column];
		}

		@Override
		public Class<?> getColumnClass(final int columnIndex) {
			return switch (columnIndex) {
				case SL_ZAPNUTO -> Boolean.class;
				case SL_BARVA -> VzhledZdroje.class;
				default -> String.class;
			};
		}

		@Override
		public boolean isCellEditable(final int rowIndex, final int columnIndex) {
			return columnIndex == SL_ZAPNUTO;
		}

		@Override
		public Object getValueAt(final int rowIndex, final int columnIndex) {
			final ZdrojFotek z = zdroje.get(rowIndex);
			return switch (columnIndex) {
				case SL_ZAPNUTO -> z.slozka() != null && z.slozka().isActive();
				case SL_BARVA -> ZdrojFotek.vzhled(zdroje, rowIndex);
				case SL_NAZEV -> z.nazev();
				case SL_SLOZKA -> z.koren() == null ? "" : z.koren().getPath();
				case SL_JMENA -> jmenaSouboru(z);
				default -> z.vynechaneSlozky().isEmpty() ? "–" : z.vynechaneSlozky().size() + " sl.";
			};
		}

		@Override
		public void setValueAt(final Object aValue, final int rowIndex, final int columnIndex) {
			if (columnIndex == SL_ZAPNUTO) {
				final ZdrojFotek z = zdroje.get(rowIndex);
				nastav(rowIndex, s(z, z.nazev(), slozka(z.koren(), (Boolean) aValue), z.zahrnout(), z.vyloucit(), z.vynechaneSlozky(), z.vzhled()));
			}
		}

		void nastav(final int radek, final ZdrojFotek z) {
			zdroje.set(radek, z);
			fireTableRowsUpdated(radek, radek);
		}

		/** @return index přidaného zdroje, -1, když je zdrojů nejvíc */
		int pridej(final File slozka) {
			final String id = ZdrojFotek.volneId(zdroje);
			if (id == null) {
				return -1;
			}
			zdroje.add(ZdrojFotek.novy(id, "", new Filex(slozka, false, true)));
			fireTableRowsInserted(zdroje.size() - 1, zdroje.size() - 1);
			return zdroje.size() - 1;
		}

		void odeber(final int radek) {
			zdroje.remove(radek);
			fireTableDataChanged();
		}

		/** Přesune zdroj o {@code o} řádků; pořadí rozhoduje, kam patří fotka, kterou přijme víc zdrojů. */
		boolean posun(final int radek, final int o) {
			final int cil = radek + o;
			if (radek < 0 || cil < 0 || cil >= zdroje.size()) {
				return false;
			}
			zdroje.add(cil, zdroje.remove(radek));
			fireTableDataChanged();
			return true;
		}
	}

	/** Masky a zúžené přípony zdroje pro tabulku: „všechny“, „jen IMG_*“, „kromě PXL_*“, „přípony jpeg“. */
	static String jmenaSouboru(final ZdrojFotek z) {
		final boolean vsechnyPripony = z.pripony().equals(PriponyFotek.VYCHOZI);
		if (z.zahrnout().isEmpty() && z.vyloucit().isEmpty() && vsechnyPripony) {
			return "všechny";
		}
		final List<String> casti = new ArrayList<>();
		if (!vsechnyPripony) {
			casti.add("přípony " + PriponyFotek.text(z.pripony()));
		}
		if (!z.zahrnout().isEmpty()) {
			casti.add("jen " + z.zahrnout());
		}
		if (!z.vyloucit().isEmpty()) {
			casti.add("kromě " + z.vyloucit());
		}
		return String.join(", ", casti);
	}

	private static ZdrojFotek s(final ZdrojFotek z, final String nazev, final Filex slozka, final String zahrnout, final String vyloucit, final List<File> vynechane,
			final VzhledZdroje vzhled) {
		return new ZdrojFotek(z.id(), nazev, slozka, z.pripony(), zahrnout, vyloucit, vynechane, z.vynechatNahledy(), vzhled);
	}

	private static Filex slozka(final File soubor, final boolean zapnuto) {
		return new Filex(soubor, false, zapnuto);
	}

	final Model model = new Model();
	final JTable tabulka = new JTable(model);
	private final JButton pridat = new JButton("Přidat zdroj…");
	private final JButton odebrat = new JButton("Odebrat");
	private final JButton nahoru = new JButton("Nahoru");
	private final JButton dolu = new JButton("Dolů");
	private final JLabel pocet = new JLabel();

	private final JLabel nadpisDetailu = new JLabel();
	final JTextField jNazev = new JTextField();
	final JTextField jSlozka = new JTextField();
	private final JButton jVybratSlozku = new JButton("Vybrat…");
	final JTextField jZahrnout = new JTextField();
	final JTextField jVyloucit = new JTextField();
	final JTextField jPripony = new JTextField();
	private final DefaultListModel<File> vynechaneModel = new DefaultListModel<>();
	private final JList<File> jVynechane = new JList<>(vynechaneModel);
	private final JButton jPridatVynechanou = new JButton("Přidat složku…");
	private final JButton jOdebratVynechanou = new JButton("Odebrat složku");
	final JCheckBox jNahledy = new JCheckBox("Vynechat skryté složky a složky náhledů (@eaDir, thumbnails.exfoto)");
	/** První barva vzhledu, vybraná je stisknutá. */
	final List<JToggleButton> jBarvy = new ArrayList<>();
	/** Vzory v pořadí {@link Vzor}. */
	final List<JToggleButton> jVzory = new ArrayList<>();
	/** Druhá barva vlajky. */
	final List<JToggleButton> jBarvy2 = new ArrayList<>();
	private final JComponent detail = new JPanel(new GridBagLayout());
	/** Model volby fotek k nálezu, v testech null. */
	private final transient FotkyKNalezuModel fotkyKNalezu;
	final JFotkyKNalezu jFotkyKNalezu = new JFotkyKNalezu();
	/** Plní se pole podrobností ze zdroje, jejich změna se do zdroje nezapisuje. */
	private boolean plnim;

	public JZdrojeFotek() {
		this(null);
	}

	JZdrojeFotek(final FotkyKNalezuModel fotkyKNalezu) {
		super(new BorderLayout(0, 8));
		this.fotkyKNalezu = fotkyKNalezu;
		setBorder(JPrehledSouboru.ramecekSekce(ZkratkyZdroju.nazevSeZkratkou(TypZdroje.FOTKY)));
		final JLabel uvod = new JLabel("<html>Složky, ze kterých se načítají fotky s polohou, i s podsložkami. Jedna složka může být ve víc zdrojích,"
				+ "<br>fotky pak rozdělí masky jmen souborů (třeba <tt>PXL_*</tt>). Fotka, kterou přijme víc zdrojů, patří prvnímu zapnutému.</html>");
		add(uvod, BorderLayout.NORTH);

		tabulka.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
		tabulka.setPreferredScrollableViewportSize(new Dimension(640, 130));
		tabulka.setFillsViewportHeight(true);
		tabulka.getColumnModel().getColumn(SL_ZAPNUTO).setMaxWidth(70);
		tabulka.getColumnModel().getColumn(SL_BARVA).setMaxWidth(24);
		tabulka.getColumnModel().getColumn(SL_VYLOUCENO).setMaxWidth(80);
		tabulka.setDefaultRenderer(VzhledZdroje.class, new DefaultTableCellRenderer() {
			private static final long serialVersionUID = 1L;

			@Override
			public Component getTableCellRendererComponent(final JTable table, final Object value, final boolean isSelected, final boolean hasFocus, final int row,
					final int column) {
				super.getTableCellRendererComponent(table, "", isSelected, hasFocus, row, column);
				setIcon(new JFiltrFotek.Ctverecek((VzhledZdroje) value));
				setHorizontalAlignment(CENTER);
				setToolTipText("Vzhled fotek zdroje na mapě");
				return this;
			}
		});

		final JPanel stred = new JPanel(new BorderLayout(0, 4));
		stred.add(new JScrollPane(tabulka), BorderLayout.CENTER);
		final Box tlacitka = Box.createHorizontalBox();
		for (final JButton b : new JButton[] { pridat, odebrat, nahoru, dolu }) {
			tlacitka.add(b);
			tlacitka.add(Box.createHorizontalStrut(4));
		}
		tlacitka.add(Box.createHorizontalGlue());
		tlacitka.add(pocet);
		stred.add(tlacitka, BorderLayout.SOUTH);
		add(stred, BorderLayout.CENTER);

		postavDetail();
		final JPanel jih = new JPanel(new BorderLayout(0, 4));
		jih.add(detail, BorderLayout.CENTER);
		jih.add(jFotkyKNalezu, BorderLayout.SOUTH);
		add(jih, BorderLayout.SOUTH);
		zapojUdalosti();
		aktualizujDetail();
	}

	private void postavDetail() {
		final GridBagConstraints c = new GridBagConstraints();
		c.insets = new Insets(2, 4, 2, 4);
		c.anchor = GridBagConstraints.WEST;
		c.fill = GridBagConstraints.HORIZONTAL;
		c.gridx = 0;
		c.gridy = 0;
		c.gridwidth = 3;
		nadpisDetailu.setFont(nadpisDetailu.getFont().deriveFont(Font.BOLD));
		detail.add(nadpisDetailu, c);
		jSlozka.setToolTipText("Složka zdroje; prochází se i s podsložkami.");
		jZahrnout.setToolTipText("Masky jmen souborů, které se načtou, oddělené mezerou (IMG_* DSC*); mezeru ve jménu nahraďte otazníkem (WhatsApp?Image*); prázdné = všechny.");
		jVyloucit.setToolTipText("Masky jmen souborů, které se nenačtou (PXL_*).");
		jPripony.setToolTipText("Které soubory se ze složky načtou; přípony oddělte mezerou.");
		jVynechane.setToolTipText("Podsložky, které se neprocházejí, ani jejich podsložky.");
		jVynechane.setVisibleRowCount(3);
		jNahledy.setToolTipText("Skryté složky a složky náhledů jiných programů obsahují kopie fotek bez polohy.");
		final JButton vychozi = new JButton("Výchozí");
		vychozi.setToolTipText("Všechny přípony, ze kterých program umí přečíst polohu.");
		vychozi.addActionListener(e -> jPripony.setText(PriponyFotek.text(PriponyFotek.VYCHOZI)));

		radek(c, 1, "Název", jNazev, null);
		radek(c, 2, "Složka", jSlozka, jVybratSlozku);
		radek(c, 3, "Jen soubory", jZahrnout, null);
		radek(c, 4, "Kromě souborů", jVyloucit, null);
		final JPanel tlacitkaVynechanych = new JPanel(new GridLayout(2, 1, 0, 2));
		tlacitkaVynechanych.add(jPridatVynechanou);
		tlacitkaVynechanych.add(jOdebratVynechanou);
		radek(c, 5, "Vyloučené podsložky", new JScrollPane(jVynechane), tlacitkaVynechanych);
		radek(c, 6, "Barva", tlacitkaBarev(jBarvy, "Barva fotek zdroje na mapě", (v, barva) -> new VzhledZdroje(barva, v.barva2(), v.vzor())), null);
		final JPanel vzory = new JPanel(new FlowLayout(FlowLayout.LEFT, 3, 0));
		final ButtonGroup skupinaVzoru = new ButtonGroup();
		for (final Vzor vzor : Vzor.values()) {
			final JToggleButton b = new JToggleButton();
			b.setMargin(new Insets(2, 2, 2, 2));
			b.setToolTipText(NAZVY_VZORU[vzor.ordinal()] + "; vlajka je vidět od " + VzhledZdroje.VZOR_OD_PRUMERU + " px.");
			b.addActionListener(e -> zmenVzhled(v -> new VzhledZdroje(v.barva(), v.jeVlajka() ? v.barva2() : druhaBarva(v.barva()), vzor)));
			skupinaVzoru.add(b);
			jVzory.add(b);
			vzory.add(b);
		}
		radek(c, 7, "Vzor", vzory, null);
		radek(c, 8, "Druhá barva", tlacitkaBarev(jBarvy2, "Druhá barva vlajky", (v, barva) -> new VzhledZdroje(v.barva(), barva, v.vzor())), null);
		radek(c, 9, "Přípony", jPripony, vychozi);
		c.gridx = 1;
		c.gridy = 10;
		c.gridwidth = 2;
		detail.add(jNahledy, c);
	}

	private JPanel tlacitkaBarev(final List<JToggleButton> tlacitka, final String popis, final java.util.function.BiFunction<VzhledZdroje, Integer, VzhledZdroje> zmena) {
		final JPanel panel = new JPanel(new FlowLayout(FlowLayout.LEFT, 3, 0));
		final ButtonGroup skupina = new ButtonGroup();
		for (int i = 0; i < BARVY.size(); i++) {
			final int barva = BARVY.get(i);
			final JToggleButton b = new JToggleButton(new JFiltrFotek.Ctverecek(VzhledZdroje.plny(barva)));
			b.setMargin(new Insets(2, 2, 2, 2));
			b.setToolTipText(popis + ": " + NAZVY_BAREV[i]);
			b.addActionListener(e -> zmenVzhled(v -> zmena.apply(v, barva)));
			skupina.add(b);
			tlacitka.add(b);
			panel.add(b);
		}
		return panel;
	}

	/** Druhá barva nové vlajky: černá, u černé oranžová. */
	static int druhaBarva(final int prvni) {
		return prvni == VzhledZdroje.CERNA ? VzhledZdroje.ORANZOVA : VzhledZdroje.CERNA;
	}

	private void zmenVzhled(final java.util.function.UnaryOperator<VzhledZdroje> zmena) {
		final ZdrojFotek z = vybrany();
		if (z != null && !plnim) {
			zmen(z.sVzhledem(zmena.apply(ZdrojFotek.vzhled(model.zdroje, tabulka.getSelectedRow()))));
			aktualizujDetail();
		}
	}

	private void radek(final GridBagConstraints c, final int y, final String popis, final JComponent pole, final JComponent tlacitko) {
		c.gridy = y;
		c.gridwidth = 1;
		c.gridx = 0;
		c.weightx = 0;
		final JLabel label = new JLabel(popis);
		label.setLabelFor(pole);
		detail.add(label, c);
		c.gridx = 1;
		c.weightx = 1;
		detail.add(pole, c);
		if (tlacitko != null) {
			c.gridx = 2;
			c.weightx = 0;
			detail.add(tlacitko, c);
		}
	}

	private void zapojUdalosti() {
		tabulka.getSelectionModel().addListSelectionListener(e -> {
			if (!e.getValueIsAdjusting()) {
				aktualizujDetail();
			}
		});
		model.addTableModelListener(e -> aktualizujTlacitka());
		pridat.addActionListener(e -> {
			final File slozka = vyberSlozku(null);
			if (slozka != null) {
				vyber(model.pridej(slozka));
			}
		});
		odebrat.addActionListener(e -> {
			final int r = tabulka.getSelectedRow();
			if (r >= 0) {
				model.odeber(r);
				vyber(Math.min(r, model.getRowCount() - 1));
			}
		});
		nahoru.addActionListener(e -> posun(-1));
		dolu.addActionListener(e -> posun(1));
		jVybratSlozku.addActionListener(e -> {
			final ZdrojFotek z = vybrany();
			final File slozka = z == null ? null : vyberSlozku(z.koren());
			if (slozka != null) {
				jSlozka.setText(slozka.getPath());
			}
		});
		jNazev.getDocument().addDocumentListener(priZmene(z -> s(z, jNazev.getText(), z.slozka(), z.zahrnout(), z.vyloucit(), z.vynechaneSlozky(), z.vzhled())));
		jSlozka.getDocument().addDocumentListener(priZmene(z -> {
			final String text = jSlozka.getText().trim();
			return s(z, z.nazev(), text.isEmpty() ? null : slozka(new File(text), z.slozka() == null || z.slozka().isActive()), z.zahrnout(), z.vyloucit(),
					z.vynechaneSlozky(), z.vzhled());
		}));
		jZahrnout.getDocument().addDocumentListener(priZmene(z -> s(z, z.nazev(), z.slozka(), jZahrnout.getText(), z.vyloucit(), z.vynechaneSlozky(), z.vzhled())));
		jVyloucit.getDocument().addDocumentListener(priZmene(z -> s(z, z.nazev(), z.slozka(), z.zahrnout(), jVyloucit.getText(), z.vynechaneSlozky(), z.vzhled())));
		jPripony.getDocument().addDocumentListener(priZmene(z -> new ZdrojFotek(z.id(), z.nazev(), z.slozka(), PriponyFotek.rozeber(jPripony.getText()), z.zahrnout(),
				z.vyloucit(), z.vynechaneSlozky(), z.vynechatNahledy(), z.vzhled())));
		jNahledy.addActionListener(e -> {
			final ZdrojFotek z = vybrany();
			if (z != null) {
				zmen(new ZdrojFotek(z.id(), z.nazev(), z.slozka(), z.pripony(), z.zahrnout(), z.vyloucit(), z.vynechaneSlozky(), jNahledy.isSelected(), z.vzhled()));
			}
		});
		jPridatVynechanou.addActionListener(e -> {
			final ZdrojFotek z = vybrany();
			final File slozka = z == null ? null : vyberSlozku(z.koren());
			if (slozka != null && !z.vynechaneSlozky().contains(slozka)) {
				final List<File> vynechane = new ArrayList<>(z.vynechaneSlozky());
				vynechane.add(slozka);
				zmen(s(z, z.nazev(), z.slozka(), z.zahrnout(), z.vyloucit(), vynechane, z.vzhled()));
				aktualizujDetail();
			}
		});
		jOdebratVynechanou.addActionListener(e -> {
			final ZdrojFotek z = vybrany();
			final File slozka = jVynechane.getSelectedValue();
			if (z != null && slozka != null) {
				final List<File> vynechane = new ArrayList<>(z.vynechaneSlozky());
				vynechane.remove(slozka);
				zmen(s(z, z.nazev(), z.slozka(), z.zahrnout(), z.vyloucit(), vynechane, z.vzhled()));
				aktualizujDetail();
			}
		});
	}

	private DocumentListener priZmene(final java.util.function.UnaryOperator<ZdrojFotek> zmena) {
		return new DocumentListener() {
			@Override
			public void insertUpdate(final DocumentEvent e) {
				zmeneno();
			}

			@Override
			public void removeUpdate(final DocumentEvent e) {
				zmeneno();
			}

			@Override
			public void changedUpdate(final DocumentEvent e) {
				zmeneno();
			}

			private void zmeneno() {
				final ZdrojFotek z = vybrany();
				if (!plnim && z != null) {
					zmen(zmena.apply(z));
				}
			}
		};
	}

	private void posun(final int o) {
		final int r = tabulka.getSelectedRow();
		if (model.posun(r, o)) {
			vyber(r + o);
		}
	}

	private void vyber(final int radek) {
		if (radek >= 0) {
			tabulka.getSelectionModel().setSelectionInterval(radek, radek);
		} else {
			tabulka.clearSelection();
		}
		aktualizujDetail();
	}

	private ZdrojFotek vybrany() {
		final int r = tabulka.getSelectedRow();
		return r < 0 || r >= model.zdroje.size() ? null : model.zdroje.get(r);
	}

	private void zmen(final ZdrojFotek z) {
		final int r = tabulka.getSelectedRow();
		if (r >= 0) {
			model.nastav(r, z);
			nadpisDetailu.setText("Vybraný zdroj: " + z.popis());
		}
	}

	private File vyberSlozku(final File vychozi) {
		final JFileChooser vyber = new JFileChooser(vychozi);
		vyber.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
		return vyber.showOpenDialog(this) == JFileChooser.APPROVE_OPTION ? vyber.getSelectedFile() : null;
	}

	private void aktualizujDetail() {
		final ZdrojFotek z = vybrany();
		plnim = true;
		try {
			nadpisDetailu.setText(z == null ? "Vyberte zdroj v tabulce" : "Vybraný zdroj: " + z.popis());
			jNazev.setText(z == null ? "" : z.nazev());
			jSlozka.setText(z == null || z.koren() == null ? "" : z.koren().getPath());
			jZahrnout.setText(z == null ? "" : z.zahrnout());
			jVyloucit.setText(z == null ? "" : z.vyloucit());
			jPripony.setText(z == null ? "" : PriponyFotek.text(z.pripony()));
			vynechaneModel.clear();
			if (z != null) {
				z.vynechaneSlozky().forEach(vynechaneModel::addElement);
			}
			jNahledy.setSelected(z == null || z.vynechatNahledy());
			final VzhledZdroje vzhled = z == null ? null : ZdrojFotek.vzhled(model.zdroje, tabulka.getSelectedRow());
			for (int i = 0; i < BARVY.size(); i++) {
				jBarvy.get(i).setSelected(vzhled != null && vzhled.barva() == BARVY.get(i));
				jBarvy2.get(i).setSelected(vzhled != null && vzhled.jeVlajka() && vzhled.barva2() == BARVY.get(i));
			}
			for (final Vzor vzor : Vzor.values()) {
				final JToggleButton b = jVzory.get(vzor.ordinal());
				b.setSelected(vzhled != null && vzhled.vzor() == vzor);
				final int prvni = vzhled == null ? VzhledZdroje.ORANZOVA : vzhled.barva();
				b.setIcon(new JFiltrFotek.Ctverecek(new VzhledZdroje(prvni, vzhled != null && vzhled.jeVlajka() ? vzhled.barva2() : druhaBarva(prvni), vzor)));
			}
		} finally {
			plnim = false;
		}
		for (final JComponent k : new JComponent[] { jNazev, jSlozka, jVybratSlozku, jZahrnout, jVyloucit, jPripony, jVynechane, jPridatVynechanou, jOdebratVynechanou,
				jNahledy }) {
			k.setEnabled(z != null);
		}
		jBarvy.forEach(b -> b.setEnabled(z != null));
		jVzory.forEach(b -> b.setEnabled(z != null));
		final boolean vlajka = z != null && ZdrojFotek.vzhled(model.zdroje, tabulka.getSelectedRow()).jeVlajka();
		jBarvy2.forEach(b -> b.setEnabled(vlajka));
		aktualizujTlacitka();
	}

	private void aktualizujTlacitka() {
		final int r = tabulka.getSelectedRow();
		pridat.setEnabled(model.getRowCount() < ZdrojFotek.NEJVIC);
		odebrat.setEnabled(r >= 0);
		nahoru.setEnabled(r > 0);
		dolu.setEnabled(r >= 0 && r < model.getRowCount() - 1);
		pocet.setText(model.getRowCount() + " z " + ZdrojFotek.NEJVIC + " zdrojů");
	}

	public void setZdroje(final List<ZdrojFotek> zdroje) {
		final int r = tabulka.getSelectedRow();
		model.zdroje.clear();
		model.zdroje.addAll(zdroje);
		model.fireTableDataChanged();
		vyber(model.getRowCount() == 0 ? -1 : Math.max(0, Math.min(r, model.getRowCount() - 1)));
	}

	public List<ZdrojFotek> getZdroje() {
		if (tabulka.isEditing()) {
			tabulka.getCellEditor().stopCellEditing();
		}
		return List.copyOf(model.zdroje);
	}

	/**
	 * Chyby, které uložení nedovolí: neznámé přípony, chybějící nebo nedostupná složka zapnutého zdroje a vynechaná složka mimo složku zdroje. Sahá na disk, nevolat z
	 * EDT.
	 */
	static List<String> chyby(final List<ZdrojFotek> zdroje) throws JPrehledSouboru.YNejdeTo {
		final List<String> chyby = new ArrayList<>();
		for (final ZdrojFotek z : zdroje) {
			final String jmeno = "Zdroj fotek „" + z.popis() + "“";
			final Set<String> nezname = PriponyFotek.nezname(z.pripony());
			if (!nezname.isEmpty()) {
				chyby.add(jmeno + ": fotky s příponou " + String.join(", ", nezname) + " program neumí přečíst.");
			}
			if (z.koren() == null) {
				chyby.add(jmeno + ": chybí složka.");
				continue;
			}
			if (!z.maPlatnouCestu()) {
				chyby.add(jmeno + ": cesta ke složce nebo k vynechané složce není platná. Opravte ji.");
				continue;
			}
			for (final File v : z.vynechaneSlozky()) {
				if (!v.toPath().toAbsolutePath().normalize().startsWith(z.koren().toPath().toAbsolutePath().normalize())) {
					chyby.add(jmeno + ": vynechaná složka \"" + v + "\" neleží ve složce zdroje.");
				}
			}
			if (z.jeZapnuty()) {
				final File koren = z.koren();
				final String vada = JJedenSouborPanel.vadaSlozky(koren);
				if (vada != null) {
					chyby.add(jmeno + ": složka \"" + koren + "\" " + vada + " Opravte cestu, nebo zdroj vypněte.");
				}
			}
		}
		return chyby;
	}

	/** Masky s mezerou, ze kterých vznikla maska, která nevyhoví žádné fotce; uložit jde, uživatel se ale nejdřív zeptá. */
	static List<String> upozorneni(final List<ZdrojFotek> zdroje) {
		final List<String> upozorneni = new ArrayList<>();
		for (final ZdrojFotek z : zdroje) {
			upozorneni(upozorneni, z, "Jen soubory", z.zahrnout());
			upozorneni(upozorneni, z, "Kromě souborů", z.vyloucit());
		}
		return upozorneni;
	}

	private static void upozorneni(final List<String> upozorneni, final ZdrojFotek z, final String pole, final String masky) {
		if (!masky.matches(".*\\s.*")) {
			return;
		}
		final List<String> bezFotek = z.maskyBezFotek(masky);
		if (!bezFotek.isEmpty()) {
			upozorneni.add("Zdroj fotek „" + z.popis() + "“, " + pole + " „" + masky + "“: mezera odděluje masky, maska „" + String.join("“, „", bezFotek)
					+ "“ nevyhoví žádné fotce. Mezeru ve jménu souboru nahraďte otazníkem: " + masky.replaceAll("\\s+", "?") + ".");
		}
	}

	@Override
	public Class<KesoidUmisteniSouboru> typUmisteni() {
		return KesoidUmisteniSouboru.class;
	}

	@Override
	public String nazev() {
		return "Fotky";
	}

	@Override
	public String popis() {
		return "Složky s fotkami, ze kterých se načítají fotky s polohou.";
	}

	@Override
	public JComponent obsah() {
		return this;
	}

	@Override
	public void nastav(final KesoidUmisteniSouboru umisteni) {
		setZdroje(umisteni.getZdrojeFotek());
		if (fotkyKNalezu != null) {
			jFotkyKNalezu.nastav(fotkyKNalezu.getNastaveni());
		}
	}

	@Override
	public void zapis(final KesoidUmisteniSouboru umisteni) {
		umisteni.setZdrojeFotek(getZdroje());
		if (fotkyKNalezu != null) {
			fotkyKNalezu.setNastaveni(jFotkyKNalezu.hodnota());
		}
	}

	@Override
	public List<String> chyby(final KesoidUmisteniSouboru umisteni) throws JPrehledSouboru.YNejdeTo {
		return chyby(umisteni.getZdrojeFotek());
	}

	@Override
	public List<String> upozorneni(final KesoidUmisteniSouboru umisteni) {
		return upozorneni(umisteni.getZdrojeFotek());
	}
}
