package cz.geokuk.plugins.kesoid.importek;

import static com.google.common.truth.Truth.assertThat;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.junit.*;
import org.junit.rules.TemporaryFolder;

import cz.geokuk.framework.ProgressModel;
import cz.geokuk.plugins.kesoid.KesBag;
import cz.geokuk.plugins.kesoid.Kesoid;
import cz.geokuk.plugins.kesoid.Wpt;
import cz.geokuk.plugins.kesoid.genetika.Genom;
import cz.geokuk.plugins.kesoid.kind.KesoidPluginManager;
import cz.geokuk.plugins.kesoid.kind.znamka.ProdejniMisto;
import cz.geokuk.plugins.kesoid.kind.znamka.Znamka;
import cz.geokuk.plugins.kesoid.mvc.*;
import cz.geokuk.util.file.KeFile;

/** Prodejní místa patří ke zdroji feedu: převezmou se z minula spolu se známkami a ukazují na známky v bagu. */
public class ProdejniMistaPrevzetiTest {

	private static final File DATA = new File("testData/znamky/mista");

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private File kese;
	private File znamky;
	private File gpx;
	private File feed;
	private File sbirka;

	private static final class Model extends KesoidModel {
		final Set<File> vypnute = new HashSet<>();

		Model() {
			final ProgressModel progress = new ProgressModel();
			progress.inject(udalost -> {});
			inject(progress);
			inject(new KesoidPluginManager());
		}

		@Override
		public void fire(final cz.geokuk.framework.Event0<?> udalost) {}

		@Override
		protected cz.geokuk.framework.MyPreferences currPrefe() {
			return cz.geokuk.framework.MyPreferences.current().node("test-prevzeti-mist");
		}

		@Override
		public GccomNick getGccomNick() {
			return new GccomNick("Ja", 42);
		}

		@Override
		public GsakParametryNacitani getGsakParametryNacitani() {
			return new GsakParametryNacitani();
		}

		@Override
		public boolean maSeNacist(final File zdroj) {
			return !vypnute.contains(zdroj);
		}

		@Override
		public boolean maSeNacist(final KeFile zdroj) {
			return maSeNacist(zdroj.getFile());
		}
	}

	@Before
	public void setUp() throws Exception {
		RozpoznaniSbirkyZnamek.zapomen();
		kese = tmp.newFolder("kese");
		znamky = tmp.newFolder("znamky");
		sbirka = new File(kese, "sbirka.csv");
		Files.copy(new File(DATA, "sbirka.csv").toPath(), sbirka.toPath());
		feed = new File(znamky, "tourist-stamps.xml");
		Files.copy(new File(DATA, "tourist-stamps.xml").toPath(), feed.toPath());
		gpx = new File(kese, "a.gpx");
		Files.write(gpx.toPath(), ImportKesiTest.gpx(ImportKesiTest.kes("GC0001", "Geocache", "Traditional Cache", "Kačer", 1, true, false, "2", ""))
				.getBytes(StandardCharsets.UTF_8));
		// Soubory nejsou čerstvě změněné (rozepsané).
		for (final File f : List.of(sbirka, feed, gpx)) {
			Assert.assertTrue(f.setLastModified(System.currentTimeMillis() - 120_000));
		}
	}

	private KesBag nacti(final MultiNacitac nacitac, final Genom genom) throws Exception {
		nacitac.setRootDirs(true, kese, null, null, null, znamky, Set.of());
		return nacitac.nacti(null, genom);
	}

	private static List<String> jmenaWpt(final KesBag bag) {
		return bag.getWpts().stream().map(Wpt::getName).collect(Collectors.toList());
	}

	private static List<ProdejniMisto> mista(final KesBag bag) {
		return bag.getKesoidy().stream().filter(ProdejniMisto.class::isInstance).map(ProdejniMisto.class::cast).collect(Collectors.toList());
	}

	/** Každá známka místa je instance známky z téhož bagu. */
	private static void znamkyMistZBagu(final KesBag bag) {
		final Map<String, Kesoid> podleJmena = bag.getKesoidy().stream().collect(Collectors.toMap(Kesoid::getIdentifier, Function.identity()));
		assertThat(mista(bag)).isNotEmpty();
		for (final ProdejniMisto m : mista(bag)) {
			for (final Kesoid z : bag.getSouvislosti().souvisejici(m).get(0).kesoidy()) {
				assertThat(z).isSameAs(podleJmena.get(z.getIdentifier()));
			}
		}
	}

	@Test
	public void prevzetiSkupinyZachovaMista() throws Exception {
		final Model model = new Model();
		final MultiNacitac nacitac = new MultiNacitac(model);
		final Genom genom = new Genom();
		final KesBag prvni = nacti(nacitac, genom);
		final List<String> mistaPrvni = mista(prvni).stream().map(Kesoid::getIdentifier).sorted().collect(Collectors.toList());
		assertThat(mistaPrvni).containsExactly("TZP31", "TZP32", "TZP34", "TZP35", "TZP36", "TZP40");

		model.vypnute.add(gpx);
		final KesBag druhy = nacti(nacitac, genom);
		final Model cisty = new Model();
		cisty.vypnute.add(gpx);
		final KesBag znovu = nacti(new MultiNacitac(cisty), new Genom());
		assertThat(jmenaWpt(druhy)).isEqualTo(jmenaWpt(znovu));
		assertThat(mista(druhy).stream().map(Kesoid::getIdentifier).sorted().collect(Collectors.toList())).isEqualTo(mistaPrvni);
		znamkyMistZBagu(druhy);
		mistoNaMapeUZnamky(druhy);
	}

	/** Souvislosti míst a známek se převezmou se skupinou feed + sbírka a po přečtení skupiny vyjdou stejně jako při plném načtení. */
	@Test
	public void souvislostiPoPrevzetiAZmeneSbirky() throws Exception {
		final Model model = new Model();
		final MultiNacitac nacitac = new MultiNacitac(model);
		final Genom genom = new Genom();
		final List<String> prvni = OtiskNacteni.souvislosti(nacti(nacitac, genom));
		assertThat(prvni).hasSize(9);

		// změna nesouvisejícího GPX: skupina známek se nečte
		Files.write(gpx.toPath(), ImportKesiTest.gpx(ImportKesiTest.kes("GC0002", "Geocache", "Traditional Cache", "Kačer", 1, true, false, "2", ""))
				.getBytes(StandardCharsets.UTF_8));
		Assert.assertTrue(gpx.setLastModified(System.currentTimeMillis() - 90_000));
		final KesBag druhy = nacti(nacitac, genom);
		assertThat((Iterable<File>) nacitac.getPosledniPrectene()).containsExactly(gpx);
		assertThat(OtiskNacteni.souvislosti(druhy)).isEqualTo(prvni);

		// změna sbírky: skupina se čte znovu, souvislosti se nemění
		Files.writeString(sbirka.toPath(), Files.readString(sbirka.toPath()) + "\"3\";\"Vyhlídka Pomyslná\";\"Česká Republika\";\"Turistická známka\";\"1\";\"\"\n");
		Assert.assertTrue(sbirka.setLastModified(System.currentTimeMillis() - 60_000));
		final KesBag treti = nacti(nacitac, genom);
		assertThat((Iterable<File>) nacitac.getPosledniPrectene()).containsAllOf(sbirka, feed);
		assertThat(OtiskNacteni.souvislosti(treti)).isEqualTo(prvni);
		assertThat(OtiskNacteni.souvislosti(nacti(new MultiNacitac(new Model()), new Genom()))).isEqualTo(prvni);
	}

	@Test
	public void rozepsanyFeedPrevezmeMista() throws Exception {
		final Model model = new Model();
		final MultiNacitac nacitac = new MultiNacitac(model);
		final Genom genom = new Genom();
		final KesBag prvni = nacti(nacitac, genom);
		final List<String> wptPrvni = jmenaWpt(prvni);

		// Feed se právě stahuje (nečitelný, čerstvě změněný) a změnila se sbírka: skupina se čte znovu, feed se převezme z minula.
		final File rozepsany = new File(tmp.getRoot(), "rozepsany.xml");
		Files.writeString(rozepsany.toPath(), "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<tourist_stamp_feed schema_version=\"1\"><tourist_stamps><tourist_stamp id=\"3");
		Files.move(rozepsany.toPath(), feed.toPath(), StandardCopyOption.REPLACE_EXISTING);
		Assert.assertTrue(feed.setLastModified(System.currentTimeMillis()));
		Files.writeString(sbirka.toPath(), Files.readString(sbirka.toPath()) + "\"3\";\"Vyhlídka Pomyslná\";\"Česká Republika\";\"Turistická známka\";\"1\";\"\"\n");
		Assert.assertTrue(sbirka.setLastModified(System.currentTimeMillis() - 60_000));

		final KesBag druhy = nacti(nacitac, genom);
		assertThat(druhy).isNotNull();
		assertThat(jmenaWpt(druhy)).containsAllIn(wptPrvni.stream().filter(j -> j.startsWith("TZ")).collect(Collectors.toList()));
		assertThat(mista(druhy)).hasSize(6);
		znamkyMistZBagu(druhy);
		mistoNaMapeUZnamky(druhy);
	}

	/** Místo 36 nemá u známky 303 souřadnice, je na mapě díky výskytu u 304; karta známky to po převzetí musí vědět dál. */
	private static void mistoNaMapeUZnamky(final KesBag bag) {
		final Znamka tz303 = (Znamka) bag.getKesoidy().stream().filter(k -> "TZ303".equals(k.getIdentifier())).findFirst().get();
		assertThat(tz303.jeMistoNaMape(36)).isTrue();
	}
}
