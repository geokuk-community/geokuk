package cz.geokuk.plugins.kesoid.importek;

import java.io.File;
import java.util.*;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Levné hlídání změn už známých databází jiných programů: porovnává jen čas změny a velikost souboru, {@code -wal} a {@code -journal}, disk neprochází. Nové a zmizelé
 * soubory najde až celý průchod disku.
 */
final class HlidaniDatabazi {

	/** Otisk databáze z posledního načtení; platí, dokud se databáze poprvé nezkontroluje. */
	private final Function<File, String> nacteny;
	private Map<File, Otisk> posledni = Collections.emptyMap();

	/** Otisk databáze a jejího žurnálu; žurnál je zvlášť, protože do otisku načtené databáze nepatří. */
	record Otisk(String databaze, String zurnal) {}

	HlidaniDatabazi(final Function<File, String> nacteny) {
		this.nacteny = nacteny;
	}

	/**
	 * Načítané databáze ze snímku; soubory GPX, fotky a vypnuté databáze se takto nehlídají. Databáze, která už čeká na načtení nebo je zamčená, taky ne: každý další zápis
	 * by spustil průchod disku, její stav obnoví pravidelný průchod.
	 */
	static List<File> hlidane(final StavZdroju stav, final Predicate<File> zamcena) {
		final List<File> vysledek = new ArrayList<>();
		for (final StavPolozky p : stav.getPolozky()) {
			if (p.getTyp() != TypZdroje.GPX && p.isNacitat() && stav.getZmena(p.getSoubor()) == null && !zamcena.test(p.getSoubor())) {
				vysledek.add(p.getSoubor());
			}
		}
		return vysledek;
	}

	/** Otisky databází z disku; volá se mimo EDT, složka může být na síti. */
	static Map<File, Otisk> otisky(final Collection<File> databaze) {
		final Map<File, Otisk> vysledek = new HashMap<>();
		for (final File f : databaze) {
			final File zurnal = new File(f.getPath() + "-journal");
			vysledek.put(f, new Otisk(DatabazeJinehoProgramu.otisk(f), zurnal.lastModified() + ":" + zurnal.length()));
		}
		return vysledek;
	}

	/** Převezme nové otisky a řekne, jestli se některá databáze od minula (poprvé od posledního načtení) změnila. */
	boolean zmenilaSe(final Map<File, Otisk> nove) {
		boolean zmena = false;
		for (final Map.Entry<File, Otisk> e : nove.entrySet()) {
			final Otisk predtim = posledni.get(e.getKey());
			if (predtim != null) {
				zmena |= !predtim.equals(e.getValue());
			} else {
				final String otisk = nacteny.apply(e.getKey());
				zmena |= otisk != null && !otisk.equals(e.getValue().databaze());
			}
		}
		posledni = nove;
		return zmena;
	}
}
