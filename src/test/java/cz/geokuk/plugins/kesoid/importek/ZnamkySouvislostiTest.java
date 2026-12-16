package cz.geokuk.plugins.kesoid.importek;

import static com.google.common.truth.Truth.assertThat;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

import org.junit.*;
import org.junit.rules.TemporaryFolder;

import cz.geokuk.framework.ProgressModel;
import cz.geokuk.plugins.kesoid.*;
import cz.geokuk.plugins.kesoid.genetika.Genom;
import cz.geokuk.plugins.kesoid.kind.KesoidPluginManager;
import cz.geokuk.plugins.kesoid.kind.znamka.Znamka;
import cz.geokuk.plugins.kesoid.kind.znamka.ZnamkaPlugin;
import cz.geokuk.plugins.kesoid.mvc.GccomNick;
import cz.geokuk.util.file.FileAndTime;
import cz.geokuk.util.file.KeFile;
import cz.geokuk.util.file.Root;

/** Souvislost prodejní místo → známka: ohlásí ji procák známek z kešoidu místa, vyřeší se proti bagu a nemění klíče feedu. */
public class ZnamkySouvislostiTest {

	private static final File DATA = new File("testData/znamky/mista");
	private static final File FEED = new File(DATA, "tourist-stamps.xml");
	private static final File SBIRKA = new File(DATA, "sbirka.csv");

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private ProgressModel progress;
	private KesoidImportBuilder builder;

	@Before
	public void setUp() {
		progress = new ProgressModel();
		progress.inject(udalost -> {});
		RozpoznaniSbirkyZnamek.zapomen();
	}

	private KesBag nacti(final File... soubory) throws Exception {
		builder = new KesoidImportBuilder(new Genom(), new GccomNick("Ja", 42), progress, new KesoidPluginManager());
		builder.init();
		builder.setSledovaneZdroje(f -> true);
		for (final File f : soubory) {
			builder.setCurrentlyLoading(new KeFile(new FileAndTime(f, 0), new Root(f.getParentFile(), new Root.Def(0, null, null))), true);
			final Nacitac0 nacitac = f.getName().endsWith(".xml") ? new NacitacFeeduZnamek() : f.getName().endsWith(".gpx") ? new NacitacGpx() : new NacitacSbirkyZnamek();
			assertThat(nacitac.umiNacist(f)).isTrue();
			nacitac.nacti(f, builder, new CompletableFuture<Void>(), progress);
		}
		builder.done();
		return builder.getKesBag();
	}

	@Test
	public void souvislostiMistAZnamek() throws Exception {
		final KesBag bag = nacti(FEED, SBIRKA);
		assertThat(OtiskNacteni.souvislosti(bag)).containsExactly(
				"znamka.prodej TZP31 -> TZ301 [0]", "znamka.prodej TZP31 -> TZ304 [0]",
				"znamka.prodej TZP32 -> TZ301 [0]", "znamka.prodej TZP32 -> TZ302 [0]",
				"znamka.prodej TZP34 -> TZ302 [0]",
				"znamka.prodej TZP35 -> TZ301 [0]",
				"znamka.prodej TZP36 -> TZ303 [0]", "znamka.prodej TZP36 -> TZ304 [0]",
				"znamka.prodej TZP40 -> TZ303 [0]").inOrder();
		assertThat(builder.getVysledekSouvislosti().nevyresenych()).isEqualTo(0);
		assertThat(builder.getVysledekSouvislosti().samaNaSebe()).isEqualTo(0);
	}

	@Test
	public void znamkaVidiMistaPodNadpisem() throws Exception {
		final KesBag bag = nacti(FEED, SBIRKA);
		final Kesoid tz301 = bag.getKesoidy().stream().filter(k -> "TZ301".equals(k.getIdentifier())).findFirst().get();
		final List<Souvislosti.Souvisejici> skupiny = bag.getSouvislosti().souvisejici(tz301);
		assertThat(skupiny).hasSize(1);
		assertThat(skupiny.get(0).nadpis()).isEqualTo("Prodává se v");
		assertThat(skupiny.get(0).typ()).isSameAs(ZnamkaPlugin.PRODEJ);
		assertThat(skupiny.get(0).kesoidy().stream().map(Kesoid::getIdentifier).collect(Collectors.toList())).containsExactly("TZP31", "TZP32", "TZP35");
	}

	@Test
	public void systemoveMistoAMistoBezSouradnicSouvislostNemaji() throws Exception {
		final String vse = String.join("\n", OtiskNacteni.souvislosti(nacti(FEED, SBIRKA)));
		assertThat(vse).doesNotContain("TZP39");
		assertThat(vse).doesNotContain("TZP33");
	}

	/**
	 * Karta známky rozhoduje podle míst, která vznikla jako kešoid: místo 36 nemá u známky 303 souřadnice, má je u 304, takže je na mapě u obou známek. Místo 33
	 * souřadnice nemá nikde.
	 */
	@Test
	public void znamkaZnaMistaNaMapePodleSloucenehoMista() throws Exception {
		final KesBag bag = nacti(FEED, SBIRKA);
		final Znamka tz303 = (Znamka) bag.getKesoidy().stream().filter(k -> "TZ303".equals(k.getIdentifier())).findFirst().get();
		final Znamka tz302 = (Znamka) bag.getKesoidy().stream().filter(k -> "TZ302".equals(k.getIdentifier())).findFirst().get();
		assertThat(tz303.jeMistoNaMape(36)).isTrue();
		assertThat(tz303.jeMistoNaMape(40)).isTrue();
		assertThat(tz303.jeMistoNaMape(37)).isFalse();
		assertThat(tz302.jeMistoNaMape(32)).isTrue();
		assertThat(tz302.jeMistoNaMape(33)).isFalse();
	}

	@Test
	public void feedBezSbirkySouvislostiNema() throws Exception {
		assertThat(nacti(FEED).getSouvislosti()).isSameAs(Souvislosti.ZADNE);
	}

	/** Ohlášení nepřidává klíč druhého kódu: feed se nespojí se zdrojem keší, jejichž kódy mají stejný konec jako TZP31 a TZ301. */
	@Test
	public void klicFeeduSeNespojiSeZdrojemKesi() throws Exception {
		final File gpx = tmp.newFile("kese.gpx");
		Files.write(gpx.toPath(), ImportKesiTest.gpx(ImportKesiTest.kes("GCP31", "Geocache", "Traditional Cache", "Kačer", 1, true, false, "2", ""),
				ImportKesiTest.kes("GC301", "Geocache", "Traditional Cache", "Kačer", 1, true, false, "2", "")).getBytes(StandardCharsets.UTF_8));
		final KesBag bag = nacti(FEED, SBIRKA, gpx);
		assertThat(bag.getSouvislosti().pocet()).isGreaterThan(0);
		final Map<File, KliceZdroje> klice = builder.getKliceZdroju();
		assertThat(klice.get(FEED).protina(klice.get(gpx))).isFalse();
		assertThat(klice.get(SBIRKA).protina(klice.get(gpx))).isFalse();
	}
}
