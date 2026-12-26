package cz.geokuk.plugins.kesoid.importek;

import cz.geokuk.plugins.kesoid.sestaveni.BodZdroje;

/**
 * Řádek tabulky {@code waypoint} databáze GeoGetu: přídavný waypoint kešoidu.
 *
 * @param bod
 *            jméno je {@code prefixid} a kód kešoidu bez prvních dvou znaků, jako v GPX exportu GeoGetu
 * @param kodKese
 *            kód kešoidu, ke kterému waypoint patří ({@code id})
 * @param prefix
 *            {@code prefixid}
 * @param typ
 *            {@code wpttype}
 * @param nazev
 *            {@code name}
 */
public record GeogetWpt(BodZdroje bod, String kodKese, String prefix, String typ, String nazev) implements Zaznam {

	/** Jméno waypointu: prefix a kód kešoidu bez prvních dvou znaků; null, když kód kešoidu nemá aspoň dva znaky. */
	static String jmeno(final String prefix, final String kodKese) {
		return kodKese != null && kodKese.length() > 1 ? prefix + kodKese.substring(2) : null;
	}

	/** Waypoint řádku turistické známky nemá klíč jména jako jeho známka. */
	@Override
	public boolean klicJmena() {
		return !KodZnamkyGeogetu.je(kodKese);
	}
}
