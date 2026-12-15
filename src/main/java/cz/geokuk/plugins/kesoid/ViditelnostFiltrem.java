package cz.geokuk.plugins.kesoid;

import java.util.function.Predicate;

import cz.geokuk.core.coordinates.Mou;
import cz.geokuk.util.index2d.BoundingRect;
import cz.geokuk.util.index2d.Indexator;

/**
 * Zda kešoid prošel filtrem: některý jeho waypoint je v indexu filtrovaného bagu (filtr smí hlavní waypoint vynechat a ostatní nechat). Dotaz na jeden bod
 * indexu za waypoint, volá se jen pro desítky souvisejících kešoidů. Přechod na kešoid (a kroužek pod myší) míří na hlavní waypoint, u kešoidu viditelného jen
 * přes vedlejší waypoint tedy na místo, kde ikona být nemusí. Jen ve vlákně Swingu.
 */
public final class ViditelnostFiltrem implements Predicate<Kesoid> {

	private Indexator<Wpt> indexator;

	/** Index filtrovaného bagu z {@code KeskyVyfiltrovanyEvent}. */
	public void nastav(final Indexator<Wpt> indexator) {
		this.indexator = indexator;
	}

	/** Před prvním filtrováním (bez indexu) není nic skryté. */
	public boolean viditelny(final Kesoid k) {
		if (indexator == null) {
			return true;
		}
		for (final Wpt w : k.getWpts()) {
			if (w.hasEmptyCoords()) {
				continue;
			}
			final Mou m = w.getMou();
			if (indexator.bound(new BoundingRect(m.xx, m.yy, m.xx + 1, m.yy + 1)).stream().anyMatch(x -> x == w)) {
				return true;
			}
		}
		return false;
	}

	@Override
	public boolean test(final Kesoid k) {
		return viditelny(k);
	}
}
