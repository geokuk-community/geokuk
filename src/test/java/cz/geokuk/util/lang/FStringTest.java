package cz.geokuk.util.lang;

import static org.junit.Assert.*;

import org.junit.Test;

public class FStringTest {

	@Test
	public void alignRight() {
		assertEquals("ab..", FString.alignRight("ab", 4, '.'));
		assertEquals("ab", FString.alignRight("ab", 2, '.'));
		assertEquals("ab", FString.alignRight("abcd", 2, '.'));
		assertEquals("výplň se uřízne", "ab-=-", FString.alignRight("ab", 5, "-="));
		assertEquals("bez výplně mezery", "ab  ", FString.alignRight("ab", 4, ""));
		assertEquals("ab  ", FString.alignRight("ab", 4, null));
	}

	@Test
	public void truncate() {
		assertEquals("cd", FString.truncateLeft("abcd", 2));
		assertEquals("ab", FString.truncateRight("abcd", 2));
		for (final int delka : new int[] { 4, 5 }) {
			assertEquals("abcd", FString.truncateLeft("abcd", delka));
			assertEquals("abcd", FString.truncateRight("abcd", delka));
		}
	}

	/** Název keše vložený do HTML se zobrazí tak, jak je, a nestane se značkou ani atributem. */
	@Test
	public void html() {
		assertEquals("&lt;img src=&quot;x&quot;&gt; A&amp;B &amp;lt; 'č'", FString.html("<img src=\"x\"> A&B &lt; 'č'"));
		assertEquals("", FString.html(""));
		assertNull(FString.html(null));
	}

	@Test
	public void prazdny() {
		assertTrue(FString.isEmpty(null));
		assertTrue(FString.isEmpty(" \t"));
		assertFalse(FString.isEmpty(" a"));
		assertTrue(FString.isVoid(""));
		assertFalse(FString.isVoid(" "));
	}
}
