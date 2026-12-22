package cz.geokuk.plugins.kesoid.kind.znamka;

import java.text.Normalizer;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Český název země z exportu sbírky → kód země ve feedu známek (feed nepoužívá ISO kódy: UK, SLO, SPA…), bez diakritiky a velikosti písmen. A obráceně kód
 * feedu → český název pro kartu známky (první z názvů země).
 */
final class ZemeZnamek {

	private static final Map<String, String> KODY = new HashMap<>();
	private static final Map<String, String> NAZVY = new HashMap<>();

	static {
		kod("CZ", "Česko", "Česká republika");
		kod("SK", "Slovensko", "Slovenská republika");
		kod("PL", "Polsko");
		kod("HU", "Maďarsko");
		kod("UA", "Ukrajina");
		kod("DE", "Německo");
		kod("RU", "Rusko");
		kod("UK", "Velká Británie", "Spojené království");
		kod("CH", "Švýcarsko");
		kod("AT", "Rakousko");
		kod("SLO", "Slovinsko");
		kod("SPA", "Španělsko");
		kod("IT", "Itálie");
		kod("RO", "Rumunsko");
		kod("NL", "Nizozemsko", "Holandsko");
		kod("SCO", "Skotsko");
		kod("LAT", "Lotyšsko");
		kod("FRA", "Francie");
		kod("US", "USA", "Spojené státy americké", "Spojené státy");
		kod("NOR", "Norsko");
		kod("HRK", "Chorvatsko");
		kod("AUS", "Austrálie");
		kod("BE", "Belgie");
	}

	private ZemeZnamek() {}

	/** První z názvů se ukazuje na kartě známky. */
	private static void kod(final String kod, final String... nazvy) {
		NAZVY.put(kod, nazvy[0]);
		for (final String n : nazvy) {
			KODY.put(normalizuj(n), kod);
		}
	}

	/** Kód feedu, null u neznámé země. */
	static String kod(final String ceskyNazev) {
		return ceskyNazev == null ? null : KODY.get(normalizuj(ceskyNazev));
	}

	/** Český název země podle kódu feedu, null u neznámého kódu. */
	static String nazev(final String kod) {
		return kod == null ? null : NAZVY.get(kod.trim().toUpperCase(Locale.ROOT));
	}

	/** Bez diakritiky, malými písmeny, s jednou mezerou mezi slovy. */
	static String normalizuj(final String s) {
		return Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT).trim().replaceAll("\\s+", " ");
	}
}
