/*
 * Copyright (c) 1995 - 2008 Sun Microsystems, Inc.  All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions
 * are met:
 *
 *   - Redistributions of source code must retain the above copyright
 *     notice, this list of conditions and the following disclaimer.
 *
 *   - Redistributions in binary form must reproduce the above copyright
 *     notice, this list of conditions and the following disclaimer in the
 *     documentation and/or other materials provided with the distribution.
 *
 *   - Neither the name of Sun Microsystems nor the names of its
 *     contributors may be used to endorse or promote products derived
 *     from this software without specific prior written permission.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS
 * IS" AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO,
 * THE IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR
 * PURPOSE ARE DISCLAIMED.  IN NO EVENT SHALL THE COPYRIGHT OWNER OR
 * CONTRIBUTORS BE LIABLE FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL,
 * EXEMPLARY, OR CONSEQUENTIAL DAMAGES (INCLUDING, BUT NOT LIMITED TO,
 * PROCUREMENT OF SUBSTITUTE GOODS OR SERVICES; LOSS OF USE, DATA, OR
 * PROFITS; OR BUSINESS INTERRUPTION) HOWEVER CAUSED AND ON ANY THEORY OF
 * LIABILITY, WHETHER IN CONTRACT, STRICT LIABILITY, OR TORT (INCLUDING
 * NEGLIGENCE OR OTHERWISE) ARISING IN ANY WAY OUT OF THE USE OF THIS
 * SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.
 */

package cz.geokuk.plugins.kesoid.hledani;

/*
 * TableDemo.java requires no other files.
 */

import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GridLayout;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javax.swing.*;
import javax.swing.event.ListSelectionListener;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.TableColumn;
import javax.swing.table.TableColumnModel;
import javax.swing.table.TableRowSorter;

import cz.geokuk.plugins.kesoid.EKesStatus;
import cz.geokuk.plugins.kesoid.Ikonizer;
import cz.geokuk.plugins.kesoid.Kesoid;
import cz.geokuk.plugins.kesoid.mapicon.IkonBag;
import cz.geokuk.plugins.kesoid.mvc.IkonyNactenyEvent;
import cz.geokuk.util.lang.FString;

/**
 * TableDemo is just like SimpleTableDemo, except that it uses a custom TableModel.
 */
public class JKesTable extends JPanel {
	class MyTableModel extends AbstractTableModel {
		private static final long serialVersionUID = -1777521413836209700L;

		private transient List<Nalezenec> keslist = new ArrayList<>();
		/** Pořadí řádků podle textu sloupce; počítá se až při řazení, platí do výměny dat. */
		private final transient Map<Integer, int[]> poradiTextu = new HashMap<>();

		private final String[] columnNames = { "Typ", "Vzdálenost", "Azimut", "Id", "Jméno", "Autor", "Stav" };
		// private Object[][] data = {
		// {"Mary", "Campione",
		// "Snowboarding", new Integer(5), new Boolean(false)},
		// {"Alison", "Huml",
		// "Rowing", new Integer(3), new Boolean(true)},
		// {"Kathy", "Walrath",
		// "Knitting", new Integer(2), new Boolean(false)},
		// {"Sharon", "Zakhour",
		// "Speed reading", new Integer(20), new Boolean(true)},
		// {"Philip", "Milne",
		// "Pool", new Integer(10), new Boolean(false)},
		// };

		/*
		 * JTable uses this method to determine the default renderer/ editor for each cell. If we didn't implement this method, then the last column would contain text ("true"/"false"), rather than a check box.
		 */
		@Override
		public Class<?> getColumnClass(final int c) {
			switch (c) {
			case 0:
			case 2:
				return Icon.class;
			case 1:
				return Double.class;
			default:
				return String.class;
			}
		}

		@Override
		public int getColumnCount() {
			return columnNames.length;
		}

		@Override
		public String getColumnName(final int col) {
			return columnNames[col];
		}

		/**
		 * @return the keslist
		 */
		public List<Nalezenec> getKeslist() {
			return keslist;
		}

		@Override
		public int getRowCount() {
			return keslist.size();
		}

		@Override
		public Object getValueAt(final int row, final int col) {
			final Nalezenec nalezenec = keslist.get(row);
			final Kesoid kesoid = nalezenec.getKes();

			Object s = null;
			switch (col) {
			case 0:
				s = kesIkona(kesoid);
				break;
			case 1:
				s = Math.round(nalezenec.getVzdalenost() / 100) / 10.0;
				break;
			case 2:
				s = Ikonizer.findSmerIcon(nalezenec.getAzimut());
				break;
			case 3:
				s = formatuj(nalezenec, kesoid.getIdentifier());
				break;
			case 4:
				s = formatuj(nalezenec, kesoid.getNazev());
				break;
			case 5:
				s = formatuj(nalezenec, computeAutora(kesoid));
				break;
			case 6:
				s = popisStavu(kesoid.getStatus());
				break;
			}
			return s;
		}

		/** Podle čeho se sloupec řadí: číslo, u textu jeho pořadí podle české abecedy. */
		Comparable<?> klicRazeni(final int row, final int col) {
			switch (col) {
			case 1:
				return keslist.get(row).getVzdalenost();
			case 2:
				return keslist.get(row).getAzimut();
			default:
				return poradiTextu.computeIfAbsent(col, c -> CeskePoradi.poradi(keslist.stream().map(n -> textRazeni(n, c)).toList()))[row];
			}
		}

		private String textRazeni(final Nalezenec nalezenec, final int col) {
			final Kesoid kesoid = nalezenec.getKes();
			switch (col) {
			case 0:
				return kesoid.getMainWpt().getSym();
			case 3:
				return kesoid.getIdentifier();
			case 4:
				return kesoid.getNazev();
			case 5:
				return computeAutora(kesoid);
			default:
				return popisStavu(kesoid.getStatus());
			}
		}

		/*
		 * Don't need to implement this method unless your table's editable.
		 */
		@Override
		public boolean isCellEditable(final int row, final int col) {
			return false;
		}

		/**
		 * @param aKeslist
		 *            the keslist to set
		 */
		public void setKeslist(final List<Nalezenec> aKeslist) {
			keslist = aKeslist;
			poradiTextu.clear();
			fireTableStructureChanged();
		}

		private String computeAutora(final Kesoid kesoid) {
			final String author = kesoid.getAuthor();
			return author == null ? "" : author;
		}

		private Object formatuj(final Nalezenec nal, final String s) {
			// TODO : ??
			// Zde je správně použito porovnání referencí, protože řetězec zde jen identifikuje, kde přesně došlo k nálezu
			if (nal.getKdeNalezeno() != s) {
				return FString.text(s);
			}
			return "<html>" + FString.html(s.substring(0, nal.getPoc())) + "<b bgcolor='yellow'>" + FString.html(s.substring(nal.getPoc(), nal.getKon())) + "</b>"
					+ FString.html(s.substring(nal.getKon())) + "</html>";
		}

		private Icon kesIkona(final Kesoid kes) {
			if (ikonBag == null) {
				return null;
			}
			return ikonBag.seekIkon(kes.getMainWpt().getGenotyp());
		}

	}

	/** Řazení klikem na záhlaví; třetí klik na stejný sloupec vrátí původní pořadí podle hledání. */
	private static final class Radic extends TableRowSorter<MyTableModel> {
		Radic(final MyTableModel model) {
			super(model);
			setModelWrapper(new ModelWrapper<MyTableModel, Integer>() {
				@Override
				public MyTableModel getModel() {
					return model;
				}

				@Override
				public int getColumnCount() {
					return model.getColumnCount();
				}

				@Override
				public int getRowCount() {
					return model.getRowCount();
				}

				@Override
				public Object getValueAt(final int row, final int column) {
					return model.klicRazeni(row, column);
				}

				@Override
				public Integer getIdentifier(final int row) {
					return row;
				}
			});
		}

		/** Komparátory nastavené přes setComparator by výměna dat zahodila. */
		@Override
		public Comparator<?> getComparator(final int column) {
			return Comparator.naturalOrder();
		}

		@Override
		protected boolean useToString(final int column) {
			return false;
		}

		@Override
		public void toggleSortOrder(final int column) {
			final List<? extends SortKey> klice = getSortKeys();
			if (!klice.isEmpty() && klice.get(0).getColumn() == column && klice.get(0).getSortOrder() == SortOrder.DESCENDING) {
				setSortKeys(null);
			} else {
				super.toggleSortOrder(column);
			}
		}
	}

	/** Text sloupce Stav; aktivní kešoid ho má prázdný. */
	static String popisStavu(final EKesStatus stav) {
		if (stav == EKesStatus.ARCHIVED) {
			return "archivovaná";
		}
		return stav == EKesStatus.DISABLED ? "nedostupná" : "";
	}

	private static final long serialVersionUID = 7687619215661046034L;

	final MyTableModel tableModel;

	private final JTable table;

	private IkonBag ikonBag;

	public JKesTable() {
		super(new GridLayout(1, 0));

		tableModel = new MyTableModel();

		table = new JTable(tableModel);
		table.setRowSorter(new Radic(tableModel));
		table.setPreferredScrollableViewportSize(new Dimension(600, 70));
		table.setFillsViewportHeight(true);

		// Create the scroll pane and add the table to it.
		final JScrollPane scrollPane = new JScrollPane(table);

		// Add the scroll pane to this panel.
		add(scrollPane);
		nastavVlastnostiSLoupcu();
	}

	public void addListSelectionListener(final ListSelectionListener listener) {
		table.getSelectionModel().addListSelectionListener(listener);
	}

	public Nalezenec getCurrent() {
		final int selectedRow = table.getSelectedRow();
		if (selectedRow < 0 || selectedRow >= tableModel.getKeslist().size()) {
			return null;
		}
		final Nalezenec nalezenec = tableModel.getKeslist().get(table.convertRowIndexToModel(selectedRow));
		return nalezenec;
	}

	/**
	 * @return the keslist
	 */
	public List<Nalezenec> getKeslist() {
		return tableModel.getKeslist();
	}

	public void onEvent(final IkonyNactenyEvent event) {
		ikonBag = event.getBag();
	}

	/**
	 * @param aKeslist
	 *            the keslist to set
	 */
	public void setKeslist(final List<Nalezenec> aKeslist) {
		final Nalezenec current = getCurrent();
		// Výměna dat řazení ruší, při psaní hledaného textu má zůstat.
		final List<? extends RowSorter.SortKey> razeni = new ArrayList<>(table.getRowSorter().getSortKeys());
		tableModel.setKeslist(aKeslist);
		table.getRowSorter().setSortKeys(razeni);
		nastavVlastnostiSLoupcu();
		if (current != null) {
			int index = 0;
			for (final Nalezenec nalezenec : aKeslist) {
				if (current.getKes() == nalezenec.getKes()) {
					final int radek = table.convertRowIndexToView(index);
					table.getSelectionModel().setSelectionInterval(radek, radek);
					return;
				}
				index++;
			}
		}
		if (aKeslist.size() > 0) {
			table.getSelectionModel().setSelectionInterval(0, 0);
		} else {
			table.getSelectionModel().setSelectionInterval(-1, -1);
		}

	}

	/** Rezerva kolem textu sloupce: okraje buňky a záhlaví. */
	static final int PODLOZENI = 16;
	static final int SIRKA_IKONY = 16;
	/** Nejdelší tvary identifikátoru: zastávka Adventure Lab, např. GC5PGVC-3. */
	static final String VZOREK_ID = "GCXXXXXXX-999";
	static final String VZOREK_VZDALENOSTI = "9999.9";

	/** Šířka sloupce, do které se vejde záhlaví i nejširší hodnota (text nebo ikona), s rezervou. */
	static int sirkaSloupce(final FontMetrics zahlavi, final String nazev, final FontMetrics bunky, final String vzorek, final int ikona) {
		final int hodnota = vzorek == null ? 0 : bunky.stringWidth(vzorek);
		return Math.max(zahlavi.stringWidth(nazev), Math.max(hodnota, ikona)) + PODLOZENI;
	}

	private static void pevnaSirka(final TableColumn sloupec, final int sirka) {
		sloupec.setMinWidth(sirka);
		sloupec.setPreferredWidth(sirka);
		sloupec.setMaxWidth(sirka);
		sloupec.setResizable(false);
	}

	/**
	 * Krátké sloupce mají pevnou šířku podle písma tabulky, takže se jim neořezává záhlaví ani hodnota při žádném měřítku obrazovky; sloupec Id se vejde i
	 * nejdelší tvar a při zmenšení okna se zužují jen Jméno a Autor.
	 */
	private void nastavVlastnostiSLoupcu() {
		final FontMetrics zahlavi = table.getTableHeader().getFontMetrics(table.getTableHeader().getFont());
		final FontMetrics bunky = table.getFontMetrics(table.getFont());
		final FontMetrics tucne = table.getFontMetrics(table.getFont().deriveFont(Font.BOLD));
		final TableColumnModel sloupce = table.getColumnModel();

		pevnaSirka(sloupce.getColumn(0), sirkaSloupce(zahlavi, "Typ", bunky, null, SIRKA_IKONY));
		pevnaSirka(sloupce.getColumn(1), sirkaSloupce(zahlavi, "Vzdálenost", bunky, VZOREK_VZDALENOSTI, 0));
		pevnaSirka(sloupce.getColumn(2), sirkaSloupce(zahlavi, "Azimut", bunky, null, SIRKA_IKONY));

		final TableColumn id = sloupce.getColumn(3);
		final int sirkaId = sirkaSloupce(zahlavi, "Id", tucne, VZOREK_ID, 0);
		id.setMinWidth(sirkaId);
		id.setPreferredWidth(sirkaId);
		id.setMaxWidth(sirkaId * 2);
		id.setResizable(true);

		final TableColumn jmeno = sloupce.getColumn(4);
		jmeno.setMinWidth(80);
		jmeno.setPreferredWidth(400);

		final TableColumn autor = sloupce.getColumn(5);
		autor.setMinWidth(60);
		autor.setPreferredWidth(100);

		pevnaSirka(sloupce.getColumn(6), sirkaSloupce(zahlavi, "Stav", bunky, popisStavu(EKesStatus.ARCHIVED), 0));
	}

	/** Pro testy: tabulka uvnitř posuvníku. */
	JTable getTable() {
		return table;
	}

	/** Pro testy: model sloupců tabulky. */
	TableColumnModel getColumnModel() {
		return table.getColumnModel();
	}

}
