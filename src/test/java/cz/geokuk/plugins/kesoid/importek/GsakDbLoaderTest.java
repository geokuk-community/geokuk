package cz.geokuk.plugins.kesoid.importek;

import java.io.File;
import java.sql.*;
import java.util.*;

import org.junit.*;
import org.junit.rules.TemporaryFolder;

import cz.geokuk.framework.ProgressModel;
import cz.geokuk.plugins.kesoid.mvc.GsakParametryNacitani;
import cz.geokuk.plugins.kesoid.sestaveni.Nalez;
import cz.geokuk.plugins.kesoid.sestaveni.Vyska;

/** Načtení keší z databáze GSAK. */
public class GsakDbLoaderTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private File db;

	@Before
	public void setUp() throws Exception {
		db = new File(tmp.getRoot(), "sqlite.db3");
		try (Connection c = DriverManager.getConnection("jdbc:sqlite:" + db); Statement s = c.createStatement()) {
			for (final String t : new String[] { "Attributes", "CacheImages", "Corrected", "Filter", "Ignore", "LogImages", "LogMemo", "Logs" }) {
				s.execute("CREATE TABLE " + t + " (Code TEXT)");
			}
			s.execute("CREATE TABLE Caches (Code TEXT, Name TEXT, PlacedBy TEXT, Archived INTEGER, CacheType TEXT, Container TEXT, County TEXT, Country TEXT, Difficulty TEXT,"
					+ " FoundByMeDate TEXT, Latitude REAL, Longitude REAL, OwnerId INTEGER, OwnerName TEXT, PlacedDate TEXT, State TEXT, TempDisabled INTEGER, Terrain TEXT,"
					+ " LatOriginal REAL, LonOriginal REAL, Elevation INTEGER, FavPoints INTEGER)");
			s.execute("CREATE TABLE CacheMemo (Code TEXT, ShortDescription TEXT, Hints TEXT)");
			s.execute("CREATE TABLE Waypoints (cParent TEXT, cCode TEXT, cPrefix TEXT, cName TEXT, cType TEXT, cLat REAL, cLon REAL, cByuser INTEGER, cDate TEXT, cFlag INTEGER, sB1 INTEGER)");
			s.execute("CREATE TABLE Custom (Code TEXT, barva TEXT, CasNalezu TEXT)");
			s.execute("INSERT INTO Caches VALUES ('GC1111', 'Mystery u řeky', 'Kačer', 0, 'U', 'Small', 'Praha', 'Czech Republic', '3.5', '2020-05-01', 50.2, 14.5, 7, 'Kačer',"
					+ " '2015-06-01', 'Praha', 0, '2', 50.1, 14.4, 250, 12)");
			s.execute("INSERT INTO Caches VALUES ('GC2222', 'Archivní', 'Jiný', 1, 'T', 'Regular', 'Brno', 'Czech Republic', '1', '', 49.2, 16.6, 8, 'Jiný', '2010-01-01', 'Brno', 0, '1',"
					+ " 0, 0, 0, 0)");
			s.execute("INSERT INTO CacheMemo VALUES ('GC1111', 'Krátký popis', 'Pod kamenem'), ('GC2222', '', '')");
			s.execute("INSERT INTO Waypoints VALUES ('GC2222', 'PK2222', 'PK', 'Parkoviště', 'Parking Area', 49.21, 16.61, 0, '', 0, 0)");
			s.execute("INSERT INTO Custom VALUES ('GC1111', 'modra', '10:15')");
		}
	}

	private Map<String, Zaznam> nacti() throws Exception {
		final Map<String, Zaznam> w = new LinkedHashMap<>();
		final IImportBuilder builder = new IImportBuilder() {
			@Override
			public cz.geokuk.plugins.kesoid.sestaveni.Zdroj zdroj() {
				return null;
			}

			@Override
			public String vygenerujJmeno() {
				return "Geokuk";
			}

			@Override
			public void pridej(final Zaznam zaznam) {
				w.put(zaznam.bod().jmeno(), zaznam);
			}

			@Override
			public void init() {}

			@Override
			public void done() {}
		};
		final GsakParametryNacitani parametry = new GsakParametryNacitani();
		parametry.setCasNalezu(Collections.singleton("CasNalezu"));
		final ProgressModel progress = new ProgressModel();
		progress.inject(udalost -> {});
		new GsakDbLoader(() -> parametry).nacti(db, builder, null, progress);
		return w;
	}

	private static GsakKes kes(final Map<String, Zaznam> w, final String kod) {
		return (GsakKes) w.get(kod);
	}

	@Test
	public void rozpoznaDatabaziGsak() {
		Assert.assertTrue(new GsakDbLoader(GsakParametryNacitani::new).umiNacist(db));
	}

	@Test
	public void kes() throws Exception {
		final GsakKes kes = kes(nacti(), "GC1111");
		Assert.assertEquals("Mystery u řeky", kes.nazev());
		Assert.assertEquals("Unknown Cache", kes.typ());
		Assert.assertTrue(kes.typUveden());
		Assert.assertEquals("okres jde do otisku", "Praha", kes.okres());
		Assert.assertEquals("3.5", kes.obtiznost());
		Assert.assertEquals("2", kes.teren());
		Assert.assertEquals("Small", kes.velikost());
		Assert.assertEquals("Pod kamenem", kes.dotahovac().apply(kes.bod().jmeno()));
		Assert.assertEquals(7, kes.idVlastnika());
		Assert.assertEquals(12, kes.favority());
		Assert.assertEquals(new Vyska.Znama(250), kes.bod().vyska());
		Assert.assertEquals("http://coord.info/GC1111", kes.url());
		Assert.assertEquals("Mystery u řeky by Kačer (3.5 / 2)", kes.bod().nazev());
	}

	@Test
	public void opraveneSouradniceJakoFinal() throws Exception {
		final Map<String, Zaznam> w = nacti();
		Assert.assertEquals("keš zůstává na původním místě", 50.1, w.get("GC1111").bod().wgs().lat, 1e-9);
		final GsakWpt fin = (GsakWpt) w.get("##1111");
		Assert.assertNotNull(fin);
		Assert.assertEquals("Final Location", fin.typ());
		Assert.assertEquals("GC1111", fin.kodKese());
		Assert.assertEquals(50.2, fin.bod().wgs().lat, 1e-9);
		Assert.assertNull("bez opravy není final", w.get("##2222"));
	}

	@Test
	public void nalezenaSCasemZVlastniHodnoty() throws Exception {
		final GsakKes kes = kes(nacti(), "GC1111");
		Assert.assertEquals("2020-05-01T10:15", kes.nalezeno());
		Assert.assertEquals(new Nalez("2020-05-01T10:15"), kes.bod().nalez());
		Assert.assertEquals("modra", kes.uzivatelskeTagy().get("barva"));
		Assert.assertFalse("kód keše není tag", kes.uzivatelskeTagy().containsKey("Code"));
	}

	@Test
	public void casNalezuZeSloupceKese() throws Exception {
		try (Connection c = DriverManager.getConnection("jdbc:sqlite:" + db); Statement s = c.createStatement()) {
			s.execute("DELETE FROM Custom");
			s.execute("ALTER TABLE Caches ADD COLUMN casnalezu TEXT");
			s.execute("UPDATE Caches SET casnalezu = '9:05' WHERE Code = 'GC1111'");
		}
		Assert.assertEquals("2020-05-01T9:05", kes(nacti(), "GC1111").nalezeno());
	}

	@Test
	public void prazdnaVlastniHodnotaNeniTag() throws Exception {
		try (Connection c = DriverManager.getConnection("jdbc:sqlite:" + db); Statement s = c.createStatement()) {
			s.execute("INSERT INTO Custom VALUES ('GC2222', '  ', NULL)");
		}
		final GsakKes kes = kes(nacti(), "GC2222");
		Assert.assertFalse(kes.uzivatelskeTagy().containsKey("barva"));
		Assert.assertFalse(kes.uzivatelskeTagy().containsKey("CasNalezu"));
	}

	@Test
	public void archivovanaAPridavnyWaypoint() throws Exception {
		final Map<String, Zaznam> w = nacti();
		Assert.assertTrue(kes(w, "GC2222").archivovana());
		Assert.assertNull("nenalezená", kes(w, "GC2222").bod().nalez());
		final GsakWpt pk = (GsakWpt) w.get("PK2222");
		Assert.assertEquals("Parkoviště", pk.nazev());
		Assert.assertEquals("Parking Area", pk.typ());
		Assert.assertEquals("GC2222", pk.kodKese());
	}
	/**
	 * Kešoid mimo GC je obecný waypoint se symbolem podle typu, nalezený i nenalezený; typ O je bez typu (#932, Z4). Záznam s kódem GC je keš a záznam s kódem MU nebo MZ
	 * munzee, jakéhokoli typu, nalezený i nenalezený (Z1).
	 */
	@Test
	public void druhASymPodleTypuBezOhleduNaNalez() throws Exception {
		try (Connection c = DriverManager.getConnection("jdbc:sqlite:" + db); Statement s = c.createStatement()) {
			s.execute("INSERT INTO Caches VALUES ('OC0001', 'Nalezená OC', 'Kačer', 0, 'T', 'Small', 'Praha', 'Czech Republic', '1', '2021-01-01', 50.3, 14.3, 7, 'Kačer',"
					+ " '2015-06-01', 'Praha', 0, '1', 0, 0, 0, 0)");
			s.execute("INSERT INTO Caches VALUES ('OC0002', 'Jiná OC', 'Kačer', 0, 'O', 'Small', 'Praha', 'Czech Republic', '1', '', 50.4, 14.4, 7, 'Kačer',"
					+ " '2015-06-01', 'Praha', 0, '1', 0, 0, 0, 0)");
			s.execute("INSERT INTO Caches VALUES ('GC0003', 'Jiná GC', 'Kačer', 0, 'O', 'Small', 'Praha', 'Czech Republic', '1', '', 50.5, 14.5, 7, 'Kačer',"
					+ " '2015-06-01', 'Praha', 0, '1', 0, 0, 0, 0)");
			s.execute("INSERT INTO Waypoints VALUES ('GC2222', 'RP2222', 'RP', NULL, 'Reference Point', 49.22, 16.62, 0, '', 0, 0)");
			s.execute("INSERT INTO Caches VALUES ('MU0004', 'Munzee nenalezená', 'Kačer', 0, 'O', 'Small', 'Praha', 'Czech Republic', '1', '', 50.6, 14.6, 7, 'Kačer',"
					+ " '2015-06-01', 'Praha', 0, '1', 0, 0, 0, 0)");
			s.execute("INSERT INTO Caches VALUES ('MZ0005', 'Munzee nalezená', 'Kačer', 0, 'Y', 'Small', 'Praha', 'Czech Republic', '1', '2021-02-02', 50.7, 14.7, 7, 'Kačer',"
					+ " '2015-06-01', 'Praha', 0, '1', 0, 0, 0, 0)");
		}
		final ProgressModel progress = new ProgressModel();
		progress.inject(udalost -> {});
		final KesoidImportBuilder builder = new KesoidImportBuilder(new cz.geokuk.plugins.kesoid.genetika.Genom(), new cz.geokuk.plugins.kesoid.mvc.GccomNick("Ja", 42), progress,
				new cz.geokuk.plugins.kesoid.kind.KesoidPluginManager());
		builder.init();
		builder.setCurrentlyLoading(new cz.geokuk.util.file.KeFile(new cz.geokuk.util.file.FileAndTime(db, 0),
				new cz.geokuk.util.file.Root(tmp.getRoot(), new cz.geokuk.util.file.Root.Def(1, null, null))), true);
		new GsakDbLoader(GsakParametryNacitani::new).nacti(db, builder, null, progress);
		builder.done();
		final Map<String, cz.geokuk.plugins.kesoid.Kesoid> kesoidy = new HashMap<>();
		for (final cz.geokuk.plugins.kesoid.Kesoid k : builder.getKesBag().getKesoidy()) {
			kesoidy.put(k.getIdentifier(), k);
		}
		Assert.assertEquals("Traditional Cache", kesoidy.get("OC0001").getFirstWpt().getSym());
		Assert.assertTrue(kesoidy.get("OC0001") instanceof cz.geokuk.plugins.kesoid.kind.simplewaypoint.SimpleWaypoint);
		Assert.assertEquals("Waypoint", kesoidy.get("OC0002").getFirstWpt().getSym());
		Assert.assertTrue(kesoidy.get("GC0003") instanceof cz.geokuk.plugins.kesoid.kind.kes.Kes);
		Assert.assertTrue("munzee typu O nenalezená", kesoidy.get("MU0004") instanceof cz.geokuk.plugins.kesoid.kind.munzee.Munzee);
		Assert.assertTrue("munzee typu Y nalezená", kesoidy.get("MZ0005") instanceof cz.geokuk.plugins.kesoid.kind.munzee.Munzee);
		final List<String> jmena = new ArrayList<>();
		kesoidy.get("GC2222").getWpts().forEach(w -> jmena.add(w.getName()));
		Assert.assertTrue("parkoviště u své keše", jmena.contains("PK2222"));
		Assert.assertTrue("waypoint bez názvu se nezahodí", jmena.contains("RP2222"));
	}

	/** Starší GSAK nemá některé sloupce a tabulky, keše se přesto načtou. */
	@Test
	public void starsiSchemaBezNepovinnychSloupcu() throws Exception {
		try (Connection c = DriverManager.getConnection("jdbc:sqlite:" + db); Statement s = c.createStatement()) {
			for (final String t : new String[] { "Attributes", "CacheImages", "Corrected", "Filter", "Ignore", "LogImages", "LogMemo", "Logs", "Waypoints", "Custom", "Caches" }) {
				s.execute("DROP TABLE " + t);
			}
			s.execute("CREATE TABLE Caches (Code TEXT, Name TEXT, PlacedBy TEXT, Archived INTEGER, CacheType TEXT, Container TEXT, County TEXT, Country TEXT, Difficulty TEXT,"
					+ " FoundByMeDate TEXT, Latitude REAL, Longitude REAL, OwnerId INTEGER, OwnerName TEXT, PlacedDate TEXT, State TEXT, TempDisabled INTEGER, Terrain TEXT)");
			s.execute("INSERT INTO Caches VALUES ('GC3333', 'Stará', 'Kačer', 0, 'T', 'Small', 'Praha', 'Czech Republic', '1', '', 50.2, 14.5, 7, 'Kačer',"
					+ " '2015-06-01', 'Praha', 0, '2')");
		}
		Assert.assertTrue(new GsakDbLoader(GsakParametryNacitani::new).umiNacist(db));
		final Map<String, Zaznam> w = nacti();
		Assert.assertEquals("keš bez řádku v CacheMemo se načte", Collections.singleton("GC3333"), w.keySet());
		Assert.assertEquals(0, kes(w, "GC3333").favority());
	}

	/** Nesmyslná souřadnice jednoho waypointu nesmí zahodit ostatní. */
	@Test
	public void vadnyWaypointNeshodiOstatni() throws Exception {
		try (Connection c = DriverManager.getConnection("jdbc:sqlite:" + db); Statement s = c.createStatement()) {
			s.execute("INSERT INTO Waypoints VALUES ('GC2222', 'S12222', 'S1', 'Nekonečná', 'Stages', 9e999, 16.61, 0, '', 0, 0)");
			s.execute("INSERT INTO Waypoints VALUES ('GC2222', 'S22222', 'S2', 'Další', 'Stages', 49.22, 16.62, 0, '', 0, 0)");
		}
		final Map<String, Zaznam> w = nacti();
		Assert.assertTrue(w.containsKey("PK2222"));
		Assert.assertTrue(w.containsKey("S22222"));
		Assert.assertFalse(w.containsKey("S12222"));
	}

	/** Vadný záznam nesmí připravit uživatele o zbytek databáze. */
	@Test
	public void vadnyZaznamNeshodiCelouDatabazi() throws Exception {
		try (Connection c = DriverManager.getConnection("jdbc:sqlite:" + db); Statement s = c.createStatement()) {
			s.execute("INSERT INTO Caches VALUES ('G', 'Zmrzačený kód', 'Nikdo', 0, 'T', 'Micro', 'Praha', 'Czech Republic', '1', '', 50.3, 14.7, 9, 'Nikdo',"
					+ " '2018-01-01', 'Praha', 0, '1', 50.31, 14.71, 0, 0)");
			s.execute("INSERT INTO CacheMemo VALUES ('G', '', '')");
		}
		final Map<String, Zaznam> w = nacti();
		Assert.assertNotNull("ostatní keše se načtou", w.get("GC1111"));
		Assert.assertNotNull(w.get("GC2222"));
	}

	/** Bez souřadnic by keše skončily na 0, 0; databáze se přeskočí se srozumitelnou hláškou. */
	@Test
	public void chybejiciPovinnySloupec() throws Exception {
		try (Connection c = DriverManager.getConnection("jdbc:sqlite:" + db); Statement s = c.createStatement()) {
			s.execute("ALTER TABLE Caches RENAME COLUMN Latitude TO Lat");
		}
		try {
			nacti();
			Assert.fail();
		} catch (final DatabazeJinehoProgramu.JineSchema e) {
			Assert.assertTrue(e.getMessage(), e.getMessage().contains("GSAKu") && e.getMessage().contains("Caches.Latitude"));
		}
	}

	/** Waypointy jsou volitelné, ale když tabulka je, musí mít souřadnice. */
	@Test
	public void waypointyBezSouradnic() throws Exception {
		try (Connection c = DriverManager.getConnection("jdbc:sqlite:" + db); Statement s = c.createStatement()) {
			s.execute("ALTER TABLE Waypoints RENAME COLUMN cLon TO cLng");
		}
		try {
			nacti();
			Assert.fail();
		} catch (final DatabazeJinehoProgramu.JineSchema e) {
			Assert.assertTrue(e.getMessage(), e.getMessage().contains("Waypoints.cLon"));
		}
	}

	/** Kódy zjištěné předem pokrývají klíče všech načtených waypointů, jinak by se překryv zdrojů nepoznal včas. */
	@Test
	public void jmenaPredemPokryvajiKliceVsechWaypointu() throws Exception {
		final KliceZdroje.Sberac s = new KliceZdroje.Sberac();
		for (final String jmeno : new GsakDbLoader(GsakParametryNacitani::new).jmenaPredem(db)) {
			s.pridej(KliceZdroje.klicJmena(jmeno));
		}
		final KliceZdroje predem = s.hotovo();
		final java.util.Map<String, Zaznam> w = nacti();
		Assert.assertTrue(w.size() > 1);
		for (final String jmeno : w.keySet()) {
			final KliceZdroje.Sberac jeden = new KliceZdroje.Sberac();
			jeden.pridej(KliceZdroje.klicJmena(jmeno));
			Assert.assertEquals(jmeno, 1, predem.spolecnych(jeden.hotovo()));
		}
	}
}
