package cz.geokuk.plugins.kesoid.importek;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.sql.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.*;
import org.junit.rules.TemporaryFolder;
import org.junit.rules.TestName;

import cz.geokuk.framework.Event0;
import cz.geokuk.framework.ProgressModel;
import cz.geokuk.plugins.kesoid.KesBag;
import cz.geokuk.plugins.kesoid.genetika.Genom;
import cz.geokuk.plugins.kesoid.kind.KesoidPluginManager;
import cz.geokuk.plugins.kesoid.mvc.GccomNick;
import cz.geokuk.plugins.kesoid.mvc.GsakParametryNacitani;
import cz.geokuk.plugins.kesoid.mvc.KesoidModel;
import cz.geokuk.smoke.SyntetickaDatabazeGsaku;
import cz.geokuk.util.file.KeFile;

/**
 * Srovnávací test přestavby načítání (#932, krok 0): výsledek načtení dnešním kódem je zachycený v textových vzorech ({@link OtiskNacteni}). Každá další změna načítání
 * musí vzory zachovat, nebo je záměrně obnovit ({@code -Dnacteni.prepsat=true}) a rozdíl popsat. Test čte jen přes {@link MultiNacitac} a to, co vydávají
 * {@link MultiNacitac} a {@link KesBag}, nevolá builder ani procáky.
 *
 * <p>
 * Vzory případů pro zlepšení Z1 až Z5 z návrhu zachycují dnešní chování, i když je špatné.
 */
public class OtiskNacteniTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();
	@Rule
	public TestName test = new TestName();

	private static final String NAMESPACE_GPXG = "https://www.geoget.cz/GpxExtensions/v2";

	private File koren;
	private File gpx;
	private File geoget;
	private File gsak;
	private File opensak;
	private final Set<File> vypnute = new HashSet<>();
	private final Genom genom = new Genom();
	private MultiNacitac nacitac;
	private KesBag zobrazene;
	private OtiskNacteni otisk;
	/** Časy souborů řídí test, pořadí zdrojů tak nezávisí na rychlosti disku ani na checkoutu. */
	private long hodiny = 1_700_000_000_000L;

	private Locale puvodniLocale;
	private TimeZone puvodniZona;

	private final ExecutorService jinyProgram = Executors.newCachedThreadPool();
	/** Zamčené databáze: uvolnění zámku a jeho dokončení. */
	private final Map<File, CountDownLatch> zamky = new LinkedHashMap<>();
	private final Map<File, Future<?>> drzeniZamku = new HashMap<>();

	@Before
	public void setUp() throws Exception {
		// Načítání i otisk nesmí záviset na nastavení stroje.
		puvodniLocale = Locale.getDefault();
		puvodniZona = TimeZone.getDefault();
		Locale.setDefault(Locale.forLanguageTag("cs-CZ"));
		TimeZone.setDefault(TimeZone.getTimeZone("Europe/Prague"));
		koren = tmp.getRoot().getCanonicalFile();
		gpx = new File(koren, "gpx");
		geoget = new File(koren, "geoget");
		gsak = new File(koren, "gsak");
		opensak = new File(koren, "opensak");
		nacitac = new MultiNacitac(model());
		otisk = new OtiskNacteni(koren);
	}

	@After
	public void tearDown() throws Exception {
		try {
			odemkni();
		} finally {
			jinyProgram.shutdownNow();
			Locale.setDefault(puvodniLocale);
			TimeZone.setDefault(puvodniZona);
		}
	}

	// ---------- případy ----------

	/** Data z {@code testData} (GPX, fotky ve složce i v zipu, databáze GeoGetu), malá syntetická databáze GSAKu a databáze OpenSAKu. */
	@Test(timeout = 120_000)
	public void zakladniData() throws Exception {
		zkopiruj(new File("testData/dev1/gkuk"), gpx);
		zkopiruj(new File("testData/dev1/gget"), geoget);
		final File gsakDb = new File(gsak, "Synteticka/sqlite.db3");
		Files.createDirectories(gsakDb.getParentFile().toPath());
		SyntetickaDatabazeGsaku.zapis(gsakDb, 12, 20);
		dotkniSe(gsakDb);
		final File os = new File(opensak, "opensak.db");
		zalozOpensak(os);
		OpensakTestDb.vlozKes(os, 1, "GC1111", "Unknown Cache", 50.1, 14.4, "difficulty", 3.5, "terrain", 2.0, "container", "Small", "placed_by", "Kačer", "owner_name", "Kačer",
				"owner_id", "77", "hidden_date", "2015-03-04", "found", 1, "found_date", "2019-05-06", "encoded_hints", "pod kamenem", "elevation", 312.4, "favorite_points", 5);
		OpensakTestDb.vlozKes(os, 2, "GC2222", "Traditional Cache", 49.2, 16.6, "archived", 1, "available", 0);
		OpensakTestDb.vlozKes(os, 3, "GC3333", "Multi-cache", 49.5, 16.0, "available", 0);
		OpensakTestDb.vloz(os, "user_notes", "id", 1, "cache_id", 1, "corrected_lat", 50.2, "corrected_lon", 14.5, "is_corrected", 1, "updated_at", "2020-01-01");
		OpensakTestDb.vloz(os, "waypoints", "id", 1, "cache_id", 2, "prefix", "PK", "wp_type", "Parking Area", "name", "Parkoviště", "latitude", 49.21, "longitude", 16.61);
		OpensakTestDb.vloz(os, "waypoints", "id", 2, "cache_id", 3, "wp_code", "S13333", "wp_type", "Stages of a Multicache", "description", "Stage 1", "latitude", 49.51,
				"longitude", 16.01);
		OpensakTestDb.vloz(os, "waypoints", "id", 3, "cache_id", 3, "prefix", "RP", "wp_type", "Reference Point", "name", "Bez souřadnic");
		dotkniSe(os);
		nacti("všechny zdroje");
		porovnej("zakladni-data");
	}

	/** Stejné keše v databázi GeoGetu a v GPX, kopie z GPX s nálezem; pak se GPX změní a je novější. */
	@Test(timeout = 120_000)
	public void geogetAGpx() throws Exception {
		final File kopie = gpx("kopie.gpx", kes("GC0001", "gpx", "2021-03-04"), kes("GC0002", "gpx", null), kes("GC0003", "gpx", null),
				pridavny("FN0003", 50.12, 14.42, "Final Location"), kes("GC0004", "gpx", "2022-02-02"));
		final File db = new File(geoget, "kese.db3");
		zalozGeoget(db);
		geogetKes(db, "GC0001", "Traditional Cache", 0, 0);
		geogetKes(db, "GC0002", "Multi-cache", 0, 20190102);
		geogetKes(db, "GC0003", "Unknown Cache", 1, 0);
		geogetWpt(db, "GC0003", "PK", "Parking Area", "Parkoviště");
		dotkniSe(db);
		nacti("databáze novější než GPX");
		Files.write(kopie.toPath(), ImportKesiTest.gpx(kes("GC0001", "gpx2", "2021-03-04"), kes("GC0002", "gpx2", null), kes("GC0003", "gpx2", null),
				pridavny("FN0003", 50.12, 14.42, "Final Location")).getBytes(StandardCharsets.UTF_8));
		dotkniSe(kopie);
		nacti("GPX změněný, novější než databáze");
		porovnej("geoget-a-gpx");
	}

	/**
	 * Geodetické body a waymarky kategorie „Czech Geodetic Points“ v různých souborech: bod v ETRS i bez něj, přidružený bod (druhé kolo), waymark bez bodu a obyčejný
	 * waymark. Pak se změní soubor s waymarky (vazba {@code cgp:}), vypne se a zase zapne.
	 */
	@Test(timeout = 120_000)
	public void geodetickeBodyAWaymarky() throws Exception {
		gpx("cgp.gpx", cgp("GC12AB34", "1234-56.1", "Traditional Cache"), cgp("GC12AB35", "1234-56.1 (ETRS)", "Traditional Cache"),
				cgp("GC12AB36", "1234-56.2", "Letterbox Hybrid"), cgp("GC12AB37", "7777-77.2", "Unknown Cache"));
		final File wm = gpx("wm.gpx", waymark("WM1234", "Czech Geodetic Points", "Bod 1234-56 Horní"), waymark("WM5555", "Czech Geodetic Points", "Bod 5555-55 Nikde"),
				waymark("WM7777", "Lookout Towers", "Rozhledna"));
		final File jine = gpx("jine.gpx", kes("GC0100", "jine", null));
		nacti("vše");
		Files.write(wm.toPath(), ImportKesiTest.gpx(waymark("WM1234", "Czech Geodetic Points", "Bod 1234-56 Dolní"), waymark("WM7777", "Lookout Towers", "Rozhledna"))
				.getBytes(StandardCharsets.UTF_8));
		dotkniSe(wm);
		nacti("změněný soubor s waymarky");
		vypnute.add(wm);
		nacti("waymarky vypnuté");
		vypnute.clear();
		nacti("waymarky zapnuté");
		vypnute.add(jine);
		nacti("vypnutý nesouvisející soubor");
		porovnej("geodeticke-body-a-waymarky");
	}

	/** Kola dispatcheru: waypoint dřív než jeho keš (v jednom souboru i z novějšího souboru), finálka na úvodních souřadnicích, waypoint bez keše. */
	@Test(timeout = 120_000)
	public void kolaDispatcheru() throws Exception {
		gpx("a-stary.gpx", kes("GC0002", "a", null), kesNa("GC0003", "a", 50.3, 14.3), pridavny("FN0003", 50.3, 14.3, "Final Location"));
		gpx("b-novy.gpx", pridavny("FN0001", 50.11, 14.41, "Final Location"), kes("GC0001", "b", null), pridavny("PK0002", 50.21, 14.21, "Parking Area"),
				pridavny("FN0099", 50.22, 14.22, "Final Location"));
		nacti("vše");
		porovnej("kola-dispatcheru");
	}

	/** Waypointy GPX bez jména (i bez souřadnic a na 0, 0) ve dvou souborech; po vypnutí novějšího, který se četl první, se jména přečíslují. */
	@Test(timeout = 120_000)
	public void bezejmenneWaypointy() throws Exception {
		gpx("a.gpx", "<wpt lat=\"50.3\" lon=\"14.3\"><sym>Waypoint</sym><desc>první</desc></wpt>\n", "<wpt><sym>Waypoint</sym><desc>bez souřadnic</desc></wpt>\n",
				"<wpt lat=\"0\" lon=\"0\"><sym>Waypoint</sym><desc>na nule</desc></wpt>\n", "<wpt lat=\"91\" lon=\"14\"><sym>Waypoint</sym><desc>mimo rozsah</desc></wpt>\n");
		final File b = gpx("b.gpx", "<wpt lat=\"50.4\" lon=\"14.4\"><sym>Waypoint</sym><desc>v b</desc></wpt>\n", "<wpt lat=\"50.41\" lon=\"14.41\"><name>JMENO</name><sym>Waypoint</sym></wpt>\n");
		nacti("oba soubory");
		vypnute.add(b);
		nacti("b.gpx vypnutý");
		porovnej("bezejmenne-waypointy");
	}

	/** Zamčená databáze GeoGetu s keší, jejíž kopie s nálezem je ve starším GPX. Keše zamčené databáze se převezmou z minula. */
	@Test(timeout = 300_000)
	public void zamcenaDatabaze() throws Exception {
		final File starsi = gpx("a-stary.gpx", kes("GC0001", "stary", "2021-03-04"), kes("GC0003", "stary", null));
		final File db = new File(geoget, "novy.db3");
		zalozGeoget(db);
		geogetKes(db, "GC0001", "Traditional Cache", 0, 0);
		geogetKes(db, "GC0002", "Traditional Cache", 0, 20200505);
		geogetWpt(db, "GC0002", "PK", "Parking Area", "Parkoviště");
		dotkniSe(db);
		gpx("c-jiny.gpx", kes("GC0009", "jiny", null));
		nacti("vše odemčené");
		zamkni(db);
		final long cas = starsi.lastModified();
		Files.write(starsi.toPath(), ImportKesiTest.gpx(kes("GC0001", "stary", "2015-06-07"), kes("GC0003", "stary", null)).getBytes(StandardCharsets.UTF_8));
		Assert.assertTrue(starsi.setLastModified(cas - 5_000));
		nacti("databáze zamčená, starší GPX změněný");
		vypnute.add(starsi);
		nacti("databáze zamčená, starší GPX vypnutý");
		nacti("databáze pořád zamčená, nic jiného se nezměnilo");
		vypnute.clear();
		odemkni();
		nacti("databáze odemčená, vše zapnuté");
		porovnej("zamcena-databaze");
	}

	/** Převzetí skupiny zdrojů bez čtení, její rozpuštění změnou člena a změna nesouvisejícího zdroje. */
	@Test(timeout = 120_000)
	public void prevzataSkupina() throws Exception {
		final File a = gpx("a.gpx", kes("GC0001", "a", "2020-01-01"), kes("GC0002", "a", null));
		gpx("b.gpx", kes("GC0002", "b", null), kes("GC0003", "b", null));
		final File c = gpx("c.gpx", kes("GC0100", "c", null));
		nacti("vše");
		Files.write(c.toPath(), ImportKesiTest.gpx(kes("GC0100", "c2", null), kes("GC0101", "c2", null)).getBytes(StandardCharsets.UTF_8));
		dotkniSe(c);
		nacti("změněný c.gpx, skupina a+b převzatá");
		vypnute.add(c);
		nacti("c.gpx vypnutý");
		nacti("beze změny");
		Files.write(a.toPath(), ImportKesiTest.gpx(kes("GC0001", "a2", null), kes("GC0002", "a2", null), kes("GC0100", "a2", null)).getBytes(StandardCharsets.UTF_8));
		dotkniSe(a);
		vypnute.clear();
		nacti("a.gpx změněný a překrývá se s c.gpx");
		porovnej("prevzata-skupina");
	}

	/** Databáze vypnutá od startu se zapne: překryv s převzatou skupinou se pozná z kódů předem. */
	@Test(timeout = 120_000)
	public void zapnutiDatabazeVypnuteOdStartu() throws Exception {
		final File a = new File(geoget, "a.db3");
		zalozGeoget(a);
		geogetKes(a, "GC0001", "Traditional Cache", 0, 0);
		geogetKes(a, "GC0002", "Traditional Cache", 0, 0);
		geogetWpt(a, "GC0001", "PK", "Parking Area", "Parkoviště");
		dotkniSe(a);
		final File b = new File(geoget, "b.db3");
		zalozGeoget(b);
		geogetKes(b, "GC0001", "Multi-cache", 0, 20180101);
		geogetKes(b, "GC0003", "Traditional Cache", 0, 0);
		dotkniSe(b);
		gpx("c.gpx", kes("GC0100", "c", null));
		vypnute.add(b);
		nacti("b.db3 vypnutá");
		vypnute.clear();
		nacti("b.db3 zapnutá");
		porovnej("zapnuti-databaze-vypnute-od-startu");
	}

	/** Změna jednoho ze dvou zdrojů se stejnou keší: nejdřív novějšího, pak staršího, který tím vyhraje. */
	@Test(timeout = 120_000)
	public void zmenaJednohoZeDvou() throws Exception {
		final File a = gpx("a.gpx", kes("GC0001", "a", null), kes("GC0002", "a", null));
		final File b = gpx("b.gpx", kes("GC0001", "b", "2020-02-02"));
		nacti("vše");
		Files.write(b.toPath(), ImportKesiTest.gpx(kes("GC0001", "b2", "2020-02-02")).getBytes(StandardCharsets.UTF_8));
		dotkniSe(b);
		nacti("změněný novější b.gpx");
		Files.write(a.toPath(), ImportKesiTest.gpx(kes("GC0001", "a2", null), kes("GC0002", "a2", null)).getBytes(StandardCharsets.UTF_8));
		dotkniSe(a);
		nacti("změněný starší a.gpx, teď nejnovější");
		porovnej("zmena-jednoho-ze-dvou");
	}

	/** GSAK: záznam typu O s kódem GC nalezený i nenalezený, waypoint s kódem bez přípony rodiče, keš mimo GC s waypointem, opravené souřadnice. */
	@Test(timeout = 120_000)
	public void gsak() throws Exception {
		final File db = zalozGsak("Test");
		gsakKes(db, "GC1001", "O", "2020-05-05", 50.01, 14.01);
		gsakKes(db, "GC1002", "O", "", 50.02, 14.02);
		gsakKes(db, "GC1003", "T", "", 50.03, 14.03);
		gsakWpt(db, "GC1003", "PKXYZ1", "PK", "Parking Area", 50.031, 14.031);
		gsakWpt(db, "GC1003", "FN1003", "FN", "Final Location", 50.032, 14.032);
		gsakKes(db, "OC1004", "T", "", 50.04, 14.04);
		gsakWpt(db, "OC1004", "PK1004", "PK", "Parking Area", 50.041, 14.041);
		gsakKes(db, "GC1005", "M", "2021-01-01", 50.05, 14.05);
		sql(db, "UPDATE Caches SET LatOriginal = 50.0, LonOriginal = 14.0 WHERE Code = 'GC1005'");
		gsakKes(db, "GC1007", "T", "", 50.07, 14.07);
		gsakKes(db, "MU1007", "O", "", 50.071, 14.071);
		gsakKes(db, "MZ1008", "Y", "2020-08-08", 50.08, 14.08);
		dotkniSe(db);
		nacti("vše");
		porovnej("gsak");
	}

	/** OpenSAK: keš mimo GC s waypointem a keš GC s waypointem. */
	@Test(timeout = 120_000)
	public void opensak() throws Exception {
		final File db = new File(opensak, "kese.db");
		zalozOpensak(db);
		OpensakTestDb.vlozKes(db, 1, "OC1004", "Traditional Cache", 50.04, 14.04);
		OpensakTestDb.vlozKes(db, 2, "GC1006", "Multi-cache", 50.06, 14.06, "found", 1, "found_date", "2018-08-08");
		OpensakTestDb.vloz(db, "waypoints", "id", 1, "cache_id", 1, "prefix", "PK", "wp_type", "Parking Area", "name", "Parkoviště", "latitude", 50.041, "longitude", 14.041);
		OpensakTestDb.vloz(db, "waypoints", "id", 2, "cache_id", 2, "prefix", "S1", "wp_type", "Stages of a Multicache", "name", "Stage", "latitude", 50.061, "longitude", 14.061);
		dotkniSe(db);
		nacti("vše");
		porovnej("opensak");
	}

	/**
	 * Z1: nenalezený a nalezený waymark v databázi GeoGetu a GSAKu, i kategorie „Czech Geodetic Points“ s geodetickým bodem v GPX; waymark této kategorie z OpenSAKu
	 * doplní geodetický bod jako dosud. V GSAKu i záznam typu Y s kódem GC.
	 */
	@Test(timeout = 120_000)
	public void z1WaymarkyZDatabazi() throws Exception {
		gpx("cgp.gpx", cgp("GC12AB34", "1234-56.1", "Traditional Cache"), cgp("GC23BC45", "2345-67.1", "Traditional Cache"), cgp("GC34CD56", "3456-78.1", "Traditional Cache"),
				cgp("GC45DE67", "4567-89.1", "Traditional Cache"), cgp("GC56EF78", "5678-90.1", "Traditional Cache"));
		final File gg = new File(geoget, "waymarky.db3");
		zalozGeoget(gg);
		geogetKes(gg, "WM0001", "Czech Geodetic Points", 0, 0, "Bod 1234-56 Horní");
		geogetKes(gg, "WM0002", "Czech Geodetic Points", 0, 20190303, "Bod 2345-67 Dolní");
		geogetKes(gg, "WM0003", "Lookout Towers", 0, 0, "Rozhledna");
		geogetKes(gg, "WM0004", "Lookout Towers", 0, 20190404, "Vyhlídka");
		dotkniSe(gg);
		final File gs = zalozGsak("Waymarky");
		gsakKes(gs, "WM0011", "Y", "", 50.11, 14.11, "Bod 3456-78 Horní");
		gsakKes(gs, "WM0012", "Y", "2020-06-06", 50.12, 14.12, "Bod 4567-89 Dolní");
		gsakKes(gs, "WM0013", "Y", "", 50.13, 14.13, "Rozhledna GSAK");
		gsakKes(gs, "GC2001", "Y", "2020-07-07", 50.14, 14.14, "Waymark s kódem GC nalezený");
		gsakKes(gs, "GC2002", "Y", "", 50.15, 14.15, "Waymark s kódem GC nenalezený");
		dotkniSe(gs);
		final File os = new File(opensak, "waymarky.db");
		zalozOpensak(os);
		OpensakTestDb.vlozKes(os, 1, "WM0021", "Czech Geodetic Points", 50.21, 14.21, "name", "Bod 5678-90 Horní");
		OpensakTestDb.vlozKes(os, 2, "WM0022", "Lookout Towers", 50.22, 14.22, "name", "Rozhledna OpenSAK");
		dotkniSe(os);
		nacti("vše");
		porovnej("z1-waymarky-z-databazi");
	}

	/** Z2: keš OC1A2B s parkovištěm, waymark WM1A2B a munzee MU1A2B s waypointy v databázi GeoGetu vedle keše GC1A2B a bez ní. */
	@Test(timeout = 120_000)
	public void z2OcKesGeoget() throws Exception {
		final File db = new File(geoget, "oc.db3");
		zalozGeoget(db);
		geogetKes(db, "OC1A2B", "Traditional Cache", 0, 0);
		geogetWpt(db, "OC1A2B", "PK", "Parking Area", "Parkoviště OC");
		geogetKes(db, "WM1A2B", "Lookout Towers", 0, 0, "Rozhledna");
		geogetWpt(db, "WM1A2B", "P2", "Parking Area", "Parkoviště WM");
		geogetKes(db, "MU1A2B", "Munzee", 0, 0);
		geogetWpt(db, "MU1A2B", "P3", "Parking Area", "Parkoviště MU");
		dotkniSe(db);
		z2SGcABez();
		porovnej("z2-oc-kes-geoget");
	}

	/** Z2: keš OC1A2B s parkovištěm v databázi GSAKu vedle keše GC1A2B a bez ní, k tomu waypoint, jehož kód nekončí příponou rodiče. */
	@Test(timeout = 120_000)
	public void z2OcKesGsak() throws Exception {
		final File db = zalozGsak("Oc");
		gsakKes(db, "OC1A2B", "T", "", 50.5, 14.5);
		gsakWpt(db, "OC1A2B", "PK1A2B", "PK", "Parking Area", 50.51, 14.51);
		gsakKes(db, "GC7777", "T", "", 50.7, 14.7);
		gsakWpt(db, "GC7777", "FN1A2B", "FN", "Final Location", 50.71, 14.71);
		dotkniSe(db);
		z2SGcABez();
		porovnej("z2-oc-kes-gsak");
	}

	/** Z2: keš OC1A2B s parkovištěm v databázi OpenSAKu vedle keše GC1A2B a bez ní. */
	@Test(timeout = 120_000)
	public void z2OcKesOpensak() throws Exception {
		final File db = new File(opensak, "oc.db");
		zalozOpensak(db);
		OpensakTestDb.vlozKes(db, 1, "OC1A2B", "Traditional Cache", 50.5, 14.5);
		OpensakTestDb.vloz(db, "waypoints", "id", 1, "cache_id", 1, "prefix", "PK", "wp_type", "Parking Area", "name", "Parkoviště OC", "latitude", 50.51, "longitude", 14.51);
		dotkniSe(db);
		z2SGcABez();
		porovnej("z2-oc-kes-opensak");
	}

	private void z2SGcABez() throws Exception {
		final File gc = gpx("gc.gpx", kesNa("GC1A2B", "gpx", 50.6, 14.6));
		nacti("vedle keše GC1A2B");
		vypnute.add(gc);
		nacti("bez keše GC1A2B");
	}

	/** Z3: munzee ve dvou GPX, starší kopie s nálezem. */
	@Test(timeout = 120_000)
	public void z3MunzeeNalezDuplicity() throws Exception {
		gpx("a-stary.gpx", munzee("MZ0001", "Geocache Found"), munzee("MU0002", "Geocache Found"), kes("GC0001", "stary", "2019-09-09"));
		gpx("b-novy.gpx", munzee("MZ0001", "Geocache"), munzee("MU0002", "Geocache"), kes("GC0001", "novy", null));
		nacti("vše");
		porovnej("z3-munzee-nalez-duplicity");
	}

	/** Z4: kešoidy GeoGetu s prefixem OC a TA, nalezené i nenalezené; munzee MZ nalezená i nenalezená je munzee (Z1). */
	@Test(timeout = 120_000)
	public void z4GeogetPrefixyMimoGc() throws Exception {
		final File db = new File(geoget, "prefixy.db3");
		zalozGeoget(db);
		geogetKes(db, "OC0001", "Traditional Cache", 0, 0);
		geogetKes(db, "OC0002", "Traditional Cache", 0, 20170707);
		geogetKes(db, "TA0001", "Adventure Lab", 0, 0);
		geogetKes(db, "TA0002", "Adventure Lab", 0, 20170808);
		geogetKes(db, "MU0003", "Munzee", 0, 0);
		geogetKes(db, "MZ0004", "Munzee", 0, 0);
		geogetKes(db, "MZ0005", "Munzee", 0, 20170909);
		dotkniSe(db);
		nacti("vše");
		porovnej("z4-geoget-prefixy-mimo-gc");
	}

	/** Z5: dvě fotky IMG_0001.jpg ve dvou složkách. */
	@Test(timeout = 120_000)
	public void z5FotkySeStejnymJmenem() throws Exception {
		final File fotky = new File("testData/dev1/gkuk/fotky/fotky - Chřiby");
		final File prvni = new File(gpx, "vylet-a/IMG_0001.jpg");
		final File druha = new File(gpx, "vylet-b/IMG_0001.jpg");
		Files.createDirectories(prvni.getParentFile().toPath());
		Files.createDirectories(druha.getParentFile().toPath());
		Files.copy(new File(fotky, "DSC04938.jpg").toPath(), prvni.toPath());
		Files.copy(new File(fotky, "DSC04996.jpg").toPath(), druha.toPath());
		dotkniSe(prvni);
		dotkniSe(druha);
		nacti("obě fotky");
		porovnej("z5-fotky-se-stejnym-jmenem");
	}

	/**
	 * Hint a výšku keše z databáze GeoGetu čte keš až při zobrazení. Tady se keše databáze poprvé zobrazí (zapíšou do otisku) až jako převzaté: nejdřív ze skupiny, která se
	 * nečetla, pak ze zamčené databáze. Mezitím se v databázi změní hint, změněná databáze se čte znovu.
	 */
	@Test(timeout = 300_000)
	public void lineUdajePrevzatychKesi() throws Exception {
		final File db = new File(geoget, "kese.db3");
		zalozGeoget(db);
		geogetKes(db, "GC0001", "Traditional Cache", 0, 0);
		geogetKes(db, "GC0002", "Multi-cache", 0, 0);
		geogetWpt(db, "GC0002", "PK", "Parking Area", "Parkoviště");
		dotkniSe(db);
		final File jiny = gpx("jiny.gpx", kes("GC0100", "jiny", null));
		nactiBezOtisku("vše, otisk se nezapíše");
		Files.write(jiny.toPath(), ImportKesiTest.gpx(kes("GC0100", "jiny2", null)).getBytes(StandardCharsets.UTF_8));
		dotkniSe(jiny);
		nacti("změněný jiny.gpx, databáze převzatá bez čtení");
		sql(db, "UPDATE geolist SET hint = 'změněný hint, který je delší než začátek zapisovaný do vzoru' WHERE id = 'GC0001'");
		dotkniSe(db);
		nactiBezOtisku("změněný hint v databázi, otisk se nezapíše");
		zamkni(db);
		Files.write(jiny.toPath(), ImportKesiTest.gpx(kes("GC0100", "jiny3", null)).getBytes(StandardCharsets.UTF_8));
		dotkniSe(jiny);
		nacti("databáze zamčená, keše převzaté z minula");
		porovnej("line-udaje-prevzatych-kesi");
	}

	/** Převzatá skupina se překrývá se dvěma znovu zapnutými databázemi; důvody rozpuštění jsou v otisku seřazené. */
	@Test(timeout = 120_000)
	public void rozpusteniKvuliDvemaZdrojum() throws Exception {
		final File a = new File(geoget, "a.db3");
		zalozGeoget(a);
		geogetKes(a, "GC0001", "Traditional Cache", 0, 0);
		geogetKes(a, "GC0002", "Traditional Cache", 0, 0);
		geogetKes(a, "GC0003", "Traditional Cache", 0, 0);
		dotkniSe(a);
		final File b = new File(geoget, "b.db3");
		zalozGeoget(b);
		geogetKes(b, "GC0001", "Multi-cache", 0, 0);
		dotkniSe(b);
		final File d = new File(geoget, "d.db3");
		zalozGeoget(d);
		geogetKes(d, "GC0002", "Unknown Cache", 0, 0);
		geogetKes(d, "GC0003", "Unknown Cache", 0, 0);
		dotkniSe(d);
		gpx("c.gpx", kes("GC0100", "c", null));
		vypnute.add(b);
		vypnute.add(d);
		nacti("b.db3 a d.db3 vypnuté");
		vypnute.clear();
		nacti("b.db3 a d.db3 zapnuté");
		porovnej("rozpusteni-kvuli-dvema-zdrojum");
	}

	/** Každý vzor patří k testu a každý test, který porovnává, má vzor; osiřelý vzor po přejmenování nebo smazání případu by jinak zůstal. */
	@Test
	public void vzoryOdpovidajiPripadum() throws Exception {
		final SortedSet<String> pripady = new TreeSet<>();
		for (final java.lang.reflect.Method m : OtiskNacteniTest.class.getDeclaredMethods()) {
			if (m.isAnnotationPresent(Test.class) && !m.getName().equals("vzoryOdpovidajiPripadum")) {
				pripady.add(pripad(m.getName()));
			}
		}
		final SortedSet<String> vzory = new TreeSet<>();
		for (final String jmeno : Objects.requireNonNull(new File("src/test/resources/nacteni").list())) {
			vzory.add(jmeno.replaceFirst("\\.txt$", ""));
		}
		Assert.assertEquals(pripady, vzory);
	}

	/** Jméno vzoru podle jména testu: zakladniData → zakladni-data. */
	private static String pripad(final String metoda) {
		return metoda.replaceAll("([A-Z])", "-$1").toLowerCase(Locale.ROOT);
	}

	// ---------- načtení a otisk ----------

	/** Načte, ale otisk nezapíše; kešoidy, které se jen převezmou, se tak poprvé zobrazí až v dalším načtení. */
	private void nactiBezOtisku(final String popis) throws Exception {
		nacitac.setRootDirs(true, slozka(gpx), slozka(geoget), slozka(gsak), slozka(opensak), Collections.<File> emptySet());
		final KesBag bag = nacitac.nacti(new CompletableFuture<Void>(), genom);
		if (bag != null) {
			zobrazene = bag;
		}
		otisk.preskoc(popis, bag);
	}


	private void nacti(final String popis) throws Exception {
		nacitac.setRootDirs(true, slozka(gpx), slozka(geoget), slozka(gsak), slozka(opensak), Collections.<File> emptySet());
		// Jako v programu běží načtení s nezrušenou úlohou. Jen s ní čeká DatabazeJinehoProgramu na zámek databáze s vlastním limitem; bez ní by čtení
		// zamčené databáze viselo na výchozím čekání SQLite.
		final KesBag bag = nacitac.nacti(new CompletableFuture<Void>(), genom);
		if (bag != null) {
			zobrazene = bag;
		}
		// Hint a výšku keše z databáze GeoGetu čte otisk až teď; zamčená databáze by je nepustila, a tak se na zápis otisku zámky uvolní.
		final List<File> zamcene = odemkni();
		otisk.zapis(popis, nacitac, bag, zobrazene);
		for (final File db : zamcene) {
			zamkni(db);
		}
	}

	private void porovnej(final String pripad) throws IOException {
		Assert.assertEquals("vzor se jmenuje podle testu", pripad(test.getMethodName()), pripad);
		OtiskNacteni.porovnej(pripad, otisk.text());
	}

	private static File slozka(final File f) {
		return f.isDirectory() ? f : null;
	}

	private void dotkniSe(final File f) {
		hodiny += 10_000;
		Assert.assertTrue(f.toString(), f.setLastModified(hodiny));
	}

	/** Zkopíruje strom a souborům dá časy v pořadí relativních cest, aby pořadí zdrojů nezáviselo na checkoutu. */
	private void zkopiruj(final File odkud, final File kam) throws IOException {
		final List<Path> soubory;
		try (Stream<Path> s = Files.walk(odkud.toPath())) {
			soubory = s.filter(Files::isRegularFile).sorted(Comparator.comparing(p -> OtiskNacteni.nfc(odkud.toPath().relativize(p).toString().replace('\\', '/')))).collect(Collectors.toList());
		}
		for (final Path p : soubory) {
			final Path cil = kam.toPath().resolve(odkud.toPath().relativize(p).toString());
			Files.createDirectories(cil.getParent());
			Files.copy(p, cil);
			dotkniSe(cil.toFile());
		}
	}

	// ---------- GPX ----------

	private File gpx(final String jmeno, final String... wpts) throws IOException {
		Files.createDirectories(gpx.toPath());
		final File f = new File(gpx, jmeno);
		Files.write(f.toPath(), ImportKesiTest.gpx(wpts).getBytes(StandardCharsets.UTF_8));
		dotkniSe(f);
		return f;
	}

	/** Keš na 50.1, 14.4; autor nese jméno zdroje, aby bylo poznat, čí kopie vyhrála; datum nálezu null = nenalezená. */
	private static String kes(final String kod, final String zdroj, final String nalezeno) {
		final String extra = nalezeno == null ? "" : "<gpxg:GeogetExtension xmlns:gpxg=\"" + NAMESPACE_GPXG + "\"><gpxg:Found>" + nalezeno + "</gpxg:Found></gpxg:GeogetExtension>";
		return ImportKesiTest.kes(kod, nalezeno == null ? "Geocache" : "Geocache Found", "Traditional Cache", zdroj, 1, true, false, "2", extra);
	}

	private static String kesNa(final String kod, final String zdroj, final double lat, final double lon) {
		return kes(kod, zdroj, null).replace("lat=\"50.1\" lon=\"14.4\"", String.format(Locale.ROOT, "lat=\"%s\" lon=\"%s\"", lat, lon));
	}

	private static String pridavny(final String jmeno, final double lat, final double lon, final String typ) {
		return String.format(Locale.ROOT, "<wpt lat=\"%s\" lon=\"%s\"><name>%s</name><desc>%s %s</desc><sym>%s</sym><type>Waypoint|%s</type></wpt>%n", lat, lon, jmeno, typ, jmeno,
				typ, typ);
	}

	private static String munzee(final String kod, final String sym) {
		return ImportKesiTest.kes(kod, sym, "Munzee", "Munzar", 5, true, false, "1", "");
	}

	private static String cgp(final String kod, final String bod, final String typ) {
		return "<wpt lat=\"49.5\" lon=\"15.5\"><name>" + kod + "</name><sym>Geocache</sym><type>Geocache|" + typ + "</type>"
				+ "<groundspeak:cache available=\"True\" archived=\"False\" xmlns:groundspeak=\"http://www.groundspeak.com/cache/1/0/1\"><groundspeak:name>" + bod
				+ "</groundspeak:name><groundspeak:placed_by>DATAZ</groundspeak:placed_by><groundspeak:owner id=\"7\">DATAZ</groundspeak:owner><groundspeak:type>" + typ
				+ "</groundspeak:type><groundspeak:encoded_hints>Bod " + bod + "</groundspeak:encoded_hints></groundspeak:cache></wpt>\n";
	}

	private static String waymark(final String kod, final String kategorie, final String nazev) {
		return "<wpt lat=\"49.5\" lon=\"15.5\"><name>" + kod + "</name><sym>Waymark</sym><type>" + kategorie + "</type><url>http://waymarking.com/" + kod + "</url><urlname>" + nazev
				+ "</urlname></wpt>\n";
	}

	// ---------- databáze ----------

	private static void sql(final File db, final String prikaz, final Object... hodnoty) throws SQLException {
		try (Connection c = DriverManager.getConnection("jdbc:sqlite:" + db); PreparedStatement ps = c.prepareStatement(prikaz)) {
			for (int i = 0; i < hodnoty.length; i++) {
				ps.setObject(i + 1, hodnoty[i]);
			}
			ps.executeUpdate();
		}
	}

	/** Databáze GeoGetu se schématem z {@code geoget-schema.sql}. */
	private static void zalozGeoget(final File db) throws Exception {
		Files.createDirectories(db.getParentFile().toPath());
		final String schema;
		try (InputStream in = OtiskNacteniTest.class.getResourceAsStream("/geoget-schema.sql")) {
			schema = new String(in.readAllBytes(), StandardCharsets.UTF_8);
		}
		try (Connection c = DriverManager.getConnection("jdbc:sqlite:" + db); Statement s = c.createStatement()) {
			for (final String prikaz : schema.split(";")) {
				if (!prikaz.trim().isEmpty()) {
					s.execute(prikaz);
				}
			}
		}
	}

	private static void geogetKes(final File db, final String kod, final String typ, final int stav, final long nalezeno) throws SQLException {
		geogetKes(db, kod, typ, stav, nalezeno, "Keš " + kod);
	}

	/** Keš na 50.1, 14.4 posunutá podle pořadí v databázi; hint v tabulce geolist. */
	private static void geogetKes(final File db, final String kod, final String typ, final int stav, final long nalezeno, final String nazev) throws SQLException {
		sql(db, "INSERT INTO geocache (id, x, y, name, author, cachetype, cachesize, difficulty, terrain, cachestatus, dthidden, dtfound, country, state, gs_ownerid)"
				+ " VALUES (?, 50.1 + (SELECT count(*) FROM geocache) / 100.0, 14.4, ?, ?, ?, 'Regular', '2', '3', ?, 20200101, ?, 'Czech Republic', 'Praha', '1')", kod, nazev,
				db.getName(), typ, stav, nalezeno);
		sql(db, "INSERT INTO geolist (id, shortdesc, hint) VALUES (?, 'popis', ?)", kod, "hint " + kod);
		// Nadmořská výška je tag kategorie Elevation, keš ji čte až při zobrazení.
		sql(db, "INSERT OR IGNORE INTO geotagcategory (key, value) VALUES (1, 'Elevation')");
		sql(db, "INSERT INTO geotagvalue (value) VALUES (CAST(300 + (SELECT count(*) FROM geocache) AS TEXT))");
		sql(db, "INSERT INTO geotag (id, ptrkat, ptrvalue) VALUES (?, 1, (SELECT max(key) FROM geotagvalue))", kod);
	}

	private static void geogetWpt(final File db, final String kodKese, final String prefix, final String typ, final String nazev) throws SQLException {
		sql(db, "INSERT INTO waypoint (id, x, y, name, prefixid, wpttype) VALUES (?, 50.15, 14.45, ?, ?, ?)", kodKese, nazev, prefix, typ);
	}

	/** Databáze GSAKu se schématem syntetické databáze, bez keší; složka GSAKu má podsložku na databázi. */
	private File zalozGsak(final String jmeno) throws Exception {
		final File db = new File(gsak, jmeno + "/sqlite.db3");
		Files.createDirectories(db.getParentFile().toPath());
		SyntetickaDatabazeGsaku.zapis(db, 0, 0);
		return db;
	}

	private static void gsakKes(final File db, final String kod, final String typ, final String nalezeno, final double lat, final double lon) throws SQLException {
		gsakKes(db, kod, typ, nalezeno, lat, lon, "Keš " + kod);
	}

	private static void gsakKes(final File db, final String kod, final String typ, final String nalezeno, final double lat, final double lon, final String nazev) throws SQLException {
		sql(db, "INSERT INTO Caches VALUES (?, ?, 'Kačer', 0, ?, 'Small', 'Brno', 'Czech Republic', '2.5', ?, ?, ?, 9, 'Kačer', '2012-05-07', 'Jihomoravsky kraj', 0, '1.5',"
				+ " 0, 0, 250, 3)", kod, nazev, typ, nalezeno, lat, lon);
		sql(db, "INSERT INTO CacheMemo VALUES (?, 'popis', ?)", kod, "hint " + kod);
	}

	private static void gsakWpt(final File db, final String rodic, final String kod, final String prefix, final String typ, final double lat, final double lon) throws SQLException {
		sql(db, "INSERT INTO Waypoints VALUES (?, ?, ?, ?, ?, ?, ?, 0, '', 0, 0)", rodic, kod, prefix, typ + " " + kod, typ, lat, lon);
	}

	private static void zalozOpensak(final File db) throws Exception {
		Files.createDirectories(db.getParentFile().toPath());
		OpensakTestDb.zaloz(db, OpensakTestDb.verze());
	}

	// ---------- zámky ----------

	/** Jiný program drží databázi zamčenou, dokud ji test neodemkne. */
	private void zamkni(final File db) throws Exception {
		final CountDownLatch zamceno = new CountDownLatch(1);
		final CountDownLatch pustit = new CountDownLatch(1);
		zamky.put(db, pustit);
		drzeniZamku.put(db, jinyProgram.submit(() -> {
			try (Connection c = DriverManager.getConnection("jdbc:sqlite:" + db); Statement s = c.createStatement()) {
				s.execute("BEGIN EXCLUSIVE");
				zamceno.countDown();
				pustit.await();
				s.execute("COMMIT");
			}
			return null;
		}));
		Assert.assertTrue("databáze se nezamkla", zamceno.await(30, TimeUnit.SECONDS));
	}

	/** Uvolní všechny zámky a počká, až jsou uvolněné; vrátí databáze, které byly zamčené. */
	private List<File> odemkni() throws Exception {
		final List<File> byly = new ArrayList<>(zamky.keySet());
		for (final File db : byly) {
			zamky.remove(db).countDown();
			drzeniZamku.remove(db).get(30, TimeUnit.SECONDS);
		}
		return byly;
	}

	// ---------- model ----------

	private KesoidModel model() {
		final ProgressModel progress = new ProgressModel();
		progress.inject(udalost -> {});
		final KesoidModel model = new KesoidModel() {
			private Set<String> casy = new LinkedHashSet<>();

			@Override
			public GccomNick getGccomNick() {
				return new GccomNick("Ja", 42);
			}

			@Override
			public GsakParametryNacitani getGsakParametryNacitani() {
				return new GsakParametryNacitani();
			}

			@Override
			public KesBag getVsechnyKesoidy() {
				return zobrazene;
			}

			@Override
			public void fire(final Event0<?> udalost) {}

			@Override
			public void setNacitaneZdroje(final InformaceOZdrojich zdroje) {}

			@Override
			public void zaradGsakDatabaze(final Set<File> databaze, final Set<File> nedostupne) {}

			@Override
			public void zaradOpensakDatabaze(final Set<File> databaze, final Set<File> nedostupne) {}

			@Override
			public void zaradGeogetDatabaze(final Set<File> databaze, final Set<File> nedostupne) {}

			@Override
			public boolean jeZdrojZapnut(final File zdroj) {
				return !vypnute.contains(zdroj);
			}

			@Override
			public boolean maSeNacist(final File zdroj) {
				return !vypnute.contains(zdroj);
			}

			@Override
			public boolean maSeNacist(final KeFile zdroj) {
				return maSeNacist(zdroj.getFile());
			}

			@Override
			public synchronized Set<String> getCasyDatZdroju() {
				return casy;
			}

			@Override
			public synchronized void setCasyDatZdroju(final Set<String> zaznamy) {
				casy = new LinkedHashSet<>(zaznamy);
			}
		};
		model.inject(progress);
		model.inject(new KesoidPluginManager());
		return model;
	}
}
