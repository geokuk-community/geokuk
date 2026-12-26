package cz.geokuk.plugins.kesoid.mvc;

import java.awt.*;
import java.awt.event.HierarchyBoundsAdapter;
import java.awt.event.HierarchyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.*;
import java.util.List;

import javax.swing.*;
import javax.swing.border.Border;

import cz.geokuk.plugins.kesoid.PodpanelOddilu;
import cz.geokuk.plugins.kesoid.importek.*;
import cz.geokuk.plugins.kesoid.importek.StavZdroju.StavVyberu;
import cz.geokuk.util.file.Filex;
import cz.geokuk.util.gui.PopupNadBlokem;
import cz.geokuk.util.lang.FString;

/**
 * Blok stavového řádku „Zdroje:“ a u každého typu zdroje zaškrtávátko, název a ikona stavu. Zaškrtávátko zapne či vypne typ i během načítání. Najetí na popisek vysune
 * tabulku všech zdrojů, najetí na název (v úzkém okně na ikonu) jen zdroje typu.
 */
public class JPrepinaceZdroju extends JPanel {

	private static final long serialVersionUID = 1L;

	/** Pod touto šířkou okna se skryjí názvy zdrojů, zůstane zaškrtávátko a ikona. */
	static final int PRAH_KOMPAKTNI = JTabulkaZdroju.PRAH_UZKE;

	/** Okraj aktivní plochy popisku a názvu; vedle zaškrtávátka a ikony zůstává místo, které popup nevyvolá. */
	private static final int PADDING = 3;

	static final int PRODLEVA_OTEVRENI_MS = PopupNadBlokem.PRODLEVA_OTEVRENI_MS;
	static final int PRODLEVA_PREPNUTI_MS = PopupNadBlokem.PRODLEVA_PREPNUTI_MS;
	static final int PRODLEVA_ZAVRENI_MS = PopupNadBlokem.PRODLEVA_ZAVRENI_MS;

	static final int VYSKA = 20;

	/** Mezera mezi buňkami typů; půlka vpravo patří ikoně, aby se na hodiny dalo kliknout i vedle nich. */
	private static final int MEZERA_BUNEK = 8;

	private final JLabel popisek = new JNatazenyPopisek("Zdroje:");
	/** Tabulky popupů se skládají až při prvním zobrazení, při startu stačí řádek bloku. */
	private JTabulkaZdroju uplna;
	private JComponent souhrn;
	private final Map<TypZdroje, JComponent> popupyTypu = new EnumMap<>(TypZdroje.class);
	private final Map<TypZdroje, JTabulkaZdroju> detaily = new EnumMap<>(TypZdroje.class);
	private final Map<TypZdroje, JButton> zaskrtavatka = new EnumMap<>(TypZdroje.class);
	private final Map<TypZdroje, JLabel> ikony = new EnumMap<>(TypZdroje.class);
	private final Map<TypZdroje, JLabel> nazvy = new EnumMap<>(TypZdroje.class);
	/** V úsporné podobě skryté, zůstává jen půlka mezery u ikony. */
	private final List<Component> leveMezery = new ArrayList<>();
	private final Map<TypZdroje, JPanel> bunky = new EnumMap<>(TypZdroje.class);
	private final PopupNadBlokem popup = new PopupNadBlokem(this, this::prizpusob);
	private final Map<TypZdroje, PodpanelOddilu> podpanely = new EnumMap<>(TypZdroje.class);
	/** Zástupný symbol nezvoleného oddílu: čárkovaný rámeček s názvem, najetí ukáže nabídku. */
	private final Map<TypZdroje, JLabel> zastupneSymboly = new EnumMap<>(TypZdroje.class);
	private final Map<TypZdroje, JComponent> nabidky = new EnumMap<>(TypZdroje.class);
	private Set<TypZdroje> zastupne = EnumSet.noneOf(TypZdroje.class);

	private static final Border RAMECEK_POPUPU = BorderFactory.createLineBorder(new Color(0x8AA0C0));

	private StavZdroju stav = StavZdroju.PRAZDNY;
	private Set<TypZdroje> povolene;
	private boolean usporny;
	private String casDat;
	private int dostupnaSirka = Integer.MAX_VALUE;
	private int dostupnaVyska = Integer.MAX_VALUE;
	private final Tocitko tocitko = new Tocitko(this, this::prekresliTocitka);
	/** Odpočet v bublině hodin se obnovuje po sekundě, jen když jsou hodiny vidět. */
	private final javax.swing.Timer odpocet = new javax.swing.Timer(1000, e -> obnovHodiny());
	/** Hodiny pro odpočet; testy je nahradí. */
	java.util.function.LongSupplier hodiny = System::currentTimeMillis;
	private OvladaniZdroju ovladani;
	private Map<TypZdroje, java.io.File> slozky = Collections.emptyMap();
	private Runnable umisteniSouboru;

	public JPrepinaceZdroju() {
		setLayout(new BoxLayout(this, BoxLayout.X_AXIS));
		setBorder(BorderFactory.createEtchedBorder());

		popisek.setBorder(BorderFactory.createEmptyBorder(0, PADDING, 0, PADDING));
		popisek.addMouseListener(new MouseAdapter() {
			@Override
			public void mouseEntered(final MouseEvent e) {
				naCil(souhrn(), JPrepinaceZdroju.this::ukazSouhrn, System.currentTimeMillis());
			}

			@Override
			public void mouseExited(final MouseEvent e) {
				opustenCil(souhrn);
			}
		});
		natahni(popisek);
		add(Box.createHorizontalStrut(5 - PADDING));
		add(popisek);
		add(Box.createHorizontalStrut(MEZERA_BUNEK / 2));

		for (final TypZdroje typ : TypZdroje.values()) {
			// Tlačítko, ne JCheckBox: jeho vlastní stav „vybráno“ by neodpovídal stavu typu (záznam kliknutí v Diagnostice).
			final JButton zaskrtavatko = new JButton(IkonyZdroju.zaskrtavatko(StavVyberu.VYPNUTO)) {
				private static final long serialVersionUID = 1L;

				@Override
				public Dimension getMaximumSize() {
					return natazena(this);
				}

				@Override
				public Point getToolTipLocation(final MouseEvent e) {
					return bublinaNadBlokem(this, e);
				}
			};
			zaskrtavatko.setFocusable(false);
			zaskrtavatko.setOpaque(false);
			zaskrtavatko.setContentAreaFilled(false);
			zaskrtavatko.setMargin(new Insets(0, 0, 0, 0));
			zaskrtavatko.setBorder(BorderFactory.createEmptyBorder(0, 2, 0, 2));
			zaskrtavatko.addActionListener(e -> {
				if (ovladani == null) {
					return;
				}
				if (JTabulkaZdroju.jenTato(e)) {
					ovladani.setNacitatJenTyp(typ);
				} else if (!JTabulkaZdroju.klikTyp(stav, typ, ovladani)) {
					zaskrtavatko.setSelected(false);
				}
			});
			final JLabel ikona = new JLabel(IkonyZdroju.prazdna()) {
				private static final long serialVersionUID = 1L;

				@Override
				public Dimension getMaximumSize() {
					return natazena(this);
				}

				@Override
				public Point getToolTipLocation(final MouseEvent e) {
					return bublinaNadBlokem(this, e);
				}
			};
			final JLabel nazev = new JNatazenyPopisek(typ.getNazev());
			nazev.setBorder(BorderFactory.createEmptyBorder(0, PADDING, 0, PADDING));
			nazev.addMouseListener(new MouseAdapter() {
				@Override
				public void mouseEntered(final MouseEvent e) {
					naCil(popupTypu(typ), () -> ukazTyp(typ), System.currentTimeMillis());
				}

				@Override
				public void mouseExited(final MouseEvent e) {
					opustenCil(popupyTypu.get(typ));
				}

				@Override
				public void mouseClicked(final MouseEvent e) {
					klikNaHodiny(typ, e);
				}
			});
			ikona.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, MEZERA_BUNEK / 2));
			ikona.addMouseListener(new MouseAdapter() {
				@Override
				public void mouseClicked(final MouseEvent e) {
					final List<StavPolozky> chybne = JTabulkaZdroju.chybne(stav.getPolozky(typ));
					if (SwingUtilities.isLeftMouseButton(e) && !chybne.isEmpty()) {
						ukazChyby(chybne);
					} else {
						klikNaHodiny(typ, e);
					}
				}

				@Override
				public void mouseEntered(final MouseEvent e) {
					if (!nazev.isVisible()) {
						naCil(popupTypu(typ), () -> ukazTyp(typ), System.currentTimeMillis());
					}
				}

				@Override
				public void mouseExited(final MouseEvent e) {
					opustenCil(popupyTypu.get(typ));
				}
			});
			natahni(zaskrtavatko);
			natahni(ikona);
			natahni(nazev);
			final JPanel bunka = new JPanel();
			bunka.setLayout(new BoxLayout(bunka, BoxLayout.X_AXIS));
			bunka.setOpaque(false);
			final Component levaMezera = Box.createHorizontalStrut(MEZERA_BUNEK / 2);
			leveMezery.add(levaMezera);
			bunka.add(levaMezera);
			bunka.add(zaskrtavatko);
			bunka.add(Box.createHorizontalStrut(2));
			bunka.add(nazev);
			bunka.add(ikona);
			add(bunka);
			bunky.put(typ, bunka);
			zaskrtavatka.put(typ, zaskrtavatko);
			ikony.put(typ, ikona);
			nazvy.put(typ, nazev);
		}

		addHierarchyBoundsListener(new HierarchyBoundsAdapter() {
			@Override
			public void ancestorResized(final HierarchyEvent e) {
				prizpusob();
			}
		});
		obnov(StavZdroju.PRAZDNY);
	}

	/** Klik na název nebo hodiny typu, jehož změna čeká na kontrolu, ji načte hned. Popup, který najetí na název otevřelo, zůstane a ukáže načítání. */
	private void klikNaHodiny(final TypZdroje typ, final MouseEvent e) {
		if (SwingUtilities.isLeftMouseButton(e) && e.getClickCount() == 1 && ikony.get(typ).getIcon() == IkonyZdroju.hodiny() && ovladani != null) {
			ovladani.nactiZmenyHned();
		}
	}

	public void setOvladani(final OvladaniZdroju ovladani) {
		this.ovladani = ovladani;
		if (uplna != null) {
			uplna.setOvladani(ovladani);
		}
		for (final JTabulkaZdroju t : detaily.values()) {
			t.setOvladani(ovladani);
		}
	}

	/** Tabulka všech zdrojů v popupu; při prvním použití ji složí a předá jí stav bloku. */
	private JComponent souhrn() {
		if (souhrn == null) {
			uplna = new JTabulkaZdroju(null);
			nastav(uplna);
			souhrn = obal(uplna);
		}
		return souhrn;
	}

	private JComponent popupTypu(final TypZdroje typ) {
		JComponent popup = popupyTypu.get(typ);
		if (popup == null) {
			final JTabulkaZdroju detail = new JTabulkaZdroju(typ);
			nastav(detail);
			detaily.put(typ, detail);
			final PodpanelOddilu podpanel = podpanely.get(typ);
			if (podpanel == null) {
				popup = obal(detail);
			} else {
				final JPanel spolu = new JPanel(new BorderLayout(0, 4));
				spolu.add(podpanel.obsah(), BorderLayout.NORTH);
				spolu.add(detail, BorderLayout.CENTER);
				popup = obal(spolu);
			}
			popupyTypu.put(typ, popup);
		}
		return popup;
	}

	/**
	 * Okno s důvody chyb: popup se nejdřív zavře (i ten, který se teprve chystá otevřít), jinak by ho jeho hlídání myši zavřelo i s oknem, které z něj
	 * vzešlo.
	 */
	private void ukazChyby(final List<StavPolozky> chybne) {
		zavriPopupy();
		JTabulkaZdroju.ukazChyby(this, chybne);
	}

	/** Zavře popup i ten, který se teprve chystá otevřít. */
	private void zavriPopupy() {
		opustenCil(popup.viditelny());
		for (final JComponent p : popupyTypu.values()) {
			opustenCil(p);
		}
		opustenCil(souhrn);
		popup.zavri();
	}

	/** Předá nové tabulce to, co blok dosud nastavil ostatním. */
	private void nastav(final JTabulkaZdroju t) {
		t.setUkazovacChyb(this::ukazChyby);
		t.setSlozky(slozky);
		t.setUmisteniSouboru(umisteniSouboruZPopupu());
		t.setOvladani(ovladani);
		if (povolene != null && t == uplna) {
			t.setPovoleneTypy(povolene);
		}
		if (casDat != null && t == uplna) {
			t.setCasDat(casDat);
		}
		t.nastavDostupnouSirku(dostupnaSirka);
		t.nastavDostupnouVysku(dostupnaVyska);
		t.obnov(stav);
	}

	/**
	 * Typy zdrojů, které má uživatel v Nastavení (Umístění souborů); ostatní buňky ani řádky tabulek nejsou. Blok tak mění šířku jen se změnou Nastavení.
	 */
	public void setPovoleneTypy(final Set<TypZdroje> povolene) {
		boolean zmena = false;
		for (final Map.Entry<TypZdroje, JPanel> e : bunky.entrySet()) {
			final boolean videt = povolene.contains(e.getKey());
			zmena |= e.getValue().isVisible() != videt;
			e.getValue().setVisible(videt);
		}
		this.povolene = EnumSet.noneOf(TypZdroje.class);
		this.povolene.addAll(povolene);
		if (uplna != null) {
			uplna.setPovoleneTypy(povolene);
		}
		if (zmena) {
			zavriSeznam();
			revalidate();
			repaint();
		}
	}

	/**
	 * Podpanel oddílu: ukáže se nad zdroji typu v popupu typu. Dokud oddíl není zvolený, je místo buňky typu zástupný symbol s nabídkou zapnutí.
	 */
	public void pridejPodpanel(final PodpanelOddilu podpanel) {
		final TypZdroje typ = podpanel.oddil().typ();
		podpanely.put(typ, podpanel);
		popupyTypu.remove(typ);
		detaily.remove(typ);
		if (zastupneSymboly.containsKey(typ)) {
			return;
		}
		final JLabel symbol = new JNatazenyPopisek(podpanel.oddil().nazev());
		symbol.setForeground(sedaNazvu());
		symbol.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createEmptyBorder(2, MEZERA_BUNEK / 2, 2, MEZERA_BUNEK / 2),
				BorderFactory.createCompoundBorder(BorderFactory.createDashedBorder(sedaNazvu(), 3, 2), BorderFactory.createEmptyBorder(0, PADDING, 0, PADDING))));
		symbol.addMouseListener(new MouseAdapter() {
			@Override
			public void mouseEntered(final MouseEvent e) {
				naCil(nabidka(typ), () -> ukaz(nabidka(typ), symbol, false), System.currentTimeMillis());
			}

			@Override
			public void mouseExited(final MouseEvent e) {
				opustenCil(nabidky.get(typ));
			}
		});
		symbol.setVisible(zastupne.contains(typ));
		zastupneSymboly.put(typ, symbol);
		add(symbol);
		revalidate();
	}

	/** Nabídka zástupného symbolu: co oddíl ukáže, kde se zapíná, a tlačítka Zapnout… a Neukazovat. */
	private JComponent nabidka(final TypZdroje typ) {
		return nabidky.computeIfAbsent(typ, t -> {
			final PodpanelOddilu podpanel = podpanely.get(t);
			final OddilZdroju oddil = podpanel.oddil();
			final JPanel panel = new JPanel(new BorderLayout(0, 6));
			panel.setBorder(BorderFactory.createEmptyBorder(6, 8, 6, 8));
			panel.add(new JLabel("<html><b>" + FString.html(oddil.nazev()) + "</b><br>" + FString.html(oddil.coDela()) + "<br><font color=gray>"
					+ FString.html(oddil.kdeZapnout()) + "</font></html>"), BorderLayout.CENTER);
			final JPanel tlacitka = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 0));
			final JButton zapnout = new JButton("Zapnout…");
			zapnout.addActionListener(e -> {
				zavriPopupy();
				podpanel.otevriNastaveni();
			});
			final JButton neukazovat = new JButton("Neukazovat");
			neukazovat.setToolTipText("Symbol skrýt natrvalo; zapnout půjde dál v Umístění souborů.");
			neukazovat.addActionListener(e -> {
				zavriPopupy();
				podpanel.neukazovat();
			});
			tlacitka.add(zapnout);
			tlacitka.add(neukazovat);
			panel.add(tlacitka, BorderLayout.SOUTH);
			return obal(panel);
		});
	}

	/** Typy, jejichž oddíl uživatel ještě nezvolil; místo buňky typu mají zástupný symbol. */
	public void setZastupne(final Set<TypZdroje> nove) {
		zastupne = nove.isEmpty() ? EnumSet.noneOf(TypZdroje.class) : EnumSet.copyOf(nove);
		boolean zmena = false;
		for (final Map.Entry<TypZdroje, JLabel> e : zastupneSymboly.entrySet()) {
			final boolean videt = zastupne.contains(e.getKey());
			zmena |= e.getValue().isVisible() != videt;
			e.getValue().setVisible(videt);
		}
		if (zmena) {
			zavriSeznam();
			revalidate();
			repaint();
		}
	}

	/** Typy, jejichž oddíl uživatel ještě nezvolil. */
	public static Set<TypZdroje> zastupne(final KesoidUmisteniSouboru u) {
		final Set<TypZdroje> vysledek = EnumSet.noneOf(TypZdroje.class);
		if (u != null && u.getZapnutiFotek() == ZapnutiOddilu.NEZVOLENO) {
			vysledek.add(TypZdroje.FOTKY);
		}
		return vysledek;
	}

	/** Datové složky typů; ukazují se v řádcích typů tabulek a v bublině ikony. */
	public void setSlozky(final Map<TypZdroje, java.io.File> nove) {
		slozky = nove;
		if (uplna != null) {
			uplna.setSlozky(nove);
		}
		for (final JTabulkaZdroju t : detaily.values()) {
			t.setSlozky(nove);
		}
		obnov(stav);
	}

	/** Akce, která otevře Umístění souborů, pro nabídku řádku typu. */
	public void setUmisteniSouboru(final Runnable akce) {
		umisteniSouboru = akce;
		if (uplna != null) {
			uplna.setUmisteniSouboru(umisteniSouboruZPopupu());
		}
		for (final JTabulkaZdroju t : detaily.values()) {
			t.setUmisteniSouboru(umisteniSouboruZPopupu());
		}
	}

	/** Akce z tabulky v popupu nejdřív popup zavře, jako okno s chybami, aby nezůstal nad otevřeným dialogem. */
	private Runnable umisteniSouboruZPopupu() {
		if (umisteniSouboru == null) {
			return null;
		}
		return () -> {
			zavriPopupy();
			umisteniSouboru.run();
		};
	}

	/** Aktivní datové složky typů podle Nastavení. */
	public static Map<TypZdroje, java.io.File> slozky(final KesoidUmisteniSouboru u) {
		final Map<TypZdroje, java.io.File> vysledek = new EnumMap<>(TypZdroje.class);
		if (u != null) {
			pridejSlozku(vysledek, TypZdroje.GPX, u.getKesDir());
			pridejSlozku(vysledek, TypZdroje.GEOGET, u.getGeogetDataDir());
			pridejSlozku(vysledek, TypZdroje.GSAK, u.getGsakDataDir());
			pridejSlozku(vysledek, TypZdroje.OPENSAK, u.getOpensakDataDir());
			if (u.getPrvniSlozkaFotek() != null) {
				vysledek.put(TypZdroje.FOTKY, u.getPrvniSlozkaFotek());
			}
		}
		return vysledek;
	}

	private static void pridejSlozku(final Map<TypZdroje, java.io.File> slozky, final TypZdroje typ, final Filex slozka) {
		if (slozka != null && slozka.isActive()) {
			slozky.put(typ, slozka.getEffectiveFile());
		}
	}

	/** Typy, jejichž datová složka je v Nastavení zapnutá. */
	public static Set<TypZdroje> povoleneTypy(final KesoidUmisteniSouboru u) {
		final Set<TypZdroje> povolene = EnumSet.noneOf(TypZdroje.class);
		if (u == null) {
			return EnumSet.allOf(TypZdroje.class);
		}
		pridejKdyzAktivni(povolene, TypZdroje.GPX, u.getKesDir());
		pridejKdyzAktivni(povolene, TypZdroje.GEOGET, u.getGeogetDataDir());
		pridejKdyzAktivni(povolene, TypZdroje.GSAK, u.getGsakDataDir());
		pridejKdyzAktivni(povolene, TypZdroje.OPENSAK, u.getOpensakDataDir());
		if (u.getZapnutiFotek() == ZapnutiOddilu.ZAPNUTO && u.getZdrojeFotek().stream().anyMatch(ZdrojFotek::maSlozku)) {
			// I se všemi zdroji vypnutými, aby je šlo v podpanelu zase zapnout.
			povolene.add(TypZdroje.FOTKY);
		}
		return povolene;
	}

	private static void pridejKdyzAktivni(final Set<TypZdroje> povolene, final TypZdroje typ, final Filex slozka) {
		if (slozka != null && slozka.isActive()) {
			povolene.add(typ);
		}
	}

	public void setCasDat(final String cas) {
		casDat = cas;
		if (uplna != null) {
			uplna.setCasDat(cas);
		}
	}

	@Override
	public void addNotify() {
		super.addNotify();
		SwingUtilities.invokeLater(this::prizpusob);
	}

	@Override
	public void removeNotify() {
		popup.zastav();
		super.removeNotify();
	}

	/** Bublina celá nad blokem: u spodního okraje obrazovky by jinak skončila pod kurzorem a zachytila klik. */
	Point bublinaNadBlokem(final JComponent c, final MouseEvent e) {
		final String text = c.getToolTipText(e);
		if (text == null) {
			return null;
		}
		final JToolTip tip = c.createToolTip();
		tip.setTipText(text);
		final int vBloku = SwingUtilities.convertPoint(c, 0, 0, this).y;
		return new Point(e.getX(), -vBloku - tip.getPreferredSize().height - 2);
	}

	private static void natahni(final JComponent c) {
		c.setAlignmentY(CENTER_ALIGNMENT);
	}

	/**
	 * Komponenta zabere celou výšku bloku, aby plocha pro najetí a klik byla dost velká. Šířka se počítá pokaždé znovu: písmo vzhledu i měřítko obrazovky ji
	 * mění až po vytvoření bloku.
	 */
	private static Dimension natazena(final JComponent c) {
		return new Dimension(c.getPreferredSize().width, Integer.MAX_VALUE);
	}

	private static final class JNatazenyPopisek extends JLabel {
		private static final long serialVersionUID = 1L;

		JNatazenyPopisek(final String text) {
			super(text);
		}

		@Override
		public Dimension getMaximumSize() {
			return natazena(this);
		}
	}

	@Override
	public Dimension getPreferredSize() {
		final Dimension d = super.getPreferredSize();
		final Insets ins = getInsets();
		return new Dimension(d.width, Math.max(d.height, VYSKA + ins.top + ins.bottom));
	}

	@Override
	public Dimension getMaximumSize() {
		return getPreferredSize();
	}

	private int sirkaOkna() {
		final Window okno = SwingUtilities.getWindowAncestor(this);
		return okno != null ? okno.getWidth() : Integer.MAX_VALUE;
	}

	/** Když se stavový řádek nevejde do jednoho řádku, zůstane u zdrojů jen zaškrtávátko a ikona, bez názvů i bez popisku Zdroje. */
	public void setUsporny(final boolean usporny) {
		if (this.usporny != usporny) {
			this.usporny = usporny;
			prizpusob();
		}
	}

	public boolean isUsporny() {
		return usporny;
	}

	/** O kolik je úsporná podoba užší: popisek, názvy zdrojů a část mezer mezi nimi. */
	public int sirkaNazvu() {
		int sirka = popisek.getPreferredSize().width;
		for (final Map.Entry<TypZdroje, JLabel> e : nazvy.entrySet()) {
			if (bunky.get(e.getKey()).isVisible()) {
				sirka += e.getValue().getPreferredSize().width + MEZERA_BUNEK / 2;
			}
		}
		return sirka;
	}

	/** V úzkém okně jen zaškrtávátko a ikona, popupy se zúží. */
	void prizpusob() {
		final int sirka = sirkaOkna();
		final boolean kompaktni = sirka < PRAH_KOMPAKTNI || usporny;
		boolean zmena = popisek.isVisible() == usporny;
		popisek.setVisible(!usporny);
		for (final Component m : leveMezery) {
			m.setVisible(!usporny);
		}
		for (final JLabel n : nazvy.values()) {
			zmena |= n.isVisible() == kompaktni;
			n.setVisible(!kompaktni);
		}
		final Insets ramecek = RAMECEK_POPUPU.getBorderInsets(this);
		final int vyska = isShowing() ? getLocationOnScreen().y - popup.horniHranice() - ramecek.top - ramecek.bottom : Integer.MAX_VALUE;
		dostupnaSirka = sirka;
		dostupnaVyska = vyska;
		if (uplna != null) {
			uplna.nastavDostupnouSirku(sirka);
			uplna.nastavDostupnouVysku(vyska);
		}
		for (final JTabulkaZdroju t : detaily.values()) {
			t.nastavDostupnouSirku(sirka);
			t.nastavDostupnouVysku(vyska);
		}
		if (zmena) {
			revalidate();
			repaint();
		}
	}

	boolean isKompaktni() {
		return !nazvy.get(TypZdroje.GPX).isVisible();
	}

	private static JComponent obal(final JComponent obsah) {
		final JPanel obal = new JPanel(new BorderLayout());
		obal.setBorder(RAMECEK_POPUPU);
		obal.add(obsah);
		return obal;
	}

	/** Mění se jen ikony, texty bublin a barva názvu; velikost buněk zůstává, aby se nic v řádku neposouvalo. */
	public void obnov(final StavZdroju novy) {
		stav = novy;
		for (final TypZdroje typ : TypZdroje.values()) {
			final StavZdroje stavTypu = stav.getStavTypu(typ);
			final StavVyberu volba = stav.getStavVyberuTypu(typ);
			final boolean zapnuto = stavTypu != StavZdroje.VYPNUTO;
			final JButton z = zaskrtavatka.get(typ);
			z.setIcon(IkonyZdroju.zaskrtavatko(volba));
			z.setToolTipText(tooltipZaskrtavatka(typ, volba));
			final JLabel ikona = ikony.get(typ);
			ikona.setIcon(IkonyZdroju.proZdroj(stav, typ, null));
			ikona.setToolTipText(tooltipIkony(stav, typ, slozky.get(typ), hodiny.getAsLong()));
			final Cursor kurzor = ikona.getIcon() == IkonyZdroju.hodiny() ? Cursor.getPredefinedCursor(Cursor.HAND_CURSOR) : null;
			ikona.setCursor(kurzor);
			nazvy.get(typ).setCursor(kurzor);
			nazvy.get(typ).setForeground(zapnuto ? UIManager.getColor("Label.foreground") : sedaNazvu());
		}
		tocitko.nastav(ikony.values().stream().anyMatch(i -> i.getIcon() == IkonyZdroju.pro(StavZdroje.NACITA_SE)));
		if (ikony.values().stream().anyMatch(i -> i.getIcon() == IkonyZdroju.hodiny())) {
			odpocet.start();
		} else {
			odpocet.stop();
		}
		if (uplna != null) {
			uplna.obnov(stav);
		}
		for (final JTabulkaZdroju t : detaily.values()) {
			t.obnov(stav);
		}
		final JComponent viditelny = viditelny();
		if (viditelny != null && !viditelny.getSize().equals(viditelny.getPreferredSize())) {
			ukaz(viditelny, viditelny == souhrn ? null : kotvaTypu(viditelny), true);
		}
	}

	private static Color sedaNazvu() {
		final Color seda = UIManager.getColor("Label.disabledForeground");
		return seda != null ? seda : Color.GRAY;
	}

	private void obnovHodiny() {
		for (final Map.Entry<TypZdroje, JLabel> e : ikony.entrySet()) {
			if (e.getValue().getIcon() == IkonyZdroju.hodiny()) {
				e.getValue().setToolTipText(tooltipIkony(stav, e.getKey(), slozky.get(e.getKey()), hodiny.getAsLong()));
			}
		}
	}

	boolean beziOdpocet() {
		return odpocet.isRunning();
	}

	/** Databáze typu, jejichž změna čeká na kontrolu (ne ty, které se právě kontrolují). */
	static List<StavPolozky> cekajiciZmeny(final StavZdroju stav, final TypZdroje typ) {
		final List<StavPolozky> vysledek = new ArrayList<>();
		for (final StavPolozky p : stav.getPolozky(typ)) {
			final Long z = JTabulkaZdroju.zmena(stav, p);
			if (z != null && z != StavZdroju.ZMENA_KONTROLA) {
				vysledek.add(p);
			}
		}
		return vysledek;
	}

	private void prekresliTocitka() {
		for (final JLabel ikona : ikony.values()) {
			if (ikona.getIcon() == IkonyZdroju.pro(StavZdroje.NACITA_SE)) {
				ikona.repaint();
			}
		}
	}

	boolean animuje() {
		return tocitko.bezi();
	}

	static String tooltipZaskrtavatka(final TypZdroje typ, final StavVyberu volba) {
		final String zkratka = ZkratkyZdroju.text(typ);
		final String ve = zkratka == null ? "" : " (" + zkratka + ")";
		switch (volba) {
		case VYPNUTO:
			return typ.getNazev() + " zapnout" + ve + jenTypem(typ);
		case CASTECNE:
			return typ.getNazev() + " vypnout" + ve + " (načítá se jen část položek)" + jenTypem(typ);
		default:
			return typ.getNazev() + " vypnout" + ve + jenTypem(typ);
		}
	}

	private static String jenTypem(final TypZdroje typ) {
		return "; " + JTabulkaZdroju.KLAVESA_JEN + "+klik: jen " + typ.getNazev();
	}

	/** Stav typu; u zámku a chyby i dotčené položky. */
	static String tooltipIkony(final StavZdroju stav, final TypZdroje typ) {
		return tooltipIkony(stav, typ, null, System.currentTimeMillis());
	}

	/** Bublina ikony typu; se složkou ji ukáže na druhém řádku, šedě. */
	static String tooltipIkony(final StavZdroju stav, final TypZdroje typ, final java.io.File slozka, final long ted) {
		final String radekSlozky = slozka == null ? "" : "<br><font color=gray>" + JTabulkaZdroju.htmlCesty(slozka) + "</font>";
		final String problem = stav.getProblemSlozky(typ);
		if (problem != null) {
			return "<html>" + FString.html(typ.getNazev() + ": " + problem) + radekSlozky + "<br>" + FString.html(JTabulkaZdroju.RADA_SLOZKA);
		}
		if (IkonyZdroju.proZdroj(stav, typ, null) == IkonyZdroju.hodiny()) {
			return "<html>" + FString.html(textZmen(stav, typ, ted)) + radekSlozky;
		}
		final StavZdroje s = stav.getStavTypu(typ);
		if (s == StavZdroje.VYPNUTO) {
			return null;
		}
		final StringBuilder sb = new StringBuilder("<html>").append(FString.html(typ.getNazev() + ": " + JTabulkaZdroju.textStavu(s, postup(stav, typ)))).append(radekSlozky);
		if (s == StavZdroje.CEKA_NA_ZAPIS || s == StavZdroje.STAHUJE_SE || s == StavZdroje.CHYBA) {
			for (final StavPolozky p : stav.getPolozky(typ)) {
				if (p.isNacitat() && p.getStav() == s) {
					sb.append("<br>").append(FString.html(p.getNazev() + (p.getChyba() != null ? ": " + p.getChyba() : "")));
				}
			}
			if (s == StavZdroje.CEKA_NA_ZAPIS) {
				sb.append("<br>").append(FString.html(JTabulkaZdroju.RADA_ZAMCENO));
			} else if (s == StavZdroje.STAHUJE_SE) {
				sb.append("<br>").append(FString.html(JTabulkaZdroju.RADA_CLOUD));
			} else {
				sb.append("<br><i>").append(FString.html(JTabulkaZdroju.RADA_KLIK)).append("</i>");
			}
		}
		return sb.toString();
	}

	/** Čekající změny typu jednou větou, třeba „Detekována změna: Cesko.db3, kontrola změny za 0:12. Kliknutím načíst hned.“ */
	static String textZmen(final StavZdroju stav, final TypZdroje typ, final long ted) {
		final StringBuilder sb = new StringBuilder(JTabulkaZdroju.DETEKOVANA_ZMENA).append(": ");
		boolean prvni = true;
		for (final StavPolozky p : cekajiciZmeny(stav, typ)) {
			final long kdy = JTabulkaZdroju.zmena(stav, p);
			if (!prvni) {
				sb.append("; ");
			}
			prvni = false;
			sb.append(p.getNazev()).append(", ").append(kdy == StavZdroju.ZMENA_ZAPIS ? "zapisuje jiný program"
					: JTabulkaZdroju.cekaNaDalsi(stav, kdy, ted) ? JTabulkaZdroju.CEKA_NA_DALSI.toLowerCase(Locale.ROOT)
							: JTabulkaZdroju.KONTROLA_ZMENY.toLowerCase(Locale.ROOT) + " za " + JTabulkaZdroju.odpocet(stav.kontrolaZmenenych(), ted));
		}
		return sb.append(". " + JTabulkaZdroju.RADA_NACIST_HNED).toString();
	}

	private static int postup(final StavZdroju stav, final TypZdroje typ) {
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

	private Component kotvaTypu(final JComponent obsah) {
		for (final Map.Entry<TypZdroje, JComponent> e : popupyTypu.entrySet()) {
			if (e.getValue() == obsah) {
				return zaskrtavatka.get(e.getKey());
			}
		}
		return null;
	}

	/** Zobrazí tabulku všech zdrojů. */
	public void ukazSouhrn() {
		ukaz(souhrn(), null, false);
	}

	/** Zobrazí jen zdroje jednoho typu. */
	public void ukazTyp(final TypZdroje typ) {
		ukaz(popupTypu(typ), zaskrtavatka.get(typ), false);
	}

	/** Úplná tabulka je zarovnaná k pravému okraji bloku, detail k buňce typu; vždy těsně nad blokem a uvnitř obrazovky. */
	private void ukaz(final JComponent obsah, final Component kotva, final boolean znovu) {
		popup.ukaz(obsah, kotva, znovu);
	}

	Point polohaPopupu(final Dimension d, final Component kotva) {
		return popup.poloha(d, kotva);
	}

	public void zavriSeznam() {
		popup.zavri();
	}

	/** Obsah zobrazeného popupu, nebo null. */
	JComponent viditelny() {
		return popup.viditelny();
	}

	JComponent getObsahSouhrnu() {
		return souhrn();
	}

	JComponent getObsahDetailu(final TypZdroje typ) {
		return popupTypu(typ);
	}

	/** Myš vjela na popisek či název: popup se otevře nebo přepne, až na něm vydrží. */
	void naCil(final JComponent obsah, final Runnable ukazani, final long ted) {
		popup.naCil(obsah, ukazani, ted);
	}

	void opustenCil(final JComponent obsah) {
		popup.opustenCil(obsah);
	}

	void tik(final Point mys, final long ted) {
		popup.tik(mys, ted);
	}

	/** Co plocha bloku dělá. */
	enum Druh {
		UPLNA_TABULKA, PREPINA, DETAIL, TOOLTIP
	}

	/** Plocha bloku, která reaguje na najetí nebo klik; souřadnice v bloku. */
	static final class Oblast {
		final Rectangle plocha;
		final Druh druh;
		final TypZdroje typ;

		Oblast(final Rectangle plocha, final Druh druh, final TypZdroje typ) {
			this.plocha = plocha;
			this.druh = druh;
			this.typ = typ;
		}
	}

	/** Plochy, ve kterých blok reaguje; mezery mezi nimi nereagují. */
	List<Oblast> oblasti() {
		final List<Oblast> oblasti = new ArrayList<>();
		oblasti.add(new Oblast(plocha(popisek), Druh.UPLNA_TABULKA, null));
		for (final TypZdroje typ : TypZdroje.values()) {
			if (!bunky.get(typ).isVisible()) {
				continue;
			}
			oblasti.add(new Oblast(plocha(zaskrtavatka.get(typ)), Druh.PREPINA, typ));
			final boolean bezNazvu = !nazvy.get(typ).isVisible();
			oblasti.add(new Oblast(plocha(ikony.get(typ)), bezNazvu ? Druh.DETAIL : Druh.TOOLTIP, typ));
			if (!bezNazvu) {
				oblasti.add(new Oblast(plocha(nazvy.get(typ)), Druh.DETAIL, typ));
			}
		}
		return oblasti;
	}

	private Rectangle plocha(final Component c) {
		return SwingUtilities.convertRectangle(c.getParent(), c.getBounds(), this);
	}

	JPanel getBunka(final TypZdroje typ) {
		return bunky.get(typ);
	}

	JButton getZaskrtavatko(final TypZdroje typ) {
		return zaskrtavatka.get(typ);
	}

	JLabel getIkona(final TypZdroje typ) {
		return ikony.get(typ);
	}

	JLabel getNazev(final TypZdroje typ) {
		return nazvy.get(typ);
	}

	JLabel getPopisek() {
		return popisek;
	}

	JLabel getZastupnySymbol(final TypZdroje typ) {
		return zastupneSymboly.get(typ);
	}

	JComponent getNabidka(final TypZdroje typ) {
		return nabidka(typ);
	}

	boolean jsouTabulkyVytvoreny() {
		return uplna != null || !detaily.isEmpty();
	}

	JTabulkaZdroju getUplna() {
		souhrn();
		return uplna;
	}

	JTabulkaZdroju getDetail(final TypZdroje typ) {
		popupTypu(typ);
		return detaily.get(typ);
	}
}
