package cz.geokuk.plugins.kesoid.importek;

import cz.geokuk.plugins.kesoid.sestaveni.BodZdroje;

/**
 * Řádek tabulky {@code Waypoints} databáze GSAKu, nebo opravené souřadnice kešoidu jako finálka.
 *
 * @param bod
 *            jméno je {@code cCode}, u opravených souřadnic „##“ a kód kešoidu bez prvních dvou znaků
 * @param kodKese
 *            kód kešoidu, ke kterému waypoint patří ({@code cParent})
 * @param typ
 *            {@code cType}, u opravených souřadnic „Final Location“
 * @param nazev
 *            {@code cName}
 */
public record GsakWpt(BodZdroje bod, String kodKese, String typ, String nazev) implements Zaznam {}
