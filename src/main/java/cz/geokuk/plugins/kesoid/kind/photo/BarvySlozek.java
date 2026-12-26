package cz.geokuk.plugins.kesoid.kind.photo;

import java.awt.Color;
import java.io.File;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

import cz.geokuk.plugins.kesoid.*;
import cz.geokuk.plugins.kesoid.importek.ZdrojFotek;
import cz.geokuk.plugins.kesoid.mvc.KeskyNactenyEvent;
import cz.geokuk.plugins.kesoid.mvc.KesoidUmisteniSouboruChangedEvent;

/** Fotky z různých zdrojů fotek mají na mapě barvu svého zdroje; bez zdrojů fotek mají různou barvu fotky z různých složek. */
public class BarvySlozek {

	/** Barvy rozlišitelné i při poruše barvocitu; při víc složkách se opakují. */
	static final List<Color> PALETA = List.of(new Color(0xE69F00), new Color(0x56B4E9), new Color(0x009E73), new Color(0xF0E442), new Color(0x0072B2), new Color(0xD55E00),
			new Color(0xCC79A7), new Color(0x7B3FA0));

	private List<ZdrojFotek> zdroje = List.of();
	private KesBag posledni;

	public void onEvent(final KeskyNactenyEvent event) {
		posledni = event.getVsechny();
		obarvi();
	}

	/** Změna barvy zdroje se projeví hned, bez nového načtení. */
	public void onEvent(final KesoidUmisteniSouboruChangedEvent event) {
		zdroje = event.getUmisteniSouboru().getZdrojeFotek();
		if (posledni != null) {
			obarvi();
		}
	}

	private void obarvi() {
		final List<Photo> fotky = fotky(posledni);
		final Function<Photo, Color> barvy = barvy(fotky, zdroje);
		for (final Photo fotka : fotky) {
			final Color barva = barvy.apply(fotka);
			if (!Objects.equals(barva, fotka.getBarvaSkupiny())) {
				fotka.setBarvaSkupiny(barva);
				fotka.getWpts().forEach(Wpt::invalidate);
			}
		}
	}

	/** Barva fotky: se zapnutým zdrojem fotek barva zdroje, do kterého fotka patří (fotka mimo zdroje barvu nemá), jinak barva složky. */
	static Function<Photo, Color> barvy(final List<Photo> fotky, final List<ZdrojFotek> zdroje) {
		if (zdroje.stream().noneMatch(ZdrojFotek::jeZapnuty)) {
			final Map<String, Color> poSlozkach = prirad(fotky);
			return f -> poSlozkach.get(f.slozka());
		}
		return f -> {
			final ZdrojFotek zdroj = ZdrojFotek.zdrojFotky(zdroje, new File(f.getIdentifier()));
			return zdroj == null ? null : ZdrojFotek.barva(zdroje, zdroje.indexOf(zdroj));
		};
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
