package cz.geokuk.plugins.kesoid.kind.simplewaypoint;

import cz.geokuk.plugins.kesoid.importek.GpxWpt;
import cz.geokuk.plugins.kesoid.importek.Zaznam;
import cz.geokuk.plugins.kesoid.kind.*;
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
		};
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
