package cz.geokuk.plugins.kesoid.kind.photo;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.event.ActionEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import javax.swing.*;

import cz.geokuk.plugins.kesoid.importek.KatalogFotek.FotkaVKatalogu;

/** Lišta okénka fotek z nálezu: přepínač jednorázového zúžení (Alt+1 až Alt+4), počet ukázaných fotek a časová osa. Nastavení nemění. */
final class JZuzeniFotek extends JPanel {

	private static final long serialVersionUID = 1L;
	private static final int NEJVIC_KLAVES = 4;

	private final JPanel prepinac = new JPanel(new FlowLayout(FlowLayout.CENTER, 0, 0));
	private final JLabel pocet = new JLabel();
	private final JOsaNalezu osa;
	private final transient Consumer<List<FotkaVKatalogu>> priZmene;
	private final List<JToggleButton> tlacitka = new ArrayList<>();
	private transient ZuzeniFotek zuzeni = ZuzeniFotek.ZADNE;
	private transient List<FotkaVKatalogu> vsechny = List.of();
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

	/** Nový výběr: zvolí výchozí zúžení; bez voleb (event) se lišta skryje. */
	void nastav(final List<FotkaVKatalogu> fotky, final ZuzeniFotek z) {
		vsechny = List.copyOf(fotky);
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
		final List<FotkaVKatalogu> vybrane = v.vyber(vsechny);
		pocet.setText(vybrane.size() == vsechny.size() ? vybrane.size() + " " + fotek(vybrane.size()) : vybrane.size() + " z " + vsechny.size() + " fotek");
		osa.setVolba(v);
		priZmene.accept(vybrane);
	}

	void setVybrana(final FotkaVKatalogu fotka) {
		osa.setVybrana(fotka);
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
