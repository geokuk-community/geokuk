package cz.geokuk.core.coord;

import java.awt.*;

import org.junit.Assert;
import org.junit.Test;

import cz.geokuk.core.coordinates.*;

/** Rohy a strany výřezu, vzdálenosti v pixelech a metrech, obdélník s okrajem. */
public class CoordGeometrieTest {

	private static final Mou STRED = new Wgs(50.08, 14.42).toMou();
	private static final int MOUMER = 12;
	private static final int MOU_NA_PIXEL = 1 << Coord.MAX_MOUMER - MOUMER;

	private final Coord c = new Coord(MOUMER, STRED, new Dimension(800, 600), 0);

	private static void over(final int x, final int y, final Mou skutecny) {
		Assert.assertEquals(STRED.add(x * MOU_NA_PIXEL, y * MOU_NA_PIXEL), skutecny);
	}

	@Test
	public void rohyAStranyVyrezu() {
		over(0, 300, c.getMouS());
		over(0, -300, c.getMouJ());
		over(400, 0, c.getMouV());
		over(-400, 0, c.getMouZ());
		over(-400, 300, c.getMouSZ());
		over(400, 300, c.getMouSV());
		over(-400, -300, c.getMouJZ());
		over(400, -300, c.getMouJV());
		Assert.assertEquals(new Moud(800L * MOU_NA_PIXEL, 600L * MOU_NA_PIXEL), c.getMouSize());
	}

	@Test
	public void obdelnikNaObrazovceSOkrajem() {
		final MouRect r = new MouRect(STRED.add(-100 * MOU_NA_PIXEL, -50 * MOU_NA_PIXEL), STRED.add(100 * MOU_NA_PIXEL, 50 * MOU_NA_PIXEL));
		Assert.assertEquals(new Rectangle(300, 250, 200, 100), c.transform(r));
		Assert.assertEquals(new Rectangle(297, 249, 207, 103), c.transform(r, new Insets(1, 3, 2, 4)));
		Assert.assertNull(c.transform(null, new Insets(1, 1, 1, 1)));
	}

	@Test
	public void vzdalenostVPixelech() {
		Assert.assertEquals(50, c.pixleDalka(STRED, STRED.add(30 * MOU_NA_PIXEL, 40 * MOU_NA_PIXEL)), 0);
	}

	/** Šířka výřezu v metrech souhlasí se vzdáleností jeho stran po Zemi. */
	@Test
	public void rozmeryVMetrech() {
		final double sirka = FGeoKonvertor.dalka(c.getMouZ(), c.getMouV());
		Assert.assertEquals(sirka, c.getWidthMetru(), sirka * 0.001);
		Assert.assertEquals(sirka * 600 / 800, c.getHeightMetru(), sirka * 0.001);
		Assert.assertEquals(800L * MOU_NA_PIXEL, c.getMouboduNaMetr() * sirka, 800L * MOU_NA_PIXEL * 0.001);
	}

	/** V Mercatorově zobrazení míří poledníky svisle, mapa není pootočená. */
	@Test
	public void severJeNaMercatoruSvisle() {
		Assert.assertEquals(0, c.computNataceciUhel(), 1e-6);
		Assert.assertEquals("prázdné okno", 0, c.derive(new Dimension(0, 0)).computNataceciUhel(), 0);
	}

	@Test
	public void odvozenyVyrezZmeniJenZadanouHodnotu() {
		Assert.assertSame("beze změny tatáž instance", c, c.derive(MOUMER));
		Assert.assertEquals(new Coord(MOUMER + 1, STRED, new Dimension(800, 600), 0), c.derive(MOUMER + 1));
		Assert.assertEquals(new Coord(MOUMER, STRED, new Dimension(100, 50), 0), c.derive(new Dimension(100, 50)));
		Assert.assertEquals(new Coord(MOUMER, STRED, new Dimension(800, 600), 0.5), c.derive(0.5));
		final Mou jinde = STRED.add(5, 7);
		Assert.assertEquals(new Coord(MOUMER, jinde, new Dimension(800, 600), 0), c.derive(jinde));
		Assert.assertEquals(c, new Coord(MOUMER, STRED, new Dimension(800, 600), 0));
		Assert.assertEquals(c.hashCode(), new Coord(MOUMER, STRED, new Dimension(800, 600), 0).hashCode());
		for (final Coord jiny : new Coord[] { c.derive(MOUMER + 1), c.derive(new Dimension(1, 1)), c.derive(0.5), c.derive(jinde) }) {
			Assert.assertNotEquals(c, jiny);
		}
	}
}
