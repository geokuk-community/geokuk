package cz.geokuk.util.lang;

import static org.junit.Assert.*;

import java.awt.Color;
import java.util.*;

import org.junit.Test;

public class FUtilTest {

	@Test
	public void cestinaPryc() {
		assertEquals("aeeioouuyzscrrdtnll", FUtil.cestinuPryc("áéěíóóúůýžščřŕďťňĺľ"));
		assertEquals("AEEIOUUZSCRRDTNLL", FUtil.cestinuPryc("ÁÉĚÍÓÚŮŽŠČŘŔĎŤŇĹĽ"));
		assertEquals("Prilis zlutoucky kun", FUtil.cestinuPryc("Příliš žluťoučký kůň"));
	}

	/** Písmena, která nejsou česká ani slovenská, zůstanou; délka textu se nemění. */
	@Test
	public void ostatniZnakyZustanou() {
		assertEquals("ß – Zelena € zed", FUtil.cestinuPryc("ß – Zelená € zeď"));
		final String bezCestiny = "Hrad 12 – ß";
		assertSame(bezCestiny, FUtil.cestinuPryc(bezCestiny));
		assertEquals("", FUtil.cestinuPryc(""));
	}

	/** Znaky, které Windows v názvu souboru nedovolí, se nahradí. */
	@Test
	public void jmenoSouboru() {
		assertEquals("a'b+c;d[e]f!g!h!i!j", FUtil.vycistiJmenoSouboru("a\"b*c:d<e>f?g|h/i\\j"));
		final String ciste = "Výlet 12. 5. (Říp).png";
		assertSame(ciste, FUtil.vycistiJmenoSouboru(ciste));
		assertNull(FUtil.vycistiJmenoSouboru(null));
	}

	@Test
	public void pridaniHlasiZmenu() {
		final Set<String> mnozina = new LinkedHashSet<>(List.of("a"));
		assertTrue("změna u prvního prvku se nesmí ztratit", FUtil.addAll(mnozina, List.of("b", "a")));
		assertEquals(List.of("a", "b"), new ArrayList<>(mnozina));
		assertFalse(FUtil.addAll(mnozina, List.of("a", "b")));
		assertFalse(FUtil.addAll(mnozina, List.of()));
	}

	@Test
	public void rovnostSNull() {
		assertTrue(FUtil.equalsa(null, null));
		assertFalse(FUtil.equalsa(null, "a"));
		assertFalse(FUtil.equalsa("a", null));
		assertTrue(FUtil.equalsa(List.of("a"), List.of("a")));
		assertFalse(FUtil.equalsa("a", "b"));

		assertTrue(FObject.isEqual(null, null));
		assertFalse(FObject.isEqual(null, "a"));
		assertFalse(FObject.isEqual("a", null));
		assertTrue(FObject.isEqual(List.of("a"), List.of("a")));
		assertFalse(FObject.isEqual("a", "b"));
	}

	@Test
	public void barvaProHtml() {
		assertEquals("#0a80ff", FUtil.getHtmlColor(new Color(10, 128, 255)));
	}

	/** Rozdíl mouřadnic přes velký kus mapy se umocňuje v longu. */
	@Test
	public void soucetKvadratuNepretece() {
		assertEquals(25, FUtil.soucetKvadratu(-3, 4));
		assertEquals(2_000_000_000_000_000_000L, FUtil.soucetKvadratu(1_000_000_000, -1_000_000_000));
	}

	@Test
	public void oriznutiDoRozsahu() {
		assertEquals(3, FMath.fit(1, 3, 7));
		assertEquals(3, FMath.fit(3, 3, 7));
		assertEquals(5, FMath.fit(5, 3, 7));
		assertEquals(7, FMath.fit(7, 3, 7));
		assertEquals(7, FMath.fit(9, 3, 7));
	}
}
