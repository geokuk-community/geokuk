package cz.geokuk.plugins.kesoid.importek;

import static com.google.common.truth.Truth.assertThat;

import java.io.File;
import java.nio.file.Files;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.junit.*;
import org.junit.rules.TemporaryFolder;

import cz.geokuk.framework.ProgressModel;
import cz.geokuk.plugins.kesoid.EKesVztah;
import cz.geokuk.plugins.kesoid.KesBag;
import cz.geokuk.plugins.kesoid.Kesoid;
import cz.geokuk.plugins.kesoid.genetika.Genom;
import cz.geokuk.plugins.kesoid.kind.KesoidPluginManager;
import cz.geokuk.plugins.kesoid.kind.znamka.Znamka;
import cz.geokuk.plugins.kesoid.mvc.GccomNick;
import cz.geokuk.util.file.FileAndTime;
import cz.geokuk.util.file.KeFile;
import cz.geokuk.util.file.Root;

/** Známky v bagu: kešoidy vzniknou jen s feedem i sbírkou, stav sbírky se spáruje podle země a čísla nebo podle čísla a názvu. */
public class ZnamkyVBaguTest {

	private static final File DATA = new File("testData/znamky");
	private static final File FEED = new File(DATA, "tourist-stamps.xml");
	private static final File CSV = new File(DATA, "Turisticke znamky - Ceska Republika.csv");
	private static final File MINIMALNI = new File(DATA, "sbirka-minimalni-cp1250.csv");
	private static final File PRAZDNA = new File(DATA, "prazdna-sbirka.csv");

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private ProgressModel progress;

	@Before
	public void setUp() {
		progress = new ProgressModel();
		progress.inject(udalost -> {});
		RozpoznaniSbirkyZnamek.zapomen();
	}

	private KesBag nacti(final File... soubory) throws Exception {
		return builder(soubory).getKesBag();
	}

	private KesoidImportBuilder builder(final File... soubory) throws Exception {
		final KesoidImportBuilder builder = new KesoidImportBuilder(new Genom(), new GccomNick("Ja", 42), progress, new KesoidPluginManager());
		builder.init();
		for (final File f : soubory) {
			builder.setCurrentlyLoading(new KeFile(new FileAndTime(f, 0), new Root(f.getParentFile(), new Root.Def(0, null, null))), true);
			final Nacitac0 nacitac = f.getName().endsWith(".xml") ? new NacitacFeeduZnamek() : new NacitacSbirkyZnamek();
			assertThat(nacitac.umiNacist(f)).isTrue();
			nacitac.nacti(f, builder, new CompletableFuture<Void>(), progress);
		}
		builder.done();
		return builder;
	}

	/** Truth přetížení pro Collection je zastaralé. */
	private static <T> Iterable<T> iter(final java.util.Collection<T> c) {
		return c;
	}

	private static Map<String, Znamka> znamky(final KesBag bag) {
		return bag.getKesoidy().stream().filter(Znamka.class::isInstance).map(Znamka.class::cast).collect(Collectors.toMap(Kesoid::getIdentifier, Function.identity()));
	}

	@Test
	public void feedBezSbirkyNedaKesoidy() throws Exception {
		assertThat(nacti(FEED).getKesoidy()).isEmpty();
	}

	@Test
	public void sbirkaBezFeeduNedaKesoidy() throws Exception {
		assertThat(nacti(CSV).getKesoidy()).isEmpty();
	}

	@Test
	public void prazdnaSbirkaAFeedDajiVsechnyZnamky() throws Exception {
		final Map<String, Znamka> z = znamky(nacti(FEED, PRAZDNA));
		assertThat(iter(z.keySet())).containsExactly("TZ101", "TZ102", "TZ201");
		for (final Znamka znamka : z.values()) {
			assertThat(znamka.getVztah()).isEqualTo(EKesVztah.NORMAL);
			assertThat(znamka.stavSbirky()).isEqualTo("Nemám");
		}
	}

	@Test
	public void parovaniPodleZemeACisla() throws Exception {
		final Map<String, Znamka> z = znamky(nacti(FEED, CSV));
		final Znamka vrch = z.get("TZ101");
		assertThat(vrch.getPocetPodob()).isEqualTo(2);
		assertThat(vrch.getVztah()).isEqualTo(EKesVztah.FOUND);
		assertThat(vrch.stavSbirky()).isEqualTo("Mám 2 podoby");
		assertThat(vrch.getNazev()).isEqualTo("No. 1 Vrch Ukázkový");
		assertThat(vrch.getUrl()).isEqualTo("https://example.test/items/101");
		assertThat(vrch.getFirstWpt().getSym()).isEqualTo("Turistická známka");
		assertThat(vrch.getProdejniMista()).hasSize(3);
		// Slovenská známka č. 1 má stejné číslo, ale jinou zemi.
		assertThat(z.get("TZ201").getPocetPodob()).isEqualTo(0);
		assertThat(z.get("TZ102").getVztah()).isEqualTo(EKesVztah.NORMAL);
	}

	/** Export bez sloupců Země a Typ se páruje podle čísla a názvu; řádek bez známky ve feedu se nespáruje. */
	@Test
	public void parovaniPodleCislaANazvu() throws Exception {
		final Map<String, Znamka> z = znamky(nacti(FEED, MINIMALNI));
		assertThat(z.get("TZ201").isBylJsemZde()).isTrue();
		assertThat(z.get("TZ201").getPocetPodob()).isEqualTo(0);
		assertThat(z.get("TZ201").stavSbirky()).isEqualTo("Byl jsem zde");
		// „Bez souřadnic“ (SK 2) ve feedu bez souřadnic chybí, „Hrad Smyšlený“ (CZ 2) má jiný název.
		assertThat(z.get("TZ102").getPocetPodob()).isEqualTo(0);
		assertThat(z.get("TZ101").getPocetPodob()).isEqualTo(0);
	}

	/** Víc souborů sbírky: maximum z počtu podob a „nebo“ z „byl jsem zde“. */
	@Test
	public void dvaSouborySbirkySeSpoji() throws Exception {
		final File druha = new File(tmp.getRoot(), "druha.csv");
		Files.writeString(druha.toPath(), "Číslo;Název;Země;Mám ve sbírce;Byl jsem zde\n1;Vrch Ukázkový;Česká republika;1;1\n2;Hrad Smyšlený;Česká republika;1;\n");
		final Map<String, Znamka> z = znamky(nacti(FEED, CSV, druha));
		assertThat(z.get("TZ101").getPocetPodob()).isEqualTo(2);
		assertThat(z.get("TZ101").isBylJsemZde()).isTrue();
		assertThat(z.get("TZ102").getPocetPodob()).isEqualTo(1);
	}

	/** Výroční známka se stejným číslem jako běžná se nespáruje: export s Typ ji odliší typem, bez Typ názvem. */
	@Test
	public void vyrocniZnamkaSeNesparuje() throws Exception {
		final File s = new File(tmp.getRoot(), "vyrocni.csv");
		Files.writeString(s.toPath(), "Číslo;Název;Země;Typ;Mám ve sbírce\n1;Výročí vrchu;Česká republika;Výroční známka;1\n");
		final File bezTypu = new File(tmp.getRoot(), "vyrocni2.csv");
		Files.writeString(bezTypu.toPath(), "Číslo;Název;Země;Mám ve sbírce\n1;Výročí vrchu;Česká republika;1\n");
		final Map<String, Znamka> z = znamky(nacti(FEED, s, bezTypu));
		assertThat(z.get("TZ101").getPocetPodob()).isEqualTo(0);
	}

	@Test
	public void genotypPodleStavu() throws Exception {
		final KesBag bag = nacti(FEED, CSV, MINIMALNI);
		final Genom genom = bag.getGenom();
		final Map<String, Znamka> z = znamky(bag);
		assertThat(iter(z.get("TZ101").getFirstWpt().getGenotyp().getAlely())).containsAllOf(genom.ALELA_tz, genom.ALELA_fnd);
		assertThat(iter(z.get("TZ201").getFirstWpt().getGenotyp().getAlely())).containsAllOf(genom.ALELA_tz, genom.ALELA_byl);
		assertThat(iter(z.get("TZ102").getFirstWpt().getGenotyp().getAlely())).containsAllOf(genom.ALELA_tz, genom.ALELA_hnf);
		assertThat(iter(bag.getPouziteAlely())).containsAllOf(genom.ALELA_tz, genom.ALELA_byl);
	}

	/** Feed a soubory sbírky jsou jedna skupina zdrojů; GPX s keší GC101 se s feedem (TZ101) nespojí, i když klíč jména bere číslo za prefixem. */
	@Test
	public void feedASbirkaJsouJednaSkupina() throws Exception {
		final File gpx = new File(tmp.getRoot(), "a.gpx");
		final KesoidImportBuilder builder = new KesoidImportBuilder(new Genom(), new GccomNick("Ja", 42), progress, new KesoidPluginManager());
		builder.init();
		for (final File f : new File[] { FEED, CSV }) {
			builder.setCurrentlyLoading(new KeFile(new FileAndTime(f, 0), new Root(f.getParentFile(), new Root.Def(0, null, null))), true);
			(f == FEED ? new NacitacFeeduZnamek() : new NacitacSbirkyZnamek()).nacti(f, builder, new CompletableFuture<Void>(), progress);
		}
		builder.setCurrentlyLoading(new KeFile(new FileAndTime(gpx, 0), new Root(gpx.getParentFile(), new Root.Def(0, null, null))), true);
		final GpxWpt wpt = new GpxWpt();
		wpt.name = "GC101";
		wpt.wgs = new cz.geokuk.core.coordinates.Wgs(50.1, 17.2);
		wpt.sym = "Waypoint";
		Nacitac0.doplnZdrojAJmeno(wpt, builder);
		builder.pridej(wpt);
		builder.done();
		final Map<File, KliceZdroje> klice = builder.getKliceZdroju();
		assertThat(klice.get(FEED).protina(klice.get(CSV))).isTrue();
		assertThat(klice.get(FEED).protina(klice.get(gpx))).isFalse();
		assertThat(klice.get(CSV).protina(klice.get(gpx))).isFalse();
	}

	@Test
	public void jmenoZnamkyNeniKlicemZdroje() throws Exception {
		final ZaznamyNacitace z = new ZaznamyNacitace(FEED);
		new NacitacFeeduZnamek().nacti(FEED, z, new CompletableFuture<Void>(), progress);
		final List<ZnamkaZFeedu> feed = z.typu(ZnamkaZFeedu.class);
		assertThat(feed.get(0).klicJmena()).isFalse();
	}
}
