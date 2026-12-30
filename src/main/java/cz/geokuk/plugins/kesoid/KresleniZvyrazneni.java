package cz.geokuk.plugins.kesoid;

import java.awt.*;
import java.util.Objects;

import cz.geokuk.core.coord.Coord;
import cz.geokuk.core.coordinates.Mou;

/** Kreslí {@link ZvyrazneniNaMape} nad ikonami: čtverečky zvýrazněných bodů a kroužky kolem kešoidů. Jen ve vlákně Swingu. */
final class KresleniZvyrazneni {

	/** Strana čtverečku v pixelech při měřítku ikon 1. */
	static final int STRANA = 14;
	/** Poloměr kroužku kolem kešoidu v pixelech při měřítku ikon 1. */
	static final int POLOMER = 15;
	/** Okraj obdélníku k překreslení (tloušťka čáry a lemu). */
	private static final int OKRAJ = 3;

	private static final Color BARVA = new Color(0xE5, 0x1C, 0x23);
	private static final Color LEM = Color.WHITE;
	private static final Color OBRYS = new Color(0x40, 0x00, 0x00);
	private static final BasicStroke CARA = new BasicStroke(3f);
	private static final BasicStroke CARA_LEMU = new BasicStroke(5f);

	private ZvyrazneniNaMape zvyrazneni;
	private int strana = STRANA;
	private int polomer = POLOMER;

	/**
	 * @param meritkoIkon
	 *            zvětšení ikon, čtverečky a kroužky rostou s ikonami
	 * @return sjednocený obdélník k překreslení (staré i nové) v souřadnicích {@code soord}, null, když se nic nemění
	 */
	Rectangle nastav(final ZvyrazneniNaMape nove, final Coord soord, final double meritkoIkon) {
		final ZvyrazneniNaMape novePlatne = nove == null || nove.jePrazdne() ? null : nove;
		final int novaStrana = (int) Math.ceil(STRANA * meritkoIkon);
		if (Objects.equals(novePlatne, zvyrazneni) && novaStrana == strana) {
			return null;
		}
		final Rectangle stary = obdelnik(soord);
		zvyrazneni = novePlatne;
		strana = novaStrana;
		polomer = (int) Math.ceil(POLOMER * meritkoIkon);
		final Rectangle novy = obdelnik(soord);
		if (stary == null) {
			return novy;
		}
		return novy == null ? stary : stary.union(novy);
	}

	/** Nastaví zvýraznění bez výpočtu obdélníku; volající překreslí celou vrstvu. */
	void nastav(final ZvyrazneniNaMape nove, final double meritkoIkon) {
		zvyrazneni = nove == null || nove.jePrazdne() ? null : nove;
		strana = (int) Math.ceil(STRANA * meritkoIkon);
		polomer = (int) Math.ceil(POLOMER * meritkoIkon);
	}

	int strana() {
		return strana;
	}

	ZvyrazneniNaMape zvyrazneni() {
		return zvyrazneni;
	}

	private Rectangle obdelnik(final Coord soord) {
		if (zvyrazneni == null) {
			return null;
		}
		Rectangle r = null;
		for (final Mou m : zvyrazneni.body()) {
			r = pridej(r, soord.transform(m), strana / 2 + OKRAJ);
		}
		for (final Mou m : zvyrazneni.kesoidy()) {
			r = pridej(r, soord.transform(m), polomer + OKRAJ);
		}
		return r;
	}

	private static Rectangle pridej(final Rectangle r, final Point p, final int d) {
		final Rectangle bod = new Rectangle(p.x - d, p.y - d, 2 * d + 1, 2 * d + 1);
		if (r == null) {
			return bod;
		}
		r.add(bod);
		return r;
	}

	void kresli(final Graphics2D g, final Coord soord) {
		if (zvyrazneni == null) {
			return;
		}
		final Graphics2D gg = (Graphics2D) g.create();
		try {
			gg.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			for (final Mou m : zvyrazneni.kesoidy()) {
				final Point p = soord.transform(m);
				gg.setStroke(CARA_LEMU);
				gg.setColor(LEM);
				gg.drawOval(p.x - polomer, p.y - polomer, 2 * polomer, 2 * polomer);
				gg.setStroke(CARA);
				gg.setColor(BARVA);
				gg.drawOval(p.x - polomer, p.y - polomer, 2 * polomer, 2 * polomer);
			}
			final int pul = strana / 2;
			for (final Mou m : zvyrazneni.body()) {
				final Point p = soord.transform(m);
				gg.setColor(OBRYS);
				gg.fillRect(p.x - pul - 2, p.y - pul - 2, strana + 4, strana + 4);
				gg.setColor(LEM);
				gg.fillRect(p.x - pul - 1, p.y - pul - 1, strana + 2, strana + 2);
				gg.setColor(BARVA);
				gg.fillRect(p.x - pul + 1, p.y - pul + 1, strana - 2, strana - 2);
			}
		} finally {
			gg.dispose();
		}
	}
}
