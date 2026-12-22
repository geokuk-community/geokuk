package cz.geokuk.plugins.kesoid.sestaveni;

import cz.geokuk.plugins.kesoid.Wpt;
import cz.geokuk.plugins.kesoid.Wpt.EZOrder;

/** Rozestavěný přídavný waypoint kešoidu. Po {@link #hotovo()} hází každé volání {@link IllegalStateException}. */
public interface WptBuilder {

	WptBuilder sym(String sym);

	WptBuilder zorder(EZOrder zorder);

	/** Jméno waypointu jiné než jméno bodu. */
	WptBuilder jmeno(String jmeno);

	WptBuilder nazev(String nazev);

	WptBuilder vyska(Vyska vyska);

	WptBuilder rucnePridany(boolean rucne);

	/** Přidá waypoint na konec kešoidu a do bagu a vrátí ho. Hlavní waypoint kešoidu nastavuje plugin sám. */
	Wpt hotovo();
}
