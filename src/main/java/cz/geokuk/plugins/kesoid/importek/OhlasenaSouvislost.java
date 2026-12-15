package cz.geokuk.plugins.kesoid.importek;

import cz.geokuk.plugins.kesoid.Kesoid;
import cz.geokuk.plugins.kesoid.TypSouvislosti;
import cz.geokuk.plugins.kesoid.sestaveni.Zdroj;

/**
 * Souvislost, jak ji ohlásil procák: kešoid je první konec, druhý je zatím jen kód. Vyřeší ji {@link SestaveniSouvislosti} proti celému bagu.
 *
 * @param zdroj
 *            zdroj záznamu, ze kterého souvislost plyne; null jen v testech sestavení
 */
record OhlasenaSouvislost(TypSouvislosti typ, Kesoid prvni, String kodDruheho, int poradi, Zdroj zdroj) {}
