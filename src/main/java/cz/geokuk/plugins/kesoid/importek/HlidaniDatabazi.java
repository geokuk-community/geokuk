package cz.geokuk.plugins.kesoid.importek;

import java.io.File;
import java.util.*;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Levné hlídání změn už známých databází jiných programů a složek s fotkami: porovnává jen čas změny a velikost souboru, {@code -wal} a {@code -journal}, disk
 * neprochází. Přidaná, smazaná nebo přejmenovaná fotka změní čas své složky. Ostatní nové a zmizelé soubory a fotky přepsané na místě najde až celý průchod disku.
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
			if (p.getTyp().jeDatabaze() && p.isNacitat() && stav.getZmena(p.getSoubor()) == null && !zamcena.test(p.getSoubor())) {
				vysledek.add(p.getSoubor());
			}
		}
		return vysledek;
	}

	/**
	 * Složky načítaných fotek a složky nad nimi až po {@code koren} (složka GPX) nebo po složku zdroje Fotky; v nich se pozná i nová podsložka.
	 *
	 * @param slozkaFotek
	 *            null bez zdroje Fotky
	 */
	static Set<File> slozkyFotek(final StavZdroju stav, final File koren, final SlozkaFotek slozkaFotek) {
		final Set<File> vysledek = new LinkedHashSet<>();
		if (koren != null) {
			for (final StavPolozky p : stav.getPolozky(TypZdroje.GPX)) {
				if (p.isNacitat() && NacitacImageMetadata.jeFotka(p.getSoubor())) {
					pridejSlozky(vysledek, p.getSoubor(), koren);
				}
			}
		}
		if (slozkaFotek != null && stav.getPolozky(TypZdroje.FOTKY).stream().anyMatch(StavPolozky::isNacitat)) {
			for (final File fotka : slozkaFotek.fotky) {
				pridejSlozky(vysledek, fotka, slozkaFotek.zdroj.getFile());
			}
		}
		return vysledek;
	}

	private static void pridejSlozky(final Set<File> slozky, final File fotka, final File koren) {
		File slozka = fotka.getParentFile();
		while (slozka != null && slozka.getPath().length() >= koren.getPath().length() && slozky.add(slozka)) {
			slozka = slozka.getParentFile();
		}
	}

	/** Otisky databází a složek z disku; volá se mimo EDT, složka může být na síti. */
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
