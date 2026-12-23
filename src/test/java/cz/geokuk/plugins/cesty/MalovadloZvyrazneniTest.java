package cz.geokuk.plugins.cesty;

import static org.junit.Assert.*;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.Arrays;

import org.junit.*;

import cz.geokuk.core.coord.Coord;
import cz.geokuk.core.coordinates.*;
import cz.geokuk.plugins.cesty.data.*;
import cz.geokuk.plugins.cesty.routovani.Trasa;

/** Barvy cesty pod kurzorem, koncové body a pozice: podle nich uživatel pozná, co kliknutím upraví. */
public class MalovadloZvyrazneniTest {

	private static final int SIRKA = 400, VYSKA = 300;
	private static final Wgs STRED = new Wgs(50.0, 14.0);
	private static final Mou A = new Wgs(50.0, 13.99).toMou();
	private static final Mou B = STRED.toMou();
	private static final Mou C = new Wgs(50.0, 14.01).toMou();

	private final Updator updator = new Updator();
	private final MalovadloParams params = new MalovadloParams();
	private Cesta cesta;

	@Before
	public void setUp() {
		params.doc = new Doc();
		params.soord = new Coord(14, STRED.toMou(), new Dimension(SIRKA, VYSKA), 0);
		cesta = cesta(A, B, C);
	}

	private Cesta cesta(final Mou... body) {
		final Cesta c = Cesta.create();
		updator.xadd(params.doc, c);
		for (final Mou bod : body) {
			updator.pridejNaKonec(c, bod);
		}
		return c;
	}

	private BufferedImage nakresli(final Rectangle vyrez) {
		final BufferedImage img = new BufferedImage(SIRKA, VYSKA, BufferedImage.TYPE_INT_RGB);
		final Graphics2D g = img.createGraphics();
		g.setColor(Color.WHITE);
		g.fillRect(0, 0, SIRKA, VYSKA);
		g.setColor(Color.BLACK);
		if (vyrez != null) {
			g.setClip(vyrez);
		}
		new Malovadlo(g, params).paint();
		g.dispose();
		return img;
	}

	private BufferedImage nakresli() {
		return nakresli(null);
	}

	/** Kolik pixelů barvy je v okolí místa. */
	private int pixelu(final BufferedImage img, final Mou mou, final int okoli, final Color barva) {
		final Point p = params.soord.transform(mou);
		int n = 0;
		for (int x = Math.max(0, p.x - okoli); x <= Math.min(SIRKA - 1, p.x + okoli); x++) {
			for (int y = Math.max(0, p.y - okoli); y <= Math.min(VYSKA - 1, p.y + okoli); y++) {
				n += (img.getRGB(x, y) & 0xFFFFFF) == (barva.getRGB() & 0xFFFFFF) ? 1 : 0;
			}
		}
		return n;
	}

	private static Mou mezi(final Mou a, final Mou b) {
		return new Mou((int) (((long) a.xx + b.xx) / 2), (int) (((long) a.yy + b.yy) / 2));
	}

	private Usek prvni() {
		return cesta.getStart().getUvpred();
	}

	@Test
	public void usekPodKurzoremRozdeliBarvyCesty() {
		params.curta = cesta;
		params.blizkyBousek = prvni();
		params.mouDeliciNaBlizkemBousku = mezi(A, B);
		final BufferedImage img = nakresli();
		assertTrue("před kurzorem", pixelu(img, mezi(A, mezi(A, B)), 12, FBarvy.CURTA_PRED_KURZOREM) > 0);
		assertEquals(0, pixelu(img, mezi(A, mezi(A, B)), 12, FBarvy.CURTA_ZA_KURZOREM));
		assertTrue("za kurzorem", pixelu(img, mezi(mezi(A, B), B), 12, FBarvy.CURTA_ZA_KURZOREM) > 0);
		assertTrue("další úseky", pixelu(img, mezi(B, C), 12, FBarvy.CURTA_ZA_KURZOREM) > 0);
		assertEquals(0, pixelu(img, mezi(B, C), 12, FBarvy.CURTA_PRED_KURZOREM));
		assertTrue("úsek je zvýrazněný", pixelu(img, mezi(A, B), 12, FBarvy.USEK_ZVYRAZNENY) > 0);
		assertEquals(0, pixelu(img, mezi(B, C), 12, FBarvy.USEK_ZVYRAZNENY));
	}

	@Test
	public void trasaPoCestePodKurzoremSeTakyRozdeli() {
		final Mou x = new Wgs(50.003, 13.995).toMou();
		updator.setTyp(prvni(), TypUseku.PO_CESTE);
		updator.setTrasa(prvni(), A, B, Trasa.nalezena(Arrays.asList(A.toWgs(), x.toWgs(), B.toWgs())));
		params.curta = cesta;
		params.blizkyBousek = prvni();
		params.mouDeliciNaBlizkemBousku = x;
		final BufferedImage img = nakresli();
		assertTrue(pixelu(img, mezi(A, x), 5, FBarvy.CURTA_PRED_KURZOREM) > 0);
		assertEquals(0, pixelu(img, mezi(A, x), 5, FBarvy.CURTA_ZA_KURZOREM));
		assertTrue(pixelu(img, mezi(x, B), 5, FBarvy.CURTA_ZA_KURZOREM) > 0);
		assertEquals(0, pixelu(img, mezi(x, B), 5, FBarvy.CURTA_PRED_KURZOREM));
		assertTrue(pixelu(img, mezi(x, B), 5, FBarvy.USEK_ZVYRAZNENY) > 0);
	}

	@Test
	public void bodPodKurzoremRozdeliBarvy() {
		params.curta = cesta;
		params.blizkyBousek = prvni().getBvpred();
		final BufferedImage img = nakresli();
		assertTrue(pixelu(img, mezi(A, B), 12, FBarvy.CURTA_PRED_KURZOREM) > 0);
		assertTrue(pixelu(img, mezi(B, C), 12, FBarvy.CURTA_ZA_KURZOREM) > 0);
		assertEquals(0, pixelu(img, mezi(B, C), 12, FBarvy.CURTA_PRED_KURZOREM));
	}

	@Test
	public void bezKurzoruJednaBarva() {
		params.curta = cesta;
		final BufferedImage img = nakresli();
		assertTrue(pixelu(img, mezi(A, B), 12, FBarvy.CURTA_NORMALNE) > 0);
		assertTrue(pixelu(img, mezi(B, C), 12, FBarvy.CURTA_NORMALNE) > 0);
		assertEquals(0, pixelu(img, B, 200, FBarvy.CURTA_PRED_KURZOREM));
	}

	@Test
	public void bodNaPoziciJeCerveny() {
		params.curta = cesta;
		final Bod bod = prvni().getBvpred();
		assertEquals(0, pixelu(nakresli(), B, 8, Color.RED));
		params.poziceMouable = bod;
		assertTrue(pixelu(nakresli(), B, 8, Color.RED) > 0);
	}

	/** Nevybraná cesta je průhledná a bez značek bodů. */
	@Test
	public void nevybranaCestaJeTlumena() {
		final BufferedImage img = nakresli();
		assertEquals(0, pixelu(img, B, 200, FBarvy.CURTA_NORMALNE));
		assertEquals(0, pixelu(img, B, 8, FBarvy.ZVYRAZNOVAC_BLIZKEHO_BOUSKU));
		assertTrue(pixelu(img, mezi(A, B), 5, Color.WHITE) < 11 * 11);
		params.blizkyBousek = prvni().getBvpred();
		assertTrue("bod pod kurzorem", pixelu(nakresli(), B, 8, FBarvy.ZVYRAZNOVAC_BLIZKEHO_BOUSKU) > 0);
	}

	@Test
	public void okruhAJednobodovaCestaMajiKolecko() {
		final Mou d = new Wgs(50.004, 14.0).toMou();
		final Mou nahore = new Wgs(50.004, 14.005).toMou();
		cesta(d);
		cesta(nahore, C, new Wgs(49.997, 14.0).toMou(), nahore);
		final BufferedImage img = nakresli();
		assertTrue("jednobodová", pixelu(img, d, 6, Color.WHITE) == 0);
		assertTrue("okruh", pixelu(img, nahore, 6, Color.WHITE) == 0);
		assertTrue("konec obyčejné cesty kolečko nemá", pixelu(img, A, 6, Color.WHITE) > 0);
	}

	@Test
	public void pridavaciUseckaVedeMeziBody() {
		params.doc = new Doc();
		params.mouPridavanyBod1 = A;
		assertEquals("bez druhého bodu nic", SIRKA * VYSKA, pixelu(nakresli(), B, SIRKA, Color.WHITE));
		params.mouPridavanyBod2 = C;
		final BufferedImage img = nakresli();
		assertTrue(pixelu(img, mezi(A, B), 4, Color.WHITE) < 9 * 9);
		assertEquals("za koncem už ne", 5 * 5, pixelu(img, new Wgs(50.0, 14.013).toMou(), 2, Color.WHITE));
	}

	/** Překreslení části mapy musí dát totéž co celá mapa, jinak by po tažení zůstaly zbytky. */
	@Test
	public void castMapySeNakresliStejneJakoCela() {
		params.curta = cesta;
		params.blizkyBousek = prvni();
		params.mouDeliciNaBlizkemBousku = mezi(A, B);
		cesta(new Wgs(50.004, 13.99).toMou(), new Wgs(49.996, 14.01).toMou());
		final BufferedImage cela = nakresli();
		for (final Rectangle r : new Rectangle[] { new Rectangle(0, 0, 120, VYSKA), new Rectangle(150, 100, 60, 60), new Rectangle(250, 140, 150, 30) }) {
			final BufferedImage cast = nakresli(r);
			for (int x = r.x; x < r.x + r.width; x++) {
				for (int y = r.y; y < r.y + r.height; y++) {
					assertEquals(r + " " + x + "," + y, cela.getRGB(x, y), cast.getRGB(x, y));
				}
			}
		}
	}
}
