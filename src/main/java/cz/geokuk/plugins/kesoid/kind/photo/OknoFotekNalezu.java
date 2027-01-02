package cz.geokuk.plugins.kesoid.kind.photo;

import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.KeyEvent;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import javax.swing.*;

import cz.geokuk.framework.JMyDialog0;
import cz.geokuk.plugins.kesoid.importek.KatalogFotek.FotkaVKatalogu;

/**
 * Nemodální okénko fotek z nálezu jedné keše nebo fotek kolem fotky z mapy; z mapy i z detailu keše se otevírá totéž. Esc ho zavře, z fotky otevřené z mřížky se vrátí do mřížky. Pamatuje si velikost a polohu, fotka se přizpůsobí
 * velikosti okna.
 */
final class OknoFotekNalezu extends JDialog {

	private static final long serialVersionUID = 1L;
	/** Velikost při prvním otevření, nejvýš 90 % pracovní plochy. */
	static final Dimension VYCHOZI_VELIKOST = new Dimension(900, 700);
	/** Vůči čemu je čas fotek a nálezů u fotky z mapy. */
	static final String FOTKY_Z_MAPY = "fotky z mapy";

	/** Kam se ukládá umístění okénka. */
	interface Ulozeni {
		Ulozeni ZADNE = new Ulozeni() {
			@Override
			public Rectangle nacti() {
				return null;
			}

			@Override
			public void uloz(final Rectangle umisteni) {}
		};

		/** Null, když umístění uložené není. */
		Rectangle nacti();

		void uloz(Rectangle umisteni);
	}

	private final JProhlizecFotekNalezu prohlizec;
	private final JZuzeniFotek zuzeni;
	private final transient Ulozeni ulozeni;
	private boolean umisteno;
	private transient JKartaKese.Akce akceKarty;
	/** Pro nejbližší {@link #ukaz(String, List, int)}. */
	private transient CasVuciNalezu vuciNalezu;

	OknoFotekNalezu(final Window vlastnik, final NahledyFotek nahledy, final Ulozeni ulozeni) {
		super(vlastnik, ModalityType.MODELESS);
		this.ulozeni = ulozeni;
		setDefaultCloseOperation(HIDE_ON_CLOSE);
		prohlizec = new JProhlizecFotekNalezu(nahledy);
		zuzeni = new JZuzeniFotek(prohlizec::zmenVyber, prohlizec::vyberFotku);
		prohlizec.setPriVyberu(zuzeni::setVybrana);
		zuzeni.setPriKlikuNaNalez(this::ukazKartu);
		final JPanel obsah = new JPanel(new BorderLayout());
		obsah.add(zuzeni, BorderLayout.NORTH);
		obsah.add(prohlizec, BorderLayout.CENTER);
		setContentPane(obsah);
		getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "zavrit");
		getRootPane().getActionMap().put("zavrit", new AbstractAction() {
			private static final long serialVersionUID = 1L;

			@Override
			public void actionPerformed(final ActionEvent e) {
				if (!prohlizec.zpet()) {
					setVisible(false);
				}
			}
		});
		addComponentListener(new ComponentAdapter() {
			@Override
			public void componentMoved(final ComponentEvent e) {
				uloz();
			}

			@Override
			public void componentResized(final ComponentEvent e) {
				uloz();
			}
		});
	}

	void ukaz(final String nazevKese, final List<FotkaVKatalogu> fotky, final int index) {
		setTitle(titulek(nazevKese, fotky));
		final CasVuciNalezu vuci = vuciNalezu;
		vuciNalezu = null;
		otevri(fotky, index, vuci, fotky.size() >= JProhlizecFotekNalezu.MRIZKA_OD);
	}

	/**
	 * Fotky kolem fotky z mapy, vždy v mřížce.
	 *
	 * @param popis
	 *            čas a jméno fotky z mapy, například „1. 6. 2026 10:26: IMG_0001.jpg“
	 */
	void ukazKolemFotky(final String popis, final List<FotkaVKatalogu> fotky, final int index, final CasVuciNalezu vuci) {
		setTitle("Fotky kolem " + popis + " (" + NahledyVPruhu.rozpis(fotky) + ")");
		otevri(fotky, index, vuci, true);
	}

	private void otevri(final List<FotkaVKatalogu> fotky, final int index, final CasVuciNalezu vuci, final boolean vMrizce) {
		if (!isVisible()) {
			prohlizec.zapomenVelke();
		}
		zuzeni.skryj();
		prohlizec.otevri(fotky, index, vuci, vMrizce);
		if (!umisteno) {
			umisti();
			umisteno = true;
		}
		setVisible(true);
		toFront();
	}

	/** @param vuci čas nebo den nálezu pro popis, kdy byla fotka pořízena; null bez něj */
	void ukaz(final String nazevKese, final List<FotkaVKatalogu> fotky, final int index, final CasVuciNalezu vuci) {
		vuciNalezu = vuci;
		ukaz(nazevKese, fotky, index);
	}

	/** Pro testy: popis vybrané fotky. */
	String popisFotky() {
		return prohlizec.popis();
	}

	/**
	 * Fotky celého intervalu se zúžením, všechny fotky dne nálezu a sousední keše, u kterých jsou fotky také (podle cesty fotky); přijde po {@link #ukaz} a ukáže
	 * výchozí zúžení.
	 */
	void setRozsireni(final List<FotkaVKatalogu> vsechny, final List<FotkaVKatalogu> fotkyDne, final ZuzeniFotek z, final Map<String, String> takeU) {
		prohlizec.setTakeU(takeU);
		zuzeni.nastav(vsechny, fotkyDne, z);
	}

	/** Co umí karta keše otevřená z osy; bez nich se karta neotevře. */
	void setAkceKarty(final JKartaKese.Akce akce) {
		akceKarty = akce;
	}

	private void ukazKartu(final ZuzeniFotek.Znacka z, final Rectangle kde) {
		if (akceKarty == null || z.kese().isEmpty()) {
			return;
		}
		final JPopupMenu karta = new JPopupMenu();
		for (final JKartaKese k : karty(z, () -> karta.setVisible(false))) {
			karta.add(k);
		}
		karta.show(zuzeni.osa(), kde.x, kde.y + kde.height);
	}

	/** Karty keší nálezu; u jiného nálezu s časem vůči nálezu okénka nebo fotce z mapy. */
	List<JKartaKese> karty(final ZuzeniFotek.Znacka z, final Runnable zavri) {
		final ZuzeniFotek.Znacka nalez = zuzeni.nalez();
		final LocalDateTime fotka = zuzeni.fotkaZMapy();
		final CasVuciNalezu vuci;
		if (nalez != null) {
			vuci = z == nalez ? null : new CasVuciNalezu(nalez.cas(), null);
		} else {
			vuci = fotka == null ? null : new CasVuciNalezu(fotka, null, FOTKY_Z_MAPY);
		}
		return z.kese().stream().map(k -> new JKartaKese(k, z.cas(), vuci, akceKarty, zavri)).toList();
	}

	/** Pro testy. */
	JZuzeniFotek zuzeni() {
		return zuzeni;
	}

	/** Uložené umístění, celé na monitoru; jinak výchozí velikost uprostřed hlavního okna. */
	private void umisti() {
		final Rectangle ulozene = ulozeni.nacti();
		final Rectangle naPlose = ulozene == null ? null : JMyDialog0.naPlochu(ulozene, JMyDialog0.pracovniPlochy());
		if (naPlose != null) {
			setBounds(naPlose);
			return;
		}
		final GraphicsConfiguration gc = getOwner() != null ? getOwner().getGraphicsConfiguration() : getGraphicsConfiguration();
		setSize(JMyDialog0.omezNaPlochu(VYCHOZI_VELIKOST, JMyDialog0.pracovniPlocha(gc)));
		setLocationRelativeTo(getOwner());
	}

	private void uloz() {
		if (isVisible()) {
			ulozeni.uloz(getBounds());
		}
	}

	static String titulek(final String nazevKese, final List<FotkaVKatalogu> fotky) {
		return "Fotky z nálezu: " + nazevKese + " (" + NahledyVPruhu.rozpis(fotky) + ")";
	}

	/**
	 * @param priVyberu
	 *            dostane vybranou fotku, null bez fotek a po zavření okénka
	 */
	void priVyberu(final java.util.function.Consumer<FotkaVKatalogu> priVyberu) {
		prohlizec.addPropertyChangeListener(JProhlizecFotekNalezu.VYBRANA, e -> {
			if (isVisible()) {
				priVyberu.accept((FotkaVKatalogu) e.getNewValue());
			}
		});
		addComponentListener(new ComponentAdapter() {
			@Override
			public void componentShown(final ComponentEvent e) {
				priVyberu.accept(prohlizec.vybranaFotka());
			}

			@Override
			public void componentHidden(final ComponentEvent e) {
				priVyberu.accept(null);
			}
		});
	}

	/** Pro testy. */
	JProhlizecFotekNalezu prohlizec() {
		return prohlizec;
	}
}
