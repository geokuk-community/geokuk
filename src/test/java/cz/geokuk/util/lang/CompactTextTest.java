package cz.geokuk.util.lang;

import org.junit.Assert;
import org.junit.Test;

public class CompactTextTest {

	@Test
	public void textSePoPrecteniNezmeni() {
		for (final String s : new String[] { "", "GC1234", "Kde je?", "Žluťoučký kůň", "äöü", "\u20ac „x“", "\ud83c\udf32 les", "\ud83c osamocený", "konec \udf32", "\ud83c", "?\ud83c", "\u0000" }) {
			Assert.assertEquals(s, CompactText.unpack(CompactText.pack(s)));
			Assert.assertEquals("znovu z posledních textů", s, CompactText.unpack(CompactText.pack(s)));
		}
		Assert.assertNull(CompactText.unpack(CompactText.pack(null)));
	}

	@Test
	public void stejnyTextPoSobeJeVPametiJednou() {
		final Object prvni = CompactText.pack(new String("Parkoviště"));
		CompactText.pack("GC1234");
		Assert.assertSame(prvni, CompactText.pack(new String("Parkoviště")));
	}

	/** Dva texty se stejným otiskem se v posledních textech nesmí zaměnit. */
	@Test
	public void textySeStejnymOtiskem() {
		Assert.assertEquals("Aa".hashCode(), "BB".hashCode());
		for (int i = 0; i < 2; i++) {
			Assert.assertEquals("Aa", CompactText.unpack(CompactText.pack("Aa")));
			Assert.assertEquals("BB", CompactText.unpack(CompactText.pack("BB")));
		}
	}
}
