package cz.geokuk.plugins.mapy.sprava;

import static org.junit.Assert.*;

import java.io.IOException;
import java.util.Collections;

import org.junit.Test;

/** Vadný katalog map se odmítne celý a chyba řekne, která mapa nebo položka je špatně. */
public class KatalogMapVadnyTest {

	private static final String ADRESA = "\"https://example.org/\"";

	private static String json(final String mapy, final String polygony, final String polozky) {
		return "{\"zdroj\": \"z\", \"licence\": \"l\", \"atribuce\": \"a\", \"mapy\": " + mapy + ", \"polygony\": " + polygony + ", \"polozky\": " + polozky + "}";
	}

	private static String mapa(final String navic) {
		return "[{\"id\": \"europe/a\", \"nazev\": \"A\", \"velikost\": 5" + navic + "}]";
	}

	private static void chyba(final String text, final String json, final boolean lenive) {
		try {
			KatalogMap.nacti(json, id -> null, lenive);
			fail("Čekám chybu: " + text);
		} catch (final IOException e) {
			assertTrue(e.getMessage(), e.getMessage().contains(text));
		}
	}

	private static void chyba(final String text, final String json) {
		chyba(text, json, false);
	}

	@Test
	public void hlavickaKatalogu() {
		final String dobra = mapa(", \"obdelnik\": [0, 0, 1, 1]");
		chyba("katalog není objekt", "[]");
		chyba("nemá položky", json(ADRESA, ADRESA, "{}"));
		chyba("položka katalogu není objekt", json(ADRESA, ADRESA, "[1]"));
		chyba("neplatná adresa v mapy", json("\"ftp://example.org/\"", ADRESA, dobra));
		chyba("neplatná adresa v mapy", json("\"https://example.org/bez-lomitka\"", ADRESA, dobra));
		chyba("neplatná adresa v polygony", json(ADRESA, "[" + ADRESA + ", 5]", dobra));
		chyba("chybí mapy", json("[]", ADRESA, dobra));
		chyba("chybí licence", json(ADRESA, ADRESA, dobra).replace("\"licence\": \"l\"", "\"licence\": \"\""));
	}

	@Test
	public void mapaSNeplatnymiUdaji() {
		chyba("europe/a v katalogu nemá velikost", json(ADRESA, ADRESA, mapa(", \"obdelnik\": [0, 0, 1, 1]").replace("5", "0")));
		chyba("europe/a v katalogu nemá velikost", json(ADRESA, ADRESA, mapa(", \"obdelnik\": [0, 0, 1, 1]").replace("5", "\"5\"")));
		chyba("nemá obrys ani obdélník", json(ADRESA, ADRESA, mapa(", \"obdelnik\": [0, 0, 1]")));
		chyba("neplatný obdélník", json(ADRESA, ADRESA, mapa(", \"obdelnik\": [0, 0, 1, \"1\"]")));
		chyba("neplatné datum", json(ADRESA, ADRESA, mapa(", \"obdelnik\": [0, 0, 1, 1], \"datum\": \"včera\"")));
		chyba("neznámou celou zemi europe/b", json(ADRESA, ADRESA, mapa(", \"obdelnik\": [0, 0, 1, 1], \"celek\": \"europe/b\"")));
	}

	@Test
	public void ohraniceniProLenivyObrys() {
		chyba("neplatné ohraničení", json(ADRESA, ADRESA, mapa(", \"ohraniceni\": 5")), true);
		chyba("neplatné ohraničení", json(ADRESA, ADRESA, mapa(", \"ohraniceni\": [0, 0, 1]")), true);
		chyba("neplatné ohraničení", json(ADRESA, ADRESA, mapa(", \"ohraniceni\": [0, 0, 1, null]")), true);
		chyba("prázdné ohraničení", json(ADRESA, ADRESA, mapa(", \"ohraniceni\": [1, 0, 1, 1]")), true);
		chyba("prázdné ohraničení", json(ADRESA, ADRESA, mapa(", \"ohraniceni\": [0, 1, 1, 1]")), true);
	}

	/** Líně se obrys čte až při použití; do té doby stačí ohraničení. */
	@Test
	public void lenivyObrysSeCteAzPriPouziti() throws IOException {
		final int[] cteni = { 0 };
		final KatalogMap k = KatalogMap.nacti(json(ADRESA, ADRESA, mapa(", \"ohraniceni\": [0, 0, 2, 2], \"obdelnik\": [0, 0, 1, 1]")), id -> {
			cteni[0]++;
			return null;
		}, true);
		final KatalogovaMapa m = k.getMapy().get(0);
		assertFalse("mimo ohraničení se obrys nečte", m.pokryva(3, 1));
		assertEquals(0, cteni[0]);
		assertTrue(m.pokryva(0.5, 0.5));
		assertFalse("v ohraničení, ale mimo obrys", m.pokryva(1.5, 1.5));
		assertEquals("obrys se čte jednou", 1, cteni[0]);
		assertEquals(Collections.singletonList(java.net.URI.create("https://example.org/europe/a.map")), m.getUrlyMapy());
	}
}
