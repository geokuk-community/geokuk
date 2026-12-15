package cz.geokuk.plugins.kesoid.importek;

import cz.geokuk.plugins.kesoid.sestaveni.BodZdroje;

/**
 * Soubor s exportem sbírky turistických známek, nativní záznam {@link NacitacSbirkyZnamek}. Vydá se za každý soubor, i když je sbírka prázdná: nález souboru
 * zapne turistické známky.
 *
 * @param pocetRadku
 *            počet řádků se známkou v souboru
 */
public record SouborSbirkyZnamek(BodZdroje bod, int pocetRadku) implements Zaznam {

	@Override
	public boolean bezPolohy() {
		return true;
	}
}
