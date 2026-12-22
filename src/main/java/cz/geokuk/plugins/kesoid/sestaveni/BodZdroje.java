package cz.geokuk.plugins.kesoid.sestaveni;

import cz.geokuk.core.coordinates.Wgs;

/**
 * Údaje bodu společné všem formátům zdrojů. Jméno je identita pro rozpoznání duplicit. U záznamu s platnými souřadnicemi není null (vygenerované má
 * {@code jmenoVygenerovane}), jiný záznam vstup zahodí před rozpoznáním duplicit.
 *
 * @param jmeno
 *            jméno bodu, identita pro rozpoznání duplicit
 * @param jmenoVygenerovane
 *            zdroj jméno neměl, vydal ho vstup načítání
 * @param wgs
 *            souřadnice
 * @param nazev
 *            název bodu odvozený ze zdroje
 * @param vyska
 *            nadmořská výška
 * @param nalez
 *            nález, null u bodu bez nálezu
 * @param zdroj
 *            zdroj, ze kterého bod přišel
 */
public record BodZdroje(String jmeno, boolean jmenoVygenerovane, Wgs wgs, String nazev, Vyska vyska, Nalez nalez, Zdroj zdroj) {

	/** Souřadnice jsou a šířka je v rozsahu ±85°. Bod s neplatnými souřadnicemi se nenačítá. */
	public static boolean platneSouradnice(final Wgs wgs) {
		return wgs != null && wgs.lat >= -85 && wgs.lat <= 85;
	}
}
