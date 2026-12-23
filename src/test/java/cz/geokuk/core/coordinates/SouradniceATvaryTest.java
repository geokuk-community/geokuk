package cz.geokuk.core.coordinates;

import org.junit.Assert;
import org.junit.Test;

/** Převody mezi zápisy téhož místa, posuny v mouřadnicích, tvary obdélníku a azimut. */
public class SouradniceATvaryTest {

	private static final Wgs PRAHA = new Wgs(50.08, 14.42);

	private static void overPraha(final Wgs wgs) {
		Assert.assertEquals(PRAHA.lat, wgs.lat, 1e-5);
		Assert.assertEquals(PRAHA.lon, wgs.lon, 1e-5);
	}

	/** Každý zápis místa se dá převést na každý jiný a pořád je to totéž místo. */
	@Test
	public void vsechnyPrevodyVedouNaStejneMisto() {
		final Misto0[] zapisy = { PRAHA, PRAHA.toMou(), PRAHA.toMercator(), PRAHA.toUtm() };
		for (final Misto0 misto : zapisy) {
			overPraha(misto.toWgs());
			overPraha(misto.toMou().toWgs());
			overPraha(misto.toMercator().toWgs());
			overPraha(misto.toUtm().toWgs());
			overPraha(misto.getMou().toWgs());
		}
	}

	@Test
	public void posunVMouradnicich() {
		final Mou a = new Mou(100, 200);
		Assert.assertEquals(new Mou(103, 196), a.add(3, -4));
		Assert.assertEquals(new Mou(103, 196), a.add(new Moud(3, -4)));
		Assert.assertEquals(new Mou(97, 204), a.sub(new Moud(3, -4)));
		Assert.assertEquals(new Moud(3, -4), new Mou(103, 196).sub(a));
		Assert.assertEquals(25, a.getKvadratVzdalenosti(new Mou(103, 196)));
		Assert.assertEquals("nevlastní bod je nekonečně daleko", Long.MAX_VALUE, a.getKvadratVzdalenosti(null));
		Assert.assertEquals("svět je dokola", new Mou(Integer.MIN_VALUE, 0), new Mou(Integer.MAX_VALUE, 0).add(new Moud(1, 0)));
	}

	@Test
	public void rozdilMouradnic() {
		final Moud m = new Moud(10, 20);
		Assert.assertEquals(new Moud(11, 22), m.add(1, 2));
		Assert.assertEquals(new Moud(9, 18), m.sub(1, 2));
		Assert.assertEquals(m, new Moud(m));
		Assert.assertEquals(m.hashCode(), new Moud(m).hashCode());
		Assert.assertNotEquals(m, new Moud(10, 21));
		Assert.assertNotEquals(m, new Moud(11, 20));
		Assert.assertFalse(m.isAnyRozmerEmpty());
		Assert.assertTrue(new Moud(0, 5).isAnyRozmerEmpty());
		Assert.assertTrue(new Moud(5, 0).isAnyRozmerEmpty());
		Assert.assertEquals(500, m.getKvadratVzdalenosti());
	}

	@Test
	public void tvarObdelniku() {
		final Mou a = new Mou(10, 20);
		Assert.assertTrue(new MouRect().isEmpty());
		overTvar(new MouRect(a), true, false, false, false);
		overTvar(new MouRect(a, new Mou(15, 20)), false, true, false, false);
		overTvar(new MouRect(a, new Mou(10, 25)), false, false, true, false);
		overTvar(new MouRect(a, new Mou(15, 25)), false, false, false, true);
	}

	private static void overTvar(final MouRect r, final boolean bod, final boolean vodorovna, final boolean svisla, final boolean obdelnik) {
		Assert.assertFalse(r.isEmpty());
		Assert.assertEquals("bod", bod, r.isPoint());
		Assert.assertEquals("vodorovná", vodorovna, r.isHorizontalLine());
		Assert.assertEquals("svislá", svisla, r.isVerticalLine());
		Assert.assertEquals("čára", vodorovna || svisla, r.isLine());
		Assert.assertEquals("obdélník", obdelnik, r.isRecangle());
	}

	@Test
	public void obdelnikObalujePridaneBody() {
		final MouRect r = new MouRect(new Mou(10, 20));
		r.add(new Mou(-5, 40));
		r.add(new Mou(3, 7));
		Assert.assertEquals(new Mou(-5, 7), r.getJz());
		Assert.assertEquals(new Mou(10, 40), r.getSv());
		Assert.assertEquals(new Mou(-5, 40), r.getSz());
		Assert.assertEquals(new Mou(10, 7), r.getJv());
		final MouRect stejny = new MouRect(new Mou(-5, 7), new Mou(10, 40));
		Assert.assertEquals(stejny, r);
		Assert.assertEquals(stejny.hashCode(), r.hashCode());
		Assert.assertNotEquals(stejny, new MouRect(new Mou(-5, 7), new Mou(10, 41)));
		Assert.assertNotEquals(stejny, new MouRect(new Mou(-5, 7), new Mou(11, 40)));
		Assert.assertNotEquals(stejny, new MouRect(new Mou(-4, 7), new Mou(10, 40)));
		Assert.assertNotEquals(stejny, new MouRect(new Mou(-5, 8), new Mou(10, 40)));
	}

	@Test
	public void azimutTextemAPosunVeStupnich() {
		Assert.assertEquals("90°", PRAHA.azimutStr(PRAHA.add(0, 1)));
		Assert.assertEquals("180°", Wgs.azimutStr(PRAHA, PRAHA.add(-1, 0)));
		Assert.assertEquals(270, PRAHA.azimut(PRAHA.add(0, -1)), 1e-6);
		Assert.assertEquals(new Wgs(51.08, 13.42), PRAHA.add(1, -1));
	}

	@Test
	public void azimutSvetovychStran() {
		Assert.assertEquals(0, ESmer.SEVER.getAzimut(), 0);
		Assert.assertEquals(Math.PI / 2, ESmer.VYCHOD.getAzimut(), 0);
		Assert.assertEquals(Math.PI, ESmer.JIH.getAzimut(), 0);
		Assert.assertEquals(Math.PI * 3 / 2, ESmer.ZAPAD.getAzimut(), 0);
	}
}
