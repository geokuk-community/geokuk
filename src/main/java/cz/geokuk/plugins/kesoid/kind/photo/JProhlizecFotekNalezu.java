package cz.geokuk.plugins.kesoid.kind.photo;

import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.List;

import javax.swing.*;

import cz.geokuk.plugins.kesoid.importek.KatalogFotek.FotkaVKatalogu;

/**
 * Obsah okénka fotek z nálezu: vybraná fotka ve velikosti okna, šipky, proužek malých náhledů, Otevřít a Otevřít složku. Fotku jde dočasně otočit a zvětšit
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
	private final JLabel popis = new JLabel(" ", SwingConstants.CENTER);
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
	private String popisFotky = " ";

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
		otevrenoVMrizce = nove.size() >= MRIZKA_OD;
		vMrizce = otevrenoVMrizce;
		ukaz(nove, index, vuci);
	}

	/** Například „ · −25 min od nálezu“; prázdné bez času pořízení nebo nálezu. */
	private String vuciNalezu(final FotkaVKatalogu fotka) {
		final String vuci = vuciNalezu == null ? "" : vuciNalezu.popis(fotka.porizeno());
		return vuci.isEmpty() ? "" : " · " + vuci;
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
		final boolean jsou = !fotky.isEmpty();
		predchozi.setEnabled(fotky.size() > 1);
		dalsi.setEnabled(fotky.size() > 1);
		otevrit.setEnabled(jsou);
		otevritSlozku.setEnabled(jsou);
		if (!jsou) {
			velky.setObrazek(null, true);
			popis.setText(" ");
			return;
		}
		final FotkaVKatalogu fotka = fotky.get(index);
		popisFotky = (index + 1) + " / " + fotky.size() + ": " + NahledyVPruhu.popis(fotka) + vuciNalezu(fotka);
		velky.zrusZobrazeni();
		aktualizujPopis();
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

	private FotkaVKatalogu vybranaFotka() {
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
			if (vybranaFotka() == fotka) {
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
		if (fotky.isEmpty()) {
			popis.setText(" ");
			return;
		}
		popis.setText(popisFotky + (vMrizce ? " · dvojklik nebo Enter: fotka" : popisZobrazeni(velky.getOtoceni(), velky.jePrizpusobena() ? null : velky.getZoom())));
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
	int vybrana() {
		return vybrana;
	}

	/** Pro testy. */
	String popis() {
		return popis.getText();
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
