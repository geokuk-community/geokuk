package cz.geokuk.plugins.challenge;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import cz.geokuk.plugins.challenge.Challenge.DruhOblasti;
import cz.geokuk.plugins.challenge.Challenge.OblastDef;
import cz.geokuk.plugins.challenge.Challenge.Stred;
import cz.geokuk.plugins.challenge.Challenge.Typ;
import cz.geokuk.plugins.challenge.Challenge.ZdrojPravidel;
import cz.geokuk.plugins.mapy.sprava.JsonCteni;

/**
 * Katalog challenge 360° ze souboru {@code katalog-360.json}: kód, název, střed (výchozí bod listingu) a oblast ({@code druh} podle {@link DruhOblasti}, {@code id} podle
 * {@link PoskytovatelOblasti}). Z každé položky je šablona, viz {@link Sablony}.
 */
final class Katalog360 {

	/** Položka katalogu. */
	static final class Polozka {
		final String kod;
		final double lat;
		final double lon;
		private final String nazev;
		private final OblastDef oblast;

		private Polozka(final String kod, final String nazev, final double lat, final double lon, final OblastDef oblast) {
			this.kod = kod;
			this.nazev = nazev;
			this.lat = lat;
			this.lon = lon;
			this.oblast = oblast;
		}

		/** Nová šablona se středem v listingu a pravidly Project-GC. */
		Challenge sablona() {
			return new Challenge(kod + " – " + nazev, Typ.SEKTORY_360, Stred.listing(kod), oblast, ZdrojPravidel.PGC);
		}
	}

	private static final String SOUBOR = "/cz/geokuk/plugins/challenge/katalog-360.json";

	private static final List<Polozka> POLOZKY = nactiVestaveny();

	private Katalog360() {}

	static List<Polozka> polozky() {
		return POLOZKY;
	}

	/** Položka s tímto kódem keše, nebo null. */
	static Polozka najdi(final String kod) {
		for (final Polozka p : POLOZKY) {
			if (p.kod.equalsIgnoreCase(kod)) {
				return p;
			}
		}
		return null;
	}

	private static List<Polozka> nactiVestaveny() {
		try (InputStream in = Katalog360.class.getResourceAsStream(SOUBOR)) {
			if (in == null) {
				throw new IllegalStateException("Chybí " + SOUBOR);
			}
			return nacti(new String(in.readAllBytes(), StandardCharsets.UTF_8));
		} catch (final IOException e) {
			throw new IllegalStateException("Katalog challenge nejde načíst: " + e.getMessage(), e);
		}
	}

	/** Přečte katalog; neúplná nebo nesmyslná položka a opakovaný kód jsou {@link IOException}. */
	static List<Polozka> nacti(final String json) throws IOException {
		final List<Polozka> polozky = new ArrayList<>();
		final Set<String> kody = new HashSet<>();
		for (final Object o : hodnota(objekt(JsonCteni.precti(json)), "challenge", List.class)) {
			final Polozka p = polozka(objekt(o));
			if (!kody.add(p.kod)) {
				throw new IOException("Kód " + p.kod + " je v katalogu dvakrát");
			}
			polozky.add(p);
		}
		return Collections.unmodifiableList(polozky);
	}

	private static Polozka polozka(final Map<?, ?> m) throws IOException {
		final String kod = hodnota(m, "kod", String.class);
		final double lat = hodnota(m, "lat", Double.class);
		final double lon = hodnota(m, "lon", Double.class);
		if (!VypocetSektoru.jePlatnyStred(lat, lon)) {
			throw new IOException("Střed " + kod + " je mimo rozsah souřadnic");
		}
		return new Polozka(kod, hodnota(m, "nazev", String.class), lat, lon, oblast(hodnota(m, "oblast", Map.class)));
	}

	private static OblastDef oblast(final Map<?, ?> m) throws IOException {
		final String druh = hodnota(m, "druh", String.class);
		if (DruhOblasti.ZADNA.name().equals(druh)) {
			return OblastDef.zadna();
		}
		final List<String> id = new ArrayList<>();
		for (final Object o : hodnota(m, "id", List.class)) {
			if (!(o instanceof String)) {
				throw new IOException("Označení oblasti není text: " + o);
			}
			id.add((String) o);
		}
		if (DruhOblasti.STAT.name().equals(druh) && id.size() == 1) {
			return OblastDef.stat(id.get(0));
		}
		if (DruhOblasti.SADA.name().equals(druh) && !id.isEmpty()) {
			return OblastDef.sada(id.toArray(new String[0]));
		}
		throw new IOException("Neplatná oblast: " + m);
	}

	private static Map<?, ?> objekt(final Object o) throws IOException {
		if (!(o instanceof Map)) {
			throw new IOException("Čekám objekt, je tu " + o);
		}
		return (Map<?, ?>) o;
	}

	private static <T> T hodnota(final Map<?, ?> m, final String klic, final Class<T> typ) throws IOException {
		final Object o = m.get(klic);
		if (!typ.isInstance(o)) {
			throw new IOException("Chybí údaj " + klic + " nebo má jiný typ: " + m);
		}
		return typ.cast(o);
	}
}
