package cz.geokuk.plugins.kesoid.kind.photo;

import java.awt.*;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

import javax.swing.JComponent;
import javax.swing.UIManager;

import cz.geokuk.plugins.kesoid.importek.KatalogFotek.CasoveOkno;
import cz.geokuk.plugins.kesoid.importek.KatalogFotek.FotkaVKatalogu;

/**
 * Časová osa nálezu: celý interval, pruh zvoleného zúžení, čárky fotek, nález a sousední nálezy. Klik vybere nejbližší fotku v pruhu, klik na nález otevře kartu keše. Nálezy mají nad osou kód
 * a čas ve dvou řádcích, zkrácené až na kód; když se ani tak nevejdou, mají nad osou čísla a pod osou legendu s časem, kódem a názvem. Konce pruhu jdou táhnout po 5 minutách, u nálezu
 * a u fotky se přichytí; dvojklik na osu vrátí výchozí zúžení. U fotky z mapy je místo nálezu oranžová čárka jejího času.
 */
final class JOsaNalezu extends JComponent {

	private static final long serialVersionUID = 1L;
	private static final DateTimeFormatter HODINY = DateTimeFormatter.ofPattern("H:mm");
	private static final int OKRAJ = 12;
	private static final Color PRUH = new Color(47, 111, 179, 36);
	private static final Color OBRYS_PRUHU = new Color(47, 111, 179, 115);
	private static final Color FOTKA = new Color(47, 111, 179);
	private static final Color MIMO = new Color(198, 198, 198);
	private static final Color VYBRANA = new Color(230, 126, 34);
	private static final Color NALEZ = new Color(192, 57, 43);
	private static final Color SOUSED = new Color(127, 140, 141);
	/** Nejmenší mezera mezi popisky v řádku. */
	private static final int MEZERA = 4;
	private static final int MEZERA_LEGENDY = 12;
	/** Kolik pixelů čárka značky přesahuje osu nahoru i dolů. */
	private static final int PRESAH = 12;
	private static final Duration KROK = Duration.ofMinutes(5);
	/** Jak daleko od konce pruhu jde konec chytit a jak blízko nálezu nebo fotky se přichytí. */
	private static final int CHYT = 5;

	/** Konec pruhu zúžení. */
	enum Konec {
		OD, DO
	}

	/** Popisek značky: text, levý okraj a řádek (nad osou 0 = nejblíž ose, v legendě 0 = první). */
	record Popisek(ZuzeniFotek.Znacka znacka, String text, int x, int radek) {}

	/**
	 * Rozvržení popisků nálezů na ose.
	 *
	 * @param legenda
	 *            nad osou jsou čísla a pod osou legenda
	 * @param radku
	 *            řádků popisků nad osou
	 */
	record Rozvrzeni(boolean legenda, int radku, List<Popisek> nadOsou, List<Popisek> vLegende) {

		int radkuLegendy() {
			return vLegende.stream().mapToInt(Popisek::radek).max().orElse(-1) + 1;
		}
	}

	private transient ZuzeniFotek.Osa osa;
	private transient List<FotkaVKatalogu> fotky = List.of();
	private transient ZuzeniFotek.Volba volba;
	private transient FotkaVKatalogu vybrana;
	private transient BiConsumer<ZuzeniFotek.Znacka, Rectangle> priKlikuNaNalez = (z, r) -> {};
	private transient Consumer<CasoveOkno> priTazeni = o -> {};
	private transient Runnable priDvojkliku = () -> {};
	private transient Konec tazenyKonec;
	/** Pruh během tažení konce. */
	private transient CasoveOkno tazeny;
	private boolean stiskNaKonci;
	private int stiskX;

	/** Nález pod myší: značka a kde je (čárka nebo popisek). */
	record Zasah(ZuzeniFotek.Znacka znacka, Rectangle kde) {}

	JOsaNalezu(final Consumer<FotkaVKatalogu> priKliku) {
		addComponentListener(new ComponentAdapter() {
			@Override
			public void componentResized(final ComponentEvent e) {
				if (getPreferredSize().height != getHeight()) {
					revalidate();
				}
			}
		});
		setToolTipText("Fotky v čase kolem nálezu; klik vybere fotku");
		final MouseAdapter mys = new MouseAdapter() {
			@Override
			public void mouseClicked(final MouseEvent e) {
				if (stiskNaKonci) {
					return;
				}
				final Zasah z = nalezU(e.getPoint());
				if (z != null) {
					if (e.getClickCount() == 1) {
						priKlikuNaNalez.accept(z.znacka(), z.kde());
					}
					return;
				}
				if (e.getClickCount() == 2) {
					priDvojkliku.run();
					return;
				}
				final FotkaVKatalogu f = fotkaU(e.getX());
				if (f != null) {
					priKliku.accept(f);
				}
			}

			@Override
			public void mousePressed(final MouseEvent e) {
				tazenyKonec = konecU(e.getPoint());
				stiskNaKonci = tazenyKonec != null;
				stiskX = e.getX();
				tazeny = stiskNaKonci ? pruh() : null;
			}

			@Override
			public void mouseDragged(final MouseEvent e) {
				if (tazenyKonec != null && e.getX() != stiskX) {
					// Po prvním pohybu už sleduje každou polohu, i tu výchozí.
					stiskX = Integer.MIN_VALUE;
					tazeny = tazeny(tazenyKonec, e.getX(), tazeny);
					repaint();
				}
			}

			@Override
			public void mouseReleased(final MouseEvent e) {
				if (tazenyKonec == null) {
					return;
				}
				final CasoveOkno o = tazeny;
				tazenyKonec = null;
				tazeny = null;
				repaint();
				if (o != null && !o.equals(pruh())) {
					priTazeni.accept(o);
				}
			}

			@Override
			public void mouseMoved(final MouseEvent e) {
				setCursor(konecU(e.getPoint()) == null ? Cursor.getDefaultCursor() : Cursor.getPredefinedCursor(Cursor.E_RESIZE_CURSOR));
			}
		};
		addMouseListener(mys);
		addMouseMotionListener(mys);
	}

	/** Kdo dostane nový interval po tažení konce pruhu. */
	void setPriTazeni(final Consumer<CasoveOkno> priTazeni) {
		this.priTazeni = priTazeni;
	}

	/** Co udělá dvojklik na osu mimo nález. */
	void setPriDvojkliku(final Runnable priDvojkliku) {
		this.priDvojkliku = priDvojkliku;
	}

	/** Zobrazený pruh: tažený, jinak zvolené zúžení ořezané na rozsah osy; null bez něj. */
	CasoveOkno pruh() {
		if (tazeny != null) {
			return tazeny;
		}
		if (osa == null || volba == null || volba.okno() == null) {
			return null;
		}
		return new CasoveOkno(max(volba.okno().od(), osa.rozsah().od()), min(volba.okno().doCasu(), osa.rozsah().doCasu()));
	}

	/** Konec pruhu, který jde v bodě chytit; null jinde. */
	Konec konecU(final Point p) {
		final CasoveOkno o = pruh();
		if (o == null || getWidth() <= 0) {
			return null;
		}
		final FontMetrics fm = getFontMetrics(pismo());
		final int y = osaY(rozvrzeni(fm, getWidth()), fm);
		if (p.y < y - PRESAH || p.y > y + PRESAH) {
			return null;
		}
		final int dOd = Math.abs(p.x - x(o.od()));
		final int dDo = Math.abs(p.x - x(o.doCasu()));
		if (Math.min(dOd, dDo) > CHYT) {
			return null;
		}
		return dOd < dDo || dOd == dDo && p.x < x(o.od()) ? Konec.OD : Konec.DO;
	}

	/** Pruh po přesunu konce na bod osy: přichycený k nálezu nebo fotce, jinak po 5 minutách, nejméně 5 minut široký a v rozsahu osy. */
	CasoveOkno tazeny(final Konec konec, final int x, final CasoveOkno puvodni) {
		final LocalDateTime t = prichyceny(konec, x);
		final CasoveOkno r = osa.rozsah();
		if (konec == Konec.OD) {
			return new CasoveOkno(max(r.od(), min(t, puvodni.doCasu().minus(KROK))), puvodni.doCasu());
		}
		return new CasoveOkno(puvodni.od(), min(r.doCasu(), max(t, puvodni.od().plus(KROK))));
	}

	private LocalDateTime prichyceny(final Konec konec, final int x) {
		LocalDateTime nejblizsi = null;
		int nejmene = CHYT + 1;
		final List<LocalDateTime> casy = new ArrayList<>();
		naOse().forEach(z -> casy.add(z.cas()));
		fotky.forEach(f -> casy.add(f.porizeno()));
		for (final LocalDateTime t : casy) {
			if (t != null && Math.abs(x(t) - x) < nejmene) {
				nejmene = Math.abs(x(t) - x);
				nejblizsi = t;
			}
		}
		if (nejblizsi != null) {
			// Konec intervalu do ho nezahrnuje, přichycený nález nebo fotka v něm má být.
			return konec == Konec.DO ? nejblizsi.plusSeconds(1) : nejblizsi;
		}
		return naKrok(cas(x));
	}

	/** Čas v bodě osy. */
	LocalDateTime cas(final int x) {
		final CasoveOkno r = osa.rozsah();
		final long celkem = Duration.between(r.od(), r.doCasu()).toSeconds();
		final double cast = (x - OKRAJ) / (double) Math.max(1, getWidth() - 2 * OKRAJ);
		return r.od().plusSeconds(Math.round(Math.max(0, Math.min(1, cast)) * celkem));
	}

	/** Čas zaokrouhlený na nejbližších 5 minut. */
	static LocalDateTime naKrok(final LocalDateTime t) {
		final long krok = KROK.toSeconds();
		return t.toLocalDate().atStartOfDay().plusSeconds(Math.round((double) t.toLocalTime().toSecondOfDay() / krok) * krok);
	}

	void nastav(final ZuzeniFotek.Osa osa, final List<FotkaVKatalogu> fotky) {
		this.osa = osa;
		this.fotky = List.copyOf(fotky);
		revalidate();
		repaint();
	}

	/** Kdo dostane nález, na který uživatel klikl, a kde na ose je. */
	void setPriKlikuNaNalez(final BiConsumer<ZuzeniFotek.Znacka, Rectangle> priKlikuNaNalez) {
		this.priKlikuNaNalez = priKlikuNaNalez;
	}

	/** Nad nálezem název a čas, jinak nápověda osy. */
	@Override
	public String getToolTipText(final MouseEvent e) {
		final Konec k = konecU(e.getPoint());
		if (k != null) {
			return k == Konec.OD ? "Táhněte: začátek intervalu" : "Táhněte: konec intervalu";
		}
		final Zasah z = nalezU(e.getPoint());
		return z == null ? super.getToolTipText(e) : z.znacka().popis() + ", nález " + HODINY.format(z.znacka().cas());
	}

	/** Nález, jehož čárka nebo popisek je v bodě; null jinde. */
	Zasah nalezU(final Point p) {
		if (osa == null || getWidth() <= 0) {
			return null;
		}
		final FontMetrics fm = getFontMetrics(pismo());
		final Rozvrzeni r = rozvrzeni(fm, getWidth());
		final int y = osaY(r, fm);
		for (final Popisek po : r.nadOsou()) {
			final Rectangle kde = new Rectangle(po.x(), y - PRESAH - (po.radek() + 1) * fm.getHeight(), fm.stringWidth(po.text()), fm.getHeight());
			if (kde.contains(p)) {
				return new Zasah(po.znacka(), kde);
			}
		}
		for (final Popisek po : r.vLegende()) {
			final Rectangle kde = new Rectangle(po.x(), legendaY(r, fm) + po.radek() * fm.getHeight(), fm.stringWidth(po.text()), fm.getHeight());
			if (kde.contains(p)) {
				return new Zasah(po.znacka(), kde);
			}
		}
		for (final ZuzeniFotek.Znacka z : naOse()) {
			final Rectangle kde = new Rectangle(x(z.cas()) - 3, y - PRESAH, 7, 2 * PRESAH + 1);
			if (kde.contains(p)) {
				return new Zasah(z, kde);
			}
		}
		return null;
	}

	void setVolba(final ZuzeniFotek.Volba volba) {
		this.volba = volba;
		repaint();
	}

	void setVybrana(final FotkaVKatalogu vybrana) {
		this.vybrana = vybrana;
		repaint();
	}

	/** Pro testy: svislá poloha osy při současné šířce. */
	int osaY() {
		final FontMetrics fm = getFontMetrics(pismo());
		return osaY(rozvrzeni(fm, getWidth()), fm);
	}

	/** Pro testy. */
	FotkaVKatalogu vybrana() {
		return vybrana;
	}

	/** Nejbližší fotka ve zvoleném zúžení k bodu na ose; null mimo ni nebo bez fotek. */
	FotkaVKatalogu fotkaU(final int x) {
		if (osa == null) {
			return null;
		}
		FotkaVKatalogu nejblizsi = null;
		int nejmene = Integer.MAX_VALUE;
		for (final FotkaVKatalogu f : fotky) {
			if (f.porizeno() != null && (volba == null || volba.obsahuje(f))) {
				final int d = Math.abs(x(f.porizeno()) - x);
				if (d < nejmene) {
					nejmene = d;
					nejblizsi = f;
				}
			}
		}
		return nejblizsi;
	}

	/** Vodorovná poloha času na ose. */
	int x(final LocalDateTime cas) {
		return x(cas, getWidth());
	}

	private int x(final LocalDateTime cas, final int sirka) {
		final CasoveOkno r = osa.rozsah();
		final double celkem = Duration.between(r.od(), r.doCasu()).toSeconds();
		final double cast = Duration.between(r.od(), cas).toSeconds() / Math.max(1, celkem);
		return OKRAJ + (int) Math.round(Math.max(0, Math.min(1, cast)) * (sirka - 2 * OKRAJ));
	}

	private Font pismo() {
		final Font f = getFont() != null ? getFont() : UIManager.getFont("Label.font");
		return f.deriveFont(Math.max(9f, f.getSize2D() - 2));
	}

	@Override
	public Dimension getPreferredSize() {
		if (isPreferredSizeSet() || osa == null) {
			return isPreferredSizeSet() ? super.getPreferredSize() : new Dimension(300, 46);
		}
		final FontMetrics fm = getFontMetrics(pismo());
		final int sirka = getWidth() > 0 ? getWidth() : 300;
		return new Dimension(300, vyska(rozvrzeni(fm, sirka), fm));
	}

	private static int osaY(final Rozvrzeni r, final FontMetrics fm) {
		return 2 + r.radku() * fm.getHeight() + PRESAH;
	}

	private static int legendaY(final Rozvrzeni r, final FontMetrics fm) {
		return osaY(r, fm) + PRESAH + fm.getHeight() + 2;
	}

	private static int vyska(final Rozvrzeni r, final FontMetrics fm) {
		return legendaY(r, fm) + r.radkuLegendy() * fm.getHeight() + 2;
	}

	/** Nález a sousední nálezy v rozsahu osy podle času. */
	private List<ZuzeniFotek.Znacka> naOse() {
		final List<ZuzeniFotek.Znacka> vysledek = new ArrayList<>();
		if (osa.nalez() != null) {
			vysledek.add(osa.nalez());
		}
		vysledek.addAll(osa.sousede());
		return vysledek.stream().filter(z -> !z.cas().isBefore(osa.rozsah().od()) && z.cas().isBefore(osa.rozsah().doCasu())).sorted(Comparator.comparing(ZuzeniFotek.Znacka::cas))
				.toList();
	}

	/** Popisky nálezů pro osu dané šířky: kód a čas ve dvou řádcích, zkrácené až na kód (přednost má nález); když se nevejdou, čísla a legenda. */
	Rozvrzeni rozvrzeni(final FontMetrics fm, final int sirka) {
		final List<ZuzeniFotek.Znacka> znacky = naOse();
		final List<ZuzeniFotek.Znacka> poradi = new ArrayList<>(znacky);
		poradi.sort(Comparator.comparing((final ZuzeniFotek.Znacka z) -> z != osa.nalez()).thenComparing(ZuzeniFotek.Znacka::cas));
		final List<List<int[]>> obsazeno = List.of(new ArrayList<>(), new ArrayList<>());
		final List<Popisek> popisky = new ArrayList<>();
		for (final ZuzeniFotek.Znacka z : poradi) {
			final Popisek p = umisti(z, fm, sirka, obsazeno);
			if (p == null) {
				return sLegendou(znacky, fm, sirka);
			}
			popisky.add(p);
		}
		return new Rozvrzeni(false, popisky.stream().anyMatch(p -> p.radek() == 1) ? 2 : 1, popisky, List.of());
	}

	private Popisek umisti(final ZuzeniFotek.Znacka z, final FontMetrics fm, final int sirka, final List<List<int[]>> obsazeno) {
		final int x = x(z.cas(), sirka);
		final String cas = HODINY.format(z.cas());
		final List<String> texty = z == osa.nalez() ? List.of("nález " + z.kod() + " " + cas, "nález " + z.kod(), z.kod()) : List.of(z.kod() + " " + cas, z.kod());
		for (final String text : texty) {
			final int w = fm.stringWidth(text);
			final int vlevo = x + 3 + w <= sirka ? x + 3 : x - 3 - w;
			if (vlevo < 0) {
				continue;
			}
			for (int radek = 0; radek < obsazeno.size(); radek++) {
				final List<int[]> r = obsazeno.get(radek);
				if (r.stream().allMatch(o -> vlevo + w + MEZERA <= o[0] || vlevo >= o[1] + MEZERA)) {
					r.add(new int[] { vlevo, vlevo + w });
					return new Popisek(z, text, vlevo, radek);
				}
			}
		}
		return null;
	}

	private Rozvrzeni sLegendou(final List<ZuzeniFotek.Znacka> znacky, final FontMetrics fm, final int sirka) {
		final List<Popisek> cisla = new ArrayList<>();
		final List<Popisek> legenda = new ArrayList<>();
		int vlevo = 0;
		int radek = 0;
		for (int i = 0; i < znacky.size(); i++) {
			final ZuzeniFotek.Znacka z = znacky.get(i);
			final String cislo = String.valueOf(i + 1);
			final int w = fm.stringWidth(cislo);
			cisla.add(new Popisek(z, cislo, Math.max(0, Math.min(sirka - w, x(z.cas(), sirka) - w / 2)), 0));
			final String text = cislo + " " + HODINY.format(z.cas()) + " " + z.popis();
			final int wl = fm.stringWidth(text);
			if (vlevo > 0 && vlevo + wl > sirka) {
				radek++;
				vlevo = 0;
			}
			legenda.add(new Popisek(z, text, vlevo, radek));
			vlevo += wl + MEZERA_LEGENDY;
		}
		return new Rozvrzeni(true, 1, cisla, legenda);
	}

	@Override
	protected void paintComponent(final Graphics g0) {
		if (osa == null) {
			return;
		}
		final Graphics2D g = (Graphics2D) g0.create();
		try {
			g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			g.setFont(pismo());
			final FontMetrics fm = g.getFontMetrics();
			final Rozvrzeni rozvrzeni = rozvrzeni(fm, getWidth());
			final int y = osaY(rozvrzeni, fm);
			g.setColor(Color.LIGHT_GRAY);
			g.fillRect(OKRAJ, y, getWidth() - 2 * OKRAJ, 2);
			final CasoveOkno pruh = pruh();
			if (pruh != null) {
				final int od = x(pruh.od());
				final int doX = x(pruh.doCasu());
				g.setColor(PRUH);
				g.fillRoundRect(od, y - 7, Math.max(2, doX - od), 16, 4, 4);
				g.setColor(OBRYS_PRUHU);
				g.drawRoundRect(od, y - 7, Math.max(2, doX - od), 16, 4, 4);
				g.fillRect(od - 1, y - 9, 3, 20);
				g.fillRect(doX - 1, y - 9, 3, 20);
			}
			for (final ZuzeniFotek.Znacka s : osa.sousede()) {
				znacka(g, s, SOUSED, y, true);
			}
			if (osa.nalez() != null) {
				znacka(g, osa.nalez(), NALEZ, y, false);
			}
			if (osa.fotka() != null) {
				g.setColor(VYBRANA);
				g.fillRect(x(osa.fotka()) - 1, y - PRESAH, 3, 2 * PRESAH + 1);
			}
			for (final Popisek p : rozvrzeni.nadOsou()) {
				g.setColor(p.znacka() == osa.nalez() ? NALEZ : SOUSED);
				g.drawString(p.text(), p.x(), y - PRESAH - fm.getDescent() - p.radek() * fm.getHeight());
			}
			for (final Popisek p : rozvrzeni.vLegende()) {
				g.setColor(p.znacka() == osa.nalez() ? NALEZ : getForeground());
				g.drawString(p.text(), p.x(), legendaY(rozvrzeni, fm) + p.radek() * fm.getHeight() + fm.getAscent());
			}
			for (final FotkaVKatalogu f : fotky) {
				if (f.porizeno() != null && f != vybrana) {
					g.setColor(volba == null || volba.obsahuje(f) ? FOTKA : MIMO);
					g.fillRect(x(f.porizeno()) - 1, y - 6, 3, 14);
				}
			}
			if (vybrana != null && vybrana.porizeno() != null) {
				g.setColor(VYBRANA);
				g.fillRect(x(vybrana.porizeno()) - 1, y - 8, 3, 18);
			}
			g.setColor(getForeground());
			final CasoveOkno r = osa.rozsah();
			for (final LocalDateTime t : List.of(r.od(), osa.stred(), r.doCasu().minusSeconds(1))) {
				final String text = HODINY.format(t);
				final int sirka = fm.stringWidth(text);
				g.drawString(text, Math.max(0, Math.min(getWidth() - sirka, x(t) - sirka / 2)), y + PRESAH + fm.getAscent());
			}
			if (tazenyKonec != null && tazeny != null) {
				bublina(g, fm, tazenyKonec == Konec.OD ? tazeny.od() : tazeny.doCasu(), y);
			}
		} finally {
			g.dispose();
		}
	}

	/** Čas taženého konce pod osou. */
	private void bublina(final Graphics2D g, final FontMetrics fm, final LocalDateTime t, final int y) {
		final String text = HODINY.format(t);
		final int sirka = fm.stringWidth(text) + 6;
		final int x = Math.max(0, Math.min(getWidth() - sirka, x(t) - sirka / 2));
		g.setColor(OBRYS_PRUHU.darker());
		g.fillRoundRect(x, y + PRESAH, sirka, fm.getHeight(), 4, 4);
		g.setColor(Color.WHITE);
		g.drawString(text, x + 3, y + PRESAH + fm.getAscent());
	}

	private void znacka(final Graphics2D g, final ZuzeniFotek.Znacka z, final Color barva, final int y, final boolean carkovane) {
		if (z.cas().isBefore(osa.rozsah().od()) || !z.cas().isBefore(osa.rozsah().doCasu())) {
			return;
		}
		final int x = x(z.cas());
		g.setColor(barva);
		final Stroke puvodni = g.getStroke();
		g.setStroke(carkovane ? new BasicStroke(1.5f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10f, new float[] { 3f, 2f }, 0f) : new BasicStroke(2f));
		g.drawLine(x, y - PRESAH, x, y + PRESAH);
		g.setStroke(puvodni);
	}

	private static LocalDateTime max(final LocalDateTime a, final LocalDateTime b) {
		return a.isAfter(b) ? a : b;
	}

	private static LocalDateTime min(final LocalDateTime a, final LocalDateTime b) {
		return a.isBefore(b) ? a : b;
	}
}
