package cz.geokuk.plugins.kesoid;

import static org.junit.Assert.*;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.image.BufferedImage;

import org.junit.Test;

import cz.geokuk.plugins.kesoid.Tecky.Styl;
import cz.geokuk.plugins.kesoid.kind.kes.Kes;

public class TeckyTest {

	private static final Dimension OKNO = new Dimension(1000, 800);

	@Test
	public void prumerPodleHustoty() {
		assertEquals("bez keší největší", Tecky.MAX_PRUMER, Tecky.prumer(0, OKNO));
		assertEquals("málo keší největší", Tecky.MAX_PRUMER, Tecky.prumer(10, OKNO));
		assertEquals("tečky pokryjí okno zhruba dvakrát", 9, Tecky.prumer(20_000, OKNO));
		assertEquals("hodně keší nejmenší", Tecky.MIN_PRUMER, Tecky.prumer(1_000_000, OKNO));
	}

	@Test
	public void barvaPodleTypu() {
		assertEquals(Tecky.TRADICNI, Tecky.barvaTypu("Traditional Cache"));
		assertEquals(Tecky.MULTI, Tecky.barvaTypu("Multi-cache"));
		assertEquals(Tecky.MYSTERY, Tecky.barvaTypu("Unknown Cache"));
		assertEquals(Tecky.MYSTERY, Tecky.barvaTypu("Letterbox Hybrid"));
		assertEquals(Tecky.MYSTERY, Tecky.barvaTypu("Wherigo Cache"));
		assertEquals(Tecky.VIRTUALNI, Tecky.barvaTypu("Virtual Cache"));
		assertEquals(Tecky.VIRTUALNI, Tecky.barvaTypu("Webcam Cache"));
		assertEquals(Tecky.VIRTUALNI, Tecky.barvaTypu("Earthcache"));
		assertEquals(Tecky.EVENT, Tecky.barvaTypu("Event Cache"));
		assertEquals(Tecky.EVENT, Tecky.barvaTypu("Mega-Event Cache"));
		assertEquals(Tecky.EVENT, Tecky.barvaTypu("Cache In Trash Out Event"));
		assertEquals(Tecky.EVENT, Tecky.barvaTypu("Geocaching HQ Celebration"));
		assertEquals(Tecky.LAB, Tecky.barvaTypu("Lab Cache"));
		assertEquals(Tecky.OSTATNI, Tecky.barvaTypu("Project APE Cache"));
		assertEquals(Tecky.OSTATNI, Tecky.barvaTypu(null));
	}

	@Test
	public void nalezenaJeMensi() {
		final Tecky tecky = new Tecky();
		assertEquals(13, tecky.obrazek(Tecky.TRADICNI, Styl.BEZNA, false, 12).getWidth());
		assertEquals(9, tecky.obrazek(Tecky.TRADICNI, Styl.NALEZENA, false, 12).getWidth());
		assertEquals("nejmenší nalezená má aspoň 3 px", 4, tecky.obrazek(Tecky.TRADICNI, Styl.NALEZENA, false, 4).getWidth());
	}

	@Test
	public void bezPruhlednostiAMichaniBarev() {
		final Tecky tecky = new Tecky();
		for (final Styl styl : Styl.values()) {
			final BufferedImage img = tecky.obrazek(Tecky.MULTI, styl, false, 12);
			for (int x = 0; x < img.getWidth(); x++) {
				for (int y = 0; y < img.getHeight(); y++) {
					final int alfa = img.getRGB(x, y) >>> 24;
					assertTrue(styl + " pixel " + x + "," + y + " alfa " + alfa, alfa == 0 || alfa == 255);
				}
			}
		}
	}

	@Test
	public void stredMaBarvuTypuNeaktivniJeSvetlejsi() {
		final Tecky tecky = new Tecky();
		assertEquals(Tecky.MYSTERY.getRGB(), tecky.obrazek(Tecky.MYSTERY, Styl.BEZNA, false, 12).getRGB(6, 6));
		final Color neaktivni = new Color(tecky.obrazek(Tecky.MYSTERY, Styl.BEZNA, true, 12).getRGB(6, 6));
		assertEquals(new Color((Tecky.MYSTERY.getRed() + 255) / 2, (Tecky.MYSTERY.getGreen() + 255) / 2, (Tecky.MYSTERY.getBlue() + 255) / 2), neaktivni);
	}

	@Test
	public void obrysJenUVetsichTecek() {
		final Tecky tecky = new Tecky();
		assertNotEquals("velká tečka má obrys", Tecky.TRADICNI.getRGB(), tecky.obrazek(Tecky.TRADICNI, Styl.BEZNA, false, 12).getRGB(6, 0));
		final BufferedImage mala = tecky.obrazek(Tecky.TRADICNI, Styl.BEZNA, false, 4);
		for (int x = 0; x < mala.getWidth(); x++) {
			for (int y = 0; y < mala.getHeight(); y++) {
				final int rgb = mala.getRGB(x, y);
				assertTrue("malá tečka je jen v barvě typu", rgb >>> 24 == 0 || rgb == Tecky.TRADICNI.getRGB());
			}
		}
	}

	@Test
	public void vlastniMaTmavyObrysVetsiTeckaSilnejsi() {
		final Tecky tecky = new Tecky();
		final BufferedImage velka = tecky.obrazek(Tecky.TRADICNI, Styl.VLASTNI, false, 12);
		assertEquals(0x111111, velka.getRGB(1, 5) & 0xFFFFFF);
		assertEquals("obrys 2 px", 0x111111, velka.getRGB(2, 5) & 0xFFFFFF);
		assertEquals(Tecky.TRADICNI.getRGB(), velka.getRGB(6, 5));
		final BufferedImage mala = tecky.obrazek(Tecky.TRADICNI, Styl.VLASTNI, false, 6);
		assertEquals(0x111111, mala.getRGB(1, 3) & 0xFFFFFF);
		assertEquals("obrys 1 px", Tecky.TRADICNI.getRGB(), mala.getRGB(2, 3));
	}

	@Test
	public void obrazekSeZnovuPouzije() {
		final Tecky tecky = new Tecky();
		assertSame(tecky.obrazek(Tecky.EVENT, Styl.VLASTNI, false, 10), tecky.obrazek(Tecky.EVENT, Styl.VLASTNI, false, 10));
		assertNotSame(tecky.obrazek(Tecky.EVENT, Styl.VLASTNI, false, 10), tecky.obrazek(Tecky.EVENT, Styl.VLASTNI, true, 10));
		assertNotSame(tecky.obrazek(Tecky.EVENT, Styl.VLASTNI, false, 10), tecky.obrazek(Tecky.EVENT, Styl.BEZNA, false, 10));
	}

	@Test
	public void dalsiWaypointyKeseJsouSede() {
		final Kes kes = new Kes();
		final Wpt hlavni = new Wpt();
		hlavni.setSym("Geocache|Traditional Cache");
		kes.addWpt(hlavni);
		final Wpt parkoviste = new Wpt();
		parkoviste.setSym("Parking Area");
		kes.addWpt(parkoviste);
		assertEquals(Tecky.TRADICNI, new Tecky().barva(hlavni));
		assertEquals(Tecky.NEKES, new Tecky().barva(parkoviste));
	}

	@Test
	public void obrazkyRuznychBarevAPrumeruSeNepletou() {
		final Tecky tecky = new Tecky();
		final BufferedImage tradicni = tecky.obrazek(Tecky.TRADICNI, Styl.BEZNA, false, 10);
		final BufferedImage multi = tecky.obrazek(Tecky.MULTI, Styl.BEZNA, false, 10);
		assertNotSame(tradicni, multi);
		assertEquals(Tecky.MULTI.getRGB(), multi.getRGB(5, 5));
		assertEquals(Tecky.TRADICNI.getRGB(), tradicni.getRGB(5, 5));
		assertEquals(Tecky.MIN_PRUMER + 1, tecky.obrazek(Tecky.MULTI, Styl.BEZNA, false, Tecky.MIN_PRUMER).getWidth());
		assertEquals(Tecky.MAX_PRUMER + 1, tecky.obrazek(Tecky.MULTI, Styl.BEZNA, false, Tecky.MAX_PRUMER).getWidth());
		assertEquals("mimo rozsah se nakreslí bez uložení", 21, tecky.obrazek(Tecky.MULTI, Styl.BEZNA, false, 20).getWidth());
	}

	private static final int OKRAJ = 0xFF222222;
	private static final VzhledZdroje SVISLE = new VzhledZdroje(VzhledZdroje.PURPUROVA, VzhledZdroje.ORANZOVA, VzhledZdroje.Vzor.SVISLE);
	private static final VzhledZdroje UHLOPRICKA = new VzhledZdroje(VzhledZdroje.ORANZOVA, VzhledZdroje.CERNA, VzhledZdroje.Vzor.UHLOPRICKA);

	@Test
	public void ctverecekMaVzdyTmavyOkraj() {
		final BufferedImage maly = ctverecek(VzhledZdroje.PALETA.get(0), 4);
		assertEquals("roh", OKRAJ, maly.getRGB(8, 8));
		assertEquals("protější roh", OKRAJ, maly.getRGB(11, 11));
		assertEquals("uvnitř první barva", 0xFF000000 | VzhledZdroje.ORANZOVA, maly.getRGB(9, 9));
		assertEquals("mimo nic", 0, maly.getRGB(7, 7));
		assertEquals("velký roh", OKRAJ, ctverecek(SVISLE, 12).getRGB(4, 4));
	}

	@Test
	public void svislaVlajkaOdSestiPixelu() {
		final BufferedImage img = ctverecek(SVISLE, 6);
		assertEquals("levá půlka", 0xFF000000 | VzhledZdroje.PURPUROVA, img.getRGB(8, 10));
		assertEquals("levá půlka", 0xFF000000 | VzhledZdroje.PURPUROVA, img.getRGB(9, 10));
		assertEquals("pravá půlka", 0xFF000000 | VzhledZdroje.ORANZOVA, img.getRGB(10, 10));
		assertEquals("pravá půlka", 0xFF000000 | VzhledZdroje.ORANZOVA, img.getRGB(11, 10));
		assertEquals("okraj", OKRAJ, img.getRGB(12, 10));
		final BufferedImage mensi = ctverecek(SVISLE, 5);
		assertEquals("pod 6 px jen první barva", 0xFF000000 | VzhledZdroje.PURPUROVA, mensi.getRGB(10, 10));
		assertEquals("pod 6 px jen první barva", 0xFF000000 | VzhledZdroje.PURPUROVA, mensi.getRGB(9, 9));
	}

	@Test
	public void uhloprickaVPravemDolnimTrojuhelniku() {
		final BufferedImage img = ctverecek(UHLOPRICKA, 10);
		assertEquals("levý horní roh", 0xFF000000 | VzhledZdroje.ORANZOVA, img.getRGB(6, 6));
		assertEquals("pravý dolní roh", 0xFF000000 | VzhledZdroje.CERNA, img.getRGB(13, 13));
		assertEquals("pravý horní roh na úhlopříčce", 0xFF000000 | VzhledZdroje.CERNA, img.getRGB(13, 6));
		assertEquals("nad úhlopříčkou", 0xFF000000 | VzhledZdroje.ORANZOVA, img.getRGB(12, 6));
		assertEquals("levý dolní roh na úhlopříčce", 0xFF000000 | VzhledZdroje.CERNA, img.getRGB(6, 13));
		assertEquals("pod 6 px jen první barva", 0xFF000000 | VzhledZdroje.ORANZOVA, ctverecek(UHLOPRICKA, 5).getRGB(10, 10));
	}

	@Test
	public void fotkaBezSkupinyMaVzhledPrvnihoZdroje() {
		assertEquals(VzhledZdroje.PALETA.get(0), Tecky.vzhledFotky(new cz.geokuk.plugins.kesoid.kind.photo.Photo()));
	}

	@Test
	public void paletaSestBarevACtyriVlajky() {
		assertEquals(10, VzhledZdroje.PALETA.size());
		assertEquals(10, new java.util.HashSet<>(VzhledZdroje.PALETA).size());
		for (int i = 0; i < 6; i++) {
			assertEquals(VzhledZdroje.Vzor.PLNY, VzhledZdroje.PALETA.get(i).vzor());
		}
		assertEquals(UHLOPRICKA, VzhledZdroje.PALETA.get(6));
		assertEquals(SVISLE, VzhledZdroje.PALETA.get(7));
		assertEquals(0xF07800, VzhledZdroje.PALETA.get(0).barva());
		assertEquals(0x1A1A1A, VzhledZdroje.PALETA.get(5).barva());
	}

	/** Čtvereček se středem v bodě [10, 10]. */
	private static BufferedImage ctverecek(final VzhledZdroje vzhled, final int prumer) {
		final BufferedImage img = new BufferedImage(20, 20, BufferedImage.TYPE_INT_ARGB);
		final Graphics2D g = img.createGraphics();
		try {
			Tecky.kresliCtverecek(g, vzhled, new Point(10, 10), prumer);
		} finally {
			g.dispose();
		}
		return img;
	}
}
