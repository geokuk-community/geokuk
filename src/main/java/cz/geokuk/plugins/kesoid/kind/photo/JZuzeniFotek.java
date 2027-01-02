package cz.geokuk.plugins.kesoid.kind.photo;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Rectangle;
import java.awt.event.ActionEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

import javax.swing.*;

import cz.geokuk.plugins.kesoid.importek.KatalogFotek.FotkaVKatalogu;

/** Lišta okénka fotek z nálezu: přepínač jednorázového zúžení (Alt+1 až Alt+5), počet ukázaných fotek a časová osa. Nastavení nemění. */
final class JZuzeniFotek extends JPanel {

	private static final long serialVersionUID = 1L;
	private static final int NEJVIC_KLAVES = 5;

	private final JPanel prepinac = new JPanel(new FlowLayout(FlowLayout.CENTER, 0, 0));
	private final JLabel pocet = new JLabel();
	private final JOsaNalezu osa;
	private final transient Consumer<List<FotkaVKatalogu>> priZmene;
	private final List<JToggleButton> tlacitka = new ArrayList<>();
	private transient ZuzeniFotek zuzeni = ZuzeniFotek.ZADNE;
	private transient List<FotkaVKatalogu> vsechny = List.of();
	/** Všechny fotky dne nálezu pro volbu „Celý den“. */
	private transient List<FotkaVKatalogu> fotkyDne = List.of();
	private transient ZuzeniFotek.Osa osaDne;
	private int zvolena;

	/**
	 * @param priZmene
	 *            dostane fotky zvoleného zúžení
	 * @param priKlikuNaOsu
	 *            dostane fotku, na kterou uživatel klikl na ose
	 */
	JZuzeniFotek(final Consumer<List<FotkaVKatalogu>> priZmene, final Consumer<FotkaVKatalogu> priKlikuNaOsu) {
		super(new BorderLayout(0, 2));
		this.priZmene = priZmene;
		osa = new JOsaNalezu(priKlikuNaOsu);
		setBorder(BorderFactory.createEmptyBorder(6, 6, 0, 6));
		final JPanel radek = new JPanel(new FlowLayout(FlowLayout.CENTER, 6, 0));
		radek.add(new JLabel("Zúžit:"));
		radek.add(prepinac);
		radek.add(pocet);
		add(radek, BorderLayout.NORTH);
		add(osa, BorderLayout.CENTER);
		for (int i = 0; i < NEJVIC_KLAVES; i++) {
			final int ktera = i;
			final String jmeno = "zuzit" + (i + 1);
			getInputMap(WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(KeyEvent.VK_1 + i, InputEvent.ALT_DOWN_MASK), jmeno);
			getActionMap().put(jmeno, new AbstractAction() {
				private static final long serialVersionUID = 1L;

				@Override
				public void actionPerformed(final ActionEvent e) {
					if (isVisible() && ktera < tlacitka.size()) {
						zvol(ktera);
					}
				}
			});
		}
		setVisible(false);
	}

	/** Nový výběr bez fotek dne. */
	void nastav(final List<FotkaVKatalogu> fotky, final ZuzeniFotek z) {
		nastav(fotky, List.of(), z);
	}

	/**
	 * Nový výběr: zvolí výchozí zúžení; bez voleb (event) se lišta skryje.
	 *
	 * @param dne
	 *            všechny fotky dne nálezu pro volbu „Celý den“
	 */
	void nastav(final List<FotkaVKatalogu> fotky, final List<FotkaVKatalogu> dne, final ZuzeniFotek z) {
		vsechny = List.copyOf(fotky);
		fotkyDne = List.copyOf(dne);
		osaDne = z.osaDne() == null ? null : z.osaDne().zuzenaNa(fotkyDne);
		zuzeni = z;
		tlacitka.clear();
		prepinac.removeAll();
		final ButtonGroup skupina = new ButtonGroup();
		for (int i = 0; i < z.volby().size(); i++) {
			final int ktera = i;
			final JToggleButton t = new JToggleButton(z.volby().get(i).nazev());
			t.setFocusable(false);
			t.setMargin(new java.awt.Insets(2, 8, 2, 8));
			if (i < NEJVIC_KLAVES) {
				t.setToolTipText("Alt+" + (i + 1));
			}
			t.addActionListener(e -> zvol(ktera));
			skupina.add(t);
			tlacitka.add(t);
			prepinac.add(t);
		}
		osa.nastav(z.osa(), vsechny);
		osa.setVisible(z.osa() != null && vsechny.size() > 1);
		setVisible(!z.volby().isEmpty());
		if (!z.volby().isEmpty()) {
			zvol(0);
		}
		revalidate();
		repaint();
	}

	/** Lišta zmizí do příchodu nového výběru. */
	void skryj() {
		zuzeni = ZuzeniFotek.ZADNE;
		setVisible(false);
	}

	void zvol(final int ktera) {
		zvolena = ktera;
		tlacitka.get(ktera).setSelected(true);
		final ZuzeniFotek.Volba v = zuzeni.volby().get(ktera);
		final List<FotkaVKatalogu> zdroj = v.celyDen() ? fotkyDne : vsechny;
		final List<FotkaVKatalogu> vybrane = v.vyber(zdroj);
		pocet.setText(vybrane.size() == zdroj.size() ? vybrane.size() + " " + fotek(vybrane.size()) : vybrane.size() + " z " + zdroj.size() + " fotek");
		if (v.celyDen() && osaDne != null) {
			osa.nastav(osaDne, fotkyDne);
		} else if (zuzeni.osa() != null) {
			osa.nastav(zuzeni.osa(), vsechny);
		}
		osa.setVolba(v);
		priZmene.accept(vybrane);
	}

	void setVybrana(final FotkaVKatalogu fotka) {
		osa.setVybrana(fotka);
	}

	/** Kdo dostane nález, na který uživatel klikl na ose, a kde na ose je. */
	void setPriKlikuNaNalez(final BiConsumer<ZuzeniFotek.Znacka, Rectangle> priKliku) {
		osa.setPriKlikuNaNalez(priKliku);
	}

	/** Značka nálezu, ke kterému je okénko otevřené; null bez osy. */
	ZuzeniFotek.Znacka nalez() {
		return zuzeni.osa() == null ? null : zuzeni.osa().nalez();
	}

	private static String fotek(final int n) {
		return n == 1 ? "fotka" : n >= 2 && n <= 4 ? "fotky" : "fotek";
	}

	/** Pro testy. */
	int zvolena() {
		return zvolena;
	}

	/** Pro testy. */
	List<String> nazvyVoleb() {
		return tlacitka.stream().map(AbstractButton::getText).toList();
	}

	/** Pro testy. */
	String pocet() {
		return pocet.getText();
	}

	/** Pro testy. */
	JOsaNalezu osa() {
		return osa;
	}
}
