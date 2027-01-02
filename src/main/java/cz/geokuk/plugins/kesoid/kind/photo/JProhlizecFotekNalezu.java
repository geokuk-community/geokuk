package cz.geokuk.plugins.kesoid.kind.photo;

import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import javax.swing.*;

import cz.geokuk.plugins.kesoid.importek.DvojiceRawJpg;
import cz.geokuk.plugins.kesoid.importek.KatalogFotek.FotkaVKatalogu;

/**
 * Obsah okénka fotek z nálezu: vybraná fotka ve velikosti okna, šipky, popis se štítky, proužek malých náhledů, Otevřít a Otevřít složku. Fotku jde dočasně otočit a zvětšit
 * (kolečko, tažení, dvojklik, klávesy R, +, -, 0, 1). Mnoho fotek se ukáže v mřížce náhledů; G přepíná mezi mřížkou a fotkou, Enter a dvojklik otevře fotku.
 */
final class JProhlizecFotekNalezu extends JPanel {

	private static final long serialVersionUID = 1L;
	/** Od tolika fotek se okénko otevře v mřížce. */
	static final int MRIZKA_OD = 13;
	private static final String FOTKA = "fotka";
	private static final String MRIZKA = "mrizka";

	private final transient NahledyFotek nahledy;
	private final transient VelkeFotky velke;
	private final PlatnoFotky velky = new PlatnoFotky();
	private final JPopisFotky popis = new JPopisFotky();
	/** Sousední keše podle cesty fotky, u kterých je fotka také. */
	private transient Map<String, String> takeUKesi = Map.of();
	private transient Consumer<FotkaVKatalogu> priVyberu = f -> {};
	private final JButton predchozi = new JButton("←");
	private final JButton dalsi = new JButton("→");
	private final JButton otevrit = new JButton("Otevřít");
	private final JButton otevritSlozku = new JButton("Otevřít složku");
	private final JPanel prouzek = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
	private final JMrizkaFotek mrizka;
	private final CardLayout karty = new CardLayout();
	private final JPanel stredKarty = new JPanel(karty);
	private final JScrollPane posuvnikProuzku;
	private boolean vMrizce;
	/** Okénko se s těmito fotkami otevřelo v mřížce; Esc z fotky se do ní vrátí. */
	private boolean otevrenoVMrizce;
	private transient CasVuciNalezu vuciNalezu;
	private transient List<FotkaVKatalogu> fotky = List.of();
	private int vybrana;
	/** Datum, čas a čas vůči nálezu vybrané fotky. */
	private String casFotky = "";
	/** Vlastnost s vybranou fotkou ({@link FotkaVKatalogu}), null bez fotek. */
	static final String VYBRANA = "vybrana";

	JProhlizecFotekNalezu(final NahledyFotek nahledy) {
		this(nahledy, new VelkeFotky());
	}

	JProhlizecFotekNalezu(final NahledyFotek nahledy, final VelkeFotky velke) {
		this.nahledy = nahledy;
		this.velke = velke;
		mrizka = new JMrizkaFotek(new NahledyFotek(JMrizkaFotek.STRANA, JMrizkaFotek.V_PAMETI, "Náhledy mřížky fotek"), this::vyber, i -> {
			vyber(i);
			prepni(false);
		});
		setLayout(new BorderLayout(4, 4));
		setBorder(BorderFactory.createEmptyBorder(6, 6, 6, 6));
		velky.addComponentListener(new ComponentAdapter() {
			@Override
			public void componentResized(final ComponentEvent e) {
				nactiVelkou();
			}
		});
		velky.addPropertyChangeListener(PlatnoFotky.ZOBRAZENI, e -> {
			aktualizujPopis();
			nactiVelkou();
		});
		predchozi.setToolTipText("Předchozí fotka (šipka vlevo)");
		dalsi.setToolTipText("Další fotka (šipka vpravo)");
		otevrit.setToolTipText("Otevře fotku v programu systému (Enter)");
		otevritSlozku.setToolTipText("Otevře složku fotky ve správci souborů a fotku v ní označí");
		predchozi.addActionListener(e -> posun(-1));
		dalsi.addActionListener(e -> posun(1));
		otevrit.addActionListener(e -> NahledyVPruhu.otevri(soubor()));
		otevritSlozku.addActionListener(e -> NahledyVPruhu.ukazVeSlozce(soubor()));
		final JPanel stred = new JPanel(new BorderLayout());
		stred.add(predchozi, BorderLayout.WEST);
		stredKarty.add(velky, FOTKA);
		stredKarty.add(mrizka, MRIZKA);
		stred.add(stredKarty, BorderLayout.CENTER);
		stred.add(dalsi, BorderLayout.EAST);
		stred.add(popis, BorderLayout.SOUTH);
		final JPanel tlacitka = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 0));
		tlacitka.add(otevrit);
		tlacitka.add(otevritSlozku);
		final JScrollPane posuvnik = new JScrollPane(prouzek, ScrollPaneConstants.VERTICAL_SCROLLBAR_NEVER, ScrollPaneConstants.HORIZONTAL_SCROLLBAR_AS_NEEDED);
		posuvnik.setBorder(BorderFactory.createEmptyBorder());
		// Šipky listují fotkami, posuvník proužku je nesmí přebírat.
		posuvnik.getInputMap(WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(KeyStroke.getKeyStroke(KeyEvent.VK_LEFT, 0), "none");
		posuvnik.getInputMap(WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(KeyStroke.getKeyStroke(KeyEvent.VK_RIGHT, 0), "none");
		posuvnik.setPreferredSize(new Dimension(6 * (NahledyVPruhu.STRANA + 6), NahledyVPruhu.STRANA + 24));
		posuvnikProuzku = posuvnik;
		final JPanel dole = new JPanel(new BorderLayout(0, 4));
		dole.add(posuvnik, BorderLayout.CENTER);
		dole.add(tlacitka, BorderLayout.SOUTH);
		add(stred, BorderLayout.CENTER);
		add(dole, BorderLayout.SOUTH);
		klavesa(KeyEvent.VK_LEFT, "predchozi", () -> posun(-1));
		klavesa(KeyEvent.VK_RIGHT, "dalsi", () -> posun(1));
		klavesa(KeyEvent.VK_ENTER, "otevrit", () -> {
			if (vMrizce) {
				prepni(false);
			} else {
				NahledyVPruhu.otevri(soubor());
			}
		});
		klavesa(KeyEvent.VK_G, "mrizka", () -> prepni(!vMrizce));
		klavesa(KeyEvent.VK_UP, "nahoru", () -> oRadky(-1));
		klavesa(KeyEvent.VK_DOWN, "dolu", () -> oRadky(1));
		klavesa(KeyEvent.VK_PAGE_UP, "stranaNahoru", () -> oRadky(-mrizka.radkuNaStranku()));
		klavesa(KeyEvent.VK_PAGE_DOWN, "stranaDolu", () -> oRadky(mrizka.radkuNaStranku()));
		klavesa(KeyEvent.VK_HOME, "prvni", () -> vyberKrajni(0));
		klavesa(KeyEvent.VK_END, "posledni", () -> vyberKrajni(fotky.size() - 1));
		klavesa(KeyStroke.getKeyStroke(KeyEvent.VK_R, 0), "otocVpravo", veFotce(() -> velky.otoc(1)));
		klavesa(KeyStroke.getKeyStroke(KeyEvent.VK_R, InputEvent.SHIFT_DOWN_MASK), "otocVlevo", veFotce(() -> velky.otoc(-1)));
		klavesa(KeyStroke.getKeyStroke('+'), "zvetsit", veFotce(() -> velky.zoomKolemStredu(PlatnoFotky.KROK_ZOOMU)));
		klavesa(KeyStroke.getKeyStroke('-'), "zmensit", veFotce(() -> velky.zoomKolemStredu(1 / PlatnoFotky.KROK_ZOOMU)));
		klavesa(KeyStroke.getKeyStroke('0'), "prizpusobit", veFotce(velky::prizpusob));
		klavesa(KeyStroke.getKeyStroke('1'), "sto", veFotce(() -> velky.zoomKolemStredu(1 / velky.getZoom())));
	}

	/** Otočení a zoom platí jen pro fotku, v mřížce nic nedělají. */
	private Runnable veFotce(final Runnable akce) {
		return () -> {
			if (!vMrizce) {
				akce.run();
			}
		};
	}

	/** Šipky nahoru a dolů a stránky posouvají výběr po řádcích mřížky; ve fotce nic. */
	private void oRadky(final int radku) {
		if (vMrizce && !fotky.isEmpty()) {
			vyber(JMrizkaFotek.oRadky(vybrana, fotky.size(), mrizka.sloupcu(), radku));
		}
	}

	private void vyberKrajni(final int index) {
		if (!fotky.isEmpty()) {
			vyber(index);
		}
	}

	/** Přepne mezi mřížkou náhledů a fotkou; vybraná fotka zůstává. */
	void prepni(final boolean mrizkou) {
		vMrizce = mrizkou && !fotky.isEmpty();
		karty.show(stredKarty, vMrizce ? MRIZKA : FOTKA);
		predchozi.setVisible(!vMrizce);
		dalsi.setVisible(!vMrizce);
		posuvnikProuzku.setVisible(!vMrizce);
		if (vMrizce) {
			mrizka.vyber(vybrana);
		} else {
			nactiVelkou();
		}
		aktualizujPopis();
		revalidate();
		repaint();
	}

	boolean jeVMrizce() {
		return vMrizce;
	}

	/** Esc ve fotce se vrátí do mřížky, když se okénko otevřelo v ní. @return false, když se má okénko zavřít */
	boolean zpet() {
		if (!vMrizce && otevrenoVMrizce) {
			prepni(true);
			return true;
		}
		return false;
	}

	private void klavesa(final int klavesa, final String jmeno, final Runnable akce) {
		klavesa(KeyStroke.getKeyStroke(klavesa, 0), jmeno, akce);
	}

	/** Znakové klávesy (+, -, 0, 1) jdou jako napsaný znak, platí tak na číselné řadě i na numerické klávesnici. */
	private void klavesa(final KeyStroke klavesa, final String jmeno, final Runnable akce) {
		getInputMap(WHEN_IN_FOCUSED_WINDOW).put(klavesa, jmeno);
		getActionMap().put(jmeno, new AbstractAction() {
			private static final long serialVersionUID = 1L;

			@Override
			public void actionPerformed(final ActionEvent e) {
				akce.run();
			}
		});
	}

	void ukaz(final List<FotkaVKatalogu> nove, final int index) {
		ukaz(nove, index, null);
	}

	/** @param vuci čas nebo den nálezu pro popis, kdy byla fotka pořízena; null bez něj */
	void ukaz(final List<FotkaVKatalogu> nove, final int index, final CasVuciNalezu vuci) {
		vuciNalezu = vuci;
		takeUKesi = Map.of();
		fotky = List.copyOf(nove);
		prouzek.removeAll();
		for (int i = 0; i < fotky.size(); i++) {
			final int ktera = i;
			final JComponent nahled = NahledyVPruhu.tlacitko(nahledy, fotky.get(i), () -> vyber(ktera));
			nahled.setFocusable(false);
			prouzek.add(nahled);
		}
		prouzek.revalidate();
		mrizka.ukaz(fotky);
		vyber(fotky.isEmpty() ? 0 : Math.floorMod(index, fotky.size()));
		prepni(vMrizce);
	}

	/** Nově otevřené fotky: s mnoha fotkami mřížka, jinak fotka. Jiný výběr fotek téže keše ({@link #ukaz}) zobrazení nemění. */
	void otevri(final List<FotkaVKatalogu> nove, final int index, final CasVuciNalezu vuci) {
		otevri(nove, index, vuci, nove.size() >= MRIZKA_OD);
	}

	/** Nově otevřené fotky v mřížce, nebo jako fotka. */
	void otevri(final List<FotkaVKatalogu> nove, final int index, final CasVuciNalezu vuci, final boolean mrizkou) {
		otevrenoVMrizce = mrizkou;
		vMrizce = otevrenoVMrizce;
		ukaz(nove, index, vuci);
	}

	/** Jiný výběr fotek téže keše; zůstane vybraná stejná fotka, a když ve výběru není, ta časově nejbližší. */
	void zmenVyber(final List<FotkaVKatalogu> nove) {
		final FotkaVKatalogu byla = vybranaFotka();
		final Map<String, String> takeU = takeUKesi;
		ukaz(nove, nejblizsi(nove, byla), vuciNalezu);
		setTakeU(takeU);
	}

	private static int nejblizsi(final List<FotkaVKatalogu> fotky, final FotkaVKatalogu fotka) {
		if (fotka == null) {
			return 0;
		}
		int nejblizsi = 0;
		long nejmene = Long.MAX_VALUE;
		for (int i = 0; i < fotky.size(); i++) {
			final FotkaVKatalogu f = fotky.get(i);
			if (f.cesta().equals(fotka.cesta())) {
				return i;
			}
			if (f.porizeno() != null && fotka.porizeno() != null) {
				final long d = Math.abs(java.time.Duration.between(f.porizeno(), fotka.porizeno()).toSeconds());
				if (d < nejmene) {
					nejmene = d;
					nejblizsi = i;
				}
			}
		}
		return nejblizsi;
	}

	/** Vybere fotku podle cesty, když je ve výběru. */
	void vyberFotku(final FotkaVKatalogu fotka) {
		for (int i = 0; i < fotky.size(); i++) {
			if (fotky.get(i).cesta().equals(fotka.cesta())) {
				vyber(i);
				return;
			}
		}
	}

	/** Kdo se dozví o vybrané fotce (null bez fotek). */
	void setPriVyberu(final Consumer<FotkaVKatalogu> priVyberu) {
		this.priVyberu = priVyberu;
	}

	/** U kterých sousedních keší je fotka podle cesty také, například „GC123 Název“. */
	void setTakeU(final Map<String, String> kese) {
		takeUKesi = Map.copyOf(kese);
		aktualizujPopis();
	}

	/** Také u sousedního nálezu, bez polohy, RAW. */
	private List<JPopisFotky.Stitek> stitky(final FotkaVKatalogu fotka) {
		final List<JPopisFotky.Stitek> stitky = new ArrayList<>();
		final String kese = takeUKesi.get(fotka.cesta());
		if (kese != null) {
			stitky.add(new JPopisFotky.Stitek("také u " + kese, "Fotka patří i k nálezu " + kese, true));
		}
		if (fotka.poloha() == null) {
			stitky.add(new JPopisFotky.Stitek("bez polohy", "Fotka nemá polohu, k nálezu patří podle času pořízení", false));
		}
		final String jmeno = new File(fotka.cesta()).getName();
		if (DvojiceRawJpg.jeRaw(jmeno)) {
			stitky.add(new JPopisFotky.Stitek("RAW", jmeno, false));
		}
		return stitky;
	}

	/** Například „1. 6. 2026 10:01 · −25 min od nálezu“; bez času pořízení prázdné. */
	private String cas(final FotkaVKatalogu fotka) {
		final String vuci = vuciNalezu == null ? "" : vuciNalezu.popis(fotka.porizeno());
		final String porizeno = NahledyVPruhu.casPorizeni(fotka);
		return vuci.isEmpty() ? porizeno : porizeno + " · " + vuci;
	}

	JComponent nahledVProuzku(final int i) {
		return (JComponent) prouzek.getComponent(i);
	}

	/** O kolik fotek dál; za poslední je zase první. */
	void posun(final int o) {
		if (!fotky.isEmpty()) {
			vyber(Math.floorMod(vybrana + o, fotky.size()));
		}
	}

	private void vyber(final int index) {
		vybrana = index;
		priVyberu.accept(vybranaFotka());
		final boolean jsou = !fotky.isEmpty();
		predchozi.setEnabled(fotky.size() > 1);
		dalsi.setEnabled(fotky.size() > 1);
		otevrit.setEnabled(jsou);
		otevritSlozku.setEnabled(jsou);
		if (!jsou) {
			velky.setObrazek(null, true);
			velky.setZprava(null);
			aktualizujPopis();
			firePropertyChange(VYBRANA, null, null);
			return;
		}
		final FotkaVKatalogu fotka = fotky.get(index);
		velky.setZprava(ObrazekFotky.zpravaBezNahledu(fotka.cesta()));
		casFotky = cas(fotka);
		velky.zrusZobrazeni();
		aktualizujPopis();
		firePropertyChange(VYBRANA, null, fotka);
		final Runnable[] poNacteni = new Runnable[1];
		poNacteni[0] = () -> {
			if (vybranaFotka() == fotka && !velky.maVelkou()) {
				final Icon nahled = nahledy.najdi(fotka.cesta(), fotka.orientace(), poNacteni[0]);
				velky.setObrazek(nahled instanceof final ImageIcon ii ? ii.getImage() : null, true);
			}
		};
		velky.setObrazek(null, true);
		poNacteni[0].run();
		nactiVelkou();
		final Component c = prouzek.getComponentCount() > index ? prouzek.getComponent(index) : null;
		if (c instanceof final JComponent jc) {
			jc.scrollRectToVisible(new Rectangle(0, 0, jc.getWidth(), jc.getHeight()));
		}
		mrizka.vyber(index);
	}

	FotkaVKatalogu vybranaFotka() {
		return vybrana < fotky.size() ? fotky.get(vybrana) : null;
	}

	/** Vybraná fotka ve velikosti plátna; do jejího načtení zůstává náhled. */
	private void nactiVelkou() {
		final FotkaVKatalogu fotka = vybranaFotka();
		// V mřížce se velká fotka nečte, načte se až s přepnutím na fotku.
		if (fotka == null || vMrizce || velky.getWidth() <= 0 || velky.getHeight() <= 0) {
			return;
		}
		final int strana = Math.max(VelkeFotky.strana(velky.getWidth(), velky.getHeight(), velky.meritkoObrazovky()), VelkeFotky.zaokrouhli(velky.potrebnaDelsi()));
		final Runnable[] poNacteni = new Runnable[1];
		poNacteni[0] = () -> {
			// Jiný výběr téže keše přináší tytéž fotky v nových instancích.
			if (fotka.equals(vybranaFotka())) {
				final BufferedImage obrazek = velke.najdi(fotka.cesta(), fotka.orientace(), strana, poNacteni[0]);
				if (obrazek != null && obrazek != velky.getObrazek()) {
					velky.setObrazek(obrazek, false, velke.puvodniDelsi(fotka.cesta()));
				}
			}
		};
		poNacteni[0].run();
	}

	/** Popis fotky, a když je otočená nebo zvětšená, i jak. */
	private void aktualizujPopis() {
		final FotkaVKatalogu fotka = vybranaFotka();
		if (fotka == null) {
			popis.nastav("", "", "", List.of());
			return;
		}
		final String dodatek = vMrizce ? " · dvojklik nebo Enter: fotka" : popisZobrazeni(velky.getOtoceni(), velky.jePrizpusobena() ? null : velky.getZoom());
		final String cas = casFotky.isEmpty() && !dodatek.isEmpty() ? dodatek.substring(3) : casFotky + dodatek;
		popis.nastav((vybrana + 1) + " / " + fotky.size(), new File(fotka.cesta()).getName(), cas, stitky(fotka));
	}

	/** Například „ · 150 % · otočeno o 90° vpravo“; prázdné, když je fotka celá a neotočená. */
	static String popisZobrazeni(final int otoceni, final Double zoom) {
		final StringBuilder sb = new StringBuilder();
		if (zoom != null) {
			sb.append(" · ").append(Math.round(zoom * 100)).append(" %");
		}
		if (otoceni != 0) {
			sb.append(" · otočeno o ").append(otoceni == 2 ? "180°" : otoceni == 1 ? "90° vpravo" : "90° vlevo");
		}
		return sb.toString();
	}

	/** S novým otevřením okénka se velké fotky čtou znovu. */
	void zapomenVelke() {
		velke.zapomen();
	}

	/** Pro testy. */
	PlatnoFotky platno() {
		return velky;
	}

	private File soubor() {
		return fotky.isEmpty() ? null : new File(fotky.get(vybrana).cesta());
	}

	/** Pro testy. */
	boolean vMrizce() {
		return vMrizce;
	}

	/** Pro testy. */
	int vybrana() {
		return vybrana;
	}

	/** Pro testy. */
	String popis() {
		return popis.text();
	}

	/** Pro testy. */
	JPopisFotky popisFotky() {
		return popis;
	}

	/** Pro testy: štítky vybrané fotky. */
	List<String> stitky() {
		return popis.stitky().stream().map(JPopisFotky.Stitek::text).toList();
	}

	/** Pro testy. */
	boolean jeVidetProuzek() {
		return posuvnikProuzku.isVisible();
	}

	/** Pro testy. */
	JMrizkaFotek mrizka() {
		return mrizka;
	}

	/** Pro testy. */
	int nahledu() {
		return prouzek.getComponentCount();
	}
}
