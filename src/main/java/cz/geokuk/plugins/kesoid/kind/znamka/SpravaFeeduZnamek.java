package cz.geokuk.plugins.kesoid.kind.znamka;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.Properties;

import cz.geokuk.plugins.kesoid.importek.NacitacFeeduZnamek;
import cz.geokuk.util.net.ConditionalGet;
import lombok.extern.slf4j.Slf4j;

/**
 * Stažený feed turistických známek ve složce {@code data/znamky}: kdy ho zkontrolovat, stažení a smazání. Feed se stahuje jen uživateli, který má sbírku,
 * nejvýš jednou za {@link #INTERVAL_KONTROLY}; bez sbírky se smaže až po {@link #LHUTA_SMAZANI}, protože sbírka může být jen dočasně nedostupná.
 * <p>
 * Soubor {@code tourist-stamps.stav} (vlastnosti {@code etag}, {@code kontrola}, {@code sbirka}) je cache jako feed sám, oba jde kdykoli smazat. Bez Swingu, volá
 * se z jednoho vlákna najednou.
 */
@Slf4j
class SpravaFeeduZnamek {

	static final URI URL_FEEDU = URI.create("https://turisticke-znamky.cz/api/feeds/tourist-stamps.xml");
	static final String JMENO_STAVU = "tourist-stamps.stav";
	static final Duration INTERVAL_KONTROLY = Duration.ofHours(24);
	static final Duration LHUTA_SMAZANI = Duration.ofDays(30);

	private static final String ETAG = "etag";
	private static final String KONTROLA = "kontrola";
	private static final String SBIRKA = "sbirka";

	/** Stažení feedu; v testech náhrada za {@link ConditionalGet}. */
	interface Stahovac {
		ConditionalGet.Result stahni(URI uri, String etag, Path cil) throws IOException;
	}

	private final Path slozka;
	private final Stahovac stahovac;

	SpravaFeeduZnamek(final Path slozka, final Stahovac stahovac) {
		this.slozka = slozka;
		this.stahovac = stahovac;
	}

	Path feed() {
		return slozka.resolve(NacitacFeeduZnamek.JMENO_SOUBORU);
	}

	private Path stav() {
		return slozka.resolve(JMENO_STAVU);
	}

	/**
	 * Výsledek načtení kešoidů. Se sbírkou zapíše čas sbírky; bez sbírky smaže feed, když sbírka chybí déle než {@link #LHUTA_SMAZANI}.
	 *
	 * @return feed je potřeba zkontrolovat (má sbírku a feed chybí nebo je kontrola stará)
	 */
	boolean hlaseni(final boolean sbirka, final Instant ted) {
		final Properties p = nactiStav();
		if (sbirka) {
			p.setProperty(SBIRKA, ted.toString());
			zapisStav(p);
			return potrebaKontroly(p, ted);
		}
		if (!Files.exists(feed()) && !Files.exists(stav())) {
			return false; // známky nemá a nikdy neměl, nic nezakládat
		}
		final Instant posledniSbirka = cas(p, SBIRKA);
		if (posledniSbirka == null) {
			// Starý nebo poškozený stav: lhůta začne běžet teď.
			p.setProperty(SBIRKA, ted.toString());
			zapisStav(p);
		} else if (posledniSbirka.plus(LHUTA_SMAZANI).isBefore(ted)) {
			smaz();
		}
		return false;
	}

	/** Pravidelná kontrola (časovač, přechod do online režimu): jen se sbírkou, když feed chybí nebo je kontrola stará. */
	boolean potrebaKontroly(final Instant ted) {
		return potrebaKontroly(nactiStav(), ted);
	}

	private boolean potrebaKontroly(final Properties p, final Instant ted) {
		if (!Files.exists(feed())) {
			return true;
		}
		final Instant kontrola = cas(p, KONTROLA);
		return kontrola == null || !kontrola.plus(INTERVAL_KONTROLY).isAfter(ted);
	}

	/**
	 * Stáhne feed, když se změnil. Feed se přepíše jen při jiném obsahu: změna času souboru by znovu načetla celou skupinu známek.
	 *
	 * @return feed se změnil
	 */
	boolean stahni(final Instant ted) throws IOException {
		Files.createDirectories(slozka);
		final Properties p = nactiStav();
		// Bez feedu se ETag neposílá: zbylý ETag smazaného feedu by vrátil 304 a feed by se nikdy nedoplnil.
		final String etag = Files.exists(feed()) ? p.getProperty(ETAG) : null;
		final ConditionalGet.Result vysledek = stahovac.stahni(URL_FEEDU, etag, feed());
		boolean zmena = false;
		if (vysledek instanceof final ConditionalGet.Downloaded d) {
			if (d.etag() == null) {
				p.remove(ETAG);
			} else {
				p.setProperty(ETAG, d.etag());
			}
			zmena = d.changed();
		}
		p.setProperty(KONTROLA, ted.toString());
		zapisStav(p);
		log.info("Feed turistických známek zkontrolován: {}", zmena ? "stažen nový" : "beze změny");
		return zmena;
	}

	private void smaz() {
		try {
			Files.deleteIfExists(feed());
			Files.deleteIfExists(stav());
			log.info("Feed turistických známek smazán, sbírka chybí déle než {} dní.", LHUTA_SMAZANI.toDays());
		} catch (final IOException e) {
			// Ve Windows může feed právě číst načítání; zkusí se při dalším hlášení.
			log.info("Feed turistických známek teď nejde smazat: {}", e.toString());
		}
	}

	private Properties nactiStav() {
		final Properties p = new Properties();
		if (Files.exists(stav())) {
			try (Reader r = Files.newBufferedReader(stav(), StandardCharsets.UTF_8)) {
				p.load(r);
			} catch (final IOException | IllegalArgumentException e) {
				log.info("Stav feedu turistických známek nejde přečíst, začíná se znovu: {}", e.toString());
				p.clear();
			}
		}
		return p;
	}

	private void zapisStav(final Properties p) {
		try {
			Files.createDirectories(slozka);
			try (Writer w = Files.newBufferedWriter(stav(), StandardCharsets.UTF_8)) {
				p.store(w, "Stav feedu turistických známek, smí se smazat");
			}
		} catch (final IOException e) {
			log.warn("Stav feedu turistických známek nejde zapsat: {}", e.toString());
		}
	}

	private static Instant cas(final Properties p, final String klic) {
		final String s = p.getProperty(klic);
		if (s == null) {
			return null;
		}
		try {
			return Instant.parse(s);
		} catch (final DateTimeParseException e) {
			return null;
		}
	}
}
