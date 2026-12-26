package cz.geokuk.core.program;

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

import cz.geokuk.plugins.kesoid.importek.PriponyFotek;
import cz.geokuk.plugins.kesoid.importek.ZdrojFotek;
import cz.geokuk.util.file.Filex;

/**
 * Záložka Fotky v Umístění souborů: tabulka zdrojů fotek (až {@value ZdrojFotek#NEJVIC}) a podrobnosti vybraného zdroje. Fotka, kterou přijme víc zdrojů, patří
 * prvnímu zapnutému v pořadí tabulky.
 */
public class JZdrojeFotek extends JPanel {

	private static final long serialVersionUID = 1L;

	static final int SL_ZAPNUTO = 0;
	static final int SL_NAZEV = 1;
	static final int SL_SLOZKA = 2;
	static final int SL_ZAHRNOUT = 3;
	static final int SL_VYLOUCIT = 4;

	/** Zdroje tak, jak je uživatel upravuje; do modelu se zapíší až uložením okna. */
	static final class Model extends AbstractTableModel {
		private static final long serialVersionUID = 1L;
		private final String[] sloupce = { "Zapnuto", "Název", "Složka", "Jen soubory", "Kromě souborů" };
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
				default -> String.class;
			};
		}

		@Override
		public boolean isCellEditable(final int rowIndex, final int columnIndex) {
			return columnIndex != SL_SLOZKA;
		}

		@Override
		public Object getValueAt(final int rowIndex, final int columnIndex) {
			final ZdrojFotek z = zdroje.get(rowIndex);
			return switch (columnIndex) {
				case SL_ZAPNUTO -> z.slozka() != null && z.slozka().isActive();
				case SL_NAZEV -> z.nazev();
				case SL_SLOZKA -> z.koren() == null ? "" : z.koren().getPath();
				case SL_ZAHRNOUT -> z.zahrnout();
				default -> z.vyloucit();
			};
		}

		@Override
		public void setValueAt(final Object aValue, final int rowIndex, final int columnIndex) {
			final ZdrojFotek z = zdroje.get(rowIndex);
			final ZdrojFotek novy = switch (columnIndex) {
				case SL_ZAPNUTO -> s(z, slozka(z.koren(), (Boolean) aValue), z.pripony(), z.zahrnout(), z.vyloucit(), z.vynechaneSlozky(), z.vynechatNahledy(), z.barva());
				case SL_NAZEV -> z.sNazvem((String) aValue);
				case SL_ZAHRNOUT -> s(z, z.slozka(), z.pripony(), (String) aValue, z.vyloucit(), z.vynechaneSlozky(), z.vynechatNahledy(), z.barva());
				case SL_VYLOUCIT -> s(z, z.slozka(), z.pripony(), z.zahrnout(), (String) aValue, z.vynechaneSlozky(), z.vynechatNahledy(), z.barva());
				default -> z;
			};
			nastav(rowIndex, novy);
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
			fireTableRowsDeleted(radek, radek);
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

	private static ZdrojFotek s(final ZdrojFotek z, final Filex slozka, final Set<String> pripony, final String zahrnout, final String vyloucit, final List<File> vynechane,
			final boolean nahledy, final Color barva) {
		return new ZdrojFotek(z.id(), z.nazev(), slozka, pripony, zahrnout, vyloucit, vynechane, nahledy, barva);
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

	private final JTextField jSlozka = new JTextField();
	private final JButton jVybratSlozku = new JButton("Vybrat…");
	private final JTextField jPripony = new JTextField();
	private final DefaultListModel<File> vynechaneModel = new DefaultListModel<>();
	private final JList<File> jVynechane = new JList<>(vynechaneModel);
	private final JButton jPridatVynechanou = new JButton("Přidat složku…");
	private final JButton jOdebratVynechanou = new JButton("Odebrat složku");
	private final JCheckBox jNahledy = new JCheckBox("Vynechat skryté složky a složky náhledů (@eaDir, thumbnails.exfoto)");
	private final JComponent detail = new JPanel(new GridBagLayout());
	/** Plní se pole podrobností ze zdroje, jejich změna se do zdroje nezapisuje. */
	private boolean plnim;

	public JZdrojeFotek() {
		super(new BorderLayout(0, 8));
		setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
		final JLabel uvod = new JLabel("<html>Složky, ze kterých se načítají fotky s polohou, i s podsložkami; nejvýš " + ZdrojFotek.NEJVIC + " zdrojů."
				+ "<br>Jedna složka může být ve víc zdrojích, fotky pak rozdělí masky jmen souborů (třeba <tt>PXL_*</tt>)."
				+ "<br>Fotka, kterou přijme víc zdrojů, patří prvnímu zapnutému zdroji v pořadí tabulky.</html>");
		add(uvod, BorderLayout.NORTH);

		tabulka.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
		tabulka.setPreferredScrollableViewportSize(new Dimension(640, 150));
		tabulka.setFillsViewportHeight(true);
		tabulka.getColumnModel().getColumn(SL_ZAPNUTO).setMaxWidth(70);
		tabulka.getColumnModel().getColumn(SL_ZAHRNOUT).setCellRenderer(sNapovedou("Masky jmen souborů, které se načtou, oddělené mezerou (IMG_* DSC*); prázdné = všechny."));
		tabulka.getColumnModel().getColumn(SL_VYLOUCIT).setCellRenderer(sNapovedou("Masky jmen souborů, které se nenačtou (PXL_*)."));

		final JPanel stred = new JPanel(new BorderLayout(0, 4));
		stred.add(new JScrollPane(tabulka), BorderLayout.CENTER);
		final Box tlacitka = Box.createHorizontalBox();
		for (final JButton b : new JButton[] { pridat, odebrat, nahoru, dolu }) {
			tlacitka.add(b);
			tlacitka.add(Box.createHorizontalStrut(4));
		}
		stred.add(tlacitka, BorderLayout.SOUTH);
		add(stred, BorderLayout.CENTER);

		postavDetail();
		add(detail, BorderLayout.SOUTH);
		zapojUdalosti();
		aktualizujDetail();
	}

	private static DefaultTableCellRenderer sNapovedou(final String napoveda) {
		final DefaultTableCellRenderer r = new DefaultTableCellRenderer();
		r.setToolTipText(napoveda);
		return r;
	}

	private void postavDetail() {
		detail.setBorder(BorderFactory.createTitledBorder("Vybraný zdroj"));
		final GridBagConstraints c = new GridBagConstraints();
		c.insets = new Insets(2, 4, 2, 4);
		c.anchor = GridBagConstraints.WEST;
		c.fill = GridBagConstraints.HORIZONTAL;
		jSlozka.setToolTipText("Složka zdroje; prochází se i s podsložkami.");
		jPripony.setToolTipText("Které soubory se ze složky načtou; přípony oddělte mezerou.");
		jVynechane.setToolTipText("Podsložky, které se neprocházejí, ani jejich podsložky.");
		jVynechane.setVisibleRowCount(3);
		jNahledy.setToolTipText("Skryté složky a složky náhledů jiných programů obsahují kopie fotek bez polohy.");
		final JButton vychozi = new JButton("Výchozí");
		vychozi.setToolTipText("Všechny přípony, ze kterých program umí přečíst polohu.");
		vychozi.addActionListener(e -> jPripony.setText(PriponyFotek.text(PriponyFotek.VYCHOZI)));

		radek(c, 0, "Složka", jSlozka, jVybratSlozku);
		radek(c, 1, "Přípony", jPripony, vychozi);
		final JPanel tlacitkaVynechanych = new JPanel(new GridLayout(2, 1, 0, 2));
		tlacitkaVynechanych.add(jPridatVynechanou);
		tlacitkaVynechanych.add(jOdebratVynechanou);
		radek(c, 2, "Vynechat složky", new JScrollPane(jVynechane), tlacitkaVynechanych);
		c.gridx = 1;
		c.gridy = 3;
		c.gridwidth = 2;
		detail.add(jNahledy, c);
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
		c.gridx = 2;
		c.weightx = 0;
		detail.add(tlacitko, c);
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
		jSlozka.getDocument().addDocumentListener(priZmene(() -> {
			final ZdrojFotek z = vybrany();
			final String text = jSlozka.getText().trim();
			zmen(s(z, text.isEmpty() ? null : slozka(new File(text), z.slozka() == null || z.slozka().isActive()), z.pripony(), z.zahrnout(), z.vyloucit(),
					z.vynechaneSlozky(), z.vynechatNahledy(), z.barva()));
		}));
		jPripony.getDocument().addDocumentListener(priZmene(() -> {
			final ZdrojFotek z = vybrany();
			zmen(s(z, z.slozka(), PriponyFotek.rozeber(jPripony.getText()), z.zahrnout(), z.vyloucit(), z.vynechaneSlozky(), z.vynechatNahledy(), z.barva()));
		}));
		jNahledy.addActionListener(e -> {
			final ZdrojFotek z = vybrany();
			if (z != null) {
				zmen(s(z, z.slozka(), z.pripony(), z.zahrnout(), z.vyloucit(), z.vynechaneSlozky(), jNahledy.isSelected(), z.barva()));
			}
		});
		jPridatVynechanou.addActionListener(e -> {
			final ZdrojFotek z = vybrany();
			final File slozka = z == null ? null : vyberSlozku(z.koren());
			if (slozka != null && !z.vynechaneSlozky().contains(slozka)) {
				final List<File> vynechane = new ArrayList<>(z.vynechaneSlozky());
				vynechane.add(slozka);
				zmen(s(z, z.slozka(), z.pripony(), z.zahrnout(), z.vyloucit(), vynechane, z.vynechatNahledy(), z.barva()));
				aktualizujDetail();
			}
		});
		jOdebratVynechanou.addActionListener(e -> {
			final ZdrojFotek z = vybrany();
			final File slozka = jVynechane.getSelectedValue();
			if (z != null && slozka != null) {
				final List<File> vynechane = new ArrayList<>(z.vynechaneSlozky());
				vynechane.remove(slozka);
				zmen(s(z, z.slozka(), z.pripony(), z.zahrnout(), z.vyloucit(), vynechane, z.vynechatNahledy(), z.barva()));
				aktualizujDetail();
			}
		});
	}

	private DocumentListener priZmene(final Runnable akce) {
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
				if (!plnim && vybrany() != null) {
					akce.run();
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
			jSlozka.setText(z == null || z.koren() == null ? "" : z.koren().getPath());
			jPripony.setText(z == null ? "" : PriponyFotek.text(z.pripony()));
			vynechaneModel.clear();
			if (z != null) {
				z.vynechaneSlozky().forEach(vynechaneModel::addElement);
			}
			jNahledy.setSelected(z == null || z.vynechatNahledy());
		} finally {
			plnim = false;
		}
		for (final JComponent k : new JComponent[] { jSlozka, jVybratSlozku, jPripony, jVynechane, jPridatVynechanou, jOdebratVynechanou, jNahledy }) {
			k.setEnabled(z != null);
		}
		aktualizujTlacitka();
	}

	private void aktualizujTlacitka() {
		final int r = tabulka.getSelectedRow();
		pridat.setEnabled(model.getRowCount() < ZdrojFotek.NEJVIC);
		odebrat.setEnabled(r >= 0);
		nahoru.setEnabled(r > 0);
		dolu.setEnabled(r >= 0 && r < model.getRowCount() - 1);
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
	 * Chyby, které uložení nedovolí: neznámé přípony, chybějící nebo nedostupná složka zapnutého zdroje a vynechaná složka mimo složku zdroje. Sahá na disk, nevolat z EDT.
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
			for (final File v : z.vynechaneSlozky()) {
				if (!v.toPath().toAbsolutePath().normalize().startsWith(z.koren().toPath().toAbsolutePath().normalize())) {
					chyby.add(jmeno + ": vynechaná složka \"" + v + "\" neleží ve složce zdroje.");
				}
			}
			if (z.jeZapnuty()) {
				final File koren = z.koren();
				final JJedenSouborPanel.StavSlozky stav = JJedenSouborPanel.sLimitem(() -> JJedenSouborPanel.kontrola.apply(koren), koren);
				if (stav != JJedenSouborPanel.StavSlozky.CITELNA) {
					chyby.add(jmeno + ": složka \"" + koren + "\" " + (stav == JJedenSouborPanel.StavSlozky.JINA ? "není čitelná složka." : "neexistuje nebo není dostupná.")
							+ " Opravte cestu, nebo zdroj vypněte.");
				}
			}
		}
		return chyby;
	}
}
