package cz.geokuk.plugins.kesoid.importek;

import java.io.File;
import java.util.*;
import java.util.function.BiConsumer;
import java.util.function.Predicate;

import cz.geokuk.framework.ProgressModel;
import cz.geokuk.framework.Progressor;
import cz.geokuk.plugins.kesoid.*;
import cz.geokuk.plugins.kesoid.Wpt.EZOrder;
import cz.geokuk.plugins.kesoid.genetika.Alela;
import cz.geokuk.plugins.kesoid.genetika.Genom;
import cz.geokuk.plugins.kesoid.kind.KesoidPlugin;
import cz.geokuk.plugins.kesoid.sestaveni.*;
import lombok.extern.slf4j.Slf4j;

/**
 * Sestaví kešoidy a waypointy z volání procáků, vede si, ze kterého zdroje který waypoint a ohlášená souvislost přišly, přiloží nálezy prohraných kopií, postaví bag a
 * vyřeší souvislosti. Procákům vydává pohledy
 * {@link KesoidyBuilder} pro jednotlivé pluginy. Jen z vlákna načítání.
 */
@Slf4j
class SestavovacKesoidu {

	private final Genom genom;
	private final ProgressModel progressModel;
	/** Vazby zdrojů hlášené procáky předává vstupu, který klíče zdrojů vede. */
	private final BiConsumer<Zdroj, String> prijemceVazeb;
	private Predicate<File> sledovaneZdroje = zdroj -> false;

	/** Waypointy v pořadí, v jakém půjdou do bagu, po úsecích: čtené waypointy, nebo převzatý zdroj se skupinou, do které patří, a její hotovou částí bagu z minula. */
	private final List<Usek> useky = new ArrayList<>();
	private Usek usek;
	/** Části bagu převzatých skupin, které se postavily při posledním {@link #done}, podle klíče skupiny. */
	private final Map<Object, KesBag.Cast> castiSkupin = new HashMap<>();
	/** Waypointy sledovaných zdrojů podle souboru, aby šly příště převzít, když zdroj nepůjde přečíst. */
	private final Map<File, List<Wpt>> wptyPodleZdroje = new HashMap<>();
	/** Názvy přídavných waypointů (parkoviště, finálka …) se opakují, stejný text se drží jednou. */
	private final Map<String, Object> nazvyPridavnych = new HashMap<>();
	/** Ohlášené i převzaté souvislosti tohoto načtení; vyřeší se v {@link #done}. */
	private final List<OhlasenaSouvislost> ohlaseni = new ArrayList<>();
	/** Ohlášení sledovaných zdrojů podle souboru, aby šla příště převzít se skupinou nebo se zamčeným zdrojem. */
	private final Map<File, List<OhlasenaSouvislost>> souvislostiPodleZdroje = new HashMap<>();
	private SestaveniSouvislosti.Vysledek vysledekSouvislosti;
	private KesBag kesBag;

	private static final class Usek {
		final Object skupina;
		final KesBag.Cast hotova;
		final List<Wpt> wpty = new ArrayList<>();

		Usek(final Object skupina, final KesBag.Cast hotova) {
			this.skupina = skupina;
			this.hotova = hotova;
		}
	}

	SestavovacKesoidu(final Genom genom, final ProgressModel progressModel, final BiConsumer<Zdroj, String> prijemceVazeb) {
		this.genom = genom;
		this.progressModel = progressModel;
		this.prijemceVazeb = prijemceVazeb;
	}

	void setSledovaneZdroje(final Predicate<File> sledovaneZdroje) {
		this.sledovaneZdroje = sledovaneZdroje;
	}

	/** Sestavení pro procák pluginu; waypointy dostanou tento plugin. */
	KesoidyBuilder pohled(final KesoidPlugin plugin) {
		return new KesoidyBuilder() {
			@Override
			public <K extends Kesoid> KesoidBuilder<K> kesoid(final K kesoid, final Kepodr kepodr, final BodZdroje prvni) {
				return new RozestavenyKesoid<>(plugin, kesoid, kepodr, prvni);
			}

			@Override
			public void vazba(final Zdroj zdroj, final String klic) {
				if (zdroj != null) {
					prijemceVazeb.accept(zdroj, klic);
				}
			}
		};
	}

	/**
	 * Převzatá ohlášení souvislostí zamčeného zdroje z minulého načtení. Uloží se i k tomuto načtení, aby šla převzít znovu, když zdroj zůstane zamčený i příště.
	 */
	void pridejPrevzateSouvislosti(final File zdroj, final List<OhlasenaSouvislost> stara) {
		if (stara.isEmpty()) {
			return;
		}
		ohlaseni.addAll(stara);
		souvislostiPodleZdroje.computeIfAbsent(zdroj, f -> new ArrayList<>()).addAll(stara);
	}

	/** Převzatý waypoint zamčeného zdroje z minulého načtení, kešoid už je sestavený. */
	void pridejPrevzaty(final Wpt wpt, final File zdroj) {
		pridej(wpt);
		zaznamenejZdroj(zdroj, wpt);
	}

	/**
	 * Převezme waypointy zdroje ze skupiny minulého načtení: kešoidy už jsou spárované. Waypoint bez souřadnic v minulém bagu nebyl a z kruhu kešoidu už je vyřazený,
	 * podruhé se přidat nesmí.
	 */
	void prevezmiZeSkupiny(final File zdroj, final List<Wpt> stareWpty, final List<OhlasenaSouvislost> stareSouvislosti, final Object skupina,
			final KesBag.Cast hotova) {
		usek = new Usek(skupina, hotova);
		useky.add(usek);
		for (final Wpt wpt : stareWpty) {
			if (!wpt.hasEmptyCoords()) {
				usek.wpty.add(wpt);
			}
		}
		wptyPodleZdroje.put(zdroj, stareWpty);
		if (!stareSouvislosti.isEmpty()) {
			ohlaseni.addAll(stareSouvislosti);
			// kopie: seznam patří skupině minulého načtení, do tohoto se ještě může přidávat
			souvislostiPodleZdroje.put(zdroj, new ArrayList<>(stareSouvislosti));
		}
	}

	boolean maWaypointyZe(final File zdroj) {
		return wptyPodleZdroje.containsKey(zdroj);
	}

	Map<File, List<Wpt>> getWptyPodleZdroje() {
		return wptyPodleZdroje;
	}

	/** Ohlášené souvislosti sledovaných zdrojů podle souboru, včetně převzatých. */
	Map<File, List<OhlasenaSouvislost>> getSouvislostiPodleZdroje() {
		return souvislostiPodleZdroje;
	}

	/** Výsledek vyřešení souvislostí z {@link #done}, null bez ohlášení. */
	SestaveniSouvislosti.Vysledek getVysledekSouvislosti() {
		return vysledekSouvislosti;
	}

	/** Části bagu skupin z posledního {@link #done}, které se postavily znovu a jde je příště převzít. */
	Map<Object, KesBag.Cast> getCastiSkupin() {
		return castiSkupin;
	}

	KesBag getKesBag() {
		return kesBag;
	}

	/**
	 * Dokončí sestavení po odložených kolech procáků: přiloží nálezy prohraných kopií, postaví bag a vyřeší proti němu ohlášené souvislosti.
	 *
	 * @param nalezyDuplicit
	 *            nálezy prohraných kopií podle jména
	 * @param prevzataJmena
	 *            jména převzatá ze zobrazeného bagu, jejich kešoidy se nemění
	 */
	void done(final Map<String, Nalez> nalezyDuplicit, final Set<String> prevzataJmena, final InformaceOZdrojich informaceOZdrojich) {
		usek = null;
		nazvyPridavnych.clear();
		sloucNalezy(nalezyDuplicit, prevzataJmena);
		int pocet = 0;
		for (final Usek u : useky) {
			pocet += u.wpty.size();
		}
		log.debug("Indexuji waypointy: " + pocet);

		kesBag = new KesBag(genom, pocet);
		final Progressor progressor = progressModel.start(pocet, "Indexování");
		int citac = 0;
		try {
			// Hotová část platí, jen když skupina má stejný počet waypointů jako minule; jinak se skupina spočítá znovu.
			final Map<Object, Integer> pocty = new HashMap<>();
			for (final Usek u : useky) {
				if (u.skupina != null) {
					pocty.merge(u.skupina, u.wpty.size(), Integer::sum);
				}
			}
			for (final Usek u : useky) {
				final KesBag.Cast hotova = u.hotova != null && u.hotova.getPocetWpt() == pocty.get(u.skupina) ? u.hotova : null;
				kesBag.zacniSkupinu(u.skupina, hotova);
				if (hotova != null) {
					kesBag.pridejHotove(u.wpty);
					citac += u.wpty.size();
					continue;
				}
				for (final Wpt wpt : u.wpty) {
					kesBag.add(wpt);
					if (++citac % 1000 == 0) {
						progressor.setProgress(citac);
					}
				}
			}
			kesBag.setInformaceOZdrojich(informaceOZdrojich);
			kesBag.done();
		} finally {
			progressor.finish();
		}
		if (!ohlaseni.isEmpty()) {
			vysledekSouvislosti = SestaveniSouvislosti.vyres(ohlaseni, kesBag);
			kesBag.setSouvislosti(vysledekSouvislosti.souvislosti());
		}
		zapamatujCastiSkupin();
		log.debug("Konec zpracování: " + pocet);
	}

	/**
	 * Kešoid je nalezený, když ho jako nalezený má kterýkoli zdroj; ostatní údaje zůstávají z kopie, která vyhrála duplicitu. Nález se přikládá podle jména prvního
	 * waypointu, mimo převzaté skupiny a převzatá jména.
	 */
	private void sloucNalezy(final Map<String, Nalez> nalezyDuplicit, final Set<String> prevzataJmena) {
		if (nalezyDuplicit.isEmpty()) {
			return;
		}
		for (final Usek u : useky) {
			if (u.skupina != null) {
				continue;
			}
			for (final Wpt wpt : u.wpty) {
				final Kesoid kesoid = wpt.getKesoid();
				if (wpt != kesoid.getFirstWpt() || prevzataJmena.contains(wpt.getName())) {
					continue;
				}
				final Nalez nalez = nalezyDuplicit.get(wpt.getName());
				if (nalez != null) {
					wpt.getKesoidPlugin().prijmiNalezDuplicity(kesoid, nalez);
				}
			}
		}
	}

	private void zapamatujCastiSkupin() {
		for (final Usek u : useky) {
			if (u.skupina != null && !castiSkupin.containsKey(u.skupina)) {
				final KesBag.Cast cast = kesBag.getCast(u.skupina);
				if (cast != null && cast != u.hotova) {
					castiSkupin.put(u.skupina, cast);
				}
			}
		}
	}

	private void pridej(final Wpt wpt) {
		if (usek == null || usek.skupina != null) {
			usek = new Usek(null, null);
			useky.add(usek);
		}
		usek.wpty.add(wpt);
	}

	private void zaznamenejZdroj(final File zdroj, final Wpt wpt) {
		if (zdroj != null && sledovaneZdroje.test(zdroj)) {
			wptyPodleZdroje.computeIfAbsent(zdroj, f -> new ArrayList<>()).add(wpt);
		}
	}

	private void ohlas(final OhlasenaSouvislost o) {
		ohlaseni.add(o);
		if (sledovaneZdroje.test(o.zdroj().soubor())) {
			souvislostiPodleZdroje.computeIfAbsent(o.zdroj().soubor(), f -> new ArrayList<>()).add(o);
		}
	}

	private void vystav(final Wpt wpt, final Zdroj zdroj) {
		pridej(wpt);
		zaznamenejZdroj(zdroj == null ? null : zdroj.soubor(), wpt);
	}

	private Set<Alela> uzivatelskeAlely(final Map<String, String> genNaAlelu) {
		final Set<Alela> alely = new HashSet<>();
		for (final Map.Entry<String, String> entry : genNaAlelu.entrySet()) {
			final Alela alela = genom.gen(entry.getKey()).alela(entry.getValue());
			if (alela == null) {
				continue;
			}
			alely.add(alela);
			genom.UNIVERZALNI_DRUH.addGen(alela.getGen());
		}
		return alely.isEmpty() ? Collections.emptySet() : alely;
	}

	/** Údaje waypointu, které se nastavují před jeho vyrobením. */
	private static final class UdajeWaypointu {
		String sym;
		EZOrder zorder;
		String jmeno;
		String nazev;
		/** Procák název nastavil, i kdyby na null. */
		boolean nazevNastaven;
		Vyska vyska;
		boolean rucnePridany;
		boolean hotovo;

		void hlidej() {
			if (hotovo) {
				throw new IllegalStateException("Waypoint už je hotový");
			}
		}

		/** Názvy z {@code nazvy} se sdílejí, null je nesdílí. */
		Wpt vyrob(final KesoidPlugin plugin, final Kepodr kepodr, final BodZdroje bod, final Map<String, Object> nazvy) {
			final Wpt wpt = new Wpt();
			wpt.setWgs(bod.wgs());
			wpt.setElevation(metru(vyska != null ? vyska : bod.vyska()));
			wpt.setName(jmeno != null ? jmeno : bod.jmeno());
			if (nazvy == null) {
				wpt.setNazev(nazevNastaven ? nazev : bod.nazev());
			} else {
				wpt.setNazev(nazevNastaven ? nazev : bod.nazev(), nazvy);
			}
			wpt.setSpolecne(sym, plugin, kepodr, zorder);
			wpt.setRucnePridany(rucnePridany);
			hotovo = true;
			return wpt;
		}

		private static int metru(final Vyska vyska) {
			return switch (vyska) {
			case Vyska.Znama z -> z.metru();
			case Vyska.Nenactena n -> Wpt.VYSKA_NENACTENA;
			case Vyska.Neuvedena n -> 0;
			};
		}
	}

	private final class RozestavenyKesoid<K extends Kesoid> implements KesoidBuilder<K> {
		private final KesoidPlugin plugin;
		private final K kesoid;
		private final Kepodr kepodr;
		private final BodZdroje prvni;
		private final UdajeWaypointu udaje = new UdajeWaypointu();
		private Map<String, String> tagy;

		RozestavenyKesoid(final KesoidPlugin plugin, final K kesoid, final Kepodr kepodr, final BodZdroje prvni) {
			this.plugin = plugin;
			this.kesoid = kesoid;
			this.kepodr = kepodr;
			this.prvni = prvni;
		}

		@Override
		public KesoidBuilder<K> sym(final String sym) {
			udaje.hlidej();
			udaje.sym = sym;
			return this;
		}

		@Override
		public KesoidBuilder<K> zorder(final EZOrder zorder) {
			udaje.hlidej();
			udaje.zorder = zorder;
			return this;
		}

		@Override
		public KesoidBuilder<K> jmeno(final String jmeno) {
			udaje.hlidej();
			udaje.jmeno = jmeno;
			return this;
		}

		@Override
		public KesoidBuilder<K> nazev(final String nazev) {
			udaje.hlidej();
			udaje.nazev = nazev;
			udaje.nazevNastaven = true;
			return this;
		}

		@Override
		public KesoidBuilder<K> vyska(final Vyska vyska) {
			udaje.hlidej();
			udaje.vyska = vyska;
			return this;
		}

		@Override
		public KesoidBuilder<K> uzivatelskeTagy(final Map<String, String> genNaAlelu) {
			udaje.hlidej();
			tagy = genNaAlelu;
			return this;
		}

		@Override
		public void hotovo() {
			udaje.hlidej();
			final Wpt wpt = udaje.vyrob(plugin, kepodr, prvni, null);
			kesoid.addWpt(wpt);
			if (tagy != null) {
				kesoid.setUserDefinedAlelas(uzivatelskeAlely(tagy));
			}
			vystav(wpt, prvni.zdroj());
		}

		@Override
		public K kesoid() {
			return kesoid;
		}

		@Override
		public KesoidBuilder<K> souvisi(final TypSouvislosti typ, final String kodDruheho, final int poradi, final Zdroj zdroj) {
			if (typ == null || kodDruheho == null || zdroj == null) {
				throw new IllegalArgumentException("Souvislost kešoidu " + kesoid.getIdentifier() + " bez typu, kódu druhého nebo zdroje: " + typ + ", " + kodDruheho + ", " + zdroj);
			}
			ohlas(new OhlasenaSouvislost(typ, kesoid, kodDruheho, poradi, zdroj));
			return this;
		}

		@Override
		public WptBuilder waypoint(final Kepodr kepodrWaypointu, final BodZdroje bod) {
			if (!udaje.hotovo) {
				throw new IllegalStateException("První waypoint kešoidu " + kesoid.getIdentifier() + " ještě není hotový");
			}
			return new RozestavenyWaypoint(plugin, kesoid, kepodrWaypointu, bod);
		}
	}

	private final class RozestavenyWaypoint implements WptBuilder {
		private final KesoidPlugin plugin;
		private final Kesoid kesoid;
		private final Kepodr kepodr;
		private final BodZdroje bod;
		private final UdajeWaypointu udaje = new UdajeWaypointu();

		RozestavenyWaypoint(final KesoidPlugin plugin, final Kesoid kesoid, final Kepodr kepodr, final BodZdroje bod) {
			this.plugin = plugin;
			this.kesoid = kesoid;
			this.kepodr = kepodr;
			this.bod = bod;
		}

		@Override
		public WptBuilder sym(final String sym) {
			udaje.hlidej();
			udaje.sym = sym;
			return this;
		}

		@Override
		public WptBuilder zorder(final EZOrder zorder) {
			udaje.hlidej();
			udaje.zorder = zorder;
			return this;
		}

		@Override
		public WptBuilder jmeno(final String jmeno) {
			udaje.hlidej();
			udaje.jmeno = jmeno;
			return this;
		}

		@Override
		public WptBuilder nazev(final String nazev) {
			udaje.hlidej();
			udaje.nazev = nazev;
			udaje.nazevNastaven = true;
			return this;
		}

		@Override
		public WptBuilder vyska(final Vyska vyska) {
			udaje.hlidej();
			udaje.vyska = vyska;
			return this;
		}

		@Override
		public WptBuilder rucnePridany(final boolean rucne) {
			udaje.hlidej();
			udaje.rucnePridany = rucne;
			return this;
		}

		@Override
		public Wpt hotovo() {
			udaje.hlidej();
			final Wpt wpt = udaje.vyrob(plugin, kepodr, bod, nazvyPridavnych);
			kesoid.addWpt(wpt);
			vystav(wpt, bod.zdroj());
			return wpt;
		}
	}
}
