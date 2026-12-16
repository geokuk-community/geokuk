package cz.geokuk.plugins.kesoid;

import java.util.*;

import cz.geokuk.core.coordinates.Wgs;
import cz.geokuk.plugins.kesoid.genetika.Genom;
import cz.geokuk.plugins.kesoid.kind.znamka.ProdejniMisto;
import cz.geokuk.plugins.kesoid.kind.znamka.Znamka;
import cz.geokuk.plugins.kesoid.kind.znamka.ZnamkaPlugin;

/** Kešoidy, bagy a souvislosti pro testy UI souvislostí bez načítání: známky a prodejní místa s waypointem a pluginem známek. */
public final class SouvislostiProTesty {

	public static final ZnamkaPlugin PLUGIN = new ZnamkaPlugin();
	public static final TypSouvislosti SERAZENY = new TypSouvislosti("test.serazeny", "Dobrodružství", "Zastávky", true);

	private final Genom genom = new Genom();

	public static Znamka znamka(final String kod, final String nazev, final int pocetPodob, final double lat, final double lon) {
		final Znamka z = new Znamka();
		z.setIdentifier(kod);
		z.setPocetPodob(pocetPodob);
		z.addWpt(wpt(kod, nazev, lat, lon));
		return z;
	}

	public static ProdejniMisto misto(final String kod, final String nazev, final double lat, final double lon) {
		final ProdejniMisto m = new ProdejniMisto();
		m.setIdentifier(kod);
		m.addWpt(wpt(kod, nazev, lat, lon));
		return m;
	}

	private static Wpt wpt(final String jmeno, final String nazev, final double lat, final double lon) {
		final Wpt w = new Wpt();
		w.setName(jmeno);
		w.setNazev(nazev);
		w.setWgs(new Wgs(lat, lon));
		w.setKesoidPlugin(PLUGIN);
		w.setKepodr(ZnamkaPlugin.ZNAMKA);
		return w;
	}

	/** Souvislost místo → známka. */
	public static Souvislost prodej(final Kesoid misto, final Kesoid znamka) {
		return new Souvislost(ZnamkaPlugin.PRODEJ, misto, znamka, 0);
	}

	/** Plný bag z kešoidů se souvislostmi. */
	public KesBag bag(final List<? extends Kesoid> kesoidy, final List<Souvislost> souvislosti) {
		final KesBag bag = new KesBag(genom);
		for (final Kesoid k : kesoidy) {
			for (final Wpt w : k.getWpts()) {
				bag.add(w);
			}
		}
		bag.done();
		bag.setSouvislosti(Souvislosti.z(souvislosti));
		return bag;
	}

	/** Filtrovaný bag jen z daných kešoidů (bez souvislostí). */
	public KesBag filtrovany(final List<? extends Kesoid> kesoidy) {
		final KesBag bag = new KesBag(genom);
		for (final Kesoid k : kesoidy) {
			bag.add(k.getMainWpt());
		}
		bag.done();
		return bag;
	}
}
