package cz.geokuk.util.lang;

import static org.junit.Assert.*;

import java.awt.Color;
import java.text.Normalizer;
import java.util.*;

import org.junit.Test;

public class FUtilTest {

	/** Hledání bez diakritiky: každé české a slovenské písmeno se převede na základní, délka textu se nezmění. */
	@Test
	public void cestinuPryc() {
		final String pismena = "áéěíóúůýžščřŕďťňĺľÁÉĚÍÓÚŮŽŠČŘŔĎŤŇĹĽ";
		final String bez = Normalizer.normalize(pismena, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
		assertEquals(pismena.length(), bez.length());
		assertEquals(bez, FUtil.cestinuPryc(pismena));
		assertEquals("Zlutoucky kun – 5 €", FUtil.cestinuPryc("Žluťoučký kůň – 5 €"));
	}

	@Test
	public void textBezCestinySeNemeni() {
		for (final String s : new String[] { "", "U dubu 12", "Straße – 5 €" }) {
			assertSame(s, FUtil.cestinuPryc(s));
		}
	}

	/** Název keše jako jméno souboru: znaky zakázané ve Windows se nahradí. */
	@Test
	public void jmenoSouboru() {
		assertEquals("'U dubu' 3+4; [a] b!c!d!e!", FUtil.vycistiJmenoSouboru("\"U dubu\" 3*4: <a> b/c\\d|e?"));
		assertEquals("!", FUtil.vycistiJmenoSouboru("/"));
		final String v = "Žluťoučký kůň (1), č. 2";
		assertSame(v, FUtil.vycistiJmenoSouboru(v));
		assertNull(FUtil.vycistiJmenoSouboru(null));
	}

	@Test
	public void barvaDoHtml() {
		assertEquals("#0a00ff", FUtil.getHtmlColor(new Color(10, 0, 255, 40)));
	}

	/** Rozdíl souřadnic Mou se na druhou nevejde do int. */
	@Test
	public void soucetKvadratuNepretece() {
		assertEquals(25, FUtil.soucetKvadratu(-3, 4));
		assertEquals(2L * Integer.MAX_VALUE * Integer.MAX_VALUE, FUtil.soucetKvadratu(Integer.MAX_VALUE, -Integer.MAX_VALUE));
	}

	@Test
	public void addAllHlasiZmenu() {
		final Set<String> set = new TreeSet<>(Arrays.asList("a"));
		assertFalse(FUtil.addAll(set, Arrays.asList("a")));
		assertFalse(FUtil.addAll(set, Collections.emptyList()));
		assertTrue("změna u prvního, u dalšího už ne", FUtil.addAll(set, Arrays.asList("b", "a")));
		assertEquals(new TreeSet<>(Arrays.asList("a", "b")), set);
	}

	@Test
	public void equalsa() {
		assertTrue(FUtil.equalsa(null, null));
		assertTrue(FUtil.equalsa("a", new String(new char[] { 'a' })));
		assertFalse(FUtil.equalsa("a", null));
		assertFalse(FUtil.equalsa(null, "a"));
		assertFalse(FUtil.equalsa("a", "b"));
	}
}
