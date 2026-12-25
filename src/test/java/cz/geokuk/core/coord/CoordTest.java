package cz.geokuk.core.coord;

import java.awt.Dimension;
import java.awt.Insets;
import java.awt.Point;
import java.awt.Rectangle;

import org.junit.Assert;
import org.junit.Test;

import cz.geokuk.core.coordinates.FGeoKonvertor;
import cz.geokuk.core.coordinates.Mou;
import cz.geokuk.core.coordinates.MouRect;
import cz.geokuk.core.coordinates.Moud;
import cz.geokuk.core.coordinates.Wgs;
import cz.geokuk.util.index2d.BoundingRect;

/** Převody mezi body obrazovky a souřadnicemi a přibližování ke kurzoru. */
public class CoordTest {

	private static final Dimension OKNO = new Dimension(800, 600);
	private static final Mou PRAHA = new Wgs(50.0755, 14.4378).toMou();

	@Test
	public void prevodDoPrepouzitehoBoduDaStejnyVysledek() {
		final Coord c = new Coord(12, PRAHA, OKNO, 0);
		final Point bod = new Point(-1, -1);
		for (final Mou mou : new Mou[] { PRAHA, new Wgs(50.1, 14.5).toMou(), new Wgs(49.9, 14.3).toMou() }) {
			Assert.assertEquals(c.transform(mou), c.transform(mou, bod));
			Assert.assertEquals(c.transform(mou), bod);
		}
	}

	@Test
	public void rozmerVyrezuPriOdzoomuNepretece() {
		// při měřítku 0 je okno širší než celý svět; v intu vyšel rozměr menší, nebo dokonce prázdný
		final Dimension okno = new Dimension(2560, 1440);
		final Coord c = new Coord(0, PRAHA, okno, 0);

		final Moud rozmer = c.getMouSize();
		Assert.assertEquals((long) okno.width << Coord.MAX_MOUMER, rozmer.dxx);
		Assert.assertEquals((long) okno.height << Coord.MAX_MOUMER, rozmer.dyy);
		Assert.assertFalse(rozmer.isAnyRozmerEmpty());
	}

	@Test
	public void posunPresCelouObrazovkuPriOdzoomuNepretece() {
		// tažení mapy o celou šířku okna je při měřítku 0 posun o víc než celý svět
		final Coord c = new Coord(0, PRAHA, new Dimension(2560, 1440), 0);

		Assert.assertEquals(2560L << Coord.MAX_MOUMER, c.transformPoindDiff(2560));
		Assert.assertEquals(-(1440L << Coord.MAX_MOUMER), c.transformShift(0, 1440).dyy);
	}

	@Test
	public void priOdzoomuNaCelySvetJeVyrezCelySvet() {
		// při malém měřítku se svět v okně opakuje; výřez se nesmí přetočit na skoro prázdný,
		// jinak počítaný výřez nic neobsahuje, kreslený je celý svět a vykreslí se všechny keše
		final Dimension okno = new Dimension(2560, 1080);
		final Coord c = new Coord(0, PRAHA, okno, 0);

		final BoundingRect pocitany = c.getBoundingRect();
		Assert.assertEquals(BoundingRect.ALL.xx1, pocitany.xx1);
		Assert.assertEquals(BoundingRect.ALL.xx2, pocitany.xx2);
		Assert.assertEquals(BoundingRect.ALL.yy1, pocitany.yy1);
		Assert.assertEquals(BoundingRect.ALL.yy2, pocitany.yy2);

		// tak, jak se ptá vykreslování: okno zvětšené o okraje ikon
		final BoundingRect kresleny = c.transforToBounding(new Rectangle(-20, -20, okno.width + 40, okno.height + 40));
		Assert.assertEquals(pocitany.xx1, kresleny.xx1);
		Assert.assertEquals(pocitany.xx2, kresleny.xx2);
		Assert.assertEquals(pocitany.yy1, kresleny.yy1);
		Assert.assertEquals(pocitany.yy2, kresleny.yy2);
	}

	@Test
	public void bodTamAZpet() {
		final Coord c = new Coord(12, new Wgs(50, 15).toMou(), OKNO, 0);
		final Point p1 = new Point(200, 225);
		final Point p2 = c.transform(c.transform(p1));
		Assert.assertEquals(p1, p2);
	}

	@Test
	public void stredJeUprostredOkna() {
		final Coord c = new Coord(14, PRAHA, OKNO, 0);
		final Point p = c.transform(PRAHA);
		Assert.assertEquals(400, p.x, 1);
		Assert.assertEquals(300, p.y, 1);
	}

	@Test
	public void severJeNahore() {
		final Coord c = new Coord(14, PRAHA, OKNO, 0);
		final Point stred = c.transform(PRAHA);
		final Point sever = c.transform(new Wgs(50.08, 14.4378).toMou());
		final Point vychod = c.transform(new Wgs(50.0755, 14.45).toMou());
		Assert.assertTrue(sever.y < stred.y);
		Assert.assertTrue(vychod.x > stred.x);
	}

	@Test
	public void priblizeniKeKurzoruNechaBodNaMiste() {
		for (final int z : new int[] { 5, 8, 12, 16 }) {
			final Coord c = new Coord(z, PRAHA, OKNO, 0);
			for (final Point kurzor : new Point[] { new Point(0, 0), new Point(123, 456), new Point(799, 599), new Point(400, 300) }) {
				final Mou podKurzorem = c.transform(new Point(kurzor));
				for (final int novy : new int[] { z - 1, z + 1, z + 3 }) {
					final Coord c2 = c.derive(novy, c.computeZoom(novy, podKurzorem));
					final Point p = c2.transform(podKurzorem);
					Assert.assertEquals("z" + z + "→" + novy + " " + kurzor, kurzor.x, p.x, 1);
					Assert.assertEquals("z" + z + "→" + novy + " " + kurzor, kurzor.y, p.y, 1);
				}
			}
		}
	}

	@Test
	public void priblizeniBezKurzoruDrziStred() {
		final Coord c = new Coord(12, PRAHA, OKNO, 0);
		final Mou stred = c.computeZoom(14, null);
		Assert.assertEquals(PRAHA.xx, stred.xx, 1 << (Coord.MAX_MOUMER - 12));
		Assert.assertEquals(PRAHA.yy, stred.yy, 1 << (Coord.MAX_MOUMER - 12));
	}

	@Test
	public void natocenaMapaTamAZpet() {
		final Coord c = new Coord(14, PRAHA, OKNO, 0.3);
		for (final Point p : new Point[] { new Point(0, 0), new Point(123, 456), new Point(799, 599) }) {
			final Point zpet = c.transform(c.transform(new Point(p)));
			Assert.assertEquals(p.x, zpet.x, 1);
			Assert.assertEquals(p.y, zpet.y, 1);
		}
	}

	@Test
	public void prevodNemeniPredanyBod() {
		final Coord c = new Coord(14, PRAHA, OKNO, 0.3);
		final Point p = new Point(123, 456);
		c.transform(p);
		Assert.assertEquals(new Point(123, 456), p);
	}

	@Test
	public void priblizeniNatoceneMapyKeKurzoru() {
		final Coord c = new Coord(12, PRAHA, OKNO, 0.3);
		final Point kurzor = new Point(123, 456);
		final Mou podKurzorem = c.transform(new Point(kurzor));
		final Coord c2 = c.derive(13, c.computeZoom(13, podKurzorem));
		final Point p = c2.transform(podKurzorem);
		Assert.assertEquals(kurzor.x, p.x, 2);
		Assert.assertEquals(kurzor.y, p.y, 2);
	}

	@Test
	public void odvozeniMeniJenZadane() {
		final Coord c = new Coord(12, PRAHA, OKNO, 0.3);
		final Mou jinde = new Wgs(49.2, 16.6).toMou();
		final Dimension jine = new Dimension(400, 200);
		Assert.assertEquals(c, new Coord(12, PRAHA, OKNO, 0.3));
		Assert.assertEquals(new Coord(12, PRAHA, jine, 0.3), c.derive(jine));
		Assert.assertEquals(new Coord(12, PRAHA, jine, 1), c.derive(jine, 1));
		Assert.assertEquals(new Coord(12, PRAHA, OKNO, 1), c.derive(1.0));
		Assert.assertEquals(new Coord(9, PRAHA, OKNO, 0.3), c.derive(9));
		Assert.assertEquals(new Coord(9, PRAHA, jine, 0.3), c.derive(9, jine));
		Assert.assertEquals(new Coord(9, PRAHA, jine, 1), c.derive(9, jine, 1));
		Assert.assertEquals(new Coord(9, PRAHA, OKNO, 1), c.derive(9, 1.0));
		Assert.assertEquals(new Coord(9, jinde, OKNO, 0.3), c.derive(9, jinde));
		Assert.assertEquals(new Coord(9, jinde, jine, 0.3), c.derive(9, jinde, jine));
		Assert.assertEquals(new Coord(9, jinde, jine, 1), c.derive(9, jinde, jine, 1));
		Assert.assertEquals(new Coord(9, jinde, OKNO, 1), c.derive(9, jinde, 1.0));
		Assert.assertEquals(new Coord(12, jinde, OKNO, 0.3), c.derive(jinde));
		Assert.assertEquals(new Coord(12, jinde, jine, 0.3), c.derive(jinde, jine));
		Assert.assertEquals(new Coord(12, jinde, jine, 1), c.derive(jinde, jine, 1));
		Assert.assertEquals(new Coord(12, jinde, OKNO, 1), c.derive(jinde, 1.0));
		Assert.assertSame("beze změny tatáž instance", c, c.derive(12, new Mou(PRAHA), new Dimension(OKNO), 0.3));
	}

	@Test
	public void rovnostPodleVsechSlozek() {
		final Coord c = new Coord(12, PRAHA, OKNO, 0);
		Assert.assertEquals(c.hashCode(), new Coord(12, new Mou(PRAHA), new Dimension(OKNO), 0).hashCode());
		for (final Coord jiny : new Coord[] { c.derive(13), c.derive(new Dimension(800, 601)), c.derive(new Mou(PRAHA.xx, PRAHA.yy + 1)), c.derive(0.1) }) {
			Assert.assertNotEquals(c, jiny);
		}
		Assert.assertNotEquals(c, null);
		Assert.assertNotEquals(c, "Coord");
	}

	/** Okraje výřezu odpovídají bodům na okrajích okna. */
	@Test
	public void rohyAStredyStran() {
		final Coord c = new Coord(12, PRAHA, OKNO, 0);
		Assert.assertEquals(c.transform(new Point(0, 0)), c.getMouSZ());
		Assert.assertEquals(c.transform(new Point(800, 0)), c.getMouSV());
		Assert.assertEquals(c.transform(new Point(0, 600)), c.getMouJZ());
		Assert.assertEquals(c.transform(new Point(800, 600)), c.getMouJV());
		Assert.assertEquals(c.transform(new Point(400, 0)), c.getMouS());
		Assert.assertEquals(c.transform(new Point(400, 600)), c.getMouJ());
		Assert.assertEquals(c.transform(new Point(0, 300)), c.getMouZ());
		Assert.assertEquals(c.transform(new Point(800, 300)), c.getMouV());
	}

	@Test
	public void obdelnikTamAZpetSOkraji() {
		final Coord c = new Coord(12, PRAHA, OKNO, 0);
		final Rectangle r = new Rectangle(100, 150, 300, 200);
		final MouRect mou = c.transform(r);
		Assert.assertEquals(r, c.transform(mou));
		Assert.assertEquals(new Rectangle(98, 149, 306, 204), c.transform(mou, new Insets(1, 2, 3, 4)));
		Assert.assertNull(c.transform(null, new Insets(1, 2, 3, 4)));
	}

	/** Vzdálenost spočítaná z měřítka mapy odpovídá skutečné vzdálenosti v terénu. */
	@Test
	public void rozmeryOknaVMetrech() {
		final Coord c = new Coord(14, PRAHA, OKNO, 0);
		Assert.assertEquals(FGeoKonvertor.dalka(c.getMouZ().toWgs(), c.getMouV().toWgs()), c.getWidthMetru(), c.getWidthMetru() * 0.01);
		Assert.assertEquals(FGeoKonvertor.dalka(c.getMouS().toWgs(), c.getMouJ().toWgs()), c.getHeightMetru(), c.getHeightMetru() * 0.01);
		Assert.assertEquals(1 / PRAHA.toWgs().metryNaMou(), c.getMouboduNaMetr(), 1e-6 / PRAHA.toWgs().metryNaMou());
		Assert.assertEquals(500, c.pixleDalka(c.transform(new Point(100, 100)), c.transform(new Point(400, 500))), 0);
	}

	@Test
	public void prazdneOknoNemaNatoceni() {
		Assert.assertEquals(0, new Coord(12, PRAHA, new Dimension(0, 0), 0).computNataceciUhel(), 0);
	}

	/** Kladné natočení otáčí mapu kolem středu okna po směru hodinových ručiček. */
	@Test
	public void smerNatoceniMapy() {
		final Coord rovne = new Coord(12, PRAHA, OKNO, 0);
		final Coord otocene = rovne.derive(Math.PI / 2);
		final Point stred = otocene.transform(PRAHA);
		Assert.assertEquals(400, stred.x, 1);
		Assert.assertEquals(300, stred.y, 1);
		final Point sever = otocene.transform(rovne.transform(new Point(400, 200)));
		Assert.assertEquals("sever je vpravo", 500, sever.x, 1);
		Assert.assertEquals(300, sever.y, 1);
	}

	@Test
	public void vyrezVMouradnicich() {
		final Coord c = new Coord(12, PRAHA, OKNO, 0);
		final BoundingRect r = c.getBoundingRect();
		Assert.assertEquals(c.getMouJZ().xx, r.xx1);
		Assert.assertEquals(c.getMouJZ().yy, r.yy1);
		Assert.assertEquals(c.getMouSV().xx, r.xx2);
		Assert.assertEquals(c.getMouSV().yy, r.yy2);
		final BoundingRect cele = c.transforToBounding(new Rectangle(OKNO));
		Assert.assertEquals(r.xx1, cele.xx1);
		Assert.assertEquals(r.yy1, cele.yy1);
		Assert.assertEquals(r.xx2, cele.xx2);
		Assert.assertEquals(r.yy2, cele.yy2);
	}
}
