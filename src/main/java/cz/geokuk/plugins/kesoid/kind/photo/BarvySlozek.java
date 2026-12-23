package cz.geokuk.plugins.kesoid.kind.photo;

import java.awt.Color;
import java.util.*;
import java.util.stream.Collectors;

import cz.geokuk.plugins.kesoid.*;
import cz.geokuk.plugins.kesoid.mvc.KeskyNactenyEvent;

/** Fotky z různých složek mají na mapě různou barvu ikony. */
public class BarvySlozek {

	/** Barvy rozlišitelné i při poruše barvocitu; při víc složkách se opakují. */
	static final List<Color> PALETA = List.of(new Color(0xE69F00), new Color(0x56B4E9), new Color(0x009E73), new Color(0xF0E442), new Color(0x0072B2), new Color(0xD55E00),
			new Color(0xCC79A7), new Color(0x7B3FA0));

	public void onEvent(final KeskyNactenyEvent event) {
		final List<Photo> fotky = fotky(event.getVsechny());
		final Map<String, Color> barvy = prirad(fotky);
		for (final Photo fotka : fotky) {
			final Color barva = barvy.get(fotka.slozka());
			if (!Objects.equals(barva, fotka.getBarvaSkupiny())) {
				fotka.setBarvaSkupiny(barva);
				fotka.getWpts().forEach(Wpt::invalidate);
			}
		}
	}

	static List<Photo> fotky(final KesBag bag) {
		return bag.getKesoidy().stream().filter(Photo.class::isInstance).map(Photo.class::cast).collect(Collectors.toList());
	}

	/** Barvy složek, ve kterých přímo leží fotky; jediná složka barvu nemá. */
	static Map<String, Color> prirad(final Collection<Photo> fotky) {
		final Set<String> slozky = fotky.stream().map(Photo::slozka).collect(Collectors.toCollection(TreeSet::new));
		if (slozky.size() < 2) {
			return Map.of();
		}
		final Map<String, Color> barvy = new HashMap<>();
		for (final String slozka : slozky) {
			barvy.put(slozka, PALETA.get(barvy.size() % PALETA.size()));
		}
		return barvy;
	}
}
