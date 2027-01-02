package cz.geokuk.plugins.kesoid.kind.photo;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.image.BufferedImage;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.function.IntConsumer;

import javax.swing.*;

import cz.geokuk.img.ImageLoader;
import cz.geokuk.plugins.kesoid.Wpt;
import cz.geokuk.plugins.kesoid.genetika.Alela;
import cz.geokuk.plugins.kesoid.genetika.Genotyp;
import cz.geokuk.plugins.kesoid.kind.kes.EKesDiffTerRating;
import cz.geokuk.plugins.kesoid.kind.kes.EKesSize;
import cz.geokuk.plugins.kesoid.kind.kes.Kes;

/** Karta keše z časové osy okénka fotek: název, kód a typ, D/T, velikost, čas nálezu, počet fotek; Fotky této keše, Ukázat na mapě, Listing. */
final class JKartaKese extends JPanel {

	private static final long serialVersionUID = 1L;
	private static final DateTimeFormatter CAS = DateTimeFormatter.ofPattern("d. M. yyyy H:mm");

	/** Co karta umí s keší. */
	interface Akce {
		/** Otevře okénko s fotkami z nálezu keše. */
		void fotky(Kes kes);

		void naMape(Kes kes);

		void listing(Kes kes);

		/** Zjistí počet fotek z nálezu keše a předá ho na vlákně Swingu. */
		void pocetFotek(Kes kes, IntConsumer naEdt);
	}

	private final JLabel nazev = new JLabel();
	private final JLabel kodATyp = new JLabel();
	private final JLabel dt = new JLabel();
	private final JLabel velikost = new JLabel();
	private final JLabel nalez = new JLabel();
	private final JLabel fotek = new JLabel("…");
	private final JButton fotky = new JButton("Fotky této keše");
	private final JButton naMape = new JButton("Ukázat na mapě");
	private final JButton listing = new JButton("Listing");

	/**
	 * @param casNalezu
	 *            čas nálezu keše
	 * @param vuci
	 *            čas nálezu, ke kterému je okénko otevřené; null u nálezu okénka
	 * @param poAkci
	 *            po kliknutí na tlačítko, třeba zavření karty
	 */
	JKartaKese(final Kes kes, final LocalDateTime casNalezu, final LocalDateTime vuci, final Akce akce, final Runnable poAkci) {
		super(new BorderLayout(0, 6));
		setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 10));
		nazev.setText(kes.getMainWpt() == null || kes.getNazev() == null ? kes.getIdentifier() : kes.getNazev());
		nazev.setFont(nazev.getFont().deriveFont(Font.BOLD));
		kodATyp.setText(kes.getIdentifier() + " · " + typ(kes));
		final JPanel hlavicka = new JPanel(new BorderLayout());
		hlavicka.setOpaque(false);
		hlavicka.add(nazev, BorderLayout.NORTH);
		hlavicka.add(kodATyp, BorderLayout.SOUTH);
		add(hlavicka, BorderLayout.NORTH);

		dt.setText(hodnoceni(kes.getDifficulty()) + " / " + hodnoceni(kes.getTerrain()));
		final EKesSize size = kes.getSize() == null ? EKesSize.UNKNOWN : kes.getSize();
		velikost.setText(velikost(size));
		velikost.setIcon(ikonaVelikosti(size));
		nalez.setText(CAS.format(casNalezu) + (vuci == null ? "" : " (" + new CasVuciNalezu(vuci, null).popis(casNalezu) + ")"));
		final JPanel udaje = new JPanel(new GridBagLayout());
		udaje.setOpaque(false);
		radek(udaje, 0, "D/T", dt);
		radek(udaje, 1, "Velikost", velikost);
		radek(udaje, 2, "Nález", nalez);
		radek(udaje, 3, "Fotky", fotek);
		add(udaje, BorderLayout.CENTER);

		final JPanel tlacitka = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
		tlacitka.setOpaque(false);
		if (vuci != null) {
			tlacitka.add(fotky);
		}
		tlacitka.add(naMape);
		tlacitka.add(listing);
		add(tlacitka, BorderLayout.SOUTH);
		listing.setEnabled(kes.getUrlShow() != null);
		fotky.addActionListener(e -> {
			poAkci.run();
			akce.fotky(kes);
		});
		naMape.addActionListener(e -> {
			poAkci.run();
			akce.naMape(kes);
		});
		listing.addActionListener(e -> {
			poAkci.run();
			akce.listing(kes);
		});
		akce.pocetFotek(kes, n -> fotek.setText(NahledyVPruhu.fotek(n)));
	}

	private static void radek(final JPanel panel, final int radek, final String popisek, final JComponent hodnota) {
		final GridBagConstraints c = new GridBagConstraints();
		c.gridy = radek;
		c.anchor = GridBagConstraints.WEST;
		c.insets = new Insets(1, 0, 1, 10);
		panel.add(new JLabel(popisek), c);
		c.gridx = 1;
		c.weightx = 1;
		c.insets = new Insets(1, 0, 1, 0);
		panel.add(hodnota, c);
	}

	/** Například „1“, „2,5“; neznámé „?“. */
	static String hodnoceni(final EKesDiffTerRating h) {
		return h == null || h == EKesDiffTerRating.UNKNOWN ? "?" : h.toNumberString().replace(".0", "").replace('.', ',');
	}

	/** Typ podle ikon (například „Tradiční“); waypoint, kterému se genotyp ještě nespočítal, má typ ze zdroje keší. */
	static String typ(final Kes kes) {
		final Wpt w = kes.getMainWpt();
		if (w == null) {
			return "";
		}
		try {
			final Genotyp g = w.getGenotyp();
			final Alela a = g.getAlela(g.getGenom().symGen);
			if (a != null) {
				return a.getDisplayName();
			}
		} catch (final IllegalStateException bezGenotypu) {
			return w.getSym();
		}
		return w.getSym();
	}

	static String velikost(final EKesSize size) {
		return switch (size) {
		case MICRO -> "mikro";
		case SMALL -> "malá";
		case REGULAR -> "normální";
		case LARGE -> "velká";
		case HUGE -> "obří";
		case VIRTUAL -> "virtuální";
		case OTHER -> "jiná";
		case NOT_CHOSEN, UNKNOWN -> "neuvedená";
		};
	}

	private static Icon ikonaVelikosti(final EKesSize size) {
		final BufferedImage obrazek = ImageLoader.seekResImage("gccom/container/" + size.name().toLowerCase(Locale.ROOT) + ".gif", 45, 12);
		return new ImageIcon(obrazek);
	}

	/** Pro testy. */
	String text() {
		return String.join(" | ", nazev.getText(), kodATyp.getText(), dt.getText(), velikost.getText(), nalez.getText(), fotek.getText());
	}

	/** Pro testy. */
	JButton tlacitkoFotky() {
		return fotky;
	}

	/** Pro testy. */
	JButton tlacitkoNaMape() {
		return naMape;
	}

	/** Pro testy. */
	JButton tlacitkoListing() {
		return listing;
	}

	/** Pro testy: ukazuje tlačítko Fotky této keše. */
	boolean maFotky() {
		return fotky.getParent() != null;
	}
}
