package cz.geokuk.plugins.kesoid.importek;

import static com.google.common.truth.Truth.assertThat;

import java.io.File;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.junit.Before;
import org.junit.Test;

import cz.geokuk.core.coordinates.Wgs;
import cz.geokuk.framework.ProgressModel;
import cz.geokuk.plugins.kesoid.*;
import cz.geokuk.plugins.kesoid.genetika.Genom;
import cz.geokuk.plugins.kesoid.kind.KesoidPluginManager;
import cz.geokuk.plugins.kesoid.kind.znamka.ProdejniMisto;
import cz.geokuk.plugins.kesoid.kind.znamka.Znamka;
import cz.geokuk.plugins.kesoid.kind.znamka.ZnamkaPlugin;
import cz.geokuk.plugins.kesoid.mvc.GccomNick;
import cz.geokuk.util.file.FileAndTime;
import cz.geokuk.util.file.KeFile;
import cz.geokuk.util.file.Root;
import cz.geokuk.util.index2d.BoundingRect;
import cz.geokuk.util.index2d.Indexator;

/** Prodejní místa známek v bagu: vznikají spolu se známkami z feedu, jedno místo na id, jen s platnými souřadnicemi. */
public class ProdejniMistaVBaguTest {

	private static final File DATA = new File("testData/znamky/mista");
	private static final File FEED = new File(DATA, "tourist-stamps.xml");
	private static final File SBIRKA = new File(DATA, "sbirka.csv");

	private ProgressModel progress;

	@Before
	public void setUp() {
		progress = new ProgressModel();
		progress.inject(udalost -> {});
		RozpoznaniSbirkyZnamek.zapomen();
	}

	private KesBag nacti(final File... soubory) throws Exception {
		final KesoidImportBuilder builder = new KesoidImportBuilder(new Genom(), new GccomNick("Ja", 42), progress, new KesoidPluginManager());
		builder.init();
		for (final File f : soubory) {
			builder.setCurrentlyLoading(new KeFile(new FileAndTime(f, 0), new Root(f.getParentFile(), new Root.Def(0, null, null))), true);
			final Nacitac0 nacitac = f.getName().endsWith(".xml") ? new NacitacFeeduZnamek() : new NacitacSbirkyZnamek();
			assertThat(nacitac.umiNacist(f)).isTrue();
			nacitac.nacti(f, builder, new CompletableFuture<Void>(), progress);
		}
		builder.done();
		return builder.getKesBag();
	}

	private static List<ProdejniMisto> mista(final KesBag bag) {
		return bag.getWpts().stream().map(Wpt::getKesoid).filter(ProdejniMisto.class::isInstance).map(ProdejniMisto.class::cast).distinct()
				.collect(Collectors.toList());
	}

	private static Map<String, ProdejniMisto> mistaPodleJmena(final KesBag bag) {
		return mista(bag).stream().collect(Collectors.toMap(Kesoid::getIdentifier, Function.identity()));
	}

	private static Map<String, Znamka> znamky(final KesBag bag) {
		return bag.getKesoidy().stream().filter(Znamka.class::isInstance).map(Znamka.class::cast)
				.collect(Collectors.toMap(Kesoid::getIdentifier, Function.identity()));
	}

	private static List<String> jmena(final List<? extends Kesoid> kesoidy) {
		return kesoidy.stream().map(Kesoid::getIdentifier).collect(Collectors.toList());
	}

	@Test
	public void feedASbirkaDajiMista() throws Exception {
		final KesBag bag = nacti(FEED, SBIRKA);
		assertThat(jmena(mista(bag))).containsExactly("TZP31", "TZP32", "TZP35", "TZP34", "TZP36", "TZP40").inOrder();
		final ProdejniMisto chata = mistaPodleJmena(bag).get("TZP31");
		assertThat(chata.getNazev()).isEqualTo("Chata pod rozhlednou");
		assertThat(Math.abs(chata.getFirstWpt().getWgs().lat - 50.001) < 1e-6).isTrue();
		assertThat(Math.abs(chata.getFirstWpt().getWgs().lon - 15.001) < 1e-6).isTrue();
		assertThat(chata.getWeb()).isEqualTo("https://example.test/chata");
		assertThat(chata.getId()).isEqualTo(31L);
		assertThat(chata.getFirstWpt().getKepodr()).isSameAs(ZnamkaPlugin.PRODEJNI_MISTO);
		assertThat(chata.getFirstWpt().getSym()).isEqualTo("Prodejní místo");
		assertThat(chata.getFirstWpt().getKesoidPlugin()).isInstanceOf(ZnamkaPlugin.class);
		assertThat(chata.getUrlShow()).isNull();
		assertThat(mistaPodleJmena(bag).get("TZP40").getNazev()).isEqualTo("");
	}

	@Test
	public void feedBezSbirkyNedaMista() throws Exception {
		assertThat(mista(nacti(FEED))).isEmpty();
	}

	@Test
	public void sbirkaBezFeeduNedaMista() throws Exception {
		assertThat(mista(nacti(SBIRKA))).isEmpty();
	}

	@Test
	public void vztahMista() throws Exception {
		final KesBag bag = nacti(FEED, SBIRKA);
		final Genom genom = bag.getGenom();
		final Map<String, ProdejniMisto> m = mistaPodleJmena(bag);
		for (final ProdejniMisto misto : m.values()) {
			final boolean mamVse = Set.of("TZP31", "TZP35").contains(misto.getIdentifier());
			assertThat(misto.getVztah()).isEqualTo(mamVse ? EKesVztah.FOUND : EKesVztah.NORMAL);
			final Set<?> alely = misto.getFirstWpt().getGenotyp().getAlely();
			assertThat(alely.contains(genom.ALELA_tzp)).isTrue();
			assertThat(alely.contains(mamVse ? genom.ALELA_fnd : genom.ALELA_hnf)).isTrue();
		}
		assertThat(m.get("TZP31").getPocetZnamek()).isEqualTo(2);
		assertThat(m.get("TZP31").getPocetNemam()).isEqualTo(0);
		assertThat(m.get("TZP31").souhrn()).isEqualTo("Prodává 2 známky (mám všechny)");
		// Byl jsem zde se počítá jako nemám.
		assertThat(m.get("TZP32").getPocetZnamek()).isEqualTo(2);
		assertThat(m.get("TZP32").getPocetNemam()).isEqualTo(1);
	}

	@Test
	public void znamkyMistaJsouZnamkyZBagu() throws Exception {
		final KesBag bag = nacti(FEED, SBIRKA);
		final Map<String, Znamka> z = znamky(bag);
		for (final ProdejniMisto misto : mista(bag)) {
			for (final Kesoid znamka : prodavane(bag, misto)) {
				assertThat(znamka).isSameAs(z.get(znamka.getIdentifier()));
			}
		}
		// Údaje místa 36 jsou z výskytu se souřadnicemi (u známky 304), známky obě.
		final ProdejniMisto obchod = mistaPodleJmena(bag).get("TZP36");
		assertThat(jmena(prodavane(bag, obchod))).containsExactly("TZ303", "TZ304").inOrder();
		assertThat(obchod.getWeb()).isEqualTo("https://example.test/mlyn");
		// Známka 304 má místo 31 ve feedu dvakrát, v místě je jednou.
		assertThat(jmena(prodavane(bag, mistaPodleJmena(bag).get("TZP31")))).containsExactly("TZ301", "TZ304").inOrder();
	}

	/** Známky, které místo prodává, ze souvislostí bagu. */
	private static List<Kesoid> prodavane(final KesBag bag, final ProdejniMisto misto) {
		return bag.getSouvislosti().souvisejici(misto).stream().filter(g -> g.typ() == ZnamkaPlugin.PRODEJ && g.prvniKonec()).flatMap(g -> g.kesoidy().stream())
				.collect(Collectors.toList());
	}

	@Test
	public void mistaAzPoZnamkach() throws Exception {
		final KesBag bag = nacti(FEED, SBIRKA);
		boolean bylMisto = false;
		for (final Wpt wpt : bag.getWpts()) {
			final boolean misto = wpt.getKesoid() instanceof ProdejniMisto;
			assertThat(!misto && bylMisto).isFalse();
			bylMisto |= misto;
			assertThat(wpt.getZorder()).isEqualTo(Wpt.EZOrder.OTHER);
		}
		assertThat(bylMisto).isTrue();
	}

	/** Místo TZP35 je přesně v bodě známky TZ301: kreslí se pod ní a myš vybere známku, i v bagu po filtru. */
	@Test
	public void vMisteZnamkyJeNahoreZnamka() throws Exception {
		final KesBag bag = nacti(FEED, SBIRKA);
		final KesBag filtrovany = new KesBag(bag.getGenom());
		bag.getWpts().forEach(filtrovany::add);
		filtrovany.done();
		for (final KesBag b : List.of(bag, filtrovany)) {
			final Wpt znamka = b.getWpts().stream().filter(w -> w.getKesoid().getIdentifier().equals("TZ301")).findFirst().get();
			final Indexator<Wpt> ind = b.getIndexator();
			final int xx = znamka.getMou().xx;
			final int yy = znamka.getMou().yy;
			final Indexator<Wpt> bod = ind.bound(new BoundingRect(xx, yy, xx + 1, yy + 1));
			assertThat(bod.stream().map(w -> w.getKesoid().getIdentifier()).collect(Collectors.toList())).containsExactly("TZP35", "TZ301").inOrder();
			assertThat(ind.bound(new BoundingRect(xx - 10, yy - 10, xx + 10, yy + 10)).locateNearestTopmost(xx, yy, Wpt.PORADI_KRESLENI).get())
					.isSameAs(znamka);
		}
	}

	@Test
	public void pouziteAlely() throws Exception {
		final KesBag bag = nacti(FEED, SBIRKA);
		assertThat(bag.getPouziteAlely().contains(bag.getGenom().ALELA_tzp)).isTrue();
	}

	@Test
	public void souradniceMistaNejsouSouradniceZnamky() throws Exception {
		final ProdejniMisto ic = mistaPodleJmena(nacti(FEED, SBIRKA)).get("TZP32");
		assertThat(ic.getFirstWpt().getWgs()).isNotEqualTo(new Wgs(49.9, 15.1));
	}
}
