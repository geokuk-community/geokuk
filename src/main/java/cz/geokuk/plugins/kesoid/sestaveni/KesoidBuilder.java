package cz.geokuk.plugins.kesoid.sestaveni;

import java.util.Map;

import cz.geokuk.plugins.kesoid.Kepodr;
import cz.geokuk.plugins.kesoid.Kesoid;
import cz.geokuk.plugins.kesoid.Wpt.EZOrder;

/**
 * Rozestavěný kešoid. Údaje prvního waypointu se nastavují jen před {@link #hotovo()}, přídavné waypointy jen po něm, jinak {@link IllegalStateException}. Procák si
 * builder smí držet ve vlastní mapě a přidávat přes něj waypointy i ze záznamů z jiného zdroje a z dalšího kola.
 */
public interface KesoidBuilder<K extends Kesoid> {

	KesoidBuilder<K> sym(String sym);

	KesoidBuilder<K> zorder(EZOrder zorder);

	/** Jméno waypointu jiné než jméno bodu (identita zůstává), například číslo geodetického bodu. */
	KesoidBuilder<K> jmeno(String jmeno);

	KesoidBuilder<K> nazev(String nazev);

	KesoidBuilder<K> vyska(Vyska vyska);

	/** Uživatelské alely z tagů zdroje: gen → alela. Neznámé alely se vynechají. */
	KesoidBuilder<K> uzivatelskeTagy(Map<String, String> genNaAlelu);

	/** Vyrobí první waypoint, přidá ho do kešoidu a kešoid do bagu. */
	void hotovo();

	/** Instance kešoidu. Data svého druhu smí plugin měnit do konce sestavení. */
	K kesoid();

	/** Začne přídavný waypoint, který se přidá na konec kešoidu. Jen po {@link #hotovo()}. */
	WptBuilder waypoint(Kepodr kepodr, BodZdroje bod);
}
