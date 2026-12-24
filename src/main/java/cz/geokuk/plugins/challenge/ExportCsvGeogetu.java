package cz.geokuk.plugins.challenge;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.TreeMap;

import cz.geokuk.plugins.challenge.Challenge.DruhStredu;
import cz.geokuk.plugins.challenge.Challenge.ZdrojPravidel;
import cz.geokuk.plugins.challenge.VypocetSektoru.Klasifikace;
import cz.geokuk.plugins.challenge.VypocetSektoru.Klasifikator;

/**
 * Export sektorů 360° do CSV, které GeoGet importuje jako kategorii tagů: řádek {@code GCkód;"NNN"} na keš, bez hlavičky, seřazeno podle kódu. NNN je celá část sférického
 * azimutu od středu ke keši. Vypíšou se všechny keše oblasti, i nalezené, bez Lab a Locationless.
 */
final class ExportCsvGeogetu {

	private ExportCsvGeogetu() {}

	/** Kód keše → sektor, seřazeno podle kódu; oblast null = bez omezení. */
	static Map<String, Integer> sektory(final double lat, final double lon, final Oblast oblast, final Iterable<? extends VstupKes> kese) {
		final Klasifikator klasifikator = VypocetSektoru.primy(ZdrojPravidel.PGC, lat, lon, oblast);
		final Map<String, Integer> sektory = new TreeMap<>();
		for (final VstupKes k : kese) {
			if (k.lab() || k.locationless()) {
				continue;
			}
			final Klasifikace c = klasifikator.klasifikuj(k);
			if (c.jeVOblasti()) {
				sektory.put(k.id(), c.sektor());
			}
		}
		return sektory;
	}

	static String naCsv(final Map<String, Integer> sektory) {
		final StringBuilder sb = new StringBuilder(sektory.size() * 16);
		for (final Map.Entry<String, Integer> e : sektory.entrySet()) {
			sb.append(e.getKey()).append(";\"");
			final int s = e.getValue();
			sb.append((char) ('0' + s / 100)).append((char) ('0' + s / 10 % 10)).append((char) ('0' + s % 10));
			sb.append("\"\r\n");
		}
		return sb.toString();
	}

	/** Zapíše soubor a vrátí počet keší; bez keší soubor nevznikne a je to {@link ChallengeChyba}. */
	static int zapis(final Path soubor, final double lat, final double lon, final Oblast oblast, final Iterable<? extends VstupKes> kese) throws IOException {
		final Map<String, Integer> sektory = sektory(lat, lon, oblast, kese);
		if (sektory.isEmpty()) {
			throw new ChallengeChyba("V oblasti challenge není žádná načtená keš.");
		}
		Files.write(soubor, naCsv(sektory).getBytes(StandardCharsets.UTF_8));
		return sektory.size();
	}

	/** Výchozí název souboru; GeoGet podle něj pojmenuje kategorii tagů. */
	static String nazevSouboru(final Challenge c) {
		final String id = c.oblast().idOblasti().size() == 1 ? c.oblast().idOblasti().get(0) : "";
		final String pripona;
		if (Sablony.STAT_CESKO.equals(id)) {
			pripona = "CZ";
		} else if (Sablony.PRAHA.equals(id)) {
			pripona = "Praha";
		} else {
			pripona = c.stred().druh() == DruhStredu.LISTING ? c.stred().kodListingu() : "";
		}
		return "360" + pripona + ".csv";
	}
}
