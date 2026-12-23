package cz.geokuk.util.lang;

import static org.junit.Assert.*;

import org.junit.Test;

public class FStringTest {

	@Test
	public void zarovnani() {
		assertEquals("ab...", FString.alignRight("ab", 5, '.'));
		assertEquals("ab-+-", FString.alignRight("ab", 5, "-+"));
		assertEquals("ab-+", FString.alignRight("ab", 4, "-+"));
		assertEquals("ab  ", FString.alignRight("ab", 4, ""));
		assertEquals("ab  ", FString.alignRight("ab", 4, null));
		assertEquals("ab", FString.alignRight("ab", 2, '.'));
		assertEquals("abc", FString.alignRight("abcde", 3, '.'));
	}

	@Test
	public void zkraceni() {
		assertEquals("abc", FString.truncateRight("abcde", 3));
		assertEquals("cde", FString.truncateLeft("abcde", 3));
		assertEquals("abc", FString.truncateRight("abc", 3));
		assertEquals("abc", FString.truncateLeft("abc", 3));
		assertEquals("a", FString.truncateLeft("a", 3));
	}

	@Test
	public void prazdnyText() {
		assertTrue(FString.isEmpty(null));
		assertTrue(FString.isEmpty(""));
		assertTrue(FString.isEmpty(" \t\n"));
		assertFalse(FString.isEmpty(" a "));

		assertTrue(FString.isVoid(null));
		assertTrue(FString.isVoid(""));
		assertFalse("mezera není prázdná", FString.isVoid(" "));
	}

	@Test
	public void rovnostSNull() {
		assertTrue(FString.equals(null, null));
		assertFalse(FString.equals(null, "a"));
		assertFalse(FString.equals("a", null));
		assertTrue(FString.equals("a", "a"));
		assertFalse(FString.equals("a", "b"));
	}

	@Test
	public void spojeniPole() {
		assertEquals("1, 2, 3", FString.mergeArray(", ", new int[] { 1, 2, 3 }));
		assertEquals("a;null", FString.mergeArray(";", new String[] { "a", null }));
		assertEquals("", FString.mergeArray(";", new String[0]));
		assertNull(FString.mergeArray(";", null));
		try {
			FString.mergeArray(";", "text");
			fail("text není pole");
		} catch (final IllegalArgumentException e) {
			// správně
		}
	}

	@Test
	public void textDoHtml() {
		assertEquals("&lt;b&gt; &amp;amp; &quot;keš&quot; 'x'", FString.html("<b> &amp; \"keš\" 'x'"));
		assertNull(FString.html(null));
	}

	@Test
	public void internNull() {
		assertNull(FString.intern(null));
		assertSame("geokuk", FString.intern(new StringBuilder("geo").append("kuk").toString()));
	}
}
