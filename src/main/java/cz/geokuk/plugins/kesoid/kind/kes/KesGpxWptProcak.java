package cz.geokuk.plugins.kesoid.kind.kes;

import java.util.HashMap;
import java.util.Map;

import cz.geokuk.plugins.kesoid.*;
import cz.geokuk.plugins.kesoid.Wpt.EZOrder;
import cz.geokuk.plugins.kesoid.importek.*;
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
		case GeogetKes k when GC.equals(k.prefix()) -> zGeogetu(k);
		case GeogetKes k -> EProcakResult.NEVER; // kešoid mimo GC není waypoint keše GC se stejnou příponou
		// GeoGet u přídavných waypointů příznak ručního přidání nemá, bere se jako u GPX bez rozšíření GeoGetu
		case GeogetWpt w -> pridejWaypoint(w.kodKese(), w.bod(), w.typ() == null ? DEFAULT_SYM : w.typ(), true);
		// keš je záznam s kódem GC jakéhokoli typu, nalezený i nenalezený
		case GsakKes k when GC.equals(k.prefix()) -> zGsaku(k);
		case GsakKes k -> EProcakResult.NEVER;
		case GsakWpt w -> pridejWaypoint(w.kodKese(), w.bod(), w.typ() == null ? DEFAULT_SYM : w.typ(), true);
		case OpensakKes k when GC.equals(k.prefix()) -> zOpensaku(k);
		case OpensakKes k -> EProcakResult.NEVER;
		case OpensakWpt w -> pridejWaypoint(w.kodKese(), w.bod(), w.typ() == null ? DEFAULT_SYM : w.typ(), true);
		case Fotka f -> EProcakResult.NEVER;
		case ZnamkaZFeedu z -> EProcakResult.NEVER;
		case SouborSbirkyZnamek s -> EProcakResult.NEVER;
		case ZnamkaZeSbirky z -> EProcakResult.NEVER;
		};
	}

	private EProcakResult zOpensaku(final OpensakKes k) {
		final Kes kes = new Kes();
		kes.setIdentifier(k.bod().jmeno());
		kes.setAuthor(k.zalozil());
		kes.setHidden(k.zalozeno());
		kes.setHintZDatabaze(k.dotahovac());
		kes.setTerrain(EKesDiffTerRating.parse(k.teren()));
		kes.setDifficulty(EKesDiffTerRating.parse(k.obtiznost()));
		kes.setSize(EKesSize.decode(k.velikost()));
		kes.setStatus(urciStatus(k.archivovana(), k.dostupna()));
		kes.setVztahx(urciVztah(k.vlastnik(), k.idVlastnika(), k.zalozil(), k.nalezena()));
		kes.setUrl(k.url());
		kes.setHodnoceni(Gpxg.NEUVEDENO);
		kes.setHodnoceniPocet(Gpxg.NEUVEDENO);
		kes.setZnamka(Gpxg.NEUVEDENO);
		kes.setBestOf(Gpxg.NEUVEDENO);
		kes.setFavorit(k.favority());
		kes.setFoundTime(k.nalezeno());
		resultKesoidsByName.put(k.bod().jmeno(), hotovaKes(kes, k.bod(), k.typ(), k.nazev() != null ? k.nazev() : k.bod().jmeno(), Map.of()));
		return EProcakResult.DONE;
	}

	private EProcakResult zGsaku(final GsakKes k) {
		final Kes kes = new Kes();
		kes.setIdentifier(k.bod().jmeno());
		kes.setAuthor(k.zalozil());
		kes.setHidden(k.zalozeno());
		kes.setHintZDatabaze(k.dotahovac());
		kes.setTerrain(EKesDiffTerRating.parse(k.teren()));
		kes.setDifficulty(EKesDiffTerRating.parse(k.obtiznost()));
		kes.setSize(EKesSize.decode(k.velikost()));
		kes.setStatus(urciStatus(k.archivovana(), k.dostupna()));
		kes.setVztahx(urciVztah(k.vlastnik(), k.idVlastnika(), k.zalozil(), k.bod().nalez() != null));
		kes.setUrl(k.url());
		kes.setHodnoceni(Gpxg.NEUVEDENO);
		kes.setHodnoceniPocet(Gpxg.NEUVEDENO);
		kes.setZnamka(Gpxg.NEUVEDENO);
		kes.setBestOf(Gpxg.NEUVEDENO);
		kes.setFavorit(k.favority());
		kes.setFoundTime(k.nalezeno());
		resultKesoidsByName.put(k.bod().jmeno(), hotovaKes(kes, k.bod(), k.typ(), k.nazev() != null ? k.nazev() : k.bod().jmeno(), k.uzivatelskeTagy()));
		return EProcakResult.DONE;
	}

	private EProcakResult zGeogetu(final GeogetKes k) {
		final Kes kes = new Kes();
		kes.setIdentifier(k.bod().jmeno());
		kes.setAuthor(k.autor());
		kes.setHidden(k.datumZalozeni());
		kes.setHintZDatabaze(k.dotahovac());
		kes.setTerrain(EKesDiffTerRating.parse(k.teren()));
		kes.setDifficulty(EKesDiffTerRating.parse(k.obtiznost()));
		kes.setSize(EKesSize.decode(k.velikost()));
		kes.setStatus(urciStatus(k.archivovana(), k.dostupna()));
		kes.setVztahx(urciVztah(k.autor(), k.idVlastnika(), k.autor(), k.bod().nalez() != null));
		kes.setUrl(k.url());
		kes.setHodnoceni(k.hodnoceni());
		kes.setHodnoceniPocet(k.hodnoceniPocet());
		kes.setZnamka(k.znamka());
		kes.setBestOf(k.bestOf());
		kes.setFavorit(k.favority());
		kes.setFoundTime(k.bod().nalez() == null ? null : k.bod().nalez().zapis());
		resultKesoidsByName.put(k.bod().jmeno(), hotovaKes(kes, k.bod(), k.typ(), k.nazev() != null ? k.nazev() : k.bod().jmeno(), k.uzivatelskeTagy()));
		return EProcakResult.DONE;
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

		kes.setTerrain(EKesDiffTerRating.parse(gpxwpt.groundspeak.terrain));
		kes.setDifficulty(EKesDiffTerRating.parse(gpxwpt.groundspeak.difficulty));
		kes.setSize(EKesSize.decode(gpxwpt.groundspeak.container));
		kes.setStatus(urciStatus(gpxwpt.groundspeak.archived, gpxwpt.groundspeak.availaible));
		kes.setVztahx(urciVztah(gpxwpt.groundspeak.owner, gpxwpt.groundspeak.ownerid, gpxwpt.groundspeak.placedBy, GEOCACHE_FOUND.equals(gpxwpt.sym)));
		kes.setUrl(gpxwpt.link.href);

		kes.setHodnoceni(gpxwpt.gpxg.hodnoceni);
		kes.setHodnoceniPocet(gpxwpt.gpxg.hodnoceniPocet);
		kes.setZnamka(gpxwpt.gpxg.znamka);
		kes.setBestOf(gpxwpt.gpxg.bestOf);
		kes.setFavorit(gpxwpt.gpxg.favorites);
		kes.setFoundTime(gpxwpt.datumNalezu());

		return hotovaKes(kes, gpxwpt.bod(), gpxwpt.groundspeak.type, gpxwpt.groundspeak.name != null ? gpxwpt.groundspeak.name : gpxwpt.name, gpxwpt.gpxg.userTags);
	}

	/** Hlavní waypoint keše; název je shodný s názvem keše. */
	private KesoidBuilder<Kes> hotovaKes(final Kes kes, final BodZdroje bod, final String sym, final String nazev, final Map<String, String> tagy) {
		final KesoidBuilder<Kes> kb = builder.kesoid(kes, KesPlugin.KES, bod)
				.sym(sym)
				.nazev(nazev)
				.zorder(EZOrder.FIRST)
				.uzivatelskeTagy(tagy);
		kb.hotovo();
		return kb;
	}

	private EKesVztah urciVztah(final String vlastnik, final int idVlastnika, final String zalozil, final boolean nalezena) {
		if (ctx.getGccomNick().name.equals(vlastnik) || ctx.getGccomNick().id == idVlastnika || ctx.getGccomNick().name.equals(zalozil)) {
			return EKesVztah.OWN;
		}
		return nalezena ? EKesVztah.FOUND : EKesVztah.NORMAL;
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
