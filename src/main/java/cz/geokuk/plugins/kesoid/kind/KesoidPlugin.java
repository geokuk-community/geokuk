package cz.geokuk.plugins.kesoid.kind;

import java.util.List;
import java.util.Set;

import javax.swing.Icon;

import cz.geokuk.plugins.kesoid.Kepodr;
import cz.geokuk.plugins.kesoid.Kesoid;
import cz.geokuk.plugins.kesoid.Wpt;
import cz.geokuk.plugins.kesoid.detail.JKesoidDetail0;
import cz.geokuk.plugins.kesoid.sestaveni.KesoidyBuilder;
import cz.geokuk.plugins.kesoid.sestaveni.Nalez;

/**
 * Rozhraní, které musí implementovat každý kešoid plugin.
 * @author Martin
 *
 */
public interface KesoidPlugin {

	/**
	 * Procák pluginu pro jedno načtení.
	 *
	 * @param builder
	 *            sestavení kešoidů; waypointy z něj dostanou tento plugin
	 */
	public ZaznamProcak createProcak(GpxToWptContext ctx, KesoidyBuilder builder);

	/**
	 * Nález téhož kešoidu z prohrané kopie (duplicity v jiném zdroji). Výchozí: nic. Přikládá se podle jména prvního waypointu, plugin, který první waypoint
	 * přejmenovává, ho nedostane. Kešoidy převzaté ze zobrazeného bagu ho nedostanou.
	 */
	default void prijmiNalezDuplicity(final Kesoid kesoid, final Nalez nalez) {}

	public JKesoidDetail0 createDetail();


	public PopiskyDef getPopiskyDef(final Kepodr kepodr);

	public Set<Kepodr> getKepodrs();

	/**
	 * Přiřadí pluginu relativní pořadí. Podle pořadí pluginů se určuje:
	 *   - Pořadí načítání kešoidů, špatné pořadí může znehodnotit vyhodncení některých typů kešoidů. Například CGP musí být před waymarky.
	 *   - V gui se prvky příslušející pluginům zobrazují v tomto pořadí.
	 * @return
	 */
	public int getOrder();

	/**
	 * Krátký stav kešoidu do seznamů souvisejících (oddíl Souvisí v detailu keše), například „Mám“ u známky; null = jen ikona a název. Ve vlákně Swingu.
	 */
	default String popisStavu(final Kesoid kesoid) {
		return null;
	}

	/**
	 * Obrázek do bubliny waypointu na mapě; null = žádný nebo ještě není načtený. Volá se ve vlákně Swingu při každém pohybu myši, nesmí číst z disku.
	 *
	 * @param poNacteni
	 *            spustí se ve vlákně Swingu, až bude obrázek načtený
	 */
	default Icon obrazekBubliny(final Wpt wpt, final Runnable poNacteni) {
		return null;
	}

	/**
	 * Vlastní otevření kešoidu waypointu dvojklikem na mapě nebo Enterem u vybraného waypointu; null = plugin ho nemá a dvojklik otevře listing. Ve vlákně Swingu,
	 * nesmí číst z disku.
	 */
	default Runnable otevreni(final Wpt wpt) {
		return null;
	}

	/**
	 * Modely a služby pluginu, které program zaregistruje vedle pluginu (injekce, události). Vrací pokaždé tytéž instance. Testy bez programu je nevolají, plugin
	 * pak běží bez nich.
	 */
	default List<Object> singletony() {
		return List.of();
	}
}
