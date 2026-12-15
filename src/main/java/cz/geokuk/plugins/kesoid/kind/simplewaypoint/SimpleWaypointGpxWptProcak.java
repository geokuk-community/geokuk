package cz.geokuk.plugins.kesoid.kind.simplewaypoint;

import java.util.Map;

import cz.geokuk.plugins.kesoid.importek.*;
import cz.geokuk.plugins.kesoid.kind.*;
import cz.geokuk.plugins.kesoid.sestaveni.BodZdroje;
import cz.geokuk.plugins.kesoid.sestaveni.KesoidyBuilder;
import cz.geokuk.util.procak.EProcakResult;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
public class SimpleWaypointGpxWptProcak implements ZaznamProcak {
	private static final String DEFAULT_SYM = "Waypoint";

	private final KesoidyBuilder builder;

	@Override
	public EProcakResult process(final Zaznam zaznam) {
		return switch (zaznam) {
		case GpxWpt gpxwpt -> zGpx(gpxwpt);
		case GeogetKes k -> obecny(k.bod(), k.url(), symTypu(k.typ()), k.uzivatelskeTagy());
		case GeogetWpt w -> obecny(w.bod(), null, w.typ() == null ? DEFAULT_SYM : w.typ(), Map.of());
		// typ O (Other) je i náhrada nerozpoznaného písmene, proto jako bez typu
		case GsakKes k -> obecny(k.bod(), k.url(), k.typUveden() ? symTypu(k.typ()) : DEFAULT_SYM, k.uzivatelskeTagy());
		case GsakWpt w -> obecny(w.bod(), null, w.typ() == null ? DEFAULT_SYM : w.typ(), Map.of());
		case OpensakKes k -> obecny(k.bod(), k.url(), symTypu(k.typ()), Map.of());
		case OpensakWpt w -> obecny(w.bod(), null, w.typ() == null ? DEFAULT_SYM : w.typ(), Map.of());
		case Fotka f -> zFotky(f);
		// Známky bez pluginu známek nemají být tisíce obecných waypointů, sbírka nemá polohu.
		case ZnamkaZFeedu z -> EProcakResult.DONE;
		case SouborSbirkyZnamek s -> EProcakResult.DONE;
		case ZnamkaZeSbirky z -> EProcakResult.DONE;
		};
	}

	/** Sym obecného waypointu z kešoidu databáze: typ kešoidu ze zdroje, nalezený i nenalezený stejně. */
	private static String symTypu(final String typ) {
		return typ == null || typ.trim().isEmpty() ? DEFAULT_SYM : typ.trim();
	}

	private EProcakResult obecny(final BodZdroje bod, final String url, final String sym, final Map<String, String> tagy) {
		final SimpleWaypoint simpleWaypoint = new SimpleWaypoint();
		simpleWaypoint.setIdentifier(bod.jmeno());
		simpleWaypoint.setUrl(url);
		builder.kesoid(simpleWaypoint, SimpleWaypointPlugin.SIMPLEWAYPOINT, bod)
				.sym(sym)
				.uzivatelskeTagy(tagy)
				.hotovo();
		return EProcakResult.DONE;
	}

	/** Fotku bere procák fotek; sem dojde, jen když plugin fotek chybí. Jméno waypointu je jméno souboru jako u fotky. */
	private EProcakResult zFotky(final Fotka fotka) {
		final SimpleWaypoint simpleWaypoint = new SimpleWaypoint();
		simpleWaypoint.setIdentifier(fotka.cesta());
		simpleWaypoint.setUrl(fotka.cesta());
		builder.kesoid(simpleWaypoint, SimpleWaypointPlugin.SIMPLEWAYPOINT, fotka.bod())
				.jmeno(fotka.jmenoSouboru())
				.sym(DEFAULT_SYM)
				.hotovo();
		return EProcakResult.DONE;
	}

	private EProcakResult zGpx(final GpxWpt gpxwpt) {
		createSimpleWaypoint(gpxwpt);
		return EProcakResult.DONE; // funguje jako výlevka, je jedno co poleme, ale musíme to už zpracovat
	}



	private void createSimpleWaypoint(final GpxWpt gpxwpt) {
		final SimpleWaypoint simpleWaypoint = new SimpleWaypoint();
		simpleWaypoint.setIdentifier(gpxwpt.name);
		simpleWaypoint.setUrl(gpxwpt.link.href);
		builder.kesoid(simpleWaypoint, SimpleWaypointPlugin.SIMPLEWAYPOINT, gpxwpt.bod())
				.sym(gpxwpt.sym == null ? DEFAULT_SYM : gpxwpt.sym)
				.uzivatelskeTagy(gpxwpt.gpxg.userTags)
				.hotovo();
	}



	@Override
	public void roundDone() {
	}


	@Override
	public void allDone() {
	}



}
