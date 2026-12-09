package cz.geokuk.plugins.kesoid.importek;

import cz.geokuk.plugins.kesoid.sestaveni.BodZdroje;

/**
 * Nativní záznam zdroje: jeden řádek nebo prvek s údaji tak, jak jsou ve formátu, bez výkladu. Načítač ho předá vstupu načítání ({@link IImportBuilder#pridej}),
 * o druhu kešoidu rozhodnou procáky. Formáty přidává jen import, proto je rozhraní sealed a všechny záznamy jsou v tomto balíku.
 */
public sealed interface Zaznam permits GpxWpt, GeogetKes, GeogetWpt, GsakKes, GsakWpt, OpensakKes, OpensakWpt, Fotka {

	/** Údaje bodu společné všem formátům. Načítač je doplní dřív, než záznam předá vstupu. */
	BodZdroje bod();

	/** Prvních dvě písmena kódu kešoidu (GC, WM, MU, OC, TA…), null u kódu kratšího než dva znaky nebo vygenerovaného. */
	static String prefixKodu(final BodZdroje bod) {
		final String kod = bod == null ? null : bod.jmeno();
		return bod == null || bod.jmenoVygenerovane() || kod == null || kod.length() < 2 ? null : kod.substring(0, 2);
	}
}
