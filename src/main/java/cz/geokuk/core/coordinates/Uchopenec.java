package cz.geokuk.core.coordinates;

/**
 * Rozhraní pouze rozlišuje objekty se souřadnicemi, které se dají uchopit, a které ne
 */
public interface Uchopenec extends Mouable {

	/**
	 * Zda objekt pořád existuje. Odebraný objekt (třeba bod odebraný z cesty) už nesmí zůstat pozicí.
	 *
	 * @return true, dokud objekt existuje
	 */
	default boolean existuje() {
		return true;
	}
}
