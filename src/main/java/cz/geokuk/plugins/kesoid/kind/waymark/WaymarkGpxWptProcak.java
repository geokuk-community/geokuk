package cz.geokuk.plugins.kesoid.kind.waymark;

import java.util.Map;

import cz.geokuk.plugins.kesoid.EKesVztah;
import cz.geokuk.plugins.kesoid.importek.*;
import cz.geokuk.plugins.kesoid.kind.*;
import cz.geokuk.plugins.kesoid.sestaveni.BodZdroje;
import cz.geokuk.plugins.kesoid.sestaveni.KesoidyBuilder;
import cz.geokuk.util.procak.EProcakResult;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
public class WaymarkGpxWptProcak implements ZaznamProcak {
	private static final String WAYMARK = "Waymark";
	private static final String WM = "WM";

	private static final String GEOCACHE = "Geocache";
	private static final String GEOCACHE_FOUND = "Geocache Found";

	private final GpxToWptContext ctx;
	private final KesoidyBuilder builder;


	@Override
	public EProcakResult process(final Zaznam zaznam) {
		return switch (zaznam) {
		case GpxWpt gpxwpt -> zGpx(gpxwpt);
		case GeogetKes k when WM.equals(k.prefix()) -> zGeogetu(k);
		case GsakKes k when WM.equals(k.prefix()) -> zDatabaze(k.bod(), k.zalozil(), k.url(), k.zalozeno(), k.nazev(), k.typ(), k.uzivatelskeTagy());
		case OpensakKes k when WM.equals(k.prefix()) -> zDatabaze(k.bod(), k.zalozil(), k.url(), k.zalozeno(), k.nazev(), k.typ(), Map.of());
		default -> EProcakResult.NEVER;
		};
	}

	/** Waymark z databáze GSAKu nebo OpenSAKu, nalezený i nenalezený stejně; kategorii GSAK nezná. */
	private EProcakResult zDatabaze(final BodZdroje bod, final String zalozil, final String url, final String zalozeno, final String nazev, final String typ,
			final Map<String, String> tagy) {
		final Waymark wm = new Waymark();
		wm.setIdentifier(bod.jmeno());
		wm.setVztahx(ctx.getGccomNick().name.equals(zalozil) ? EKesVztah.OWN : EKesVztah.NORMAL);
		wm.setUrl(url);
		wm.setAuthor(zalozil);
		wm.setHidden(zalozeno);
		builder.kesoid(wm, WaymarkPlugin.WAYMARK, bod)
				.nazev(nazev)
				.sym(odstranNadbytecneMezery(typ))
				.uzivatelskeTagy(tagy)
				.hotovo();
		return EProcakResult.DONE;
	}

	/** Waymark z databáze GeoGetu má stejné údaje nalezený i nenalezený. */
	private EProcakResult zGeogetu(final GeogetKes k) {
		final Waymark wm = new Waymark();
		wm.setIdentifier(k.bod().jmeno());
		wm.setVztahx(ctx.getGccomNick().name.equals(k.autor()) ? EKesVztah.OWN : EKesVztah.NORMAL);
		wm.setUrl(k.url());
		wm.setAuthor(k.autor());
		wm.setHidden(k.datumZalozeni());
		builder.kesoid(wm, WaymarkPlugin.WAYMARK, k.bod())
				.nazev(k.nazev())
				.sym(odstranNadbytecneMezery(k.typ()))
				.uzivatelskeTagy(k.uzivatelskeTagy())
				.hotovo();
		return EProcakResult.DONE;
	}

	private EProcakResult zGpx(final GpxWpt gpxwpt) {

		if (isWaymarkNormal(gpxwpt)) {
			createWaymarkNormal(gpxwpt);
		} else if (isWaymarkGeoget(gpxwpt)) {
			createWaymarkGeoget(gpxwpt);
		} else {
			return EProcakResult.NEVER;
		}
		return EProcakResult.DONE;
	}


	@Override
	public void roundDone() {
	}

	private boolean isWaymarkNormal(final GpxWpt gpxWpt) {
		return WAYMARK.equals(gpxWpt.sym) && gpxWpt.name.startsWith(WM);
	}

	private boolean isWaymarkGeoget(final GpxWpt gpxWpt) {
		return gpxWpt.name.startsWith(WM) && (GEOCACHE.equals(gpxWpt.sym) || GEOCACHE_FOUND.equals(gpxWpt.sym));
	}


	private void createWaymarkGeoget(final GpxWpt gpxwpt) {
		final Waymark wm = new Waymark();
		wm.setIdentifier(gpxwpt.name);
		if (ctx.getGccomNick().name.equals(gpxwpt.groundspeak.placedBy)) {
			wm.setVztahx(EKesVztah.OWN);
		} else {
			wm.setVztahx(EKesVztah.NORMAL);
		}
		wm.setUrl(gpxwpt.link.href);
		wm.setAuthor(gpxwpt.groundspeak.placedBy);
		wm.setHidden(gpxwpt.time);

		builder.kesoid(wm, WaymarkPlugin.WAYMARK, gpxwpt.bod())
				.nazev(gpxwpt.groundspeak.name)
				.sym(odstranNadbytecneMezery(gpxwpt.groundspeak.type))
				.uzivatelskeTagy(gpxwpt.gpxg.userTags)
				.hotovo();
	}

	private void createWaymarkNormal(final GpxWpt gpxwpt) {
		final Waymark wm = new Waymark();
		wm.setIdentifier(gpxwpt.name);
		if (gpxwpt.groundspeak != null) {
			if (ctx.getGccomNick().name.equals(gpxwpt.groundspeak.placedBy)) {
				wm.setVztahx(EKesVztah.OWN);
			} else {
				wm.setVztahx(EKesVztah.NORMAL);
			}
			wm.setAuthor(gpxwpt.groundspeak.placedBy);
		} else {
			wm.setVztahx(EKesVztah.NORMAL);
		}
		wm.setUrl(gpxwpt.link.href);

		builder.kesoid(wm, WaymarkPlugin.WAYMARK, gpxwpt.bod())
				.nazev(gpxwpt.link.text)
				.sym(odstranNadbytecneMezery(gpxwpt.type))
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
	public void allDone() {
		// TODO Auto-generated method stub

	}

}
