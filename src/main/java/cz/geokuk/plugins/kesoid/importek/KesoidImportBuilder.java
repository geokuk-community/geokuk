package cz.geokuk.plugins.kesoid.importek;

import java.io.File;
import java.util.*;
import java.util.concurrent.Future;
import java.util.function.Predicate;

import cz.geokuk.framework.ProgressModel;
import cz.geokuk.plugins.kesoid.*;
import cz.geokuk.plugins.kesoid.genetika.Genom;
import cz.geokuk.plugins.kesoid.kind.GpxToWptContext;
import cz.geokuk.plugins.kesoid.kind.KesoidPluginManager;
import cz.geokuk.plugins.kesoid.mvc.GccomNick;
import cz.geokuk.plugins.kesoid.sestaveni.BodZdroje;
import cz.geokuk.plugins.kesoid.sestaveni.Nalez;
import cz.geokuk.plugins.kesoid.sestaveni.Zdroj;
import cz.geokuk.util.file.KeFile;
import cz.geokuk.util.procak.ProcakDispatcher;
import lombok.extern.slf4j.Slf4j;

/**
 * Vstup načítání kešoidů. Vede zdroje, jejich počty, otisk obsahu a klíče vazeb, pouští záznamy přes rozpoznání duplicit k procákům a skládá převzetí z minulého
 * načtení. Rozpoznání duplicit ({@link RozpoznaniDuplicit}) a sestavení kešoidů ({@link SestavovacKesoidu}) vlastní a {@link MultiNacitac} mu přes ně dává výsledky. Jen z vlákna načítání;
 * během čtení velké databáze za něj záznamy předává pomocné vlákno ({@link ZpracovaniNaPozadi}), nikdy obě najednou.
 */
@Slf4j
public class KesoidImportBuilder implements IImportBuilder, GpxToWptContext {

	private static final String PREFIX_BEZEJMENNYCH_WAYPOINTU = "Geokuk";

	private int citacBezejmennychWaypintu;
	private InformaceOZdroji infoOCurrentnimZdroji;
	private Zdroj aktualniZdroj;
	private final InformaceOZdrojich.Builder informaceOZdrojichBuilder = InformaceOZdrojich.builder();

	private final GccomNick gccomNick;

	private final KesoidPluginManager kesoidPluginManager;

	private ProcakDispatcher<Zaznam> dispatcher;

	private final RozpoznaniDuplicit duplicity = new RozpoznaniDuplicit();
	private final SestavovacKesoidu sestavovac;

	private final Map<File, KliceZdroje.Sberac> kliceZdroju = new HashMap<>();
	private KliceZdroje.Sberac sberacKlicu = new KliceZdroje.Sberac();
	/** Kam se ukládají záznamy právě čteného zdroje, null když se nepamatují. */
	private ZaznamyZdroju.Sber sberZaznamu;

	public KesoidImportBuilder(final Genom genom, final GccomNick gccomNick, final ProgressModel progressModel, final KesoidPluginManager kesoidPluginManager) {
		this.gccomNick = gccomNick;
		this.kesoidPluginManager = kesoidPluginManager;
		sestavovac = new SestavovacKesoidu(genom, progressModel, this::vazba);
	}

	@Override
	public void pridej(final Zaznam zaznam) {
		final BodZdroje bod = zaznam.bod();
		if (bod.zdroj() == null) {
			throw new IllegalStateException("Načítač nedoplnil záznamu zdroj: " + zaznam);
		}
		if (sberZaznamu != null) {
			sberZaznamu.pridej(zaznam);
		}
		sberacKlicu.obsah(zaznam);
		if (zaznam.bezPolohy()) {
			dispatcher.dispatch(zaznam);
			return;
		}
		if (!BodZdroje.platneSouradnice(bod.wgs())) {
			log.debug("Souradnice jsou mimo povoleny rozsah: {} - {}", bod.wgs(), zaznam);
			return;
		}
		if (bod.jmeno() == null) {
			throw new IllegalStateException("Načítač nedoplnil jméno záznamu s platnými souřadnicemi: " + zaznam);
		}
		if (zaznam.klicJmena()) {
			sberacKlicu.pridej(KliceZdroje.klicJmena(bod.jmeno()));
		}
		infoOCurrentnimZdroji.pocetWaypointuCelkem++;
		if (duplicity.pust(bod)) {
			infoOCurrentnimZdroji.pocetWaypointuBranych++;
			dispatcher.dispatch(zaznam);
		}
	}

	void setSberZaznamu(final ZaznamyZdroju.Sber sberZaznamu) {
		this.sberZaznamu = sberZaznamu;
	}

	/** Zdroj se od minulého čtení nezměnil: jeho záznamy projdou stejnou cestou, jako by se četly ze souboru. */
	void prehraj(final KeFile zdroj, final Iterable<Zaznam> zaznamy, final Future<?> future) {
		setCurrentlyLoading(zdroj, true);
		int n = 0;
		for (final Zaznam zaznam : zaznamy) {
			if (n++ % 1000 == 0 && future != null && future.isCancelled()) {
				return;
			}
			pridej(zaznam);
		}
	}

	@Override
	public Zdroj zdroj() {
		return aktualniZdroj;
	}

	@Override
	public String vygenerujJmeno() {
		citacBezejmennychWaypintu++;
		sberacKlicu.bezejmenny();
		return PREFIX_BEZEJMENNYCH_WAYPOINTU + citacBezejmennychWaypintu;
	}

	@Override
	public void init() {
		dispatcher = kesoidPluginManager.createProcakDispatcher(this, sestavovac::pohled);
	}

	/** Dokončí odložená kola procáků a sestaví bag. */
	@Override
	public void done() {
		dispatcher.done();
		sestavovac.done(duplicity.getNalezyDuplicit(), duplicity.getPrevzataJmena(), informaceOZdrojichBuilder.done());
	}

	/** Části bagu skupin z posledního {@link #done()}, které se postavily znovu a jde je příště převzít. */
	Map<Object, KesBag.Cast> getCastiSkupin() {
		return sestavovac.getCastiSkupin();
	}

	public KesBag getKesBag() {
		return sestavovac.getKesBag();
	}

	public void setSledovaneZdroje(final Predicate<File> sledovaneZdroje) {
		sestavovac.setSledovaneZdroje(sledovaneZdroje);
	}

	/** Vazba zdrojů ohlášená procákem. */
	private void vazba(final Zdroj zdroj, final String klic) {
		kliceZdroju.computeIfAbsent(zdroj.soubor(), f -> new KliceZdroje.Sberac()).pridej(KliceZdroje.klic(klic));
	}

	/** Klíče vazeb všech waypointů přečtených z každého zdroje (i těch zahozených jako duplicity) a otisk jeho obsahu. */
	Map<File, KliceZdroje> getKliceZdroju() {
		final Map<File, KliceZdroje> vysledek = new HashMap<>();
		for (final Map.Entry<File, KliceZdroje.Sberac> e : kliceZdroju.entrySet()) {
			vysledek.put(e.getKey(), e.getValue().hotovo());
		}
		return vysledek;
	}

	/** Zdroj má záznamy s vygenerovaným jménem. */
	boolean maBezejmenne(final File zdroj) {
		final KliceZdroje.Sberac s = kliceZdroju.get(zdroj);
		return s != null && s.maBezejmenne();
	}

	/** Nálezy zahozených duplicit po zdrojích. */
	public Map<File, Map<String, Nalez>> getNalezyPodleZdroje() {
		return duplicity.getNalezyPodleZdroje();
	}

	/**
	 * Nálezy zahozených duplicit zdroje z minulého načtení: u zamčeného zdroje se znovu sloučí, u zdroje z převzaté skupiny se jen předají dalšímu načtení (keše skupiny je už
	 * mají).
	 */
	void prevezmiNalezy(final File zdroj, final Map<String, Nalez> nalezy, final boolean sloucit) {
		duplicity.prevezmiNalezy(zdroj, nalezy, sloucit);
	}

	public Map<File, List<Wpt>> getWptyPodleZdroje() {
		return sestavovac.getWptyPodleZdroje();
	}

	/** Ohlášené souvislosti sledovaných zdrojů podle souboru, včetně převzatých; příště se převezmou se zdrojem. */
	Map<File, List<OhlasenaSouvislost>> getSouvislostiPodleZdroje() {
		return sestavovac.getSouvislostiPodleZdroje();
	}

	/** Výsledek vyřešení souvislostí po {@link #done()}, null bez ohlášení. */
	SestaveniSouvislosti.Vysledek getVysledekSouvislosti() {
		return sestavovac.getVysledekSouvislosti();
	}

	public boolean maWaypointyZe(final File zdroj) {
		return sestavovac.maWaypointyZe(zdroj);
	}

	/**
	 * Převezme kešoidy zdroje z minulého načtení (hlavní waypoint z toho zdroje) i s jejich waypointy. Kešoid, jehož hlavní waypoint už je načtený z jiného zdroje, se přeskočí.
	 * Ohlášené souvislosti zdroje se převezmou všechny, souvislosti přeskočených kešoidů zahodí vyřešení.
	 */
	void prevezmi(final KeFile zdroj, final List<Wpt> stareWpty, final List<OhlasenaSouvislost> stareSouvislosti, final InformaceOZdroji stareInformace) {
		setCurrentlyLoading(zdroj, true);
		for (final Wpt hlavni : stareWpty) {
			if (!hlavni.isMainWpt() || duplicity.zna(hlavni.getName())) {
				continue;
			}
			for (final Wpt wpt : hlavni.getKesoid().getWpts()) {
				if (duplicity.prevezmiJmeno(wpt.getName())) {
					sestavovac.pridejPrevzaty(wpt, zdroj.getFile());
				}
			}
		}
		sestavovac.pridejPrevzateSouvislosti(zdroj.getFile(), stareSouvislosti);
		if (stareInformace != null) {
			infoOCurrentnimZdroji.pocetWaypointuCelkem = stareInformace.pocetWaypointuCelkem;
			infoOCurrentnimZdroji.pocetWaypointuBranych = stareInformace.pocetWaypointuBranych;
		}
	}

	/**
	 * Převezme waypointy a ohlášené souvislosti zdroje ze skupiny minulého načtení, se kterou se nic jiného nepřekrývá: kešoidy už jsou spárované, neposílají se znovu
	 * procákům. Souvislosti se vyřeší znovu proti celému novému bagu.
	 *
	 * @param skupina
	 *            klíč skupiny; její kešoidy a nejvyšší hodnoty se počítají dohromady, po {@link #done()} jsou v {@link #getCastiSkupin()}
	 * @param hotova
	 *            část bagu skupiny z minula (stejná u všech členů), nebo null
	 */
	void prevezmiZeSkupiny(final KeFile zdroj, final List<Wpt> stareWpty, final List<OhlasenaSouvislost> stareSouvislosti, final int celkem, final int brano,
			final Object skupina, final KesBag.Cast hotova) {
		setCurrentlyLoading(zdroj, true);
		sestavovac.prevezmiZeSkupiny(zdroj.getFile(), stareWpty, stareSouvislosti, skupina, hotova);
		infoOCurrentnimZdroji.pocetWaypointuCelkem = celkem;
		infoOCurrentnimZdroji.pocetWaypointuBranych = brano;
	}

	/** Počty waypointů právě načítaného zdroje: celkem a braných. */
	public int[] getPoctyCurrent() {
		return new int[] { infoOCurrentnimZdroji.pocetWaypointuCelkem, infoOCurrentnimZdroji.pocetWaypointuBranych };
	}

	public void setCurrentlyLoading(final KeFile aJmenoZdroje, final boolean nacteno) {
		infoOCurrentnimZdroji = informaceOZdrojichBuilder.add(aJmenoZdroje, nacteno);
		if (aktualniZdroj == null || !aktualniZdroj.soubor().equals(aJmenoZdroje.getFile())) {
			aktualniZdroj = new Zdroj(aJmenoZdroje.getFile());
		}
		sberacKlicu = kliceZdroju.computeIfAbsent(aJmenoZdroje.getFile(), f -> new KliceZdroje.Sberac());
	}


	@Override
	public GccomNick getGccomNick() {
		return gccomNick;
	}
}
