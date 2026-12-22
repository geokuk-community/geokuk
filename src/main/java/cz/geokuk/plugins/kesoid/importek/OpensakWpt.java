package cz.geokuk.plugins.kesoid.importek;

import cz.geokuk.plugins.kesoid.sestaveni.BodZdroje;

/**
 * Řádek tabulky {@code waypoints} databáze OpenSAKu, nebo opravené souřadnice kešoidu jako finálka.
 *
 * @param bod
 *            jméno je kód waypointu složený z prefixu a přípony kódu kešoidu, u opravených souřadnic „##“ a kód kešoidu bez prvních dvou znaků
 * @param kodKese
 *            kód kešoidu, ke kterému waypoint patří
 * @param typ
 *            {@code wp_type}, u opravených souřadnic „Final Location“
 * @param nazev
 *            {@code name}, když chybí, {@code description}
 */
public record OpensakWpt(BodZdroje bod, String kodKese, String typ, String nazev) implements Zaznam {}
