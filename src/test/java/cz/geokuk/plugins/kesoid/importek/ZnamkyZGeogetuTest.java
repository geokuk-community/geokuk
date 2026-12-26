package cz.geokuk.plugins.kesoid.importek;

import static com.google.common.truth.Truth.assertThat;

import java.io.File;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.junit.*;
import org.junit.rules.TemporaryFolder;

import cz.geokuk.framework.ProgressModel;
import cz.geokuk.plugins.kesoid.EKesVztah;
import cz.geokuk.plugins.kesoid.KesBag;
import cz.geokuk.plugins.kesoid.Kesoid;
import cz.geokuk.plugins.kesoid.Wpt;
import cz.geokuk.plugins.kesoid.genetika.Genom;
import cz.geokuk.plugins.kesoid.kind.KesoidPluginManager;
import cz.geokuk.plugins.kesoid.kind.znamka.NalezVGeogetu;
import cz.geokuk.plugins.kesoid.kind.znamka.Znamka;
import cz.geokuk.plugins.kesoid.mvc.GccomNick;
import cz.geokuk.util.file.FileAndTime;
import cz.geokuk.util.file.KeFile;
import cz.geokuk.util.file.Root;

/** Řádky turistických známek v databázi GeoGetu (doplněk Tznamky) se nezobrazí jako keše ani waypointy; nález české známky se spáruje se známkou z feedu. */
public class ZnamkyZGeogetuTest {

	private static final File FEED = new File("testData/znamky/tourist-stamps.xml");

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private ProgressModel progress;
	private File db;

	@Before
	public void setUp() throws Exception {
		progress = new ProgressModel();
		progress.inject(udalost -> {});
		RozpoznaniSbirkyZnamek.zapomen();
		db = new File(tmp.getRoot(), "geoget.db3");
		try (Connection c = DriverManager.getConnection("jdbc:sqlite:" + db); Statement s = c.createStatement()) {
			s.execute("CREATE TABLE geocache (id TEXT, x REAL, y REAL, name TEXT, author TEXT, cachetype TEXT, cachesize TEXT, difficulty TEXT, terrain TEXT,"
					+ " cachestatus INTEGER, gs_ownerid INTEGER, dthidden INTEGER, country TEXT, state TEXT, dtfound INTEGER)");
			s.execute("CREATE TABLE geolist (id TEXT, shortdesc BLOB, hint TEXT)");
			s.execute("CREATE TABLE waypoint (id TEXT, x REAL, y REAL, prefixid TEXT, wpttype TEXT, name TEXT)");
			s.execute("CREATE TABLE geotag (id TEXT, ptrkat INTEGER, ptrvalue INTEGER)");
			s.execute("CREATE TABLE geotagcategory (key INTEGER, value TEXT)");
			s.execute("CREATE TABLE geotagvalue (key INTEGER, value TEXT)");
			s.execute("INSERT INTO geocache VALUES ('GC12345', 50.1, 14.4, 'Keš', 'autor', 'Traditional Cache', 'Regular', '2', '3', 0, 1, 20200101, 'CZ', 'Praha', 0)");
			// č. 1 má dvě podoby k8, nalezená je jen „ab“; č. 2 nalezená s neznámým datem; č. 9 ve feedu není
			znamka(s, "TA0001aa", 0);
			znamka(s, "TA0001ab", 20200105);
			znamka(s, "TA0002aa", 19000101);
			znamka(s, "TA0009aa", 20210101);
			znamka(s, "PA2000aa", 20200101);
			znamka(s, "TALS12", 20200101);
			s.execute("INSERT INTO waypoint VALUES ('TA0001ab', 50.11, 14.41, 'PK', 'Parking Area', 'Parkoviště u známky')");
		}
	}

	private static void znamka(final Statement s, final String kod, final long nalezeno) throws Exception {
		s.execute("INSERT INTO geocache VALUES ('" + kod + "', 50.0, 15.0, 'Známka " + kod + "', 'k8', 'Project APE Cache', 'Other', '1', '1', 0, 0, 20000101, 'Czech Republic', '', "
				+ nalezeno + ")");
	}

	private KesoidImportBuilder builder(final File... soubory) throws Exception {
		final KesoidImportBuilder builder = new KesoidImportBuilder(new Genom(), new GccomNick("Ja", 42), progress, new KesoidPluginManager());
		builder.init();
		for (final File f : soubory) {
			builder.setCurrentlyLoading(new KeFile(new FileAndTime(f, 0), new Root(f.getParentFile(), new Root.Def(0, null, null))), true);
			if (f.getName().endsWith(".xml")) {
				new NacitacFeeduZnamek().nacti(f, builder, new CompletableFuture<Void>(), progress);
			} else if (f.getName().endsWith(".gpx")) {
				new NacitacGpx().nacti(f, builder, new CompletableFuture<Void>(), progress);
			} else {
				new GeogetLoader().nacti(f, builder, new CompletableFuture<Void>(), progress);
			}
		}
		builder.done();
		return builder;
	}

	private static Map<String, Znamka> znamky(final KesBag bag) {
		return bag.getKesoidy().stream().filter(Znamka.class::isInstance).map(Znamka.class::cast).collect(Collectors.toMap(Kesoid::getIdentifier, Function.identity()));
	}

	/** Truth přetížení pro Collection je zastaralé. */
	private static <T> Iterable<T> iter(final Collection<T> c) {
		return c;
	}

	private static Set<String> jmenaWaypointu(final KesBag bag) {
		final Set<String> jmena = new HashSet<>();
		for (final Wpt w : bag.getWpts()) {
			jmena.add(w.getName());
		}
		return jmena;
	}

	@Test
	public void nalezZGeogetuSeSparujeSeZnamkouZFeedu() throws Exception {
		final KesBag bag = builder(FEED, db).getKesBag();
		final Map<String, Znamka> z = znamky(bag);
		assertThat(iter(z.keySet())).containsExactly("TZ101", "TZ102", "TZ201");

		final Znamka prvni = z.get("TZ101");
		assertThat(iter(prvni.getNalezyVGeogetu())).containsExactly(new NalezVGeogetu("ab", 20200105));
		assertThat(prvni.mam()).isTrue();
		assertThat(prvni.getVztah()).isEqualTo(EKesVztah.FOUND);
		assertThat(prvni.stavSbirky()).isEqualTo("Mám");
		assertThat(iter(prvni.getFirstWpt().getGenotyp().getAlely())).contains(bag.getGenom().ALELA_fnd);

		final Znamka druha = z.get("TZ102");
		assertThat(druha.mam()).isTrue();
		assertThat(druha.getNalezyVGeogetu().get(0).datumZname()).isFalse();

		// Slovenská č. 1: GeoGet dává jen české známky.
		assertThat(z.get("TZ201").mam()).isFalse();
		assertThat(z.get("TZ201").getVztah()).isEqualTo(EKesVztah.NORMAL);
	}

	@Test
	public void radkyZnamekNejsouKeseAniWaypointy() throws Exception {
		final KesBag bag = builder(FEED, db).getKesBag();
		final Iterable<String> jmena = iter(jmenaWaypointu(bag));
		assertThat(jmena).contains("GC12345");
		for (final String kod : List.of("TA0001aa", "TA0001ab", "TA0002aa", "TA0009aa", "PA2000aa", "TALS12", "PK0001ab")) {
			assertThat(jmena).doesNotContain(kod);
		}
	}

	/** Bez feedu známky nevzniknou, ale řádky známek se ani tak neukážou jako keše nebo obecné waypointy. */
	@Test
	public void bezFeeduSeRadkyZnamekJenSkryji() throws Exception {
		final KesBag bag = builder(db).getKesBag();
		assertThat(iter(jmenaWaypointu(bag))).containsExactly("GC12345");
	}

	/** Kód známky TA0001ab by bez prefixu měl stejný klíč jako keš GC0001AB z GPX; skupinu známek spojuje jen vazba, ne klíč jména. */
	@Test
	public void kodZnamkyNeniKlicemZdroje() throws Exception {
		final File gpx = new File(tmp.getRoot(), "a.gpx");
		java.nio.file.Files.writeString(gpx.toPath(), """
				<?xml version="1.0" encoding="UTF-8"?>
				<gpx version="1.0" creator="test" xmlns="http://www.topografix.com/GPX/1/0">
				<wpt lat="50.1" lon="14.4"><name>GC0001ab</name><sym>Geocache</sym></wpt>
				<wpt lat="50.1" lon="14.4"><name>GC12345</name><sym>Geocache</sym></wpt>
				</gpx>
				""");
		final File jenZnamky = new File(tmp.getRoot(), "jen-znamky.db3");
		java.nio.file.Files.copy(db.toPath(), jenZnamky.toPath());
		try (Connection c = DriverManager.getConnection("jdbc:sqlite:" + jenZnamky); Statement s = c.createStatement()) {
			s.execute("DELETE FROM geocache WHERE id = 'GC12345'");
		}
		final Map<File, KliceZdroje> klice = builder(jenZnamky, gpx).getKliceZdroju();
		assertThat(klice.get(jenZnamky).protina(klice.get(gpx))).isFalse();

		final Collection<String> predem = new GeogetLoader().jmenaPredem(db);
		assertThat(iter(predem)).containsExactly("GC12345");
	}
}
