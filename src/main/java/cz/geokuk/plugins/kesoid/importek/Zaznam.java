package cz.geokuk.plugins.kesoid.importek;

import cz.geokuk.plugins.kesoid.sestaveni.BodZdroje;

/**
 * Nativní záznam zdroje: jeden řádek nebo prvek s údaji tak, jak jsou ve formátu, bez výkladu. Načítač ho předá vstupu načítání ({@link IImportBuilder#pridej}),
 * o druhu kešoidu rozhodnou procáky. Formáty přidává jen import, proto je rozhraní sealed a všechny záznamy jsou v tomto balíku.
 */
public sealed interface Zaznam permits GpxWpt {

	/** Údaje bodu společné všem formátům. Načítač je doplní dřív, než záznam předá vstupu. */
	BodZdroje bod();
}
