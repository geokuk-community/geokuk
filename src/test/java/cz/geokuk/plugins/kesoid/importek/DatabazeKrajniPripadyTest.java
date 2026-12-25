package cz.geokuk.plugins.kesoid.importek;

import static org.junit.Assert.*;

import java.io.File;
import java.io.IOException;
import java.sql.*;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Future;

import org.junit.*;
import org.junit.rules.TemporaryFolder;
import org.sqlite.Collation;

import cz.geokuk.framework.ProgressModel;
import cz.geokuk.plugins.kesoid.mvc.GsakParametryNacitani;
import cz.geokuk.plugins.kesoid.sestaveni.Vyska;

/** Databáze GeoGetu, GSAKu a OpenSAKu: zrušené načítání, cizí a poškozený soubor, neobvyklé hodnoty. */
public class DatabazeKrajniPripadyTest {

	private static final String GSAK_CACHES = "CREATE TABLE Caches (Code TEXT, Name TEXT, PlacedBy TEXT, CacheType TEXT, Difficulty TEXT, Terrain TEXT, Latitude REAL, Longitude REAL,"
			+ " LatOriginal REAL, LonOriginal REAL, FoundByMeDate TEXT, Elevation INTEGER)";

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private static void sql(final File db, final String... prikazy) throws SQLException {
		try (Connection c = DriverManager.getConnection("jdbc:sqlite:" + db); Statement s = c.createStatement()) {
			for (final String prikaz : prikazy) {
				s.execute(prikaz);
			}
		}
	}

	private static Map<String, Zaznam> nacti(final Nacitac0 nacitac, final File db, final Future<?> future) throws IOException {
		final Map<String, Zaznam> w = new LinkedHashMap<>();
		final ProgressModel progress = new ProgressModel();
		progress.inject(udalost -> {});
		nacitac.nacti(db, new OpensakDbLoaderTest.Builder(w), future, progress);
		return w;
	}

	private static Nacitac0 gsak() {
		return new GsakDbLoader(GsakParametryNacitani::new);
	}

	private File opensakDb() throws Exception {
		final File db = new File(tmp.getRoot(), "opensak.db");
		OpensakTestDb.zaloz(db, OpensakTestDb.verze());
		return db;
	}

	private File gsakDb() throws Exception {
		final File db = new File(tmp.getRoot(), "gsak.db3");
		sql(db, GSAK_CACHES, "CREATE TABLE CacheMemo (Code TEXT, Hints TEXT)", "CREATE TABLE Waypoints (cParent TEXT, cCode TEXT, cName TEXT, cType TEXT, cLat REAL, cLon REAL)",
				"INSERT INTO Caches VALUES ('GC1111', 'První', 'Kačer', 'T', '1', '2', 50.1, 14.4, 0, 0, '', 0)",
				"INSERT INTO Waypoints VALUES ('GC1111', 'PK1111', NULL, 'Parking Area', 50.11, 14.41)");
		return db;
	}

	private File geogetDb() throws Exception {
		final File db = new File(tmp.getRoot(), "geoget.db3");
		sql(db, "CREATE TABLE geocache (id TEXT, x REAL, y REAL, name TEXT)", "CREATE TABLE geolist (id TEXT, shortdesc BLOB, hint TEXT)",
				"CREATE TABLE waypoint (id TEXT, x REAL, y REAL, prefixid TEXT, wpttype TEXT, name TEXT)", "CREATE TABLE geotag (id TEXT, ptrkat INTEGER, ptrvalue INTEGER)",
				"CREATE TABLE geotagcategory (key INTEGER, value TEXT)", "CREATE TABLE geotagvalue (key INTEGER, value TEXT)",
				"INSERT INTO geocache VALUES ('GC1111', 50.1, 14.4, 'První')", "INSERT INTO waypoint VALUES ('GC1111', 50.11, 14.41, 'PK', 'Parking Area', NULL)",
				"INSERT INTO geotagcategory VALUES (1, 'favorites'), (2, 'Hodnoceni'), (3, 'Hodnoceni-Pocet')", "INSERT INTO geotagvalue VALUES (1, '5'), (2, '')",
				"INSERT INTO geotag VALUES ('GC1111', 1, 1), ('GC1111', 2, 2), ('GC1111', 3, 2), ('GC1111', 1, 99), (NULL, 1, 1)");
		return db;
	}

	/** Zrušené načítání nesmí dál plnit data, která už nikdo nechce. */
	@Test
	public void zruseneNacitaniNicNepreda() throws Exception {
		final Map<Nacitac0, File> zdroje = new LinkedHashMap<>();
		zdroje.put(gsak(), gsakDb());
		zdroje.put(new GeogetLoader(), geogetDb());
		final File opensak = opensakDb();
		OpensakDbLoaderTest.naplnKese(opensak);
		zdroje.put(new OpensakDbLoader(), opensak);
		final CompletableFuture<Void> zruseno = new CompletableFuture<>();
		zruseno.cancel(true);
		for (final Map.Entry<Nacitac0, File> z : zdroje.entrySet()) {
			assertEquals(z.getValue().getName(), Collections.emptySet(), nacti(z.getKey(), z.getValue(), zruseno).keySet());
			assertFalse(z.getValue().getName(), nacti(z.getKey(), z.getValue(), new CompletableFuture<>()).isEmpty());
		}
	}

	@Test
	public void ciziDatabazeSeOdmitne() throws Exception {
		final File cizi = new File(tmp.getRoot(), "cizi.db3");
		sql(cizi, "CREATE TABLE neco (id TEXT)");
		assertFalse(gsak().umiNacist(cizi));
		assertFalse(new GeogetLoader().umiNacist(cizi));
		assertThrows(IllegalArgumentException.class, () -> nacti(gsak(), cizi, null));
		assertThrows(IllegalArgumentException.class, () -> nacti(new GeogetLoader(), cizi, null));
	}

	/** Prázdné a neúplné tagy se berou jako neuvedené, ne jako nula. */
	@Test
	public void geogetPrazdneTagy() throws Exception {
		final GeogetKes kes = (GeogetKes) nacti(new GeogetLoader(), geogetDb(), null).get("GC1111");
		assertEquals(5, kes.favority());
		assertEquals(-1, kes.hodnoceni());
		assertEquals(-1, kes.hodnoceniPocet());
	}

	@Test
	public void geogetWaypointBezNazvu() throws Exception {
		final GeogetWpt wpt = (GeogetWpt) nacti(new GeogetLoader(), geogetDb(), null).get("PK1111");
		assertNull(wpt.nazev());
		assertEquals("Parking Area", wpt.typ());
	}

	/** GSAK má databázi s vlastním řazením; uživatel se musí dozvědět, jak ji opravit. */
	@Test
	public void gsakNestandardniRazeniPoradiOpravu() throws Exception {
		final File db = gsakDb();
		try (Connection c = DriverManager.getConnection("jdbc:sqlite:" + db); Statement s = c.createStatement()) {
			Collation.create(c, "gsaknocase", new Collation() {
				@Override
				protected int xCompare(final String a, final String b) {
					return a.compareToIgnoreCase(b);
				}
			});
			s.execute("CREATE INDEX podleKodu ON Caches (Code COLLATE gsaknocase)");
		}
		final IOException e = assertThrows(IOException.class, () -> nacti(gsak(), db, null));
		assertTrue(e.getMessage(), e.getMessage().contains("nestandardní řazení") && e.getMessage().contains("vybrat jako aktivní"));
	}

	/** Vlastní hodnoty jsou navíc, jejich poškození nesmí připravit uživatele o keše. */
	@Test
	public void gsakPoskozeneVlastniHodnotyNeshodiKese() throws Exception {
		final File db = gsakDb();
		sql(db, "PRAGMA writable_schema = ON", "INSERT INTO sqlite_master VALUES ('table', 'Custom', 'Custom', 0, 'CREATE VIRTUAL TABLE Custom USING neznamy(a)')");
		assertEquals(new HashSet<>(Arrays.asList("GC1111", "PK1111")), nacti(gsak(), db, null).keySet());
	}

	@Test
	public void gsakBezVolitelnychTabulek() throws Exception {
		final File db = gsakDb();
		sql(db, "DROP TABLE Waypoints");
		assertEquals(Collections.singleton("GC1111"), nacti(gsak(), db, null).keySet());
	}

	/** Opravené souřadnice jsou jen tam, kde se od původních liší; 0, 0 znamená neuvedené. */
	@Test
	public void gsakOpraveneSouradnice() throws Exception {
		final File db = gsakDb();
		sql(db, "INSERT INTO Caches VALUES ('GC2222', 'Stejné', 'K', 'T', '1', '1', 50.2, 14.5, 50.2, 14.5, '', 300)",
				"INSERT INTO Caches VALUES ('GC3333', 'Posunuté na rovnoběžce', 'K', 'U', '1', '1', 50.3, 14.7, 50.3, 14.6, '', 0)");
		final Map<String, Zaznam> w = nacti(gsak(), db, null);
		assertEquals(new HashSet<>(Arrays.asList("GC1111", "GC2222", "GC3333", "##3333", "PK1111")), w.keySet());
		assertEquals(14.6, w.get("GC3333").bod().wgs().lon, 1e-9);
		assertEquals(14.7, w.get("##3333").bod().wgs().lon, 1e-9);
		assertEquals(new Vyska.Znama(300), ((GsakKes) w.get("GC2222")).bod().vyska());
		assertEquals(Vyska.NEUVEDENA, ((GsakKes) w.get("GC1111")).bod().vyska());
	}

	@Test
	public void opensakNeobvykleHodnotyKese() throws Exception {
		final File db = opensakDb();
		OpensakTestDb.vlozKes(db, 1, "GC1111", "Traditional Cache", 50.1, 14.4, "difficulty", "těžká", "owner_id", "abc", "container", " ");
		OpensakTestDb.vlozKes(db, 2, "GC2222", null, 50.2, 14.5, "owner_id", " 42 ");
		OpensakTestDb.vlozKes(db, 3, "GC3333", " Neznámý typ ", 50.3, 14.6, "available", null);
		final Map<String, Zaznam> w = nacti(new OpensakDbLoader(), db, null);
		final OpensakKes prvni = (OpensakKes) w.get("GC1111");
		assertEquals("nečíselná obtížnost se nezahodí", "těžká", prvni.obtiznost());
		assertNull(prvni.teren());
		assertEquals(0, prvni.idVlastnika());
		assertEquals("Unknown", prvni.velikost());
		final OpensakKes druha = (OpensakKes) w.get("GC2222");
		assertNull(druha.typ());
		assertEquals(42, druha.idVlastnika());
		final OpensakKes treti = (OpensakKes) w.get("GC3333");
		assertEquals("Neznámý typ", treti.typ());
		assertTrue("neuvedená dostupnost není zakázaná keš", treti.dostupna());
	}

	@Test
	public void opensakOpravaNaStejneMistoNeniFinal() throws Exception {
		final File db = opensakDb();
		OpensakTestDb.vlozKes(db, 1, "GC1111", "Unknown Cache", 50.1, 14.4);
		OpensakTestDb.vlozKes(db, 2, "GC2222", "Unknown Cache", 50.2, 14.5);
		OpensakTestDb.vloz(db, "user_notes", "id", 1, "cache_id", 1, "corrected_lat", 50.1, "corrected_lon", 14.4, "is_corrected", 1);
		OpensakTestDb.vloz(db, "user_notes", "id", 2, "cache_id", 2, "corrected_lat", 50.2, "is_corrected", 1);
		assertEquals(new HashSet<>(Arrays.asList("GC1111", "GC2222")), nacti(new OpensakDbLoader(), db, null).keySet());
	}

	/** Volných kódů se stejnou příponou je konečně mnoho; waypointy navíc se vynechají, ostatní keše se načtou. */
	@Test
	public void opensakPrilisMnohoWaypointu() throws Exception {
		final File db = opensakDb();
		OpensakTestDb.vlozKes(db, 1, "GC1111", "Multi-cache", 50.1, 14.4);
		OpensakTestDb.vlozKes(db, 2, "GC2222", "Multi-cache", 50.2, 14.5);
		sql(db, "WITH RECURSIVE n(i) AS (SELECT 1 UNION ALL SELECT i + 1 FROM n WHERE i < 1500)"
				+ " INSERT INTO waypoints (id, cache_id, prefix, latitude, longitude) SELECT i, 1, 'ST', 50.1, 14.4 FROM n");
		OpensakTestDb.vloz(db, "waypoints", "id", 2000, "cache_id", 2, "prefix", "PK", "latitude", 50.21, "longitude", 14.5);
		final Map<String, Zaznam> w = nacti(new OpensakDbLoader(), db, null);
		// 36 × 36 kombinací a k nim ST, které mezi ně patří, bez GC obsazeného keší
		assertEquals(36 * 36 - 1, w.values().stream().filter(z -> z instanceof OpensakWpt && ((OpensakWpt) z).kodKese().equals("GC1111")).count());
		assertTrue(w.containsKey("PK2222"));
		assertTrue(w.containsKey("GC1111"));
	}
}
