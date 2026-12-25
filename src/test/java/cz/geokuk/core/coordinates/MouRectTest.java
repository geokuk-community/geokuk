package cz.geokuk.core.coordinates;

import org.junit.Assert;
import org.junit.Test;

import cz.geokuk.core.coord.Coord;

/** Obdélník v mouřadnicích; celý svět je 2^32 mouřadnic, takže int snadno přeteče. */
public class MouRectTest {

	@Test
	public void stredNepreteceUVelkychSouradnic() {
		// součet dvou velkých mouřadnic přeteče, aniž by bylo potřeba odzoomovat
		final Mou roh1 = new Mou(2_000_000_000, 2_000_000_000);
		final Mou roh2 = new Mou(2_100_000_000, 2_100_000_000);
		final MouRect obdelnik = new MouRect(roh1, roh2);

		Assert.assertEquals(new Mou(2_050_000_000, 2_050_000_000), obdelnik.getStred());
	}

	@Test
	public void rozmerObdelnikuPresCelySvetNepretece() {
		final MouRect obdelnik = new MouRect(new Mou(Integer.MIN_VALUE, Integer.MIN_VALUE), new Mou(Integer.MAX_VALUE, Integer.MAX_VALUE));

		Assert.assertEquals((1L << Coord.MOU_BITS) - 1, obdelnik.getMouWidth());
		Assert.assertEquals((1L << Coord.MOU_BITS) - 1, obdelnik.getMouHeight());
	}

	@Test
	public void zvetseniObdelnikuNepresahneOkrajSveta() {
		// zoom na keše zvětšuje výřez o pětinu; přes okraj světa by se přetočil na skoro prázdný
		final MouRect obdelnik = new MouRect(new Mou(-2_000_000_000, -2_000_000_000), new Mou(2_000_000_000, 2_000_000_000));

		obdelnik.resize(1.2);

		Assert.assertEquals(Integer.MIN_VALUE, obdelnik.getJz().xx);
		Assert.assertEquals(Integer.MIN_VALUE, obdelnik.getJz().yy);
		Assert.assertEquals(Integer.MAX_VALUE, obdelnik.getSv().xx);
		Assert.assertEquals(Integer.MAX_VALUE, obdelnik.getSv().yy);
	}

	@Test
	public void rohyNezavisiNaPoradiBodu() {
		final Mou jz = new Mou(-10, -20);
		final Mou sv = new Mou(30, 40);
		for (final MouRect r : new MouRect[] { new MouRect(jz, sv), new MouRect(sv, jz), new MouRect(new Mou(-10, 40), new Mou(30, -20)) }) {
			Assert.assertEquals(jz, r.getJz());
			Assert.assertEquals(sv, r.getSv());
			Assert.assertEquals(new Mou(30, -20), r.getJv());
			Assert.assertEquals(new Mou(-10, 40), r.getSz());
			Assert.assertEquals(new Mou(10, 10), r.getStred());
			Assert.assertEquals(40, r.getMouWidth());
			Assert.assertEquals(60, r.getMouHeight());
			Assert.assertEquals(new MouRect(jz, sv), r);
			Assert.assertEquals(new MouRect(jz, sv).hashCode(), r.hashCode());
		}
	}

	@Test
	public void bodUvnitrObdelnikNezmeni() {
		final MouRect r = new MouRect(new Mou(1, 1), new Mou(5, 5));
		r.add(new Mou(3, 2));
		Assert.assertEquals(new MouRect(new Mou(1, 1), new Mou(5, 5)), r);
		for (final Mou venku : new Mou[] { new Mou(0, 3), new Mou(6, 3), new Mou(3, 0), new Mou(3, 6) }) {
			final MouRect vetsi = new MouRect(new Mou(1, 1), new Mou(5, 5));
			vetsi.add(venku);
			Assert.assertNotEquals(r, vetsi);
		}
	}

	@Test
	public void tvarObdelniku() {
		final Mou a = new Mou(1, 1);
		Assert.assertTrue(new MouRect().isEmpty());
		Assert.assertFalse(new MouRect().isPoint());
		Assert.assertTrue(new MouRect(a).isPoint());
		Assert.assertFalse(new MouRect(a).isLine());
		final MouRect vodorovna = new MouRect(a, new Mou(5, 1));
		Assert.assertTrue(vodorovna.isHorizontalLine() && vodorovna.isLine() && !vodorovna.isVerticalLine());
		final MouRect svisla = new MouRect(a, new Mou(1, 5));
		Assert.assertTrue(svisla.isVerticalLine() && svisla.isLine() && !svisla.isHorizontalLine());
		final MouRect plocha = new MouRect(a, new Mou(5, 5));
		Assert.assertTrue(plocha.isRecangle() && !plocha.isLine() && !plocha.isPoint() && !plocha.isEmpty());
		Assert.assertFalse(vodorovna.isRecangle() || svisla.isRecangle());
	}

	@Test
	public void zvetseniZachovaStred() {
		final MouRect r = new MouRect(new Mou(100, 200), new Mou(200, 600));
		r.resize(1.5);
		Assert.assertEquals(new MouRect(new Mou(75, 100), new Mou(225, 700)), r);
		r.resize(1);
		Assert.assertEquals(new MouRect(new Mou(75, 100), new Mou(225, 700)), r);
	}
}
