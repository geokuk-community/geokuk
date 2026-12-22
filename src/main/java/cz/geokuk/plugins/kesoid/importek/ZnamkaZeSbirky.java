package cz.geokuk.plugins.kesoid.importek;

import cz.geokuk.plugins.kesoid.sestaveni.BodZdroje;

/**
 * Řádek exportu sbírky turistických známek, nativní záznam {@link NacitacSbirkyZnamek}. Nemá polohu, k známce z feedu ho přiřadí plugin známek.
 *
 * @param zeme
 *            sloupec „Země“ (česky), null když ho export nemá
 * @param typ
 *            sloupec „Typ“, null když ho export nemá
 * @param pocetPodob
 *            sloupec „Mám ve sbírce“: kolik podob známky je ve sbírce
 * @param bylJsemZde
 *            sloupec „Byl jsem zde“
 */
public record ZnamkaZeSbirky(BodZdroje bod, String zeme, String typ, int cislo, String nazev, int pocetPodob, boolean bylJsemZde) implements Zaznam {

	@Override
	public boolean bezPolohy() {
		return true;
	}
}
