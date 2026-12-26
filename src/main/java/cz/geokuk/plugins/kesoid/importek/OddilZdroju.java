package cz.geokuk.plugins.kesoid.importek;

import java.util.Objects;

/**
 * Oddíl zdrojů: obsah, jak ho vidí uživatel (třeba Fotky), nad dnešním typem zdroje. Definice je bez Swingu, panel oddílu dodává plugin.
 *
 * @param nazev
 *            název oddílu v panelu zdrojů
 * @param typ
 *            typ zdroje, ze kterého oddíl čte
 * @param coDela
 *            jedna věta pro uživatele, co oddíl ukáže
 * @param zalozka
 *            název záložky Umístění souborů, kde se oddíl zapíná
 */
public record OddilZdroju(String nazev, TypZdroje typ, String coDela, String zalozka) {

	public OddilZdroju {
		Objects.requireNonNull(nazev);
		Objects.requireNonNull(typ);
	}

	/** Kde se oddíl zapíná, jak to uživatel najde v menu. */
	public String kdeZapnout() {
		return "Soubor › Umístění souborů › " + zalozka;
	}
}
