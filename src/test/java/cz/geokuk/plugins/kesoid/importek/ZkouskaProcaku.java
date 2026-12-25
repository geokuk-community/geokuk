package cz.geokuk.plugins.kesoid.importek;

import java.io.File;
import java.util.*;

import cz.geokuk.core.coordinates.Wgs;
import cz.geokuk.framework.ProgressModel;
import cz.geokuk.plugins.kesoid.Kesoid;
import cz.geokuk.plugins.kesoid.genetika.Genom;
import cz.geokuk.plugins.kesoid.kind.*;
import cz.geokuk.plugins.kesoid.mvc.GccomNick;
import cz.geokuk.plugins.kesoid.sestaveni.*;
import cz.geokuk.util.procak.EProcakResult;

/** Jeden procák nad záznamy zadanými v testu, bez čtení souborů a databází. */
public class ZkouskaProcaku {

	public static final String NICK = "Ja";
	private static final Zdroj ZDROJ = new Zdroj(new File("a.gpx"));

	private final List<String> vazby = new ArrayList<>();
	private final SestavovacKesoidu sestavovac;
	private final ZaznamProcak procak;

	public ZkouskaProcaku(final KesoidPlugin plugin) {
		final ProgressModel progress = new ProgressModel();
		progress.inject(udalost -> {});
		sestavovac = new SestavovacKesoidu(new Genom(), progress, (zdroj, klic) -> vazby.add(klic));
		sestavovac.setSledovaneZdroje(f -> true);
		procak = plugin.createProcak(() -> new GccomNick(NICK, 42), sestavovac.pohled(plugin));
	}

	public static BodZdroje bod(final String jmeno) {
		return new BodZdroje(jmeno, false, new Wgs(49.5, 15.5), jmeno, Vyska.NEUVEDENA, null, ZDROJ);
	}

	/** Záznam GPX; typ null je bod bez rozšíření Groundspeak. */
	public static GpxWpt gpx(final String jmeno, final String sym, final String nazev, final String typ) {
		final GpxWpt wpt = new GpxWpt();
		wpt.name = jmeno;
		wpt.sym = sym;
		wpt.wgs = new Wgs(49.5, 15.5);
		wpt.zdroj = ZDROJ;
		if (typ != null) {
			wpt.groundspeak = new Groundspeak();
			wpt.groundspeak.name = nazev;
			wpt.groundspeak.type = typ;
		}
		return wpt;
	}

	public EProcakResult zpracuj(final Zaznam zaznam) {
		return procak.process(zaznam);
	}

	/** Klíče, podle kterých se zdroje při přenačtení drží pohromadě. */
	public List<String> vazby() {
		return vazby;
	}

	public void dalsiKolo() {
		procak.roundDone();
	}

	public List<Kesoid> kesoidy() {
		procak.allDone();
		sestavovac.done(Collections.emptyMap(), Collections.emptySet(), InformaceOZdrojich.builder().done());
		return new ArrayList<>(sestavovac.getKesBag().getKesoidy());
	}

	public Kesoid jediny() {
		final List<Kesoid> kesoidy = kesoidy();
		if (kesoidy.size() != 1) {
			throw new AssertionError("Čekal se jeden kešoid: " + kesoidy);
		}
		return kesoidy.get(0);
	}
}
