package cz.geokuk.plugins.kesoid.importek;

import cz.geokuk.plugins.kesoid.sestaveni.BodZdroje;
import lombok.Builder;

/**
 * Řádek tabulky {@code caches} databáze OpenSAKu. Údaje jsou, jak je OpenSAK má (typ s aliasy převedenými na název z GPX), o druhu kešoidu rozhodnou procáky.
 *
 * @param bod
 *            jméno je kód kešoidu ({@code gc_code}), souřadnice z listingu
 * @param typ
 *            {@code cache_type} s aliasy převedenými na název typu z GPX
 * @param velikost
 *            {@code container}, „Unknown“ když chybí
 * @param zalozeno
 *            {@code hidden_date} ve tvaru data z GPX
 * @param nalezena
 *            {@code found}: kešoid je nalezený, i když datum nálezu chybí; nález bodu je pak {@code new Nalez("")}
 * @param nalezeno
 *            {@code found_date} ve tvaru data z GPX, null když chybí nebo má neznámý tvar; samo o nálezu nerozhoduje
 * @param favority
 *            {@code favorite_points}, {@link Gpxg#NEUVEDENO} když chybí
 * @param dotahovac
 *            hint z databáze až při zobrazení, null když databáze hinty nemá
 * @param prefix
 *            prvních dvě písmena kódu (GC, WM, MU…), null u kódu kratšího než dva znaky nebo vygenerovaného; načítač ji nezadává, spočítá se jednou z bodu
 */
@Builder
public record OpensakKes(BodZdroje bod, String nazev, String zalozil, String vlastnik, int idVlastnika, String typ, String velikost, String obtiznost, String teren,
		String zeme, String kraj, String zalozeno, boolean nalezena, String nalezeno, boolean archivovana, boolean dostupna, int vyska, int favority,
		DotahovacZDatabaze dotahovac, String prefix) implements Zaznam {

	public OpensakKes {
		if (prefix == null) {
			prefix = Zaznam.prefixKodu(bod);
		}
	}

	/** Odkaz na kešoid, jak ho OpenSAK skládá. */
	public String url() {
		return "http://coord.info/" + bod.jmeno();
	}
}
