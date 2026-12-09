package cz.geokuk.plugins.kesoid.kind.munzee;

import cz.geokuk.plugins.kesoid.EKesVztah;
import cz.geokuk.plugins.kesoid.importek.GpxWpt;
import cz.geokuk.plugins.kesoid.importek.Zaznam;
import cz.geokuk.plugins.kesoid.kind.*;
import cz.geokuk.plugins.kesoid.sestaveni.KesoidyBuilder;
import cz.geokuk.util.procak.EProcakResult;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
public class MunzeeGpxWptProcak implements ZaznamProcak {
	private static final String MZ = "MZ";
	private static final String MU = "MU";

	private static final String GEOCACHE = "Geocache";
	private static final String GEOCACHE_FOUND = "Geocache Found";

	private final GpxToWptContext ctx;
	private final KesoidyBuilder builder;


	@Override
	public EProcakResult process(final Zaznam zaznam) {
		return switch (zaznam) {
		case GpxWpt gpxwpt -> zGpx(gpxwpt);
		};
	}

	private EProcakResult zGpx(final GpxWpt gpxwpt) {
		if (isMunzee(gpxwpt)) {
			createMunzee(gpxwpt);
			return EProcakResult.DONE;
		} else {
			return EProcakResult.NEVER;
		}

	}

	private boolean isMunzee(final GpxWpt gpxWpt) {
		return (gpxWpt.name.startsWith(MZ) || gpxWpt.name.startsWith(MU)) && (GEOCACHE.equals(gpxWpt.sym) || GEOCACHE_FOUND.equals(gpxWpt.sym));
	}



	private void createMunzee(final GpxWpt gpxwpt) {
		final Munzee mz = new Munzee();
		mz.setIdentifier(gpxwpt.name);
		if (ctx.getGccomNick().name.equals(gpxwpt.groundspeak.placedBy)) {
			mz.setVztahx(EKesVztah.OWN);
		} else if (GEOCACHE_FOUND.equals(gpxwpt.sym)) {
			mz.setVztahx(EKesVztah.FOUND);
		} else {
			mz.setVztahx(EKesVztah.NORMAL);
		}
		mz.setUrl(gpxwpt.link.href);
		mz.setAuthor(gpxwpt.groundspeak.placedBy);
		mz.setHidden(gpxwpt.time);

		final String sym = odstranNadbytecneMezery(gpxwpt.groundspeak.type);
		builder.kesoid(mz, MunzeePlugin.MUNZEE, gpxwpt.bod())
				.nazev(gpxwpt.groundspeak.name)
				.sym(gpxwpt.name.startsWith(MZ) ? "MZ " + sym : sym)
				.uzivatelskeTagy(gpxwpt.gpxg.userTags)
				.hotovo();
	}


	/**
	 * @param s
	 * @return
	 */
	private String odstranNadbytecneMezery(final String s) {
		return s == null ? null : s.replaceAll(" +", " ");
	}


	@Override
	public void roundDone() {
		// TODO Auto-generated method stub

	}

	@Override
	public void allDone() {
		// TODO Auto-generated method stub

	}



}
