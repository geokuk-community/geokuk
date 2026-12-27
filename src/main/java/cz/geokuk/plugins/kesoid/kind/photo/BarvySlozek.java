package cz.geokuk.plugins.kesoid.kind.photo;

import java.util.*;
import java.util.stream.Collectors;

import cz.geokuk.plugins.kesoid.*;
import cz.geokuk.plugins.kesoid.mvc.KeskyNactenyEvent;

/** Fotky z různých složek mají na mapě různý vzhled (barvu ikony, v režimu teček barvu nebo vlajku čtverečku). */
public class BarvySlozek {

	/** Vzhledy složek v pořadí; při víc složkách se opakují. */
	static final List<VzhledZdroje> PALETA = VzhledZdroje.PALETA;

	public void onEvent(final KeskyNactenyEvent event) {
		final List<Photo> fotky = fotky(event.getVsechny());
		final Map<String, VzhledZdroje> vzhledy = prirad(fotky);
		for (final Photo fotka : fotky) {
			final VzhledZdroje vzhled = vzhledy.get(fotka.slozka());
			if (!Objects.equals(vzhled, fotka.getVzhledSkupiny())) {
				fotka.setVzhledSkupiny(vzhled);
				fotka.getWpts().forEach(Wpt::invalidate);
			}
		}
	}

	static List<Photo> fotky(final KesBag bag) {
		return bag.getKesoidy().stream().filter(Photo.class::isInstance).map(Photo.class::cast).collect(Collectors.toList());
	}

	/** Vzhledy složek, ve kterých přímo leží fotky; jediná složka vlastní vzhled nemá. */
	static Map<String, VzhledZdroje> prirad(final Collection<Photo> fotky) {
		final Set<String> slozky = fotky.stream().map(Photo::slozka).collect(Collectors.toCollection(TreeSet::new));
		if (slozky.size() < 2) {
			return Map.of();
		}
		final Map<String, VzhledZdroje> barvy = new HashMap<>();
		for (final String slozka : slozky) {
			barvy.put(slozka, PALETA.get(barvy.size() % PALETA.size()));
		}
		return barvy;
	}
}
