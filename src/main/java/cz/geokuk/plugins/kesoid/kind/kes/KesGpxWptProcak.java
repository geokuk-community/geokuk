package cz.geokuk.plugins.kesoid.kind.kes;

import java.util.HashMap;
import java.util.Map;

import cz.geokuk.plugins.kesoid.*;
import cz.geokuk.plugins.kesoid.Wpt.EZOrder;
import cz.geokuk.plugins.kesoid.importek.GpxWpt;
import cz.geokuk.plugins.kesoid.importek.Zaznam;
import cz.geokuk.plugins.kesoid.kind.*;
import cz.geokuk.plugins.kesoid.sestaveni.BodZdroje;
import cz.geokuk.plugins.kesoid.sestaveni.KesoidBuilder;
import cz.geokuk.plugins.kesoid.sestaveni.KesoidyBuilder;
import cz.geokuk.util.procak.EProcakResult;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@RequiredArgsConstructor
public class KesGpxWptProcak implements ZaznamProcak {


	private static final String GC = "GC";
	static final String GEOCACHE = "Geocache";
	static final String GEOCACHE_FOUND = "Geocache Found";
	private static final String DEFAULT_SYM = "Waypoint";

	private final GpxToWptContext ctx;
	private final KesoidyBuilder builder;

	/** Zde shromažďujeme stvořené keše */
	private final Map<String, KesoidBuilder<Kes>> resultKesoidsByName = new HashMap<>();
	private boolean druheKolo;

	@Override
	public EProcakResult process(final Zaznam zaznam) {
		return switch (zaznam) {
		case GpxWpt g when isGeocache(g) -> zGpx(g);
		// TODO dodatečné waypointy též pro waymarky
		case GpxWpt g -> pridejWaypoint(potentialGcCode(g), g.bod(), g.sym == null ? DEFAULT_SYM : g.sym, (g.gpxg.flag & 1) == 0);
		};
	}

	private EProcakResult zGpx(final GpxWpt gpxwpt) {
		resultKesoidsByName.put(gpxwpt.name, createKes(gpxwpt));
		return EProcakResult.DONE;
	}

	/** Připojí přídavný waypoint ke keši z vlastní mapy; když tam keš zatím není, v dalším kole znovu, pak už ne. */
	private EProcakResult pridejWaypoint(final String kodKese, final BodZdroje bod, final String sym, final boolean rucnePridany) {
		// TODO přísnější test na to, co může být additional waypoint
		final KesoidBuilder<Kes> kb = resultKesoidsByName.get(kodKese);
		if (kb == null) {
			return druheKolo ? EProcakResult.NEVER // když to neumíme teď, nebudeme to umět nikdy
					: EProcakResult.NEXT_ROUND; // teď to neumíme spárovat
		}
		final boolean finalka = EKesWptType.decode(sym) == EKesWptType.FINAL_LOCATION;
		final Kes kes = kb.kesoid();
		if (finalka && Wpt.TRADITIONAL_CACHE.equals(kes.getFirstWpt().getSym()) && Math.abs(kes.getFirstWpt().lat - bod.wgs().lat) < 0.001
				&& Math.abs(kes.getFirstWpt().lon - bod.wgs().lon) < 0.001) {
			log.debug("Vypouštíme finální waypointy tradičních keší na úvodních souřadnicích: {} {} {} {} {}", kes.getNazev(), kes.getFirstWpt().lat, bod.wgs().lat,
					kes.getFirstWpt().lon, bod.wgs().lon);
			return EProcakResult.DONE;
		}
		final Wpt wpt = kb.waypoint(KesPlugin.KESADWPT, bod)
				.sym(sym)
				.rucnePridany(rucnePridany)
				.zorder(finalka ? EZOrder.FINAL : EZOrder.KESWPT)
				.hotovo();
		if (finalka) {
			kes.setMainWpt(wpt);
		}
		return EProcakResult.DONE;
	}

	/**
	 * Vyrobí kód odtržením prvních dvou znaků a přidání GC.
	 * @param gpxwpt
	 * @return
	 */
	private String potentialGcCode(final GpxWpt gpxwpt) {
		return "GC" + gpxwpt.name.substring(Math.min(2,  gpxwpt.name.length()));
	}


	@Override
	public void roundDone() {
		druheKolo = true;
	}

	private boolean isGeocache(final GpxWpt gpxWpt) {
		// TODO: Je špatné rozpoznávat geokeše podle prefixu GC - jsou systémy (Geocaching.su, OpenCaching, ...) které tento prefix nemají a přitom to jsou keše! [2016-04-09, Bohusz]
		return (GEOCACHE.equals(gpxWpt.sym) || GEOCACHE_FOUND.equals(gpxWpt.sym)) && gpxWpt.groundspeak != null && gpxWpt.name.startsWith(GC);
	}

	private KesoidBuilder<Kes> createKes(final GpxWpt gpxwpt) {
		final Kes kes = new Kes();
		kes.setIdentifier(gpxwpt.name);
		kes.setAuthor(gpxwpt.groundspeak.placedBy);
		kes.setHidden(gpxwpt.time);
		kes.setHint(gpxwpt.groundspeak.encodedHints);
		kes.setHintZDatabaze(gpxwpt.groundspeak.hintZDatabaze);

		kes.setTerrain(EKesDiffTerRating.parse(gpxwpt.groundspeak.terrain));
		kes.setDifficulty(EKesDiffTerRating.parse(gpxwpt.groundspeak.difficulty));
		kes.setSize(EKesSize.decode(gpxwpt.groundspeak.container));
		kes.setStatus(urciStatus(gpxwpt.groundspeak.archived, gpxwpt.groundspeak.availaible));
		kes.setVztahx(urciVztah(gpxwpt));
		kes.setUrl(gpxwpt.link.href);

		kes.setHodnoceni(gpxwpt.gpxg.hodnoceni);
		kes.setHodnoceniPocet(gpxwpt.gpxg.hodnoceniPocet);
		kes.setZnamka(gpxwpt.gpxg.znamka);
		kes.setBestOf(gpxwpt.gpxg.bestOf);
		kes.setFavorit(gpxwpt.gpxg.favorites);
		kes.setFoundTime(gpxwpt.gpxg.found);

		final KesoidBuilder<Kes> kb = builder.kesoid(kes, KesPlugin.KES, gpxwpt.bod())
				.sym(gpxwpt.groundspeak.type)
				.nazev(gpxwpt.groundspeak.name != null ? gpxwpt.groundspeak.name : gpxwpt.name) // název hlavního waypointu shodný s názvem keše
				.zorder(EZOrder.FIRST)
				.uzivatelskeTagy(gpxwpt.gpxg.userTags);
		kb.hotovo();
		return kb;
	}

	private EKesVztah urciVztah(final GpxWpt gpxwpt) {
		if (ctx.getGccomNick().name.equals(gpxwpt.groundspeak.owner)) {
			return EKesVztah.OWN;
		}
		if (ctx.getGccomNick().id == gpxwpt.groundspeak.ownerid) {
			return EKesVztah.OWN;
		}
		if (ctx.getGccomNick().name.equals(gpxwpt.groundspeak.placedBy)) {
			return EKesVztah.OWN;
		} else if (GEOCACHE_FOUND.equals(gpxwpt.sym)) {
			return EKesVztah.FOUND;
		} else {
			return EKesVztah.NORMAL;
		}
	}

	private EKesStatus urciStatus(final boolean archived, final boolean availaible) {
		if (archived) {
			return EKesStatus.ARCHIVED;
		} else if (!availaible) {
			return EKesStatus.DISABLED;
		} else {
			return EKesStatus.ACTIVE;
		}
	}

	@Override
	public void allDone() {
		// TODO Auto-generated method stub

	}


}
