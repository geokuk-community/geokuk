package cz.geokuk.plugins.kesoid.importek;

import java.util.Map;

import cz.geokuk.plugins.kesoid.sestaveni.BodZdroje;
import lombok.Builder;

/**
 * Řádek tabulky {@code geocache} databáze GeoGetu s tagy kešoidu. Údaje jsou, jak je GeoGet má, o druhu kešoidu rozhodnou procáky.
 *
 * @param bod
 *            jméno je kód kešoidu ({@code id})
 * @param nazev
 *            {@code name}
 * @param autor
 *            {@code author}
 * @param typ
 *            {@code cachetype}, text typu z geocaching.com
 * @param velikost
 *            {@code cachesize}
 * @param obtiznost
 *            {@code difficulty}
 * @param teren
 *            {@code terrain}
 * @param stav
 *            {@code cachestatus}: 0 aktivní, 1 deaktivovaná, 2 archivovaná
 * @param idVlastnika
 *            {@code gs_ownerid}
 * @param zalozeno
 *            {@code dthidden}, RRRRMMDD
 * @param zeme
 *            {@code country}
 * @param kraj
 *            {@code state}
 * @param nalezeno
 *            {@code dtfound}, 0 u nenalezeného
 * @param hodnoceni
 *            tag Hodnoceni bez procent, {@link Gpxg#NEUVEDENO} když chybí; stejně ostatní tagy hodnocení
 * @param uzivatelskeTagy
 *            uživatelské tagy {@code geokuk_*}: gen → alela, v pořadí čtení (podle něj se zakládají geny); načítač předá neměnnou mapu, záznam ji nekopíruje
 * @param dotahovac
 *            hint a nadmořská výška z databáze až při zobrazení
 * @param prefix
 *            prvních dvě písmena kódu (GC, WM, MU, OC, TA…), null u kódu kratšího než dva znaky nebo vygenerovaného; načítač ji nezadává, spočítá se jednou z bodu
 */
@Builder
public record GeogetKes(BodZdroje bod, String nazev, String autor, String typ, String velikost, String obtiznost, String teren, int stav, int idVlastnika, int zalozeno,
		String zeme, String kraj, long nalezeno, int hodnoceni, int hodnoceniPocet, int bestOf, int favority, int znamka, Map<String, String> uzivatelskeTagy,
		DotahovacZDatabaze dotahovac, String prefix) implements Zaznam {

	public GeogetKes {
		uzivatelskeTagy = uzivatelskeTagy == null ? Map.of() : uzivatelskeTagy;
		if (prefix == null) {
			prefix = Zaznam.prefixKodu(bod);
		}
	}

	/** Řádek turistické známky (doplněk Tznamky), ne keš. */
	public boolean jeZnamka() {
		return KodZnamkyGeogetu.je(bod.jmeno());
	}

	/** Kód známky nekoliduje s ostatními zdroji jen náhodou (klíč jména zahodí prefix), skupinu známek spojí vazba. */
	@Override
	public boolean klicJmena() {
		return !jeZnamka();
	}

	/** Datum založení, jak ho uvádí GPX ({@code 2020-01-31T00:00:00.000}). */
	public String datumZalozeni() {
		final int den = zalozeno % 100;
		final int mesic = zalozeno / 100 % 100;
		final int rok = zalozeno / 10000;
		return rok + (mesic < 10 ? "-0" : "-") + mesic + (den < 10 ? "-0" : "-") + den + "T00:00:00.000";
	}

	/** Odkaz na kešoid na geocaching.com, jak ho GeoGet skládá. */
	public String url() {
		return "http://coord.info/" + bod.jmeno();
	}

	public boolean archivovana() {
		return stav == 2;
	}

	public boolean dostupna() {
		return stav == 0;
	}
}
