package cz.geokuk.plugins.mrizky;

import static org.junit.Assert.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;

import java.awt.*;
import java.util.*;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.Test;

import cz.geokuk.core.coord.Coord;
import cz.geokuk.core.coordinates.*;

/** Kreslení mřížek: hustota čar podle měřítka, poloha čar a popisků, silné a slabé čáry. */
public class MrizkaKresleniTest {

	private static final int SIRKA = 800;
	private static final int VYSKA = 600;
	private static final double MINUTA = 1.0 / 60;
	private static final double VTERINA = MINUTA / 60;
	private static final Wgs CECHY = new Wgs(49.8, 15.3);

	/** Popisek nahoře a dole je vpravo od své svislé čáry, vlevo a vpravo nad svou vodorovnou čárou. */
	private static final int ODSAZENI_X = 3;
	private static final int ODSAZENI_Y = 5;

	private static class Cara {
		final Point a;
		final Point b;
		final boolean silna;
		final Color barva;

		Cara(final Point a, final Point b, final boolean silna, final Color barva) {
			this.a = a;
			this.b = b;
			this.silna = silna;
			this.barva = barva;
		}
	}

	/** Zapamatuje si nakreslené čáry a popisky. */
	private static class Kresba {
		final List<Cara> cary = new ArrayList<>();
		/** Text popisku podle polohy čáry v pixelech. */
		final Map<Integer, String> nahore = new TreeMap<>();
		final Map<Integer, String> dole = new TreeMap<>();
		final Map<Integer, String> vlevo = new TreeMap<>();
		final Map<Integer, String> vpravo = new TreeMap<>();
		private BasicStroke stroke;
		private Color barva;

		Kresba(final JMrizka0 mrizka) {
			final Graphics2D g = mock(Graphics2D.class);
			doAnswer(v -> stroke = v.getArgument(0)).when(g).setStroke(any());
			doAnswer(v -> barva = v.getArgument(0)).when(g).setColor(any());
			doAnswer(v -> cary.add(new Cara(new Point(v.getArgument(0), v.getArgument(1)), new Point(v.getArgument(2), v.getArgument(3)), stroke.getDashArray() == null, barva)))
					.when(g).drawLine(anyInt(), anyInt(), anyInt(), anyInt());
			doAnswer(v -> {
				popisek(v.getArgument(0), v.getArgument(1), v.getArgument(2));
				return null;
			}).when(g).drawString(anyString(), anyInt(), anyInt());
			mrizka.paintComponent(g);
		}

		private void popisek(final String text, final int x, final int y) {
			if (y == 35) {
				pridej(nahore, x - ODSAZENI_X, SIRKA, text);
			} else if (y == VYSKA - 10) {
				pridej(dole, x - ODSAZENI_X, SIRKA, text);
			} else if (x == 7) {
				pridej(vlevo, y + ODSAZENI_Y, VYSKA, text);
			} else if (x == SIRKA - 60) {
				pridej(vpravo, y + ODSAZENI_Y, VYSKA, text);
			} else {
				fail("Popisek mimo okraje: " + text + " na " + x + "," + y);
			}
		}

		/** Popisky čar mimo okno nejsou vidět, nezajímají nás. */
		private static void pridej(final Map<Integer, String> kam, final int kde, final int mez, final String text) {
			if (kde >= 0 && kde < mez) {
				assertNull("dva popisky na jednom místě: " + text, kam.put(kde, text));
			}
		}

		boolean maPrusecik(final Point p) {
			return cary.stream().anyMatch(c -> blizko(c.a, p) || blizko(c.b, p));
		}

		private static boolean blizko(final Point a, final Point b) {
			return Math.abs(a.x - b.x) <= 1 && Math.abs(a.y - b.y) <= 1;
		}
	}

	private static Coord coord(final int moumer, final Wgs stred, final double natoceni) {
		return new Coord(moumer, stred.toMou(), new Dimension(SIRKA, VYSKA), natoceni);
	}

	private static Kresba nakresli(final JMrizka0 mrizka, final Coord coord) {
		mrizka.setSoord(coord);
		mrizka.setSize(coord.getDim());
		return new Kresba(mrizka);
	}

	private static double hodnota(final String popisek) {
		final Matcher m = Pattern.compile("(-?)(\\d+)(?:°([\\d.]+)(?:'(\\d+)\")?)?").matcher(popisek);
		assertTrue(popisek, m.matches());
		try {
			final double minuty = m.group(3) == null ? 0 : Double.parseDouble(m.group(3));
			final double vteriny = m.group(4) == null ? 0 : Double.parseDouble(m.group(4));
			return (m.group(1).isEmpty() ? 1 : -1) * (Double.parseDouble(m.group(2)) + minuty * MINUTA + vteriny * VTERINA);
		} catch (final NumberFormatException e) {
			throw new AssertionError(popisek, e);
		}
	}

	/**
	 * Zkontroluje celou stupňovou mřížku proti výpočtu ze souřadnic.
	 *
	 * @param krok
	 *            vzdálenost čar ve stupních
	 * @param kazdaSilna
	 *            kolikátá čára od nuly je silná
	 */
	private static void overStupne(final JMrizka0 mrizka, final int moumer, final Wgs stred, final double krok, final int kazdaSilna) {
		final Coord coord = coord(moumer, stred, 0);
		final Kresba k = nakresli(mrizka, coord);
		final String kde = mrizka.getSubType() + " moumer " + moumer;

		final Map<Integer, Long> poledniky = new TreeMap<>();
		final Map<Integer, Long> rovnobezky = new TreeMap<>();
		for (long i = Math.round(-180 / krok); i * krok < 180; i++) {
			final int x = coord.transform(new Wgs(stred.lat, i * krok).toMou()).x;
			if (x >= 0 && x < SIRKA) {
				poledniky.put(x, i);
			}
		}
		for (long i = Math.round(-85 / krok); i * krok < 85; i++) {
			final int y = coord.transform(new Wgs(i * krok, stred.lon).toMou()).y;
			if (y >= 0 && y < VYSKA) {
				rovnobezky.put(y, i);
			}
		}
		assertTrue(kde + " má mít čáry", poledniky.size() > 1 && rovnobezky.size() > 1);

		overPopisky(kde + " nahoře", poledniky, krok, k.nahore);
		overPopisky(kde + " dole", poledniky, krok, k.dole);
		overPopisky(kde + " vlevo", rovnobezky, krok, k.vlevo);
		overPopisky(kde + " vpravo", rovnobezky, krok, k.vpravo);
		poledniky.forEach((x, i) -> overCaru(kde + " poledník " + i * krok, k, true, x, VYSKA, i % kazdaSilna == 0));
		rovnobezky.forEach((y, i) -> overCaru(kde + " rovnoběžka " + i * krok, k, false, y, SIRKA, i % kazdaSilna == 0));
	}

	private static void overPopisky(final String kde, final Map<Integer, Long> cary, final double krok, final Map<Integer, String> popisky) {
		assertEquals(kde, new ArrayList<>(cary.values()).toString(), dilky(popisky, krok).toString());
		final Iterator<Integer> skutecne = popisky.keySet().iterator();
		for (final int ocekavane : cary.keySet()) {
			assertEquals(kde, ocekavane, skutecne.next(), 1);
		}
	}

	private static List<Long> dilky(final Map<Integer, String> popisky, final double krok) {
		final List<Long> dilky = new ArrayList<>();
		for (final String popisek : popisky.values()) {
			final double dilek = hodnota(popisek) / krok;
			assertEquals(popisek + " není násobek kroku", Math.rint(dilek), dilek, 1e-3);
			dilky.add(Math.round(dilek));
		}
		return dilky;
	}

	/** Čára vede přes celé okno a v celé délce je stejně silná. */
	private static void overCaru(final String kde, final Kresba k, final boolean svisla, final int poloha, final int delka, final boolean silna) {
		int od = Integer.MAX_VALUE;
		int po = Integer.MIN_VALUE;
		for (final Cara c : k.cary) {
			final int kolmo1 = svisla ? c.a.x : c.a.y;
			final int kolmo2 = svisla ? c.b.x : c.b.y;
			if (Math.abs(kolmo1 - poloha) <= 1 && Math.abs(kolmo2 - poloha) <= 1) {
				assertEquals(kde + " silná", silna, c.silna);
				od = Math.min(od, svisla ? Math.min(c.a.y, c.b.y) : Math.min(c.a.x, c.b.x));
				po = Math.max(po, svisla ? Math.max(c.a.y, c.b.y) : Math.max(c.a.x, c.b.x));
			}
		}
		assertTrue(kde + " vede od " + od + " do " + po, od <= 0 && po >= delka);
	}

	/** Čáry jsou od sebe aspoň 50 pixelů a krok je nejmenší z řady, který to splní. */
	@Test
	public void krokMinutoveMrizkyPodleMeritka() {
		overStupne(new JMrizkaDdMmMmm(), 19, CECHY, 0.01 * MINUTA, 1);
		overStupne(new JMrizkaDdMmMmm(), 18, CECHY, 0.02 * MINUTA, 5);
		overStupne(new JMrizkaDdMmMmm(), 17, CECHY, 0.05 * MINUTA, 2);
		overStupne(new JMrizkaDdMmMmm(), 16, CECHY, 0.1 * MINUTA, 1);
		overStupne(new JMrizkaDdMmMmm(), 15, CECHY, 0.2 * MINUTA, 5);
		overStupne(new JMrizkaDdMmMmm(), 14, CECHY, 0.5 * MINUTA, 2);
		overStupne(new JMrizkaDdMmMmm(), 13, CECHY, MINUTA, 1);
		overStupne(new JMrizkaDdMmMmm(), 12, CECHY, 2 * MINUTA, 5);
		overStupne(new JMrizkaDdMmMmm(), 10, CECHY, 5 * MINUTA, 2);
		overStupne(new JMrizkaDdMmMmm(), 9, CECHY, 10 * MINUTA, 1);
		overStupne(new JMrizkaDdMmMmm(), 8, CECHY, 20 * MINUTA, 3);
		overStupne(new JMrizkaDdMmMmm(), 7, CECHY, 1, 1);
		overStupne(new JMrizkaDdMmMmm(), 5, CECHY, 5, 1);
	}

	@Test
	public void krokVterinoveMrizkyPodleMeritka() {
		overStupne(new JMrizkaDdMmSs(), 18, CECHY, VTERINA, 1);
		overStupne(new JMrizkaDdMmSs(), 17, CECHY, 2 * VTERINA, 5);
		overStupne(new JMrizkaDdMmSs(), 16, CECHY, 5 * VTERINA, 2);
		overStupne(new JMrizkaDdMmSs(), 15, CECHY, 10 * VTERINA, 1);
		overStupne(new JMrizkaDdMmSs(), 14, CECHY, 20 * VTERINA, 3);
		overStupne(new JMrizkaDdMmSs(), 13, CECHY, MINUTA, 1);
		overStupne(new JMrizkaDdMmSs(), 7, CECHY, 1, 1);
	}

	@Test
	public void krokStupnoveMrizkyPodleMeritka() {
		overStupne(new JMrizkaDd(), 7, CECHY, 1, 1);
		overStupne(new JMrizkaDd(), 5, CECHY, 5, 1);
		overStupne(new JMrizkaDd(), 4, CECHY, 5, 1);
		overStupne(new JMrizkaDd(), 3, CECHY, 10, 1);
	}

	/** Na jižní a západní polokouli mají popisky znaménko minus. */
	@Test
	public void zapornaPolokoule() {
		final Wgs chile = new Wgs(-33.4, -70.6);
		overStupne(new JMrizkaDd(), 7, chile, 1, 1);
		overStupne(new JMrizkaDdMmMmm(), 13, chile, MINUTA, 1);
		overStupne(new JMrizkaDdMmSs(), 13, chile, MINUTA, 1);
		assertTrue(nakresli(new JMrizkaDdMmMmm(), coord(13, chile, 0)).nahore.containsValue("-70°36.000"));
	}

	/** Přes nultý poledník a rovník. */
	@Test
	public void pocatekSouradnic() {
		final Wgs pocatek = new Wgs(0.01, 0.01);
		overStupne(new JMrizkaDd(), 7, pocatek, 1, 1);
		overStupne(new JMrizkaDdMmMmm(), 10, pocatek, 5 * MINUTA, 2);
		overStupne(new JMrizkaDdMmSs(), 14, pocatek, 20 * VTERINA, 3);
	}

	@Test
	public void popiskyVeTvaruMrizky() {
		assertTrue(nakresli(new JMrizkaDd(), coord(7, CECHY, 0)).nahore.containsValue("15"));
		assertTrue(nakresli(new JMrizkaDdMmMmm(), coord(13, CECHY, 0)).nahore.containsValue("15°18.000"));
		assertTrue(nakresli(new JMrizkaDdMmSs(), coord(13, CECHY, 0)).nahore.containsValue("15°18'00\""));
	}

	@Test
	public void barvaMrizky() {
		overBarvu(new JMrizkaDdMmMmm(), Color.BLACK);
		overBarvu(new JMrizkaDdMmSs(), Color.CYAN);
		overBarvu(new JMrizkaUtm(), Color.BLUE);
	}

	private static void overBarvu(final JMrizka0 mrizka, final Color barva) {
		final Kresba k = nakresli(mrizka, coord(13, CECHY, 0));
		assertFalse(mrizka.getSubType(), k.cary.isEmpty());
		k.cary.forEach(c -> assertEquals(mrizka.getSubType(), barva, c.barva));
	}

	/** Průsečíky popsaných čar leží tam, kde je na mapě bod s těmi souřadnicemi, i v pootočené mapě. */
	@Test
	public void pruseciky() {
		for (final double natoceni : new double[] { 0, 0.05, -0.05 }) {
			final Coord coord = coord(13, CECHY, natoceni);
			final Kresba stupne = nakresli(new JMrizkaDdMmMmm(), coord);
			overPruseciky(stupne, coord, (x, y) -> new Wgs(y, x).toMou());
			final Kresba utm = nakresli(new JMrizkaUtm(), coord);
			overPruseciky(utm, coord, (x, y) -> new Utm(x, y, 33, 'U').toMou());
		}
	}

	private interface NaMou {
		Mou mou(double x, double y);
	}

	private static void overPruseciky(final Kresba k, final Coord coord, final NaMou naMou) {
		assertTrue(k.nahore.size() > 3 && k.vlevo.size() > 3);
		int vOkne = 0;
		for (final String x : k.nahore.values()) {
			for (final String y : k.vlevo.values()) {
				final Point p = coord.transform(naMou.mou(hodnota(x), hodnota(y)));
				if (p.x >= 0 && p.x < SIRKA && p.y >= 0 && p.y < VYSKA) {
					assertTrue("průsečík " + x + " " + y + " na " + p, k.maPrusecik(p));
					vOkne++;
				}
			}
		}
		assertTrue("průsečíků v okně " + vOkne, vOkne > 12);
	}

	/** Mřížka UTM má krok v metrech 1, 2 a 5 krát mocnina deseti. */
	@Test
	public void krokUtmPodleMeritka() {
		overUtm(18, 20, 5);
		overUtm(17, 50, 2);
		overUtm(16, 100, 1);
		overUtm(15, 200, 5);
		overUtm(13, 1000, 1);
		overUtm(12, 2000, 5);
		overUtm(11, 5000, 2);
	}

	private static void overUtm(final int moumer, final int krok, final int kazdaSilna) {
		final Coord coord = coord(moumer, CECHY, 0);
		final Kresba k = nakresli(new JMrizkaUtm(), coord);
		for (final Map<Integer, String> popisky : List.of(k.nahore, k.dole, k.vlevo, k.vpravo)) {
			final List<Long> dilky = new ArrayList<>(dilky(popisky, krok));
			assertTrue("UTM moumer " + moumer + " " + popisky, dilky.size() > 3);
			Collections.sort(dilky);
			for (int i = 1; i < dilky.size(); i++) {
				assertEquals("UTM moumer " + moumer + " " + popisky, dilky.get(i - 1) + 1, (long) dilky.get(i));
			}
		}
		// čáry se vůči mapě stáčejí, síla se proto ověřuje na úsečce mezi dvěma sousedními průsečíky
		final long x = dilky(k.nahore, krok).get(1);
		final long y = Math.round(CECHY.toUtm().uy / krok);
		for (int i = 0; i < kazdaSilna; i++) {
			assertEquals("UTM moumer " + moumer + " svislá " + i, (x + i) % kazdaSilna == 0, silaUtm(k, coord, krok, x + i, y, x + i, y + 1));
			assertEquals("UTM moumer " + moumer + " vodorovná " + i, (y + i) % kazdaSilna == 0, silaUtm(k, coord, krok, x, y + i, x + 1, y + i));
		}
	}

	private static boolean silaUtm(final Kresba k, final Coord coord, final int krok, final long x1, final long y1, final long x2, final long y2) {
		final Point p1 = coord.transform(new Utm(x1 * krok, y1 * krok, 33, 'U').toMou());
		final Point p2 = coord.transform(new Utm(x2 * krok, y2 * krok, 33, 'U').toMou());
		for (final Cara c : k.cary) {
			if (Kresba.blizko(c.a, p1) && Kresba.blizko(c.b, p2) || Kresba.blizko(c.a, p2) && Kresba.blizko(c.b, p1)) {
				return c.silna;
			}
		}
		throw new AssertionError("chybí čára " + p1 + " " + p2);
	}

	/** UTM se kreslí, jen když je v okně nejvýš jedna hranice poledníkových zón. */
	@Test
	public void utmJenVSousednichZonach() {
		assertTrue(smimUtm(13, CECHY));
		assertTrue("hranice zón 32 a 33", smimUtm(10, new Wgs(49.8, 12)));
		assertFalse("tři zóny", smimUtm(7, CECHY));
		assertTrue(nakresli(new JMrizkaUtm(), coord(7, CECHY, 0)).cary.isEmpty());
	}

	private static boolean smimUtm(final int moumer, final Wgs stred) {
		final JMrizkaUtm mrizka = new JMrizkaUtm();
		mrizka.setSoord(coord(moumer, stred, 0));
		return mrizka.smimVykreslovat();
	}

	/** Když se svět do okna vejde víckrát, mřížka se nekreslí a výpočet skončí. */
	@Test(timeout = 30_000)
	public void opakovanySvetSeNekresli() {
		for (final JMrizka0 mrizka : List.of(new JMrizkaDd(), new JMrizkaDdMmMmm(), new JMrizkaDdMmSs())) {
			for (int moumer = 0; moumer <= 1; moumer++) {
				assertTrue(mrizka.getSubType() + " " + moumer, nakresli(mrizka, coord(moumer, CECHY, 0)).cary.isEmpty());
			}
		}
	}

	/** Pro export obrázku se kreslí nová instance stejné mřížky. */
	@Test
	public void mrizkaProRendrovani() {
		for (final JMrizka0 mrizka : List.of(new JMrizkaDd(), new JMrizkaDdMmMmm(), new JMrizkaDdMmSs(), new JMrizkaUtm())) {
			final Object nova = mrizka.createRenderableSlide();
			assertNotSame(mrizka, nova);
			assertSame(mrizka.getClass(), nova.getClass());
		}
	}
}
