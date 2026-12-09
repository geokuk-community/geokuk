package cz.geokuk.plugins.kesoid.importek;

import java.util.Map;

import cz.geokuk.plugins.kesoid.sestaveni.BodZdroje;
import lombok.Builder;

/**
 * Řádek tabulky {@code Caches} databáze GSAKu s vlastními hodnotami (tabulka {@code Custom}). Údaje jsou, jak je GSAK má, o druhu kešoidu rozhodnou procáky.
 *
 * @param bod
 *            jméno je kód kešoidu ({@code Code}), souřadnice jsou původní, když má kešoid opravené
 * @param nazev
 *            {@code Name}
 * @param zalozil
 *            {@code PlacedBy}
 * @param vlastnik
 *            {@code OwnerName}
 * @param idVlastnika
 *            {@code OwnerId}
 * @param typUveden
 *            písmeno typu ({@code CacheType}) určuje typ; ne u typu O (Other) a nerozpoznaného písmene
 * @param typ
 *            název typu podle písmene, jak ho uvádí geocaching.com; „Other“ u písmene O a nerozpoznaného
 * @param zalozeno
 *            {@code PlacedDate}
 * @param nalezeno
 *            {@code FoundByMeDate} s časem z nastavených sloupců, null u nenalezeného
 * @param okres
 *            {@code County}
 * @param uzivatelskeTagy
 *            vlastní hodnoty: sloupec → hodnota, v pořadí sloupců (podle něj se zakládají geny); načítač předá neměnnou mapu, záznam ji nekopíruje
 * @param dotahovac
 *            hint z databáze až při zobrazení
 * @param prefix
 *            prvních dvě písmena kódu (GC, WM, MU…), null u kódu kratšího než dva znaky nebo vygenerovaného; načítač ji nezadává, spočítá se jednou z bodu
 */
@Builder
public record GsakKes(BodZdroje bod, String nazev, String zalozil, String vlastnik, int idVlastnika, boolean typUveden, String typ, String velikost, String obtiznost, String teren,
		String zeme, String kraj, String okres, String zalozeno, String nalezeno, boolean archivovana, boolean dostupna, int vyska, int favority, Map<String, String> uzivatelskeTagy,
		DotahovacZDatabaze dotahovac, String prefix) implements Zaznam {

	public GsakKes {
		uzivatelskeTagy = uzivatelskeTagy == null ? Map.of() : uzivatelskeTagy;
		if (prefix == null) {
			prefix = Zaznam.prefixKodu(bod);
		}
	}

	/** Odkaz na kešoid, jak ho GSAK skládá. */
	public String url() {
		return "http://coord.info/" + bod.jmeno();
	}
}
