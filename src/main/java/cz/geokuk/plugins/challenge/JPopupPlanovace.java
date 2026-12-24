package cz.geokuk.plugins.challenge;

import java.awt.*;
import java.awt.event.AWTEventListener;
import java.awt.event.ActionEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.function.Supplier;

import javax.swing.*;
import javax.swing.border.CompoundBorder;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;

import cz.geokuk.core.coordinates.Wgs;
import cz.geokuk.framework.JSlide0;
import cz.geokuk.framework.RozmisteniPrekryvu;

/**
 * Popup plánovače challenge pod odznakem pruhu: název, pravidla a střed, shrnutí a chybějící sektory po kružnici (klik na řádek vybere sektor) nebo matice D/T. Leží ve vrstvě mapy a
 * myš zachytává jen ve svém obdélníku; zavře se klávesou Esc, kliknutím mimo (klik se přitom neztratí) nebo znovu kliknutím na odznak.
 */
public class JPopupPlanovace extends JSlide0 {

	private static final long serialVersionUID = 1L;

	/** Aspoň tolik, aby popup u 360° nebyl nižší než u D/T; výška řádku závisí na písmu, proto řádek rezervy (na macOS chyběl 1 px). */
	static final int RADKU_SEZNAMU = 12;

	/** Vznikne až při prvním otevření, ať nezdržuje start. */
	private transient Obsah obsah;
	private transient Supplier<Wgs> stredMapy = () -> null;
	private transient Supplier<Wgs> domov = () -> null;
	private transient ChallengeModel model;
	private boolean otevreno;
	private transient AWTEventListener mimo;
	private transient Supplier<? extends Collection<Rectangle>> prekazky = Collections::emptyList;

	public JPopupPlanovace() {
		setOpaque(false);
		setLayout(null);
		setVisible(false);
		getInputMap(WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke("ESCAPE"), "zavriPopupPlanovace");
		getActionMap().put("zavriPopupPlanovace", new AbstractAction() {
			private static final long serialVersionUID = 1L;

			@Override
			public boolean isEnabled() {
				return otevreno;
			}

			@Override
			public void actionPerformed(final ActionEvent e) {
				zavri();
			}
		});
	}

	Obsah obsah() {
		if (obsah == null) {
			obsah = new Obsah();
			obsah.stredMapy = () -> stredMapy.get();
			obsah.domov = () -> domov.get();
			obsah.setNaKlikRadku(this::klikNaRadek);
			obsah.matice.setNaVyber(this::vyberPolicko);
			obsah.nasobnostMin.addActionListener(e -> zmenNasobnost(-1));
			obsah.nasobnostPlus.addActionListener(e -> zmenNasobnost(1));
			add(obsah);
		}
		return obsah;
	}

	public void inject(final ChallengeModel model) {
		this.model = model;
	}

	public void inject(final cz.geokuk.plugins.refbody.RefbodyModel refbodyModel) {
		setDomov(refbodyModel::getHc);
	}

	public void inject(final cz.geokuk.core.coord.VyrezModel vyrezModel) {
		setStredMapy(() -> vyrezModel.getMoord() == null ? null : vyrezModel.getMoord().getMoustred().toWgs());
	}

	/** Střed mapy pro dovětek „mimo výřez“. */
	void setStredMapy(final Supplier<Wgs> stredMapy) {
		this.stredMapy = stredMapy;
	}

	/** Domovské souřadnice pro řádek „Střed: domov …“. */
	void setDomov(final Supplier<Wgs> domov) {
		this.domov = domov;
	}

	/** Dovětek „mimo výřez“ s šipkou a vzdáleností se po posunu mapy přepočítá. */
	public void onEvent(final cz.geokuk.core.coord.VyrezChangedEvent event) {
		if (otevreno && model != null && model.jePruhViditelny() && obsah.mimoVyrez.isVisible()) {
			obnov();
		}
	}

	public void onEvent(final cz.geokuk.plugins.refbody.DomaciSouradniceSeZmenilyEvent event) {
		if (otevreno && model != null && model.jePruhViditelny()) {
			obnov();
		}
	}

	/** Panely v rozích mapy a legenda, do kterých popup nesmí zasahovat (souřadnice mapy). */
	public void setPrekazky(final Supplier<? extends Collection<Rectangle>> prekazky) {
		this.prekazky = prekazky;
	}

	public void onEvent(final ChallengeZmenenyEvent event) {
		if (!otevreno) {
			return;
		}
		if (model == null || !model.jePruhViditelny()) {
			zavri();
		} else {
			obnov();
		}
	}

	public boolean jeOtevreno() {
		return otevreno;
	}

	/** Otevře popup, nebo ho zavře, když je otevřený (klik na odznak). */
	public void prepni() {
		if (otevreno) {
			zavri();
		} else {
			otevri();
		}
	}

	void otevri() {
		if (model == null || !model.jePruhViditelny()) {
			return;
		}
		otevreno = true;
		obnov();
		setVisible(true);
		if (mimo == null) {
			mimo = this::mysKdekoli;
			try {
				Toolkit.getDefaultToolkit().addAWTEventListener(mimo, AWTEvent.MOUSE_EVENT_MASK);
			} catch (final SecurityException e) {
				mimo = null;
			}
		}
		revalidate();
		repaint();
	}

	void zavri() {
		otevreno = false;
		if (mimo != null) {
			Toolkit.getDefaultToolkit().removeAWTEventListener(mimo);
			mimo = null;
		}
		setVisible(false);
		repaint();
	}

	/** Při odebrání z okna se popup zavře, ať po něm nezůstane globální posluchač myši. */
	@Override
	public void removeNotify() {
		if (otevreno) {
			zavri();
		}
		super.removeNotify();
	}

	/**
	 * Stisk myši mimo popup ho zavře; událost dál normálně pokračuje. Stisk na odznaku nechá na odznaku, ten popup přepíná sám; stisk na ◀ ▶, Jen kandidáti, Sektory a Štítky ho nechá otevřený a
	 * akci provede lišta.
	 */
	void mysKdekoli(final AWTEvent e) {
		if (e.getID() != MouseEvent.MOUSE_PRESSED || !otevreno || !(e instanceof MouseEvent)) {
			return;
		}
		final MouseEvent me = (MouseEvent) e;
		final Component zdroj = me.getComponent();
		if (zdroj == null || SwingUtilities.isDescendingFrom(zdroj, obsah)) {
			return;
		}
		final Point p = SwingUtilities.convertPoint(zdroj, me.getPoint(), this);
		if (JPruhPlanovace.oblastOdznaku(getWidth(), prekazky.get()).contains(p)) {
			return;
		}
		final Challenge zobrazena = model == null ? null : model.zobrazena();
		for (final Rectangle ovladani : JPruhPlanovace.oblastiOvladani(getWidth(), prekazky.get(), zobrazena == null || JPruhPlanovace.maSektory(zobrazena.typ()))) {
			if (ovladani.contains(p)) {
				return;
			}
		}
		zavri();
	}

	@Override
	public boolean contains(final int x, final int y) {
		return otevreno && obsah.getBounds().contains(x, y);
	}

	@Override
	public void doLayout() {
		if (obsah == null) {
			return;
		}
		final Dimension pref = obsah.getPreferredSize();
		Rectangle r = poloha(getSize(), pref, prekazky.get());
		if (r.height < pref.height) {
			// Obsah se posouvá a posuvník nesmí ubrat šířku prvkům.
			r = poloha(getSize(), new Dimension(pref.width + obsah.sirkaPosuvniku(), pref.height), prekazky.get());
		}
		obsah.setBounds(r);
	}

	/** Popup v souřadnicích mapy, viz {@link RozmisteniPrekryvu#popupPlanovace}; měřítko dole je také překážka. */
	static Rectangle poloha(final Dimension mapa, final Dimension pozadovana, final Collection<Rectangle> prekazky) {
		final List<Rectangle> vse = new ArrayList<>(prekazky);
		vse.add(RozmisteniPrekryvu.meritko(mapa));
		return RozmisteniPrekryvu.popupPlanovace(mapa, JPruhPlanovace.oblastOdznaku(mapa.width, prekazky), pozadovana, vse);
	}

	/** Prodleva, po které se násobnost uloží; rychlé klikání na ◀ ▶ dá jedno uložení a jeden přepočet. */
	static final int ODKLAD_NASOBNOSTI_MS = 300;
	private final transient javax.swing.Timer casovacNasobnosti = new javax.swing.Timer(ODKLAD_NASOBNOSTI_MS, e -> ulozNasobnost());
	private int cekajiciNasobnost;
	/** Challenge, ke které patří čekající násobnost; uloží se k ní, i kdyby se mezitím zobrazila jiná. */
	private transient Challenge cekajiciChallenge;

	{
		casovacNasobnosti.setRepeats(false);
	}

	/** ◀ ▶ u řádku „Každé políčko splnit“: hodnota se ukáže hned, uloží se po krátké prodlevě. */
	private void zmenNasobnost(final int delta) {
		final Challenge c = challenge();
		if (c == null || model == null || c.typ() != Challenge.Typ.DT_MATICE) {
			return;
		}
		if (casovacNasobnosti.isRunning() && !cekajiciChallenge.nazev().equals(c.nazev())) {
			// Mezitím se zobrazila jiná challenge: čekající změna té předchozí se uloží hned.
			casovacNasobnosti.stop();
			ulozNasobnost();
		}
		final int zaklad = casovacNasobnosti.isRunning() ? cekajiciNasobnost : c.opakovani();
		cekajiciChallenge = c;
		cekajiciNasobnost = Math.max(1, Math.min(Challenge.NEJVETSI_OPAKOVANI, zaklad + delta));
		obsah().nastavNasobnost(cekajiciNasobnost);
		casovacNasobnosti.restart();
	}

	private void ulozNasobnost() {
		final Challenge c = cekajiciChallenge;
		if (c == null || model == null || c.typ() != Challenge.Typ.DT_MATICE) {
			return;
		}
		try {
			model.nastavOpakovani(c, cekajiciNasobnost);
		} catch (final ChallengeChyba e) {
			obnov();
		}
	}

	/** Stejná challenge jako v pruhu. */
	private Challenge challenge() {
		return model == null ? null : model.zobrazena();
	}

	void obnov() {
		final Obsah obsah = obsah();
		final Challenge c = challenge();
		obsah.omezeniStitku.setText(model == null ? " " : TextyPopupuPlanovace.omezeniStitku(model.kandidatuVeVyrezu()));
		// Prázdný řádek by v popupu nechal mezeru nad tlačítky.
		obsah.omezeniStitku.setVisible(!obsah.omezeniStitku.getText().trim().isEmpty());
		obsah.dosahKandidatu.setText(model == null ? " " : TextyPopupuPlanovace.dosahKandidatu(model.dosahPresazeny()));
		obsah.dosahKandidatu.setVisible(!obsah.dosahKandidatu.getText().trim().isEmpty());
		if (c != null && model != null) {
			final boolean jenKandidati = model.stavPruhu().jenKandidati();
			obsah.vyberMimoVyrez = model.vyberVeVyrezu() == 0;
			if (c.typ() == Challenge.Typ.SEKTORY_360) {
				obsah.nastav(c, model.vysledek(c), model.stavPredpoctu(c), jenKandidati, model.zvyraznenySektor(c));
			} else {
				obsah.nastavPolicka(c, model.vysledekPolicek(c), model.stavPredpoctu(c), jenKandidati, model.zvyraznenePolicko(c), model.poctyVOkne(c));
				if (!casovacNasobnosti.isRunning()) {
					obsah.nastavNasobnost(c.opakovani());
				}
			}
		}
		revalidate();
		repaint();
	}

	/** Klik na políčko matice D/T: vybere ho, jeho keše se zvýrazní; filtr „jen kandidáti“ zůstává na volbě uživatele. null výběr zruší. */
	void vyberPolicko(final String stitek) {
		final Challenge c = challenge();
		if (c == null || c.typ() != Challenge.Typ.DT_MATICE) {
			return;
		}
		model.setVybranePolicko(c, stitek);
	}

	/** Klik na řádek s kandidáty vybere jeho sektor nebo políčko; klik na vybraný výběr zruší. Keš se nevybírá a mapa se nevystřeďuje. */
	void klikNaRadek(final Object polozka) {
		final Challenge c = challenge();
		if (c == null || polozka == null) {
			return;
		}
		if (polozka instanceof Integer) {
			final int s = (Integer) polozka;
			model.setVybranySektor(c, model.zvyraznenySektor(c) == s ? PosunVyberu.ZADNY_SEKTOR : s);
		} else {
			model.setVybranePolicko(c, polozka.equals(model.zvyraznenePolicko(c)) ? null : (String) polozka);
		}
	}

	/** Vlastní obsah popupu; barvy a písmo z aktuálního vzhledu. */
	static final int NEJVETSI_SIRKA_NADPISU = 380;
	/** Šířka, na kterou se zalamuje nápověda pod maticí nebo seznamem, aby popup nerozšiřovala. */
	static final int SIRKA_NAPOVEDY = 330;

	static String html(final String text, final int sirka) {
		return "<html><body style='width: " + sirka + "px'>" + text.replace("&", "&amp;").replace("<", "&lt;") + "</body></html>";
	}

	static final class Obsah extends JPanel {
		private static final long serialVersionUID = 1L;

		/** Konstruktor nadtřídy volá {@link #updateUI()} dřív, než se inicializují pole této třídy; barvy se nastavují až po sestavení. */
		private boolean postaveno;

		/** Název challenge může být dlouhý (šablony mají GC kód a anglický název): zkrátí se „…“ a plný je v tooltipu. */
		final cz.geokuk.util.gui.JZkracenyLabel nadpis = new cz.geokuk.util.gui.JZkracenyLabel(NEJVETSI_SIRKA_NADPISU);
		final JLabel typ = new JLabel();
		/** Řádek „Každé políčko splnit: ◀ N× ▶“ jen u matice D/T. */
		final JButton nasobnostMin = new JButton("◀");
		final JButton nasobnostPlus = new JButton("▶");
		final JLabel nasobnostHodnota = new JLabel("1×");
		private final JPanel radekNasobnosti = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
		final JLabel stred = new JLabel();
		private final JPanel radekStredu = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
		private transient Supplier<Wgs> domov = () -> null;
		transient Supplier<Wgs> stredMapy = () -> null;
		final JLabel souhrn = new JLabel();
		final JLabel kruznice = new JLabel(" ");
		final JLabel nadpisSeznamu = new JLabel(TextyPopupuPlanovace.nadpisSeznamu(Challenge.Typ.SEKTORY_360));
		/** Vybraný sektor nebo políčko nemá na mapě žádného kandidáta ve výřezu. */
		boolean vyberMimoVyrez;
		final JLabel mimoVyrez = new JLabel(TextyPopupuPlanovace.MIMO_VYREZ);
		final JProgressBar postup = new JProgressBar(0, 360);
		final DefaultListModel<String> radky = new DefaultListModel<>();
		final JList<String> seznam = new JList<>(radky);
		final JLabel bezKandidatu = new JLabel(" ");
		final JMaticeDT matice = new JMaticeDT();
		final JLabel legenda = new JLabel(TextyPopupuPlanovace.LEGENDA_MATICE);
		final JScrollPane posuvnik = new JScrollPane(seznam);
		final JLabel napoveda = new JLabel(TextyPopupuPlanovace.napovedaSeznamu(Challenge.Typ.SEKTORY_360));
		final JLabel nejiste = new JLabel();
		final JLabel omezeniStitku = new JLabel(" ");
		final JLabel dosahKandidatu = new JLabel(" ");
		/** Sektor (Integer) nebo štítek políčka (String) každého řádku seznamu, null u řádku, který nejde vybrat (den kalendáře bez kandidátů). */
		final List<Object> polozky = new ArrayList<>();
		private Challenge.Typ typSeznamu = Challenge.Typ.SEKTORY_360;
		private int podMysi = -1;
		private boolean nastavujeSe;
		private transient java.util.function.Consumer<Object> naKlikRadku = p -> {};

		/** Vlastní obsah; když se popup nevejde na výšku, posouvá se celý a žádná část nezmizí. */
		private final Telo telo = new Telo();
		final JScrollPane posuvnikObsahu = new JScrollPane(telo, ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED, ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);

		Obsah() {
			super(new BorderLayout());
			setOpaque(true);
			nadpis.setFont(nadpis.getFont().deriveFont(Font.BOLD));
			// Procenta jsou ve shrnutí: text přes výplň má v některých vzhledech malý kontrast.
			postup.setStringPainted(false);
			postup.setBorderPainted(true);
			seznam.setVisibleRowCount(RADKU_SEZNAMU);
			seznam.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
			seznam.setPrototypeCellValue("359°  99 kandidátů  nejbližší 99,9 km od středu");
			seznam.setCellRenderer(new RadekRenderer());
			// Seznam si bere šipky s Shiftem a Ctrlem pro rozšíření výběru; ty patří zkratkám plánovače (Shift+←/→, Ctrl+Shift+šipky), seznam má jednoduchý výběr.
			for (final int kod : new int[] { KeyEvent.VK_LEFT, KeyEvent.VK_RIGHT, KeyEvent.VK_UP, KeyEvent.VK_DOWN }) {
				seznam.getInputMap().put(KeyStroke.getKeyStroke(kod, InputEvent.SHIFT_DOWN_MASK), "none");
				seznam.getInputMap().put(KeyStroke.getKeyStroke(kod, InputEvent.CTRL_DOWN_MASK | InputEvent.SHIFT_DOWN_MASK), "none");
			}
			final java.awt.event.MouseAdapter mys = new java.awt.event.MouseAdapter() {
				@Override
				public void mouseMoved(final MouseEvent e) {
					najeti(radekNa(e.getPoint()));
				}

				@Override
				public void mouseExited(final MouseEvent e) {
					najeti(-1);
				}

				@Override
				public void mouseClicked(final MouseEvent e) {
					final int i = radekNa(e.getPoint());
					if (SwingUtilities.isLeftMouseButton(e) && i >= 0 && polozky.get(i) != null) {
						naKlikRadku.accept(polozky.get(i));
					}
				}
			};
			seznam.addMouseListener(mys);
			seznam.addMouseMotionListener(mys);
			// Výběr v seznamu ukazuje výběr v modelu; mění se jen klikem na řádek.
			seznam.setSelectionModel(new DefaultListSelectionModel() {
				private static final long serialVersionUID = 1L;

				@Override
				public void setSelectionInterval(final int a, final int b) {
					if (nastavujeSe) {
						super.setSelectionInterval(a, b);
					}
				}

				@Override
				public void addSelectionInterval(final int a, final int b) {
					setSelectionInterval(a, b);
				}
			});
			seznam.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
			napoveda.setFont(napoveda.getFont().deriveFont(Font.PLAIN, napoveda.getFont().getSize2D() - 1));
			kruznice.setFont(napoveda.getFont());
			legenda.setFont(legenda.getFont().deriveFont(Font.PLAIN, legenda.getFont().getSize2D() - 1));
			nejiste.setFont(legenda.getFont());
			final GridBagConstraints g = new GridBagConstraints();
			g.gridx = 0;
			g.gridy = 0;
			g.anchor = GridBagConstraints.WEST;
			g.weightx = 1;
			g.gridwidth = 2;
			g.fill = GridBagConstraints.HORIZONTAL;
			g.insets = new Insets(0, 0, 4, 0);
			telo.add(nadpis, g);
			radekStredu.setOpaque(false);
			radekStredu.add(stred);
			radekNasobnosti.setOpaque(false);
			radekNasobnosti.add(new JLabel(TextyPopupuPlanovace.NASOBNOST));
			radekNasobnosti.add(nasobnostMin);
			radekNasobnosti.add(nasobnostHodnota);
			radekNasobnosti.add(nasobnostPlus);
			for (final JButton b : new JButton[] { nasobnostMin, nasobnostPlus }) {
				b.setFocusable(false);
				b.setMargin(new Insets(0, 4, 0, 4));
			}
			for (final JComponent c : new JComponent[] { typ, radekNasobnosti, radekStredu, souhrn, postup }) {
				g.gridy++;
				telo.add(c, g);
			}
			g.gridy++;
			telo.add(nadpisSeznamu, g);
			g.gridy++;
			telo.add(mimoVyrez, g);
			g.gridy++;
			g.fill = GridBagConstraints.BOTH;
			g.weighty = 1;
			telo.add(posuvnik, g);
			g.fill = GridBagConstraints.NONE;
			g.anchor = GridBagConstraints.WEST;
			telo.add(matice, g);
			g.weighty = 0;
			g.gridy++;
			telo.add(legenda, g);
			g.fill = GridBagConstraints.HORIZONTAL;
			g.gridy++;
			telo.add(bezKandidatu, g);
			g.gridy++;
			telo.add(kruznice, g);
			g.gridy++;
			telo.add(napoveda, g);
			g.gridy++;
			telo.add(nejiste, g);
			g.gridy++;
			telo.add(omezeniStitku, g);
			g.gridy++;
			telo.add(dosahKandidatu, g);
			telo.setOpaque(false);
			posuvnikObsahu.setBorder(null);
			posuvnikObsahu.setOpaque(false);
			posuvnikObsahu.getViewport().setOpaque(false);
			posuvnikObsahu.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
			posuvnikObsahu.getVerticalScrollBar().setUnitIncrement(16);
			super.add(posuvnikObsahu, BorderLayout.CENTER);
			postaveno = true;
			obnovVzhled();
		}

		@Override
		public void updateUI() {
			super.updateUI();
			obnovVzhled();
		}

		int sirkaPosuvniku() {
			return posuvnikObsahu.getVerticalScrollBar().getPreferredSize().width;
		}

		/** Panel s prvky popupu: výška se při nedostatku místa nezmenšuje pod potřebnou, šířka sleduje okno posuvníku, dokud se do ní prvky vejdou. */
		private static final class Telo extends JPanel implements Scrollable {
			private static final long serialVersionUID = 1L;

			Telo() {
				super(new GridBagLayout());
			}

			@Override
			public Dimension getPreferredScrollableViewportSize() {
				return getPreferredSize();
			}

			@Override
			public int getScrollableUnitIncrement(final Rectangle r, final int orientation, final int direction) {
				return 16;
			}

			@Override
			public int getScrollableBlockIncrement(final Rectangle r, final int orientation, final int direction) {
				return Math.max(16, r.height - 16);
			}

			@Override
			public boolean getScrollableTracksViewportWidth() {
				return getParent() == null || getParent().getWidth() >= getMinimumSize().width;
			}

			@Override
			public boolean getScrollableTracksViewportHeight() {
				return getParent() != null && getParent().getHeight() >= getPreferredSize().height;
			}
		}

		/** Rámeček a barva upozornění podle pozadí vzhledu (světlý i tmavý skin). */
		private void obnovVzhled() {
			final Color pozadi = UIManager.getColor("Panel.background");
			final Color hrana = UIManager.getColor("Separator.foreground");
			setBorder(new CompoundBorder(new LineBorder(hrana == null ? Color.GRAY : hrana), new EmptyBorder(8, 10, 8, 10)));
			if (!postaveno) {
				return;
			}
			final Color text = UIManager.getColor("Label.foreground");
			final Color p = pozadi == null ? Color.WHITE : pozadi;
			final Color t = text == null ? Color.BLACK : text;
			final Color tlumena = new Color((t.getRed() + p.getRed()) / 2, (t.getGreen() + p.getGreen()) / 2, (t.getBlue() + p.getBlue()) / 2);
			napoveda.setForeground(tlumena);
			kruznice.setForeground(tlumena);
			nejiste.setForeground(tlumena);
			postup.setForeground(jeTmave(pozadi) ? VYPLN_TMAVA : VYPLN_SVETLA);
			postup.setBackground(jeTmave(pozadi) ? DRAHA_TMAVA : DRAHA_SVETLA);
		}

		/** Výplň a dráha ukazatele postupu; barvy vzhledu mají někde výplň skoro stejnou jako dráhu. */
		static final Color VYPLN_SVETLA = new Color(0x2F6FC0);
		static final Color DRAHA_SVETLA = new Color(0xE6E6E6);
		static final Color VYPLN_TMAVA = new Color(0x7FB2F0);
		static final Color DRAHA_TMAVA = new Color(0x2E2E2E);

		static boolean jeTmave(final Color c) {
			return c != null && c.getRed() * 299 + c.getGreen() * 587 + c.getBlue() * 114 < 128_000;
		}

		/** Řádek násobnosti ukáže počet; u hranic 1 a 9 je příslušná šipka nedostupná. */
		void nastavNasobnost(final int n) {
			nasobnostHodnota.setText(n + "×");
			nasobnostMin.setEnabled(n > 1);
			nasobnostPlus.setEnabled(n < Challenge.NEJVETSI_OPAKOVANI);
			nasobnostMin.setToolTipText(n > 1 ? TextyPopupuPlanovace.nasobnostTip(n - 1) : null);
			nasobnostPlus.setToolTipText(n < Challenge.NEJVETSI_OPAKOVANI ? TextyPopupuPlanovace.nasobnostTip(n + 1) : null);
		}

		/** Společná hlavička; vrátí false, když výsledek ještě není a ukáže se jen průběh. */
		private boolean zahlavi(final Challenge c, final boolean maVysledek, final StavPredpoctu stav, final boolean jenKandidati) {
			nadpis.setPlnyText(TextyPopupuPlanovace.nadpis(c));
			typ.setText("Pravidla: " + TextyPopupuPlanovace.pravidla(c.zdroj()));
			typ.setVisible(c.typ() == Challenge.Typ.SEKTORY_360);
			final boolean doma = c.stred().druh() == Challenge.DruhStredu.DOMOV;
			stred.setText("Střed: " + (doma ? TextyPopupuPlanovace.stredDomov(domov.get()) : TextyPopupuPlanovace.stred(c.stred())));
			radekNasobnosti.setVisible(c.typ() == Challenge.Typ.DT_MATICE);
			stred.setVisible(c.typ() == Challenge.Typ.SEKTORY_360);
			radekStredu.setVisible(stred.isVisible());
			nadpisSeznamu.setText(TextyPopupuPlanovace.nadpisSeznamu(c.typ()));
			napoveda.setText(html(TextyPopupuPlanovace.napovedaSeznamu(c.typ()), SIRKA_NAPOVEDY));
			napoveda.setVisible(true);
			typSeznamu = c.typ();
			final boolean matice = c.typ() == Challenge.Typ.DT_MATICE;
			posuvnik.setVisible(!matice);
			this.matice.setVisible(matice);
			legenda.setVisible(matice);
			bezKandidatu.setVisible(c.typ() == Challenge.Typ.SEKTORY_360);
			if (matice) {
				this.matice.nastav(null);
			}
			postup.setVisible(true);
			nadpisSeznamu.setVisible(true);
			mimoVyrez.setVisible(false);
			radky.clear();
			polozky.clear();
			podMysi = -1;
			bezKandidatu.setText(" ");
			bezKandidatu.setToolTipText(TextyPopupuPlanovace.tipBezKandidatu(c.typ()));
			nejiste.setText(" ");
			nejiste.setVisible(false);
			kruznice.setVisible(false);
			if (maVysledek) {
				return true;
			}
			// Bez výsledku by matice ukázala všechna políčka jako splněná.
			this.matice.setVisible(false);
			legenda.setVisible(false);
			if (stav.faze() == StavPredpoctu.Faze.CHYBA) {
				souhrn.setText(TextyPopupuPlanovace.chyba(stav.chyba(), NEJVETSI_SIRKA_NADPISU));
				postup.setVisible(false);
				nadpisSeznamu.setVisible(false);
				posuvnik.setVisible(false);
				napoveda.setVisible(false);
			} else {
				souhrn.setText(stav.faze() == StavPredpoctu.Faze.POCITA && stav.celkem() > 0 ? "Počítá se… " + stav.hotovo() + " z " + stav.celkem() + " keší" : "Počítá se…");
			}
			postup.setValue(0);
			postup.setString("…");
			return false;
		}

		void nastav(final Challenge c, final VysledekSektoru v, final StavPredpoctu stav, final boolean jenKandidati, final int vybranySektor) {
			if (!zahlavi(c, v != null, stav, jenKandidati)) {
				return;
			}
			souhrn.setText(TextyPopupuPlanovace.souhrn(v));
			postup.setMaximum(360);
			postup.setValue(v.pocetObsazenych());
			postup.setString(TextyPopupuPlanovace.procenta(v));
			int vybrany = -1;
			int bez = 0;
			for (final int s : TextyPopupuPlanovace.chybejiciPoKruznici(v)) {
				final VysledekSektoru.Kandidati k = v.kandidati(s);
				if (k == null || k.pocet() == 0) {
					bez++;
					continue;
				}
				if (s == vybranySektor) {
					vybrany = radky.size();
				}
				radky.addElement(TextyPopupuPlanovace.radekSektoru(s, k) + (s == vybranySektor && vyberMimoVyrez ? "  " + TextyPopupuPlanovace.MIMO_VYREZ_SEKTORU : ""));
				polozky.add(s);
			}
			vyberRadek(vybrany);
			kruznice.setVisible(!radky.isEmpty());
			kruznice.setText(html(TextyPopupuPlanovace.kruznice(TvarPlanovace.polomerKruznice(v)), SIRKA_NAPOVEDY));
			bezKandidatu.setText(bez == 0 ? " " : TextyPopupuPlanovace.bezKandidatu(c.typ(), bez));
			final String n = TextyPopupuPlanovace.nejiste(v);
			nejiste.setText(n.isEmpty() ? " " : n);
			nejiste.setVisible(!n.isEmpty());
		}

		/** D/T matice a kalendář: shrnutí a chybějící políčka nebo dny v pořadí z výpočtu. */
		void nastavPolicka(final Challenge c, final VysledekPolicek p, final StavPredpoctu stav, final boolean jenKandidati, final String vybranePolicko,
				final java.util.Map<String, Integer> vOkne) {
			if (!zahlavi(c, p != null, stav, jenKandidati)) {
				return;
			}
			souhrn.setText(TextyPopupuPlanovace.souhrn(p));
			postup.setMaximum(Math.max(1, p.celkemNalezu()));
			postup.setValue(p.splnenoNalezu());
			postup.setString(TextyPopupuPlanovace.procenta(p));
			if (c.typ() == Challenge.Typ.DT_MATICE) {
				matice.nastav(p, vOkne);
				matice.setVybrane(vybranePolicko);
				nadpisSeznamu.setText(TextyPopupuPlanovace.vybranePolicko(vybranePolicko, vybranePolicko == null ? 0 : p.pocetKandidatu(vybranePolicko),
						vybranePolicko != null && p.jePlne(vybranePolicko), jenKandidati, vybranePolicko == null ? 0 : p.pocetNalezu(vybranePolicko), p.cil(),
						vybranePolicko == null ? -1 : vOkne.getOrDefault(vybranePolicko, -1)));
				legenda.setText(p.cil() > 1 ? TextyPopupuPlanovace.legendaMatice(p.cil()) : vOkne.isEmpty() ? TextyPopupuPlanovace.LEGENDA_MATICE : TextyPopupuPlanovace.LEGENDA_MATICE_V_OKNE);
				mimoVyrez.setVisible(vybranePolicko != null && vyberMimoVyrez);
				if (mimoVyrez.isVisible()) {
					final Wgs stred = stredMapy.get();
					mimoVyrez.setText("<html><body style='width: " + NEJVETSI_SIRKA_NADPISU + "px'>"
							+ TextyPopupuPlanovace.mimoVyrez(stred == null ? null : SkokVeSmeru.nejblizsiSmer(p, vybranePolicko, stred.lat, stred.lon)) + "</body></html>");
				}
				return;
			}
			int vybrany = -1;
			for (final String s : p.stitkyChybejicich()) {
				if (s.equals(vybranePolicko)) {
					vybrany = radky.size();
				}
				radky.addElement(TextyPopupuPlanovace.radekDne(p, s) + (s.equals(vybranePolicko) && vyberMimoVyrez ? "  " + TextyPopupuPlanovace.MIMO_VYREZ_SEKTORU : ""));
				polozky.add(p.pocetKandidatu(s) > 0 ? s : null);
			}
			vyberRadek(vybrany);
			bezKandidatu.setVisible(p.nalezuBezData() > 0);
			bezKandidatu.setText(TextyPopupuPlanovace.nalezyBezData(p.nalezuBezData()));
			bezKandidatu.setToolTipText(null);
		}

		void setNaKlikRadku(final java.util.function.Consumer<Object> naKlikRadku) {
			this.naKlikRadku = naKlikRadku;
		}

		private void vyberRadek(final int i) {
			nastavujeSe = true;
			try {
				if (i < 0) {
					seznam.clearSelection();
				} else {
					seznam.setSelectedIndex(i);
					seznam.ensureIndexIsVisible(i);
				}
			} finally {
				nastavujeSe = false;
			}
		}

		private int radekNa(final Point p) {
			final int i = seznam.locationToIndex(p);
			return i >= 0 && seznam.getCellBounds(i, i).contains(p) ? i : -1;
		}

		/** Řádek pod myší, který jde vybrat: ruka, podtržení a tooltip. */
		private void najeti(final int i) {
			if (i == podMysi) {
				return;
			}
			podMysi = i;
			final boolean klikaci = i >= 0 && polozky.get(i) != null;
			seznam.setCursor(klikaci ? Cursor.getPredefinedCursor(Cursor.HAND_CURSOR) : Cursor.getDefaultCursor());
			seznam.setToolTipText(klikaci ? TextyPopupuPlanovace.tipRadku(typSeznamu, seznam.isSelectedIndex(i)) : null);
			seznam.repaint();
		}

		/** Řádek pod myší, který jde vybrat, je podtržený a podbarvený. */
		private final class RadekRenderer extends DefaultListCellRenderer {
			private static final long serialVersionUID = 1L;

			@Override
			public Component getListCellRendererComponent(final JList<?> l, final Object hodnota, final int i, final boolean vybrany, final boolean fokus) {
				final JLabel r = (JLabel) super.getListCellRendererComponent(l, hodnota, i, vybrany, false);
				final boolean klikaci = i >= 0 && i < polozky.size() && polozky.get(i) != null;
				if (klikaci && i == podMysi) {
					final java.util.Map<java.awt.font.TextAttribute, Object> atributy = new java.util.HashMap<>(r.getFont().getAttributes());
					atributy.put(java.awt.font.TextAttribute.UNDERLINE, java.awt.font.TextAttribute.UNDERLINE_ON);
					r.setFont(r.getFont().deriveFont(atributy));
					if (!vybrany) {
						final Color z = UIManager.getColor("List.selectionBackground");
						final Color b = l.getBackground();
						if (z != null && b != null) {
							r.setBackground(new Color((z.getRed() + 3 * b.getRed()) / 4, (z.getGreen() + 3 * b.getGreen()) / 4, (z.getBlue() + 3 * b.getBlue()) / 4));
						}
					}
				}
				return r;
			}
		}
	}
}
