package cz.geokuk.plugins.kesoid;

import java.awt.*;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

import cz.geokuk.core.coord.Coord;
import cz.geokuk.core.coordinates.Mou;
import cz.geokuk.plugins.kesoid.Souvislosti.Souvisejici;

/**
 * Související pod myší: kroužky kolem hlavních waypointů souvisejících kešoidů kešoidu pod myší na mapě (kešoid viditelný filtrem jen přes vedlejší waypoint
 * má kroužek tam, kde ikona být nemusí). Viditelný související má plný kroužek, skrytý filtrem prázdný čárkovaný
 * (známka pod myší ukáže zhasnutá prodejní místa). U seřazené skupiny spojí kešoidy lomenou čarou v pořadí. Bez nové alely, vlastní kresba nad ikonami. Jen ve
 * vlákně Swingu.
 */
public final class SouvisejiciPodMysi {

	/** Nad tolik souvisejícími kreslí jen ty ve výřezu. */
	static final int STROP = 500;
	/** Poloměr kroužku v pixelech při měřítku ikon 1. */
	static final int POLOMER = 13;
	/** Okraj obdélníku k překreslení kolem kroužku a čáry (tloušťka čáry a lemu). */
	private static final int OKRAJ = 3;

	private static final Color BARVA = new Color(0xFF, 0x88, 0x00);
	private static final Color LEM = new Color(0x40, 0x20, 0x00);
	private static final BasicStroke CARA = new BasicStroke(2f);
	private static final BasicStroke CARA_LEMU = new BasicStroke(4f);
	private static final BasicStroke CARKOVANA = new BasicStroke(2f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10f, new float[] { 4f, 3f }, 0f);

	/** Kroužek kolem hlavního waypointu souvisejícího kešoidu. */
	record Krouzek(Mou mou, boolean viditelny) {}

	private Kesoid podMysi;
	/** Poloměr kroužků podle měřítka ikon, z posledního {@link #nastav}. */
	private int polomer = POLOMER;
	private List<Krouzek> krouzky = List.of();
	/** Lomené čáry seřazených skupin, body v pořadí. */
	private List<List<Mou>> cary = List.of();

	/**
	 * Nastaví kešoid pod myší. Kroužky platí pro daný výřez a měřítko ikon: při jejich změně je volající zruší ({@code nastav(null, …)}), nad stropem by jinak
	 * chyběly kroužky, které se do výřezu dostaly.
	 *
	 * @param meritkoIkon
	 *            zvětšení ikon ({@code ZvetseniIkonEvent}), kroužek je kolem ikony
	 * @return sjednocený obdélník k překreslení (staré i nové kroužky a čáry) v souřadnicích {@code soord}, null, když se nic nemění
	 */
	public Rectangle nastav(final Kesoid k, final Souvislosti s, final Predicate<Kesoid> viditelny, final Coord soord, final double meritkoIkon) {
		final List<Souvisejici> skupiny = k == null || s == null ? List.of() : s.souvisejici(k);
		final Kesoid novy = skupiny.isEmpty() ? null : k;
		if (novy == podMysi) {
			return null;
		}
		final Rectangle stary = obdelnik(soord);
		podMysi = novy;
		polomer = (int) Math.ceil(POLOMER * meritkoIkon);
		krouzky = new ArrayList<>();
		cary = new ArrayList<>();
		for (final Souvisejici g : skupiny) {
			pridej(g, s, viditelny);
		}
		if (krouzky.size() > STROP) {
			final Rectangle vyrez = new Rectangle(soord.getDim());
			krouzky.removeIf(kr -> !vyrez.contains(soord.transform(kr.mou())));
		}
		final Rectangle novyObdelnik = obdelnik(soord);
		if (stary == null) {
			return novyObdelnik;
		}
		return novyObdelnik == null ? stary : stary.union(novyObdelnik);
	}

	private void pridej(final Souvisejici g, final Souvislosti s, final Predicate<Kesoid> viditelny) {
		for (final Kesoid p : g.kesoidy()) {
			final Wpt w = p.getMainWpt();
			if (w != null && !w.hasEmptyCoords()) {
				krouzky.add(new Krouzek(w.getMou(), viditelny.test(p)));
			}
		}
		if (!g.typ().serazena()) {
			return;
		}
		// Seřazené jsou souvislosti u druhého konce (dobrodružství, zastávky v pořadí). Od druhého konce jeho zastávky, od prvního (zastávky) celé
		// dobrodružství každého druhého konce.
		if (!g.prvniKonec()) {
			cary.add(body(g.kesoidy()));
		} else {
			for (final Kesoid druhy : g.kesoidy()) {
				for (final Souvisejici h : s.souvisejici(druhy)) {
					if (h.typ().equals(g.typ()) && !h.prvniKonec()) {
						cary.add(body(h.kesoidy()));
					}
				}
			}
		}
	}

	private static List<Mou> body(final List<Kesoid> kesoidy) {
		final List<Mou> body = new ArrayList<>(kesoidy.size());
		for (final Kesoid k : kesoidy) {
			final Wpt w = k.getMainWpt();
			if (w != null && !w.hasEmptyCoords()) {
				body.add(w.getMou());
			}
		}
		return body;
	}

	/** Obdélník všech kroužků a čar v souřadnicích {@code soord}, null bez nich. */
	private Rectangle obdelnik(final Coord soord) {
		Rectangle r = null;
		final int d = polomer + OKRAJ;
		for (final Krouzek k : krouzky) {
			r = pridej(r, soord.transform(k.mou()), d);
		}
		for (final List<Mou> cara : cary) {
			for (final Mou m : cara) {
				r = pridej(r, soord.transform(m), OKRAJ);
			}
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

	/** Nakreslí kroužky a čáry nad ikony. */
	public void kresli(final Graphics2D g, final Coord soord) {
		if (podMysi == null) {
			return;
		}
		final Graphics2D gg = (Graphics2D) g.create();
		try {
			gg.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			for (final List<Mou> cara : cary) {
				kresliCaru(gg, cara, soord);
			}
			for (final Krouzek k : krouzky) {
				final Point p = soord.transform(k.mou());
				if (k.viditelny()) {
					gg.setColor(LEM);
					gg.setStroke(CARA_LEMU);
					gg.drawOval(p.x - polomer, p.y - polomer, 2 * polomer, 2 * polomer);
					gg.setColor(BARVA);
					gg.setStroke(CARA);
				} else {
					gg.setColor(BARVA);
					gg.setStroke(CARKOVANA);
				}
				gg.drawOval(p.x - polomer, p.y - polomer, 2 * polomer, 2 * polomer);
			}
		} finally {
			gg.dispose();
		}
	}

	private static void kresliCaru(final Graphics2D gg, final List<Mou> cara, final Coord soord) {
		if (cara.size() < 2) {
			return;
		}
		final int[] xs = new int[cara.size()];
		final int[] ys = new int[cara.size()];
		for (int i = 0; i < cara.size(); i++) {
			final Point p = soord.transform(cara.get(i));
			xs[i] = p.x;
			ys[i] = p.y;
		}
		gg.setColor(BARVA);
		gg.setStroke(CARA);
		gg.drawPolyline(xs, ys, xs.length);
	}

	/** Poloměr kroužků v pixelech (testy). */
	int polomer() {
		return polomer;
	}

	/** Kešoid, jehož související jsou zakroužkované, null bez kroužků. */
	Kesoid getPodMysi() {
		return podMysi;
	}

	/** Kroužky (testy). */
	List<Krouzek> krouzky() {
		return krouzky;
	}

	/** Lomené čáry (testy). */
	List<List<Mou>> cary() {
		return cary;
	}
}
