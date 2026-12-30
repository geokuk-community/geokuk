package cz.geokuk.plugins.kesoid.mvc;

import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.InputEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.File;
import java.util.*;
import java.util.List;
import java.util.stream.Collectors;

import javax.swing.*;
import javax.swing.border.Border;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.TableColumn;

import cz.geokuk.plugins.kesoid.importek.*;
import cz.geokuk.plugins.kesoid.importek.StavZdroju.StavVyberu;
import cz.geokuk.util.lang.FString;

/**
 * Tabulka zdrojů Načíst | Zdroj | Velikost | WP | Stav: řádek typu zdroje a pod ním jeho soubory či databáze. Bez typu ukazuje všechny typy, s typem jen jeden.
 * Táž komponenta je v popupech stavového řádku i v okně Přehled zdrojů.
 */
public class JTabulkaZdroju extends JPanel {

	private static final long serialVersionUID = 1L;

	private static final Locale CS = Locale.of("cs");

	static final int SL_NACIST = 0;
	static final int SL_ZDROJ = 1;
	static final int SL_VELIKOST = 2;
	static final int SL_WP = 3;
	static final int SL_STAV = 4;
	private static final String[] SLOUPCE = { "Načíst", "Zdroj", "Velikost", "WP", "Stav" };
	private static final int[] SIRKY = { 56, 220, 100, 150, 220 };

	static final int PLNA_SIRKA = 776;
	/** Pod touto šířkou okna odpadne sloupec Velikost. */
	static final int PRAH_UZKE = 900;
	static final int VYSKA_RADKU = 22;

	static final Color BARVA_DUPLICIT = new Color(0x9A5B00);

	/** Řádek je buď typ zdroje (polozka == null), nebo jeho položka. */
	static final class Radek {
		final TypZdroje typ;
		final StavPolozky polozka;
		/** Pořadí položky ve skupině typu, pro střídavé podbarvení. */
		final int poradi;

		Radek(final TypZdroje typ, final StavPolozky polozka, final int poradi) {
			this.typ = typ;
			this.polozka = polozka;
			this.poradi = poradi;
		}
	}

	/** Typ, jehož položky se ukazují; null jsou všechny typy. */
	private final TypZdroje zobrazenyTyp;
	private final List<Radek> radky = new ArrayList<>();
	private final JTable tabulka;
	private final JScrollPane scroll;
	private final TableColumn sloupecVelikost;
	private final JLabel casDat = new JLabel();
	private StavZdroju stav = StavZdroju.PRAZDNY;
	private final Tocitko tocitko = new Tocitko(this, () -> getTabulka().repaint());
	/** Odpočet do načtení změněné databáze se překresluje po sekundě. */
	private final javax.swing.Timer odpocet = new javax.swing.Timer(1000, e -> getTabulka().repaint());
	private final JButton nactiHned = new JButton("<html><a href=\"#\">Načíst hned</a></html>");
	private final JLabel oddelovacNactiHned = new JLabel("|");
	/** Hodiny pro odpočet; testy je nahradí. */
	java.util.function.LongSupplier hodiny = System::currentTimeMillis;
	private Set<TypZdroje> povolene = EnumSet.allOf(TypZdroje.class);
	private OvladaniZdroju ovladani;
	/** Co udělá klik na chybný řádek; tabulka v popupu ho dostane od bloku, který popup nejdřív zavře, aby nezrušil i okno s důvodem. */
	private java.util.function.Consumer<List<StavPolozky>> ukazovacChyb = chybne -> ukazChyby(this, chybne);

	void setUkazovacChyb(final java.util.function.Consumer<List<StavPolozky>> ukazovac) {
		ukazovacChyb = ukazovac;
	}

	/** Datová složka každého typu, ukazuje se v řádku typu. */
	private Map<TypZdroje, File> slozky = Collections.emptyMap();
	/** Otevře Umístění souborů; null, kde není k dispozici. */
	private Runnable umisteniSouboru;
	private final BunkaTypu bunkaTypu = new BunkaTypu();
	private boolean uzka;
	private int sirka = PLNA_SIRKA;
	/** Nejvyšší výška celé tabulky; nad ní se řádky posouvají. */
	private int maxVyska = Integer.MAX_VALUE;

	private final AbstractTableModel tm = new AbstractTableModel() {
		private static final long serialVersionUID = 1L;

		@Override
		public int getRowCount() {
			return radky.size();
		}

		@Override
		public int getColumnCount() {
			return SLOUPCE.length;
		}

		@Override
		public String getColumnName(final int c) {
			return SLOUPCE[c];
		}

		@Override
		public Object getValueAt(final int r, final int c) {
			return text(radky.get(r), c);
		}
	};

	public JTabulkaZdroju(final TypZdroje zobrazenyTyp) {
		super(new BorderLayout(0, 6));
		this.zobrazenyTyp = zobrazenyTyp;
		setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));

		final JPanel odkazy = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
		odkazy.add(odkaz("Vše zapnout", true));
		odkazy.add(new JLabel("|"));
		odkazy.add(odkaz("Vše vypnout", false));
		stylOdkazu(nactiHned);
		nactiHned.setToolTipText("Načíst změněné databáze hned, bez čekání na konec zápisu");
		nactiHned.addActionListener(e -> {
			if (ovladani != null) {
				ovladani.nactiZmenyHned();
			}
		});
		odkazy.add(oddelovacNactiHned);
		odkazy.add(nactiHned);
		add(odkazy, BorderLayout.NORTH);

		tabulka = new JTable(tm) {
			private static final long serialVersionUID = 1L;

			@Override
			public String getToolTipText(final MouseEvent e) {
				final int r = rowAtPoint(e.getPoint());
				final int c = columnAtPoint(e.getPoint());
				if (r < 0 || c < 0) {
					return null;
				}
				final Radek radek = radky.get(r);
				if (convertColumnIndexToModel(c) == SL_ZDROJ && radek.polozka == null && slozky.get(radek.typ) != null && !jeNaCeste(e.getPoint())) {
					return null;
				}
				return tooltip(radek, convertColumnIndexToModel(c));
			}
		};
		tabulka.setRowHeight(VYSKA_RADKU);
		tabulka.setShowGrid(false);
		tabulka.setIntercellSpacing(new Dimension(0, 0));
		tabulka.setFocusable(false);
		tabulka.setRowSelectionAllowed(false);
		tabulka.getTableHeader().setReorderingAllowed(false);
		tabulka.setDefaultRenderer(Object.class, new Vykreslovac());
		for (int i = 0; i < SIRKY.length; i++) {
			tabulka.getColumnModel().getColumn(i).setPreferredWidth(SIRKY[i]);
		}
		tabulka.getColumnModel().getColumn(SL_NACIST).setMaxWidth(SIRKY[SL_NACIST]);
		tabulka.addMouseListener(new MouseAdapter() {
			private boolean menuPriStisku;

			@Override
			public void mousePressed(final MouseEvent e) {
				menuPriStisku = e.isPopupTrigger();
				ukazMenu(e);
			}

			@Override
			public void mouseReleased(final MouseEvent e) {
				menuPriStisku |= e.isPopupTrigger();
				ukazMenu(e);
			}

			@Override
			public void mouseClicked(final MouseEvent e) {
				if (menuPriStisku || SwingUtilities.isRightMouseButton(e)) {
					return;
				}
				final int r = tabulka.rowAtPoint(e.getPoint());
				final int c = tabulka.columnAtPoint(e.getPoint());
				if (r >= 0 && c >= 0 && tabulka.convertColumnIndexToModel(c) == SL_NACIST) {
					klik(radky.get(r), jenTato(e));
				} else if (jeNaCeste(e.getPoint())) {
					if (e.getClickCount() == 1) {
						otevriSlozku(slozky.get(radky.get(r).typ));
					}
				} else if (cekaNaKontrolu(e.getPoint())) {
					if (e.getClickCount() == 1 && ovladani != null) {
						ovladani.nactiZmenyHned();
					}
				} else if (r >= 0) {
					final List<StavPolozky> sPodrobnostmi = sPodrobnostmi(radky.get(r));
					if (!sPodrobnostmi.isEmpty()) {
						ukazovacChyb.accept(sPodrobnostmi);
					}
				}
			}
		});
		tabulka.addMouseMotionListener(new java.awt.event.MouseMotionAdapter() {
			@Override
			public void mouseMoved(final MouseEvent e) {
				tabulka.setCursor(jeNaCeste(e.getPoint()) || cekaNaKontrolu(e.getPoint()) ? Cursor.getPredefinedCursor(Cursor.HAND_CURSOR) : null);
			}
		});
		sloupecVelikost = tabulka.getColumnModel().getColumn(SL_VELIKOST);
		scroll = new JScrollPane(tabulka);
		add(scroll, BorderLayout.CENTER);

		casDat.setForeground(Color.GRAY);
		casDat.setVisible(false);
		add(casDat, BorderLayout.SOUTH);
		obnov(StavZdroju.PRAZDNY);
	}

	public void setOvladani(final OvladaniZdroju ovladani) {
		this.ovladani = ovladani;
	}

	public void obnov(final StavZdroju novy) {
		stav = novy;
		radky.clear();
		for (final TypZdroje typ : TypZdroje.values()) {
			if (zobrazenyTyp != null ? zobrazenyTyp != typ : !povolene.contains(typ)) {
				continue;
			}
			radky.add(new Radek(typ, null, 0));
			int poradi = 0;
			for (final StavPolozky p : stav.getPolozky(typ)) {
				radky.add(new Radek(typ, p, poradi++));
			}
		}
		tm.fireTableDataChanged();
		prepocitejVelikost();
		tocitko.nastav(radky.stream().anyMatch(r -> IkonyZdroju.proZdroj(stav, r.typ, r.polozka) == IkonyZdroju.pro(StavZdroje.NACITA_SE)));
		final boolean zmeny = radky.stream().anyMatch(r -> r.polozka != null && stav.getZmena(r.polozka.getSoubor()) != null);
		final boolean nabizet = radky.stream().anyMatch(r -> {
			final Long z = r.polozka == null ? null : stav.getZmena(r.polozka.getSoubor());
			return z != null && z != StavZdroju.ZMENA_KONTROLA;
		});
		nactiHned.setVisible(nabizet);
		oddelovacNactiHned.setVisible(nabizet);
		if (zmeny) {
			odpocet.start();
		} else {
			odpocet.stop();
		}
	}

	/** Tlačítko Načíst hned je vidět, jen když některá změna čeká na kontrolu. */
	boolean nabiziNacistHned() {
		return nactiHned.isVisible();
	}

	boolean ukazujeOddelovacNactiHned() {
		return oddelovacNactiHned.isVisible();
	}

	void klikNaNacistHned() {
		nactiHned.doClick();
	}

	/** Stav databáze, jejíž změna čeká na kontrolu; null bez čekající změny. */
	String textZmeny(final StavPolozky p) {
		final Long kdy = zmena(p);
		if (kdy == null) {
			return null;
		}
		if (kdy == StavZdroju.ZMENA_ZAPIS) {
			return DETEKOVANA_ZMENA;
		}
		if (kdy == StavZdroju.ZMENA_KONTROLA) {
			return KONTROLA_ZMENY;
		}
		return cekaNaDalsi(stav, kdy, hodiny.getAsLong()) ? CEKA_NA_DALSI : KONTROLA_ZMENY + " za " + odpocet(stav.kontrolaZmenenych());
	}

	/**
	 * Databázi už okno po zápisu uplynulo, nebo do jiné ze změněných databází pořád zapisuje jiný program: načte se až s ní a vlastní odpočet nemá.
	 */
	static boolean cekaNaDalsi(final StavZdroju stav, final long kdy, final long ted) {
		final long spolecna = stav.kontrolaZmenenych();
		return kdy != spolecna && (kdy <= ted || spolecna == StavZdroju.ZMENA_ZAPIS);
	}

	/** Bod je v buňce Stav s hodinami (změna databáze čeká na kontrolu); klik na ni změny načte hned. */
	boolean cekaNaKontrolu(final java.awt.Point bod) {
		final int r = tabulka.rowAtPoint(bod);
		final int c = tabulka.columnAtPoint(bod);
		return r >= 0 && c >= 0 && tabulka.convertColumnIndexToModel(c) == SL_STAV
				&& IkonyZdroju.proZdroj(stav, radky.get(r).typ, radky.get(r).polozka) == IkonyZdroju.hodiny();
	}

	/** Bublina ke stavu změny; null bez čekající změny. */
	String tooltipZmeny(final StavPolozky p) {
		final Long kdy = zmena(p);
		if (kdy == null) {
			return null;
		}
		if (kdy == StavZdroju.ZMENA_ZAPIS) {
			return "Do databáze teď zapisuje jiný program. Po skončení zápisu se změna zkontroluje. " + RADA_NACIST_HNED;
		}
		if (kdy == StavZdroju.ZMENA_KONTROLA) {
			return "Čte se jen tato databáze a porovnává se s minulým načtením.";
		}
		if (cekaNaDalsi(stav, kdy, hodiny.getAsLong())) {
			return "Databáze se změnila. Zkontroluje se spolu s ostatními změněnými databázemi. " + RADA_NACIST_HNED;
		}
		return "Databáze se změnila. Za " + odpocet(stav.kontrolaZmenenych()) + " se zkontroluje, a pokud se liší obsah, načte se znovu. " + RADA_NACIST_HNED;
	}

	/** Změna se ukazuje u načítané databáze, dokud se nezačne opravdu číst. */
	private Long zmena(final StavPolozky p) {
		return zmena(stav, p);
	}

	/** Změna se ukazuje u načítané databáze, dokud se nezačne opravdu číst; null bez čekající změny. */
	static Long zmena(final StavZdroju stav, final StavPolozky p) {
		return p.isNacitat() && (p.getStav() == StavZdroje.NACTENO || p.getStav() == StavZdroje.CAST_JEN_V_CLOUDU || p.getStav() == StavZdroje.CEKA_NA_RADU) ? stav.getZmena(p.getSoubor()) : null;
	}

	private String odpocet(final long kdy) {
		return odpocet(kdy, hodiny.getAsLong());
	}

	/** Zbývající čas do kontroly změny, třeba „0:12“. */
	static String odpocet(final long kdy, final long ted) {
		final long zbyva = Math.max(0, (kdy - ted + 999) / 1000);
		return zbyva / 60 + ":" + (zbyva % 60 < 10 ? "0" : "") + zbyva % 60;
	}

	static final String DETEKOVANA_ZMENA = "Detekována změna";
	static final String KONTROLA_ZMENY = "Kontrola změny";
	static final String CEKA_NA_DALSI = "Čeká na další změněnou databázi";
	static final String RADA_NACIST_HNED = "Kliknutím načíst hned.";

	boolean animuje() {
		return tocitko.bezi();
	}

	/** Čas nejmladšího načteného souboru k zobrazení; bez načtených zdrojů prázdný. */
	public static String casDat(final long nejmladsi) {
		return nejmladsi <= 0 ? "" : String.format("%tF %<tR", nejmladsi);
	}

	/** Typy zdrojů zapnuté v Nastavení; jen ty má tabulka všech typů. */
	public void setPovoleneTypy(final Set<TypZdroje> nove) {
		povolene = EnumSet.noneOf(TypZdroje.class);
		povolene.addAll(nove);
		obnov(stav);
	}

	/** Datové složky typů podle Nastavení (Umístění souborů). */
	public void setSlozky(final Map<TypZdroje, File> nove) {
		slozky = nove.isEmpty() ? Collections.<TypZdroje, File>emptyMap() : new EnumMap<>(nove);
		tabulka.repaint();
	}

	File getSlozka(final TypZdroje typ) {
		return slozky.get(typ);
	}

	/** Akce, která otevře Umístění souborů; bez ní nabídka položku nemá. */
	public void setUmisteniSouboru(final Runnable akce) {
		umisteniSouboru = akce;
	}

	/** Nejdelší řádek bubliny s cestou; dlouhá cesta se zalomí za oddělovačem složek, aby bublina nepřetekla obrazovku. */
	static final int RADEK_BUBLINY = 70;

	/** Celá cesta pro bublinu (bez {@code <html>}), zalomená za oddělovači složek. */
	static String htmlCesty(final File slozka) {
		final List<String> radky = new ArrayList<>();
		for (final String r : cz.geokuk.util.file.ZobrazeniCesty.zalom(slozka.getPath(), RADEK_BUBLINY)) {
			radky.add(FString.html(r));
		}
		return String.join("<br>", radky);
	}

	/**
	 * Bublina složky typu. Na disk se nesahá (volá se při každém pohybu myši, složka může být na síti nebo v cloudu): dostupnost se bere z posledního skenu.
	 */
	String tooltipSlozky(final TypZdroje typ) {
		final File slozka = slozky.get(typ);
		return "<html>" + htmlCesty(slozka) + "<br><i>" + FString.html(stav.getProblemSlozky(typ) == null ? RADA_OTEVRIT : RADA_NENI) + "</i>";
	}

	static final String RADA_OTEVRIT = "Kliknutím otevřete složku.";
	static final String RADA_NENI = "Složka není dostupná, zkontrolujte ji v Soubor > Umístění souborů.";

	/** Bod je nad šedou cestou ke složce v řádku typu (ne nad názvem typu); klik na ni otevře složku. */
	boolean jeNaCeste(final java.awt.Point bod) {
		final int r = tabulka.rowAtPoint(bod);
		final int c = tabulka.columnAtPoint(bod);
		if (r < 0 || c < 0 || tabulka.convertColumnIndexToModel(c) != SL_ZDROJ || radky.get(r).polozka != null || slozky.get(radky.get(r).typ) == null) {
			return false;
		}
		final java.awt.Component bunka = tabulka.prepareRenderer(tabulka.getCellRenderer(r, c), r, c);
		if (!(bunka instanceof BunkaTypu)) {
			return false;
		}
		final BunkaTypu b = (BunkaTypu) bunka;
		final int zacatekCesty = tabulka.getCellRect(r, c, true).x + b.zacatekCesty();
		return !b.cesta.getText().isEmpty() && bod.x >= zacatekCesty && bod.x < zacatekCesty + b.cesta.getFontMetrics(b.cesta.getFont()).stringWidth(b.cesta.getText());
	}

	/** Otevře složku ve správci souborů; mimo EDT, protože se ptá disku a spouští proces. */
	static void otevriSlozku(final File slozka) {
		new Thread(() -> {
			if (slozka.isDirectory()) {
				cz.geokuk.util.process.OtevreniSlozky.otevri(slozka);
			}
		}, "Otevření složky").start();
	}

	/** Čas nejmladšího načteného souboru; jen v tabulce všech typů. */
	public void setCasDat(final String cas) {
		casDat.setText(cas == null || cas.isEmpty() ? "" : "Nejnovější data: " + cas);
		casDat.setVisible(zobrazenyTyp == null && cas != null && !cas.isEmpty());
	}

	/** V úzkém okně se tabulka zúží na šířku okna a odpadne sloupec Velikost. */
	public void nastavDostupnouSirku(final int sirkaOkna) {
		final boolean nove = sirkaOkna < PRAH_UZKE;
		if (nove != uzka) {
			uzka = nove;
			if (nove) {
				tabulka.removeColumn(sloupecVelikost);
			} else {
				tabulka.addColumn(sloupecVelikost);
				tabulka.moveColumn(tabulka.getColumnCount() - 1, SL_VELIKOST);
			}
		}
		sirka = Math.min(PLNA_SIRKA, sirkaOkna);
		prepocitejVelikost();
	}

	boolean isUzka() {
		return uzka;
	}

	/** Výška, kterou má tabulka i s tlačítky k dispozici; víc řádků se posouvá. */
	public void nastavDostupnouVysku(final int vyska) {
		maxVyska = vyska;
		prepocitejVelikost();
	}

	private void prepocitejVelikost() {
		final int hlavicka = tabulka.getTableHeader().getPreferredSize().height + 4;
		final int vsechnyRadky = VYSKA_RADKU * Math.max(1, radky.size()) + hlavicka;
		scroll.setPreferredSize(new Dimension(sirka - 16, vsechnyRadky));
		final int navic = getPreferredSize().height - vsechnyRadky;
		scroll.setPreferredSize(new Dimension(sirka - 16, Math.max(VYSKA_RADKU + hlavicka, Math.min(vsechnyRadky, maxVyska - navic))));
		revalidate();
	}

	private static void stylOdkazu(final JButton b) {
		b.setBorder(BorderFactory.createEmptyBorder(0, 2, 0, 2));
		b.setContentAreaFilled(false);
		b.setFocusable(false);
		b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
	}

	private JButton odkaz(final String text, final boolean zapnout) {
		final JButton b = new JButton("<html><a href=\"#\">" + text + "</a></html>");
		stylOdkazu(b);
		b.addActionListener(e -> {
			if (ovladani == null) {
				return;
			}
			if (zobrazenyTyp == null) {
				ovladani.setNacitatVse(zapnout);
			} else {
				ovladani.setNacitatVseVTypu(zobrazenyTyp, zapnout);
			}
		});
		return b;
	}

	/** Ctrl (na macOS Cmd) s klikem vybere jen tuto položku nebo jen tento typ. */
	static final int MASKA_JEN = System.getProperty("os.name", "").startsWith("Mac") ? InputEvent.META_DOWN_MASK : InputEvent.CTRL_DOWN_MASK;
	static final String KLAVESA_JEN = MASKA_JEN == InputEvent.META_DOWN_MASK ? "⌘" : "Ctrl";

	static boolean jenTato(final InputEvent e) {
		return (e.getModifiersEx() & MASKA_JEN) != 0;
	}

	static boolean jenTato(final ActionEvent e) {
		return (e.getModifiers() & (MASKA_JEN == InputEvent.META_DOWN_MASK ? ActionEvent.META_MASK : ActionEvent.CTRL_MASK)) != 0;
	}

	private void ukazMenu(final MouseEvent e) {
		if (!e.isPopupTrigger() || ovladani == null) {
			return;
		}
		final int r = tabulka.rowAtPoint(e.getPoint());
		if (r >= 0) {
			menu(radky.get(r)).show(tabulka, e.getX(), e.getY());
		}
	}

	JPopupMenu menu(final Radek radek) {
		final JPopupMenu menu = new JPopupMenu();
		final TypZdroje typ = radek.typ;
		final StavPolozky p = radek.polozka;
		if (p == null) {
			pridej(menu, "Načítat jen " + typ.getNazev(), () -> ovladani.setNacitatJenTyp(typ));
			pridej(menu, "Načítat všechny položky " + typ.getNazev(), () -> ovladani.setNacitatVseVTypu(typ, true));
			pridej(menu, "Nenačítat " + typ.getNazev(), () -> ovladani.setNacitatTyp(typ, false)).setEnabled(stav.getStavVyberuTypu(typ) != StavVyberu.VYPNUTO);
			final File slozka = slozky.get(typ);
			if (slozka != null || umisteniSouboru != null) {
				menu.addSeparator();
			}
			if (slozka != null) {
				pridej(menu, "Otevřít složku", () -> otevriSlozku(slozka)).setEnabled(stav.getProblemSlozky(typ) == null);
				pridej(menu, "Kopírovat cestu ke složce", () -> java.awt.Toolkit.getDefaultToolkit().getSystemClipboard()
						.setContents(new java.awt.datatransfer.StringSelection(slozka.getPath()), null));
			}
			if (umisteniSouboru != null) {
				pridej(menu, "Umístění souborů...", umisteniSouboru);
			}
		} else {
			pridej(menu, "Načítat jen tuto", () -> ovladani.setNacitatJenPolozku(typ, p.getSoubor()));
			pridej(menu, "Načítat všechny v typu " + typ.getNazev(), () -> ovladani.setNacitatVseVTypu(typ, true));
			pridej(menu, "Nenačítat tuto", () -> ovladani.setNacitatPolozku(p.getSoubor(), false)).setEnabled(p.isZapnuto());
		}
		return menu;
	}

	private static JMenuItem pridej(final JPopupMenu menu, final String text, final Runnable akce) {
		final JMenuItem polozka = new JMenuItem(text);
		polozka.addActionListener(e -> akce.run());
		menu.add(polozka);
		return polozka;
	}

	private void klik(final Radek radek, final boolean jen) {
		if (ovladani == null) {
			return;
		}
		if (radek.polozka == null) {
			if (jen) {
				ovladani.setNacitatJenTyp(radek.typ);
			} else {
				klikTyp(stav, radek.typ, ovladani);
			}
		} else if (jen || radek.polozka.isTypVypnut()) {
			ovladani.setNacitatJenPolozku(radek.typ, radek.polozka.getSoubor());
		} else {
			ovladani.setNacitatPolozku(radek.polozka.getSoubor(), !radek.polozka.isZapnuto());
		}
	}

	/**
	 * Klik na zaškrtávátko typu: zapnutý i částečně zapnutý typ se vypne (výběr položek zůstane), vypnutý se zapne s dřívějším výběrem; když žádná položka vybraná není,
	 * zapnou se všechny.
	 */
	/** @return false, když se nic nezměnilo: typ bez vybrané databáze s volbou „Nové databáze načíst až po vybrání“ */
	static boolean klikTyp(final StavZdroju stav, final TypZdroje typ, final OvladaniZdroju ovladani) {
		if (stav.getStavVyberuTypu(typ) != StavVyberu.VYPNUTO) {
			ovladani.setNacitatTyp(typ, false);
		} else if (stav.getPolozky(typ).stream().anyMatch(StavPolozky::isZapnuto)) {
			ovladani.setNacitatTyp(typ, true);
		} else if (ovladani.isNacitatAzPoVybrani(typ)) {
			// Zapnout naráz všechny databáze může u velkých dat vyčerpat paměť; uživatel vybere, které chce.
			ovladani.zadnaVybranaDatabaze(typ);
			return false;
		} else {
			ovladani.setNacitatVseVTypu(typ, true);
		}
		return true;
	}

	/** Název typu a v závorce jeho zkratka, třeba „GSAK (Ctrl+3)“. */
	static String nazevTypuSeZkratkou(final TypZdroje typ) {
		final String zkratka = ZkratkyZdroju.text(typ);
		return zkratka == null ? typ.getNazev() : typ.getNazev() + " (" + zkratka + ")";
	}

	String text(final Radek radek, final int sloupec) {
		final StavPolozky p = radek.polozka;
		switch (sloupec) {
		case SL_NACIST:
			return "";
		case SL_ZDROJ:
			return p != null ? p.getNazev() : nazevTypuSeZkratkou(radek.typ);
		case SL_VELIKOST:
			return velikost(p != null ? p.getVelikostNaDisku() : velikostTypu(radek.typ));
		case SL_WP:
			return p != null ? (p.isNacitat() ? wp(p.getWpBrano(), p.getWpCelkem()) : "–") : wpTypu(radek.typ);
		default:
			if (p == null && stav.getProblemSlozky(radek.typ) != null) {
				return stav.getProblemSlozky(radek.typ);
			}
			if (p != null && textZmeny(p) != null) {
				return textZmeny(p);
			}
			return p != null ? (p.isNacitat() ? textStavu(p) : StavZdroje.VYPNUTO.getText()) : textStavu(stav.getStavTypu(radek.typ), postupTypu(radek.typ));
		}
	}

	String tooltip(final Radek radek, final int sloupec) {
		final StavPolozky p = radek.polozka;
		if (sloupec == SL_ZDROJ && p != null) {
			return FString.text(p.getCesta());
		}
		if (sloupec == SL_ZDROJ && slozky.get(radek.typ) != null) {
			return tooltipSlozky(radek.typ);
		}
		if (sloupec == SL_NACIST && p != null && p.isTypVypnut()) {
			return "Zapnout " + radek.typ.getNazev() + " jen s tímto souborem";
		}
		if (sloupec == SL_NACIST) {
			return KLAVESA_JEN + "+klik: načítat jen " + (p != null ? "tento soubor" : radek.typ.getNazev());
		}
		if (sloupec == SL_STAV && p == null && stav.getProblemSlozky(radek.typ) != null) {
			return RADA_SLOZKA;
		}
		if (sloupec == SL_WP) {
			final int dup = p != null ? (p.isNacitat() ? p.getPocetDuplicit() : 0) : duplicityTypu(radek.typ);
			return dup > 0 ? textDuplicit(dup) : null;
		}
		if (sloupec == SL_STAV && p != null && tooltipZmeny(p) != null) {
			return tooltipZmeny(p);
		}
		if (sloupec == SL_STAV && p != null && p.isNacitat()) {
			if (p.getStav() == StavZdroje.CHYBA && p.getChyba() != null) {
				return "<html>" + FString.html(p.getChyba()) + "<br><i>" + FString.html(RADA_KLIK) + "</i>";
			}
			if (p.getStav() == StavZdroje.CAST_JEN_V_CLOUDU && p.getChyba() != null) {
				return "<html>" + FString.html(p.getChyba()) + "<br><i>" + FString.html(RADA_KLIK) + "</i>";
			}
			if (p.getStav() == StavZdroje.CEKA_NA_ZAPIS) {
				return RADA_ZAMCENO;
			}
			if (p.getStav() == StavZdroje.STAHUJE_SE) {
				return RADA_CLOUD;
			}
		}
		return null;
	}

	static final String ZAMCENO = "Zamčeno";
	static final String RADA_KLIK = "Kliknutím zobrazíte podrobnosti.";
	static final Color BARVA_CHYBY = new Color(0xC00000);

	/** Načítané položky řádku s oknem podrobností: u řádku souboru on sám, u řádku typu všechny takové. */
	List<StavPolozky> sPodrobnostmi(final Radek radek) {
		return sPodrobnostmi(radek.polozka != null ? List.of(radek.polozka) : stav.getPolozky(radek.typ));
	}

	/** Načítané položky, které skončily chybou nebo mají část fotek jen v cloudu. */
	static List<StavPolozky> sPodrobnostmi(final List<StavPolozky> polozky) {
		final List<StavPolozky> vysledek = new ArrayList<>();
		for (final StavPolozky p : polozky) {
			if (p.isNacitat() && (p.getStav() == StavZdroje.CHYBA || p.getStav() == StavZdroje.CAST_JEN_V_CLOUDU)) {
				vysledek.add(p);
			}
		}
		return vysledek;
	}

	/** Text okna podrobností: u každého souboru název, celá cesta, důvod a celé cesty fotek jen v cloudu. */
	static String textPodrobnosti(final List<StavPolozky> polozky) {
		final StringBuilder sb = new StringBuilder();
		for (final StavPolozky p : polozky) {
			if (sb.length() > 0) {
				sb.append("\n\n");
			}
			sb.append(p.getNazev()).append('\n').append(p.getCesta()).append("\n\n").append(p.getChyba() != null ? p.getChyba() : p.getStav().getText());
			if (!p.getFotkyVCloudu().isEmpty()) {
				sb.append("\n\n").append(p.getFotkyVCloudu().stream().map(File::getPath).collect(Collectors.joining("\n")));
			}
		}
		return sb.toString();
	}

	/**
	 * Okno s důvody, proč se soubory nenačetly, a s úplným seznamem fotek jen v cloudu. Text jde označit a zkopírovat; co se ze souboru přečíst dalo, zůstává
	 * načtené a soubor se zkusí znovu, až se změní.
	 */
	static void ukazChyby(final Component vlastnik, final List<StavPolozky> polozky) {
		final JTextArea text = new JTextArea(textPodrobnosti(polozky));
		text.setEditable(false);
		text.setLineWrap(true);
		text.setWrapStyleWord(true);
		text.setColumns(60);
		text.setRows(Math.min(20, Math.max(5, text.getLineCount() + 2)));
		text.setOpaque(false);
		final JPanel obsah = new JPanel(new BorderLayout(0, 8));
		obsah.add(new JScrollPane(text), BorderLayout.CENTER);
		final Window okno = vlastnik == null ? null : SwingUtilities.getWindowAncestor(vlastnik);
		final long chybnych = polozky.stream().filter(p -> p.getStav() == StavZdroje.CHYBA).count();
		if (chybnych == 0) {
			JOptionPane.showMessageDialog(okno, obsah, StavZdroje.CAST_JEN_V_CLOUDU.getText(), JOptionPane.INFORMATION_MESSAGE);
			return;
		}
		obsah.add(new JLabel("Soubor se zkusí načíst znovu, až se změní. Co se z něj přečíst dalo, je načtené."), BorderLayout.SOUTH);
		JOptionPane.showMessageDialog(okno, obsah, chybnych == 1 ? "Soubor se nenačetl celý" : "Soubory se nenačetly celé", JOptionPane.WARNING_MESSAGE);
	}
	static final String RADA_SLOZKA = "Zkontrolujte složku v Soubor > Umístění souborů.";
	static final String RADA_CLOUD = "Soubor je jen v cloudu (OneDrive, iCloud). Načte se, až se stáhne.";
	static final String RADA_ZAMCENO = "Databázi má zamčenou jiný program. Načte se, až ji uvolní.";

	/** Stav položky; zdroj fotek, který se čte poprvé, ukazuje místo procenta počet přečtených fotek. */
	static String textStavu(final StavPolozky p) {
		final StavPolozky.PocetFotek pocet = p.getPocetFotek();
		if (p.getStav() == StavZdroje.NACITA_SE && pocet != null) {
			return String.format(CS, "Načítá se %,d z %,d fotek", pocet.precteno(), pocet.celkem());
		}
		return textStavu(p.getStav(), p.getPostup());
	}

	static String textStavu(final StavZdroje s, final int postup) {
		switch (s) {
		case NACITA_SE:
			return "Načítá se " + postup + " %";
		case CEKA_NA_ZAPIS:
			return ZAMCENO;
		default:
			return s.getText();
		}
	}

	private int postupTypu(final TypZdroje typ) {
		int soucet = 0;
		int pocet = 0;
		for (final StavPolozky p : stav.getPolozky(typ)) {
			if (p.isNacitat()) {
				soucet += p.getStav() == StavZdroje.NACITA_SE ? p.getPostup() : p.getStav() == StavZdroje.CEKA_NA_RADU ? 0 : 100;
				pocet++;
			}
		}
		return pocet == 0 ? 0 : soucet / pocet;
	}

	private long velikostTypu(final TypZdroje typ) {
		long s = 0;
		for (final StavPolozky p : stav.getPolozky(typ)) {
			s += p.getVelikostNaDisku();
		}
		return s;
	}

	private String wpTypu(final TypZdroje typ) {
		long brano = 0;
		long celkem = 0;
		boolean znamo = false;
		for (final StavPolozky p : stav.getPolozky(typ)) {
			if (p.isNacitat() && p.getWpCelkem() != StavPolozky.NEZNAMO) {
				brano += p.getWpBrano();
				celkem += p.getWpCelkem();
				znamo = true;
			}
		}
		return znamo ? wp(brano, celkem) : "–";
	}

	private int duplicityTypu(final TypZdroje typ) {
		int s = 0;
		for (final StavPolozky p : stav.getPolozky(typ)) {
			s += p.isNacitat() ? p.getPocetDuplicit() : 0;
		}
		return s;
	}

	private boolean maDuplicity(final Radek radek) {
		return radek.polozka != null ? radek.polozka.isNacitat() && radek.polozka.getPocetDuplicit() > 0 : duplicityTypu(radek.typ) > 0;
	}

	static String textDuplicit(final int pocet) {
		return String.format(CS, "%,d keší se neukazuje, protože jsou ve více zdrojích.", pocet);
	}

	static String wp(final long brano, final long celkem) {
		if (celkem == StavPolozky.NEZNAMO) {
			return "–";
		}
		return brano == celkem ? String.format(CS, "%,d", brano) : String.format(CS, "%,d z %,d  ≠", brano, celkem);
	}

	static String velikost(final long bajty) {
		if (bajty < 1_000_000L) {
			return String.format(CS, "%,d kB", Math.max(bajty > 0 ? 1 : 0, bajty / 1000));
		}
		return bajty < 1_000_000_000L ? String.format(CS, "%.1f MB", bajty / 1e6) : String.format(CS, "%.2f GB", bajty / 1e9);
	}

	JTable getTabulka() {
		return tabulka;
	}

	List<Radek> getRadky() {
		return radky;
	}

	/** Šedé podbarvení odvozené z barev vzhledu: skupina typu výrazněji, položky střídavě, aby oko udrželo řádek. */
	static Color pozadi(final JTable t, final Radek radek) {
		if (radek.polozka == null) {
			return smichej(t.getBackground(), t.getForeground(), 0.15);
		}
		return radek.poradi % 2 == 0 ? t.getBackground() : smichej(t.getBackground(), t.getForeground(), 0.08);
	}

	private static Color smichej(final Color a, final Color b, final double podilB) {
		return new Color((int) Math.round(a.getRed() * (1 - podilB) + b.getRed() * podilB), (int) Math.round(a.getGreen() * (1 - podilB) + b.getGreen() * podilB),
				(int) Math.round(a.getBlue() * (1 - podilB) + b.getBlue() * podilB));
	}

	private class Vykreslovac extends DefaultTableCellRenderer {
		private static final long serialVersionUID = 1L;

		Vykreslovac() {
			putClientProperty("html.disable", Boolean.TRUE);
		}

		@Override
		public Component getTableCellRendererComponent(final JTable t, final Object v, final boolean sel, final boolean fokus, final int r, final int sloupec) {
			super.getTableCellRendererComponent(t, v, false, false, r, sloupec);
			final int c = t.convertColumnIndexToModel(sloupec);
			final Radek radek = radky.get(r);
			final StavPolozky p = radek.polozka;
			final boolean aktivni = p != null ? p.isNacitat() : stav.getStavVyberuTypu(radek.typ) != StavVyberu.VYPNUTO;
			setIcon(null);
			setHorizontalAlignment(c == SL_NACIST ? CENTER : c == SL_VELIKOST || c == SL_WP ? RIGHT : LEFT);
			setFont(t.getFont().deriveFont(p == null ? Font.BOLD : Font.PLAIN));
			final Border odsazeni = BorderFactory.createEmptyBorder(0, c == SL_ZDROJ && p != null ? 22 : 6, 0, 6);
			setBorder(p == null ? BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, smichej(t.getBackground(), t.getForeground(), 0.25)), odsazeni) : odsazeni);
			setBackground(pozadi(t, radek));
			setForeground(aktivni ? t.getForeground() : Color.GRAY);
			if (c == SL_NACIST) {
				final StavVyberu volba = p == null ? stav.getStavVyberuTypu(radek.typ) : p.isZapnuto() ? StavVyberu.ZAPNUTO : StavVyberu.VYPNUTO;
				setIcon(p != null && p.isTypVypnut() ? IkonyZdroju.zaskrtavatkoSede(volba) : IkonyZdroju.zaskrtavatko(volba));
			} else if (c == SL_STAV && p == null && stav.getProblemSlozky(radek.typ) != null) {
				setIcon(IkonyZdroju.proZdroj(stav, radek.typ, null));
				setForeground(t.getForeground());
			} else if (c == SL_STAV && aktivni) {
				setIcon(IkonyZdroju.proZdroj(stav, radek.typ, p));
				if (getIcon() == IkonyZdroju.pro(StavZdroje.CHYBA)) {
					setForeground(BARVA_CHYBY);
				}
			} else if (c == SL_WP && maDuplicity(radek)) {
				setForeground(BARVA_DUPLICIT);
			}
			setOpaque(true);
			if (c == SL_ZDROJ && p == null && slozky.get(radek.typ) != null) {
				return bunkaTypu.nastav(this, slozky.get(radek.typ), t.getColumnModel().getColumn(sloupec).getWidth());
			}
			return this;
		}
	}

	/**
	 * Buňka Zdroj řádku typu: název typu a za ním šedě složka, zkrácená uprostřed do místa, které sloupec má. Do šířky sloupce se cesta nezapočítává, takže
	 * dlouhá cesta tabulku ani okno nerozšíří; celá je v bublině.
	 */
	static final class BunkaTypu extends JPanel {
		private static final long serialVersionUID = 1L;
		static final int MEZERA = 8;
		final JLabel nazev = new JLabel();
		final JLabel cesta = new JLabel();

		BunkaTypu() {
			setLayout(new BoxLayout(this, BoxLayout.X_AXIS));
			nazev.putClientProperty("html.disable", Boolean.TRUE);
			cesta.putClientProperty("html.disable", Boolean.TRUE);
			add(nazev);
			add(Box.createHorizontalStrut(MEZERA));
			add(cesta);
		}

		BunkaTypu nastav(final JLabel vzor, final File slozka, final int sirkaSloupce) {
			setBackground(vzor.getBackground());
			setBorder(vzor.getBorder());
			setOpaque(true);
			nazev.setText(vzor.getText());
			nazev.setFont(vzor.getFont());
			nazev.setForeground(vzor.getForeground());
			cesta.setFont(vzor.getFont().deriveFont(Font.PLAIN, vzor.getFont().getSize2D() - 1));
			cesta.setForeground(Color.GRAY);
			final Insets ins = vzor.getBorder().getBorderInsets(vzor);
			final int volno = sirkaSloupce - ins.left - ins.right - nazev.getFontMetrics(nazev.getFont()).stringWidth(vzor.getText()) - MEZERA;
			cesta.setText(volno <= 0 ? "" : cz.geokuk.util.gui.ZkraceniTextu.zkratUprostred(cz.geokuk.util.file.ZobrazeniCesty.sVlnovkou(slozka), cesta.getFontMetrics(cesta.getFont()), volno));
			return this;
		}

		/** Kde v buňce začíná text cesty. */
		int zacatekCesty() {
			return getInsets().left + nazev.getFontMetrics(nazev.getFont()).stringWidth(nazev.getText()) + MEZERA;
		}
	}
}
