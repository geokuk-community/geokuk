package cz.geokuk.plugins.mapy.kachle.podklady;

import java.io.File;
import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;

import cz.geokuk.plugins.mapy.kachle.data.EKaType;
import cz.geokuk.util.file.BezpecnyZapis;
import lombok.extern.slf4j.Slf4j;

/**
 * Typ dlaždice uživatelské mapy v cache podle vzoru adresy. Dlaždice vzoru, se kterým se mapa poprvé použila, mají v cache typ {@code user-označení}; k tomu si složka
 * cache pamatuje otisk vzoru. Dlaždice jiného vzoru mají typ {@code user-označení.otisk}, takže se po změně adresy nemíchají a po jejím vrácení se znovu použijí.
 */
@Slf4j
final class KliceUzivatelskychMap {

	static final String SOUBOR = "uzivatelske-mapy.txt";

	private static final class Zaznam {
		final File slozka;
		/** Id mapy → otisk vzoru, jehož dlaždice mají v cache typ bez otisku. */
		final Map<String, String> otisky;

		Zaznam(final File slozka, final Map<String, String> otisky) {
			this.slozka = slozka;
			this.otisky = otisky;
		}
	}

	private volatile Zaznam zaznam;

	/** Typ dlaždice podkladu ve složce cache; u vestavěného podkladu a bez složky je to id podkladu. */
	String typ(final EKaType mapa, final File slozka) {
		final String id = mapa.name();
		final String otisk = mapa.getOtiskAdresy();
		if (otisk == null || slozka == null) {
			return id;
		}
		return otisk.equals(puvodniOtisk(mapa, slozka)) ? id : id + '.' + otisk;
	}

	private String puvodniOtisk(final EKaType mapa, final File slozka) {
		Zaznam z = zaznam;
		if (z != null && z.slozka.equals(slozka) && z.otisky.containsKey(mapa.name())) {
			return z.otisky.get(mapa.name());
		}
		synchronized (this) {
			z = zaznam;
			if (z == null || !z.slozka.equals(slozka) || !z.otisky.containsKey(mapa.name())) {
				z = new Zaznam(slozka, doplnene(mapa, new File(slozka, SOUBOR)));
				zaznam = z;
			}
			return z.otisky.get(mapa.name());
		}
	}

	/** Otisky ze souboru doplněné o všechny načtené mapy, ať se pozná i pozdější změna adresy mapy, která se zatím nezobrazila. */
	private static Map<String, String> doplnene(final EKaType mapa, final File soubor) {
		final Map<String, String> otisky = new TreeMap<>();
		boolean zapsat = true;
		if (soubor.exists()) {
			final Properties p = new Properties();
			try (Reader reader = Files.newBufferedReader(soubor.toPath(), StandardCharsets.UTF_8)) {
				p.load(reader);
				p.stringPropertyNames().forEach(id -> otisky.put(id, p.getProperty(id).trim()));
			} catch (final IOException | IllegalArgumentException e) {
				log.warn("Adresy uživatelských map v cache {} nejdou přečíst: {}", soubor, e.toString());
				zapsat = false;
			}
		}
		final int pred = otisky.size();
		otisky.putIfAbsent(mapa.name(), mapa.getOtiskAdresy());
		for (final EKaType jina : EKaType.values()) {
			if (jina.getOtiskAdresy() != null) {
				otisky.putIfAbsent(jina.name(), jina.getOtiskAdresy());
			}
		}
		if (zapsat && otisky.size() > pred) {
			try {
				BezpecnyZapis.zapisText(soubor, StandardCharsets.UTF_8, out -> otisky.forEach((id, otisk) -> out.println(id + '=' + otisk)));
			} catch (final IOException e) {
				log.warn("Adresy uživatelských map v cache nejdou zapsat do {}: {}", soubor, e.toString());
			}
		}
		return otisky;
	}
}
