package cz.geokuk.plugins.kesoid;

import java.util.Objects;

/**
 * Typ souvislosti mezi kešoidy. Definuje ho plugin jako konstantu, jádro konkrétní typy nezná. Souvislost má první a druhý konec; v detailu prvního konce jsou druhé
 * konce pod nadpisem {@code nadpisUPrvniho}, a naopak. Kešoid smí být prvním i druhým koncem libovolně mnoha souvislostí téhož typu (M:N).
 *
 * @param id
 *            jednoznačné označení s předponou pluginu („znamka.prodej“); diagnostika, testy, budoucí filtr
 * @param nadpisUPrvniho
 *            nadpis souvisejících v detailu prvního konce („Prodává“)
 * @param nadpisUDruheho
 *            nadpis souvisejících v detailu druhého konce („Prodává se v“)
 * @param serazena
 *            první konce u druhého konce mají pořadí z ohlášení (zastávky dobrodružství); jinak se řadí podle názvu
 */
public record TypSouvislosti(String id, String nadpisUPrvniho, String nadpisUDruheho, boolean serazena) {

	public TypSouvislosti {
		Objects.requireNonNull(id);
		Objects.requireNonNull(nadpisUPrvniho);
		Objects.requireNonNull(nadpisUDruheho);
	}
}
