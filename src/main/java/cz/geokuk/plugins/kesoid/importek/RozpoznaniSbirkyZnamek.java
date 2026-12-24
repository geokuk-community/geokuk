package cz.geokuk.plugins.kesoid.importek;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.StringReader;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import cz.geokuk.util.file.CloudFile;
import cz.geokuk.util.file.CsvReader;
import cz.geokuk.util.file.TextovySoubor;
import lombok.extern.slf4j.Slf4j;

/**
 * Pozná export sbírky turistických známek (CSV nebo TXT z turisticke-znamky.cz) podle záhlaví. Volá se při skenu složky kešoidů pro každý soubor
 * s příponou csv nebo txt, proto si výsledky pamatuje podle cesty, času změny a velikosti.
 */
@Slf4j
final class RozpoznaniSbirkyZnamek {

	static final String SLOUPEC_CISLO = "číslo";
	static final String SLOUPEC_MAM = "mám ve sbírce";
	/** Záhlaví nemá víceřádková pole; delší první řádek už není export. */
	private static final int MAX_ZAHLAVI = 64 * 1024;

	private record Verdikt(long cas, long velikost, boolean sbirka) {}

	private static final Map<File, Verdikt> verdikty = new ConcurrentHashMap<>();

	private RozpoznaniSbirkyZnamek() {}

	static boolean maPriponu(final String jmeno) {
		final String j = jmeno.toLowerCase(Locale.ROOT);
		return j.endsWith(".csv") || j.endsWith(".txt");
	}

	/**
	 * Soubor je export sbírky. Soubor, který nejde přečíst (drží ho jiný program), je sbírkou jen tehdy, když jím byl při posledním úspěšném rozpoznání; jeho
	 * čtení pak selže a načítání ho zkusí znovu.
	 */
	static boolean jeSbirka(final File soubor) {
		if (!maPriponu(soubor.getName())) {
			return false;
		}
		final long cas = soubor.lastModified();
		final long velikost = soubor.length();
		final Verdikt minule = verdikty.get(soubor);
		if (minule != null && minule.cas == cas && minule.velikost == velikost) {
			return minule.sbirka;
		}
		if (!CloudFile.onlineOnly(List.of(soubor)).isEmpty()) {
			// Čtení by soubor stáhlo; posoudí se, až bude na disku.
			return minule != null && minule.sbirka;
		}
		final boolean sbirka;
		try {
			sbirka = jeZahlaviSbirky(prvniRadek(soubor));
		} catch (final IOException e) {
			log.debug("Soubor {} teď nejde přečíst: {}", soubor, e.toString());
			return minule != null && minule.sbirka;
		}
		verdikty.put(soubor, new Verdikt(cas, velikost, sbirka));
		return sbirka;
	}

	/** Bajty do prvního konce řádku, dekódované. Řez uprostřed souboru by rozdělil vícebajtový znak a dekódování by spadlo do cp1250. */
	private static String prvniRadek(final File soubor) throws IOException {
		final byte[] buf = new byte[MAX_ZAHLAVI];
		int n = 0;
		try (InputStream in = Files.newInputStream(soubor.toPath())) {
			for (int r; n < buf.length && (r = in.read(buf, n, buf.length - n)) > 0;) {
				final int od = n;
				n += r;
				for (int i = od; i < n; i++) {
					if (buf[i] == '\n') {
						n = i;
						return TextovySoubor.dekoduj(java.util.Arrays.copyOf(buf, n));
					}
				}
			}
		}
		return TextovySoubor.dekoduj(java.util.Arrays.copyOf(buf, n));
	}

	static boolean jeZahlaviSbirky(final String radek) throws IOException {
		final List<String> sloupce = sloupce(radek);
		return sloupce.contains(SLOUPEC_CISLO) && sloupce.contains(SLOUPEC_MAM);
	}

	/** Názvy sloupců malými písmeny bez okolních mezer, s oddělovačem, který dá víc sloupců. */
	static List<String> sloupce(final String radek) throws IOException {
		final List<String> strednik = normalizuj(new CsvReader(new StringReader(radek), ';').next());
		final List<String> tab = normalizuj(new CsvReader(new StringReader(radek), '\t').next());
		return tab.size() > strednik.size() ? tab : strednik;
	}

	/** Oddělovač záhlaví: tabulátor, když dá víc sloupců než středník. */
	static char oddelovac(final String radek) throws IOException {
		final List<String> strednik = normalizuj(new CsvReader(new StringReader(radek), ';').next());
		final List<String> tab = normalizuj(new CsvReader(new StringReader(radek), '\t').next());
		return tab.size() > strednik.size() ? '\t' : ';';
	}

	static List<String> normalizuj(final List<String> pole) {
		final List<String> vysledek = new ArrayList<>();
		if (pole != null) {
			for (final String p : pole) {
				vysledek.add(p.trim().toLowerCase(Locale.ROOT));
			}
		}
		return vysledek;
	}

	/** Jen pro testy. */
	static void zapomen() {
		verdikty.clear();
	}
}
