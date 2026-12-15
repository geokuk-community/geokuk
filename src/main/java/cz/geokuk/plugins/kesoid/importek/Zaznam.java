package cz.geokuk.plugins.kesoid.importek;

import cz.geokuk.plugins.kesoid.sestaveni.BodZdroje;

/**
 * Nativní záznam zdroje: jeden řádek nebo prvek s údaji tak, jak jsou ve formátu, bez výkladu. Načítač ho předá vstupu načítání ({@link IImportBuilder#pridej}),
 * o druhu kešoidu rozhodnou procáky. Formáty přidává jen import, proto je rozhraní sealed a všechny záznamy jsou v tomto balíku.
 */
public sealed interface Zaznam permits GpxWpt, GeogetKes, GeogetWpt, GsakKes, GsakWpt, OpensakKes, OpensakWpt, Fotka, ZnamkaZFeedu, SouborSbirkyZnamek, ZnamkaZeSbirky {

	/** Údaje bodu společné všem formátům. Načítač je doplní dřív, než záznam předá vstupu. */
	BodZdroje bod();

	/** Záznam nenese polohu, jen údaje k jinému kešoidu (sbírka známek). Nejde přes kontrolu souřadnic ani duplicit a nemá klíč jména. */
	default boolean bezPolohy() {
		return false;
	}

	/** Jméno bodu jde do klíčů zdroje, podle kterých se poznají zdroje se stejnými kešoidy. */
	default boolean klicJmena() {
		return true;
	}

	/** Prvních dvě písmena kódu kešoidu (GC, WM, MU, OC, TA…), null u kódu kratšího než dva znaky nebo vygenerovaného. */
	static String prefixKodu(final BodZdroje bod) {
		final String kod = bod == null ? null : bod.jmeno();
		return bod == null || bod.jmenoVygenerovane() || kod == null || kod.length() < 2 ? null : kod.substring(0, 2);
	}
}
