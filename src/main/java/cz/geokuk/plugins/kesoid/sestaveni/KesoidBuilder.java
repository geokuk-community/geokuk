package cz.geokuk.plugins.kesoid.sestaveni;

import java.util.Map;

import cz.geokuk.plugins.kesoid.Kepodr;
import cz.geokuk.plugins.kesoid.Kesoid;
import cz.geokuk.plugins.kesoid.TypSouvislosti;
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

	/**
	 * Ohlásí souvislost: tento kešoid je první konec, druhý se najde podle identifikátoru ({@link Kesoid#getIdentifier()}) až po načtení všech zdrojů a nálezech
	 * duplicit, a při každém dalším načtení znovu, i když se jeho zdroj čte a zdroj ohlášení se převezme z minula. Druhý kešoid smí být z jiného zdroje i pluginu; když
	 * neexistuje, souvislost nevznikne. Smí se volat před i po {@link #hotovo()}, opakovaně i v dalším kole a v {@code allDone}; bez {@link #hotovo()} se ohlášení
	 * zahodí. Ohlášení nepřidává žádný klíč vazby zdrojů.
	 *
	 * <p>
	 * Souvislost smí záviset jen na záznamech zdroje {@code zdroj} (a na tom, zda druhý kešoid existuje). Když plyne ze záznamu jiného zdroje, než ze kterého je první
	 * bod tohoto kešoidu, musí plugin oba zdroje svázat sám: {@link KesoidyBuilder#vazba(Zdroj, String)} se stejným klíčem při <b>prvním</b> {@code process} záznamu
	 * prvního bodu i záznamu, ze kterého souvislost plyne, ještě než záznam odloží do dalšího kola (vzor: geodetický bod a waymark v {@code CgpGpxWptProcak}). Jinak by se
	 * po změně zdroje prvního bodu převzaté ohlášení vztahovalo ke starému objektu kešoidu a souvislost by zmizela.
	 *
	 * <p>
	 * Známé omezení: plyne-li souvislost ze zdroje D a první bod kešoidu je ze zdroje A, souvislost se ztratí, dokud je jeden z nich zamčený jiným programem a druhý se
	 * čte znovu. Zamčený zdroj se převezme ze zobrazeného bagu bez procáků: zamčený A dá starý objekt kešoidu, ke kterému procák při čtení D nemá builder; zamčený D dá
	 * převzaté ohlášení ke starému objektu kešoidu, který znovu přečtený A nahradil. Po uvolnění zámku se souvislost vrátí. Stejné omezení mají přídavné waypointy
	 * z jiného zdroje u keše ze zamčené databáze.
	 *
	 * @param typ
	 *            typ souvislosti, konstanta pluginu
	 * @param kodDruheho
	 *            identifikátor druhého kešoidu, ne null
	 * @param poradi
	 *            pořadí tohoto kešoidu mezi prvními konci téhož druhého (seřazený typ, jinak 0)
	 * @param zdroj
	 *            zdroj záznamu, ze kterého souvislost plyne; s ním se ohlášení uloží a příště převezme
	 * @throws IllegalArgumentException
	 *             typ, kód druhého nebo zdroj je null (bez zdroje by se souvislost po přenačtení tiše ztratila)
	 */
	KesoidBuilder<K> souvisi(TypSouvislosti typ, String kodDruheho, int poradi, Zdroj zdroj);

	/** {@link #souvisi(TypSouvislosti, String, int, Zdroj)} s pořadím 0. */
	default KesoidBuilder<K> souvisi(final TypSouvislosti typ, final String kodDruheho, final Zdroj zdroj) {
		return souvisi(typ, kodDruheho, 0, zdroj);
	}

	/** Začne přídavný waypoint, který se přidá na konec kešoidu. Jen po {@link #hotovo()}. */
	WptBuilder waypoint(Kepodr kepodr, BodZdroje bod);
}
