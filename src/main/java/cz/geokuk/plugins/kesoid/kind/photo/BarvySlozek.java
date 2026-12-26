package cz.geokuk.plugins.kesoid.kind.photo;

import java.io.File;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

import cz.geokuk.plugins.kesoid.*;
import cz.geokuk.plugins.kesoid.importek.ZdrojFotek;
import cz.geokuk.plugins.kesoid.mvc.KeskyNactenyEvent;
import cz.geokuk.plugins.kesoid.mvc.KesoidUmisteniSouboruChangedEvent;

/** Fotky z různých zdrojů fotek mají na mapě vzhled svého zdroje; bez zdrojů fotek mají různý vzhled fotky z různých složek. */
public class BarvySlozek {

	/** Vzhledy složek v pořadí; při víc složkách se opakují. */
	static final List<VzhledZdroje> PALETA = VzhledZdroje.PALETA;

	private List<ZdrojFotek> zdroje = List.of();
	private KesBag posledni;

	public void onEvent(final KeskyNactenyEvent event) {
		posledni = event.getVsechny();
		obarvi();
	}

	/** Změna vzhledu zdroje se projeví hned, bez nového načtení. */
	public void onEvent(final KesoidUmisteniSouboruChangedEvent event) {
		zdroje = event.getUmisteniSouboru().getZdrojeFotek();
		if (posledni != null) {
			obarvi();
		}
	}

	private void obarvi() {
		final List<Photo> fotky = fotky(posledni);
		final Function<Photo, VzhledZdroje> vzhledy = vzhledy(fotky, zdroje);
		for (final Photo fotka : fotky) {
			final VzhledZdroje vzhled = vzhledy.apply(fotka);
			if (!Objects.equals(vzhled, fotka.getVzhledSkupiny())) {
				fotka.setVzhledSkupiny(vzhled);
				fotka.getWpts().forEach(Wpt::invalidate);
			}
		}
	}

	/** Vzhled fotky: se zapnutým zdrojem fotek vzhled zdroje, do kterého fotka patří (fotka mimo zdroje vzhled nemá), jinak vzhled složky. */
	static Function<Photo, VzhledZdroje> vzhledy(final List<Photo> fotky, final List<ZdrojFotek> zdroje) {
		if (zdroje.stream().noneMatch(ZdrojFotek::jeZapnuty)) {
			final Map<String, VzhledZdroje> poSlozkach = prirad(fotky);
			return f -> poSlozkach.get(f.slozka());
		}
		return f -> {
			final ZdrojFotek zdroj = ZdrojFotek.zdrojFotky(zdroje, new File(f.getIdentifier()));
			return zdroj == null ? null : ZdrojFotek.vzhled(zdroje, zdroje.indexOf(zdroj));
		};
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
