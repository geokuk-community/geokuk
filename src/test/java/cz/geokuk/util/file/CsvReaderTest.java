package cz.geokuk.util.file;

import static com.google.common.truth.Truth.assertThat;

import java.io.IOException;
import java.io.StringReader;
import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

public class CsvReaderTest {

	private static List<List<String>> vse(final String text, final char oddelovac) throws IOException {
		final CsvReader csv = new CsvReader(new StringReader(text), oddelovac);
		final List<List<String>> vysledek = new ArrayList<>();
		List<String> radek;
		while ((radek = csv.next()) != null) {
			vysledek.add(radek);
		}
		return vysledek;
	}

	@Test
	public void jednoduchePole() throws Exception {
		assertThat(vse("a;b;c\n1;2;3\n", ';')).containsExactly(List.of("a", "b", "c"), List.of("1", "2", "3")).inOrder();
	}

	@Test
	public void posledniRadekBezKonce() throws Exception {
		assertThat(vse("a;b\n1;2", ';')).containsExactly(List.of("a", "b"), List.of("1", "2")).inOrder();
	}

	@Test
	public void crlf() throws Exception {
		assertThat(vse("a;b\r\n1;2\r\n", ';')).containsExactly(List.of("a", "b"), List.of("1", "2")).inOrder();
	}

	@Test
	public void samotneCr() throws Exception {
		assertThat(vse("a\rb\r", ';')).containsExactly(List.of("a"), List.of("b")).inOrder();
	}

	@Test
	public void prazdnaPole() throws Exception {
		assertThat(vse(";;\n", ';')).containsExactly(List.of("", "", ""));
	}

	@Test
	public void prazdnyRadekJeJednoPrazdnePole() throws Exception {
		assertThat(vse("a\n\nb\n", ';')).containsExactly(List.of("a"), List.of(""), List.of("b")).inOrder();
	}

	@Test
	public void prazdnyVstup() throws Exception {
		assertThat(vse("", ';')).isEmpty();
	}

	@Test
	public void uvozovkyAZdvojeneUvozovky() throws Exception {
		assertThat(vse("\"a;b\";\"řekl \"\"ahoj\"\"\";\"\"\n", ';')).containsExactly(List.of("a;b", "řekl \"ahoj\"", ""));
	}

	@Test
	public void viceradkovePoleVUvozovkach() throws Exception {
		assertThat(vse("\"1\";\"Chata A (http://a)\nChata B\r\nChata C\";\"2\"\n\"3\";\"x\";\"\"\n", ';'))
				.containsExactly(List.of("1", "Chata A (http://a)\nChata B\r\nChata C", "2"), List.of("3", "x", "")).inOrder();
	}

	@Test
	public void tabulator() throws Exception {
		assertThat(vse("\"Číslo\"\t\"Název\"\n\"1\"\t\"Praděd; vrchol\"\n", '\t')).containsExactly(List.of("Číslo", "Název"), List.of("1", "Praděd; vrchol")).inOrder();
	}

	@Test
	public void uvozovkaUprostredNeuzavrenehoPole() throws Exception {
		assertThat(vse("a\"b;c\n", ';')).containsExactly(List.of("a\"b", "c"));
	}

	@Test
	public void neukoncenaUvozovkaVezmeZbytek() throws Exception {
		assertThat(vse("a;\"b\nc", ';')).containsExactly(List.of("a", "b\nc"));
	}

	@Test(expected = IllegalArgumentException.class)
	public void uvozovkaNemuzeBytOddelovac() {
		new CsvReader(new StringReader(""), '"');
	}
}
