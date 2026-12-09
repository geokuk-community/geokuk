package cz.geokuk.plugins.kesoid.importek;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.sql.*;
import java.util.*;
import java.util.zip.DeflaterOutputStream;

import org.junit.*;
import org.junit.rules.TemporaryFolder;

import cz.geokuk.framework.ProgressModel;
import cz.geokuk.plugins.kesoid.sestaveni.Nalez;
import cz.geokuk.plugins.kesoid.sestaveni.Vyska;

/** Tagy z databáze GeoGetu musí být u keše už ve chvíli, kdy ji loader předá dál. */
public class GeogetLoaderTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	@Test
	public void tagyJsouUKeseUzPriPridani() throws Exception {
		final File db = new File(tmp.getRoot(), "test.db3");
		try (Connection c = DriverManager.getConnection("jdbc:sqlite:" + db); Statement s = c.createStatement()) {
			s.execute("CREATE TABLE geocache (id TEXT, x REAL, y REAL, name TEXT, author TEXT, cachetype TEXT, cachesize TEXT, difficulty TEXT, terrain TEXT,"
					+ " cachestatus INTEGER, gs_ownerid INTEGER, dthidden INTEGER, country TEXT, state TEXT, dtfound INTEGER)");
			s.execute("CREATE TABLE geolist (id TEXT, shortdesc BLOB, hint TEXT)");
			s.execute("CREATE TABLE waypoint (id TEXT, x REAL, y REAL, prefixid TEXT, wpttype TEXT, name TEXT)");
			s.execute("CREATE TABLE geotag (id TEXT, ptrkat INTEGER, ptrvalue INTEGER)");
			s.execute("CREATE TABLE geotagcategory (key INTEGER, value TEXT)");
			s.execute("CREATE TABLE geotagvalue (key INTEGER, value TEXT)");
			s.execute("INSERT INTO geocache VALUES ('GC12345', 50.1, 14.4, 'Keš', 'autor', 'Traditional Cache', 'Regular', '2', '3', 0, 1, 20200101, 'CZ', 'Praha', 0)");
			s.execute("INSERT INTO geocache VALUES ('GC99999', 50.2, 14.5, 'Bez tagů', 'autor', 'Traditional Cache', 'Regular', '1', '1', 0, 1, 20191123, 'CZ', 'Praha', 0)");
			s.execute("INSERT INTO geotagcategory VALUES (1, 'Hodnoceni'), (2, 'Znamka'), (3, 'favorites'), (4, 'Elevation'), (5, 'BestOf'), (6, 'geokuk_barva')");
			s.execute("INSERT INTO geotagvalue VALUES (1, '80%'), (2, '75'), (3, '12'), (4, '450'), (5, '3'), (6, 'modra')");
			s.execute("INSERT INTO geotag VALUES ('GC12345', 1, 1), ('GC12345', 2, 2), ('GC12345', 3, 3), ('GC12345', 4, 4), ('GC12345', 5, 5), ('GC12345', 6, 6)");
		}

		final Map<String, String> priPridani = new HashMap<>();
		final Map<String, String> texty = new HashMap<>();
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
				final GeogetKes k = (GeogetKes) zaznam;
				texty.put(k.bod().jmeno(), k.datumZalozeni() + "|" + k.bod().nazev() + "|" + k.bod().vyska());
				priPridani.put(k.bod().jmeno(), k.hodnoceni() + "/" + k.znamka() + "/" + k.favority() + "/" + k.bestOf() + "/" + k.uzivatelskeTagy());
			}

			@Override
			public void init() {}

			@Override
			public void done() {}
		};

		new GeogetLoader().nacti(db, builder, null, progress());

		Assert.assertEquals("80/75/12/3/{barva=modra}", priPridani.get("GC12345"));
		Assert.assertEquals("keš bez tagů má hodnocení neuvedené", "-1/-1/-1/-1/{}", priPridani.get("GC99999"));
		Assert.assertEquals("2020-01-01T00:00:00.000|Keš by autor (2 / 3)|" + Vyska.NENACTENA, texty.get("GC12345"));
		Assert.assertEquals("2019-11-23T00:00:00.000|Bez tagů by autor (1 / 1)|" + Vyska.NENACTENA, texty.get("GC99999"));
	}
	/** Sloupce databáze se převedou na správné položky keše a waypointu. */
	@Test
	public void polozkyKeseAWaypointu() throws Exception {
		final File db = new File(tmp.getRoot(), "polozky.db3");
		try (Connection c = DriverManager.getConnection("jdbc:sqlite:" + db); Statement s = c.createStatement()) {
			vytvorTabulky(s);
			s.execute("INSERT INTO geocache VALUES ('GC00001', 50.125, 14.375, 'Nalezená', 'Autor', 'Multi-cache', 'Small', '2.5', '3', 1, 42, 20190305, 'Czech Republic', 'Praha', 20210510)");
			s.execute("INSERT INTO geocache VALUES ('GC00002', 49.5, 16.25, 'Archivovaná', 'Jiný', 'Traditional Cache', 'Regular', '1', '1.5', 2, 7, 20001231, 'Czech Republic', 'Brno', 0)");
			s.execute("INSERT INTO geocache VALUES ('WM00003', 49.0, 15.0, 'Waymark', 'Někdo', 'Waymark', 'Other', '1', '1', 0, 0, 20101010, '', '', 0)");
			s.execute("INSERT INTO waypoint VALUES ('GC00001', 50.126, 14.376, 'PK', 'Parking Area', 'Parkoviště')");
		}

		final Map<String, Zaznam> nactene = nacti(db);
		Assert.assertEquals(new HashSet<>(Arrays.asList("GC00001", "GC00002", "WM00003", "PK00001")), nactene.keySet());
		// kódy zjištěné předem pokrývají klíče všech waypointů (předpověď překryvu zdrojů)
		final KliceZdroje.Sberac predem = new KliceZdroje.Sberac();
		for (final String jmeno : new GeogetLoader().jmenaPredem(db)) {
			predem.pridej(KliceZdroje.klicJmena(jmeno));
		}
		final KliceZdroje.Sberac nacteno = new KliceZdroje.Sberac();
		for (final String jmeno : nactene.keySet()) {
			nacteno.pridej(KliceZdroje.klicJmena(jmeno));
		}
		Assert.assertEquals(nacteno.hotovo().klice.length, predem.hotovo().spolecnych(nacteno.hotovo()));

		final GeogetKes nalezena = (GeogetKes) nactene.get("GC00001");
		Assert.assertEquals(50.125, nalezena.bod().wgs().lat, 1e-9);
		Assert.assertEquals(14.375, nalezena.bod().wgs().lon, 1e-9);
		Assert.assertEquals("2019-03-05T00:00:00.000", nalezena.datumZalozeni());
		Assert.assertEquals(new Nalez("20210510"), nalezena.bod().nalez());
		Assert.assertEquals("Nalezená", nalezena.nazev());
		Assert.assertEquals("Autor", nalezena.autor());
		Assert.assertEquals(42, nalezena.idVlastnika());
		Assert.assertEquals("Multi-cache", nalezena.typ());
		Assert.assertEquals("Small", nalezena.velikost());
		Assert.assertEquals("2.5", nalezena.obtiznost());
		Assert.assertEquals("3", nalezena.teren());
		Assert.assertEquals("Czech Republic", nalezena.zeme());
		Assert.assertEquals("Praha", nalezena.kraj());
		Assert.assertFalse("stav 1 je neaktivní", nalezena.dostupna());
		Assert.assertFalse(nalezena.archivovana());
		Assert.assertEquals("http://coord.info/GC00001", nalezena.url());

		final GeogetKes archivovana = (GeogetKes) nactene.get("GC00002");
		Assert.assertEquals("2000-12-31T00:00:00.000", archivovana.datumZalozeni());
		Assert.assertNull("nenalezená nemá nález", archivovana.bod().nalez());
		Assert.assertTrue("stav 2 je archivovaná", archivovana.archivovana());
		Assert.assertFalse(archivovana.dostupna());

		final GeogetKes waymark = (GeogetKes) nactene.get("WM00003");
		Assert.assertEquals("Waymark", waymark.typ());
		Assert.assertTrue("stav 0 je aktivní", waymark.dostupna());
		Assert.assertFalse(waymark.archivovana());

		final GeogetWpt parkoviste = (GeogetWpt) nactene.get("PK00001");
		Assert.assertEquals(50.126, parkoviste.bod().wgs().lat, 1e-9);
		Assert.assertEquals(14.376, parkoviste.bod().wgs().lon, 1e-9);
		Assert.assertEquals("GC00001", parkoviste.kodKese());
		Assert.assertEquals("Parking Area", parkoviste.typ());
		Assert.assertEquals("Parkoviště", parkoviste.nazev());
		Assert.assertEquals("Parkoviště", parkoviste.bod().nazev());
	}

	/** Popisy se při načítání nečtou, hint se dotáhne až na požádání. */
	@Test
	public void popisyANapovedyAzNaPozadani() throws Exception {
		final File db = new File(tmp.getRoot(), "vadny.db3");
		try (Connection c = DriverManager.getConnection("jdbc:sqlite:" + db); Statement s = c.createStatement()) {
			vytvorTabulky(s);
			s.execute("INSERT INTO geocache VALUES ('GC00001', 50.1, 14.4, 'První', 'autor', 'Traditional Cache', 'Regular', '2', '3', 0, 1, 20200101, 'CZ', 'Praha', 0)");
			s.execute("INSERT INTO geocache VALUES ('GC00002', 50.2, 14.5, 'Druhá', 'autor', 'Traditional Cache', 'Regular', '2', '3', 0, 1, 20200101, 'CZ', 'Praha', 0)");
			s.execute("INSERT INTO geocache VALUES ('GC00003', 50.3, 14.6, 'Třetí', 'autor', 'Traditional Cache', 'Regular', '2', '3', 0, 1, 20200101, 'CZ', 'Praha', 0)");
			try (PreparedStatement ps = c.prepareStatement("INSERT INTO geolist VALUES (?,?,?)")) {
				zapisPopis(ps, "GC00001", zabal("První popis"), "Pod kamenem");
				zapisPopis(ps, "GC00002", "tohle není zabalené".getBytes(StandardCharsets.UTF_8), "");
			}
		}

		final Map<String, Zaznam> nactene = nacti(db);
		Assert.assertEquals("vadný popis nevadí, popisy se nečtou", new HashSet<>(Arrays.asList("GC00001", "GC00002", "GC00003")), nactene.keySet());
		Assert.assertEquals("Pod kamenem", kes(nactene, "GC00001").dotahovac().apply("GC00001"));
		Assert.assertNull("keš bez řádku v geolist nemá hint", kes(nactene, "GC00003").dotahovac().apply("GC00003"));
		Assert.assertSame("jeden dotahovač pro celou databázi", kes(nactene, "GC00001").dotahovac(), kes(nactene, "GC00003").dotahovac());

		final ProgressModel progress = progress();
		final KesoidImportBuilder builder = new KesoidImportBuilder(new cz.geokuk.plugins.kesoid.genetika.Genom(), new cz.geokuk.plugins.kesoid.mvc.GccomNick("Ja", 42), progress,
				new cz.geokuk.plugins.kesoid.kind.KesoidPluginManager());
		builder.init();
		builder.setCurrentlyLoading(new cz.geokuk.util.file.KeFile(new cz.geokuk.util.file.FileAndTime(db, 0), new cz.geokuk.util.file.Root(tmp.getRoot(), new cz.geokuk.util.file.Root.Def(1, null, null))), true);
		new GeogetLoader().nacti(db, builder, null, progress);
		builder.done();
		final Map<String, cz.geokuk.plugins.kesoid.kind.kes.Kes> kese = new HashMap<>();
		for (final cz.geokuk.plugins.kesoid.Kesoid k : builder.getKesBag().getKesoidy()) {
			kese.put(k.getIdentifier(), (cz.geokuk.plugins.kesoid.kind.kes.Kes) k);
		}
		Assert.assertEquals("hint keše se dotáhne podle jejího kódu", "Pod kamenem", kese.get("GC00001").getHint());
		Assert.assertEquals("", kese.get("GC00003").getHint());
	}

	/** Nadmořská výška (tag Elevation) se při načítání nečte, dotáhne se až při dotazu na výšku waypointu keše. */
	@Test
	public void nadmorskaVyskaAzNaPozadani() throws Exception {
		final File db = new File(tmp.getRoot(), "vyska.db3");
		try (Connection c = DriverManager.getConnection("jdbc:sqlite:" + db); Statement s = c.createStatement()) {
			vytvorTabulky(s);
			s.execute("INSERT INTO geocache VALUES ('GC00001', 50.1, 14.4, 'První', 'autor', 'Traditional Cache', 'Regular', '2', '3', 0, 1, 20200101, 'CZ', 'Praha', 0)");
			s.execute("INSERT INTO geocache VALUES ('GC00002', 50.2, 14.5, 'Druhá', 'autor', 'Traditional Cache', 'Regular', '2', '3', 0, 1, 20200101, 'CZ', 'Praha', 0)");
			s.execute("INSERT INTO geotagcategory VALUES (3, 'favorites'), (4, 'Elevation')");
			s.execute("INSERT INTO geotagvalue VALUES (2, '7'), (4, '450')");
			s.execute("INSERT INTO geotag VALUES ('GC00001', 3, 2), ('GC00001', 4, 4)");
		}

		final Map<String, Zaznam> nactene = nacti(db);
		Assert.assertEquals("výška se při načítání nečte", Vyska.NENACTENA, kes(nactene, "GC00001").bod().vyska());
		Assert.assertEquals("ostatní tagy se načtou", 7, kes(nactene, "GC00001").favority());

		final ProgressModel progress = progress();
		final KesoidImportBuilder builder = new KesoidImportBuilder(new cz.geokuk.plugins.kesoid.genetika.Genom(), new cz.geokuk.plugins.kesoid.mvc.GccomNick("Ja", 42), progress,
				new cz.geokuk.plugins.kesoid.kind.KesoidPluginManager());
		builder.init();
		builder.setCurrentlyLoading(new cz.geokuk.util.file.KeFile(new cz.geokuk.util.file.FileAndTime(db, 0), new cz.geokuk.util.file.Root(tmp.getRoot(), new cz.geokuk.util.file.Root.Def(1, null, null))), true);
		new GeogetLoader().nacti(db, builder, null, progress);
		builder.done();
		final Map<String, cz.geokuk.plugins.kesoid.Kesoid> kese = new HashMap<>();
		for (final cz.geokuk.plugins.kesoid.Kesoid k : builder.getKesBag().getKesoidy()) {
			kese.put(k.getIdentifier(), k);
		}

		try (Connection c = DriverManager.getConnection("jdbc:sqlite:" + db); Statement s = c.createStatement()) {
			s.execute("UPDATE geotagvalue SET value = '460' WHERE key = 4");
		}
		Assert.assertEquals("výška se čte z databáze až při dotazu", 460, kese.get("GC00001").getFirstWpt().getElevation());
		Assert.assertEquals("keš bez tagu Elevation má výšku 0", 0, kese.get("GC00002").getFirstWpt().getElevation());
	}

	/** Zamčená databáze nesmí shodit detail: výška chybí, a při dalším dotazu se dotáhne. */
	@Test
	public void nadmorskaVyskaPriZamceneDatabazi() throws Exception {
		final File db = new File(tmp.getRoot(), "vyska-zamek.db3");
		try (Connection c = DriverManager.getConnection("jdbc:sqlite:" + db); Statement s = c.createStatement()) {
			vytvorTabulky(s);
			s.execute("INSERT INTO geocache VALUES ('GC00001', 50.1, 14.4, 'První', 'autor', 'Traditional Cache', 'Regular', '2', '3', 0, 1, 20200101, 'CZ', 'Praha', 0)");
			s.execute("INSERT INTO geotagcategory VALUES (4, 'Elevation')");
			s.execute("INSERT INTO geotagvalue VALUES (4, '450')");
			s.execute("INSERT INTO geotag VALUES ('GC00001', 4, 4)");
		}

		final ProgressModel progress = progress();
		final KesoidImportBuilder builder = new KesoidImportBuilder(new cz.geokuk.plugins.kesoid.genetika.Genom(), new cz.geokuk.plugins.kesoid.mvc.GccomNick("Ja", 42), progress,
				new cz.geokuk.plugins.kesoid.kind.KesoidPluginManager());
		builder.init();
		builder.setCurrentlyLoading(new cz.geokuk.util.file.KeFile(new cz.geokuk.util.file.FileAndTime(db, 0), new cz.geokuk.util.file.Root(tmp.getRoot(), new cz.geokuk.util.file.Root.Def(1, null, null))), true);
		new GeogetLoader().nacti(db, builder, null, progress);
		builder.done();
		final cz.geokuk.plugins.kesoid.Wpt wpt = builder.getKesBag().getKesoidy().iterator().next().getFirstWpt();

		try (Connection zamek = DriverManager.getConnection("jdbc:sqlite:" + db); Statement s = zamek.createStatement()) {
			s.execute("BEGIN EXCLUSIVE");
			final long start = System.nanoTime();
			Assert.assertEquals("při zamčené databázi výška chybí", 0, wpt.getElevation());
			Assert.assertTrue("čeká se na zámek jen krátce, ne celou minutu", System.nanoTime() - start < 10_000_000_000L);
			final long druhy = System.nanoTime();
			Assert.assertEquals("po chybě se databáze chvíli nezkouší", 0, wpt.getElevation());
			Assert.assertTrue("druhý dotaz nečeká na zámek", System.nanoTime() - druhy < 500_000_000L);
			s.execute("ROLLBACK");
		}
	}

	/** Po chybě (zamčená databáze) dotahovač výšku znovu zkusí, až uplyne odstup. */
	@Test
	public void dotahovacVyskyPoOdstupuZnovuZkusi() throws Exception {
		final File db = new File(tmp.getRoot(), "vyska-odstup.db3");
		try (Connection c = DriverManager.getConnection("jdbc:sqlite:" + db); Statement s = c.createStatement()) {
			vytvorTabulky(s);
			s.execute("INSERT INTO geotagcategory VALUES (4, 'Elevation')");
			s.execute("INSERT INTO geotagvalue VALUES (4, '450')");
			s.execute("INSERT INTO geotag VALUES ('GC00001', 4, 4)");
		}
		final DotahovacZDatabaze dotahovac = HintZDatabaze.dotahovac(db, HintZDatabaze.GEOGET, HintZDatabaze.GEOGET_VYSKA, 0);
		try (Connection zamek = DriverManager.getConnection("jdbc:sqlite:" + db); Statement s = zamek.createStatement()) {
			s.execute("BEGIN EXCLUSIVE");
			try {
				dotahovac.nadmorskaVyska("GC00001");
				Assert.fail("zamčená databáze");
			} catch (final java.io.UncheckedIOException e) {
				// očekávané
			}
			s.execute("ROLLBACK");
		}
		Assert.assertEquals(450, dotahovac.nadmorskaVyska("GC00001"));
	}

	/** Nesmyslná hodnota tagu nesmí zabránit načtení keše. */
	@Test
	public void vadnaHodnotaTaguNeshodiNacitani() throws Exception {
		final File db = new File(tmp.getRoot(), "tagy.db3");
		try (Connection c = DriverManager.getConnection("jdbc:sqlite:" + db); Statement s = c.createStatement()) {
			vytvorTabulky(s);
			s.execute("INSERT INTO geocache VALUES ('GC00001', 50.1, 14.4, 'První', 'autor', 'Traditional Cache', 'Regular', '2', '3', 0, 1, 20200101, 'CZ', 'Praha', 0)");
			s.execute("INSERT INTO geotagcategory VALUES (1, 'Hodnoceni'), (3, 'favorites')");
			s.execute("INSERT INTO geotagvalue VALUES (1, '0'), (2, '7')");
			s.execute("INSERT INTO geotag VALUES ('GC00001', 1, 1), ('GC00001', 3, 2)");
		}

		final Map<String, Zaznam> nactene = nacti(db);
		Assert.assertEquals(1, nactene.size());
		Assert.assertEquals("nesmyslné hodnocení se zahodí", Gpxg.NEUVEDENO, kes(nactene, "GC00001").hodnoceni());
		Assert.assertEquals("ostatní tagy se načtou", 7, kes(nactene, "GC00001").favority());
	}

	/** Starší GeoGet nemá některé sloupce, keše se přesto načtou. */
	@Test
	public void starsiSchemaBezNepovinnychSloupcu() throws Exception {
		final File db = new File(tmp.getRoot(), "stary.db3");
		try (Connection c = DriverManager.getConnection("jdbc:sqlite:" + db); Statement s = c.createStatement()) {
			s.execute("CREATE TABLE geocache (id TEXT, x REAL, y REAL, name TEXT, author TEXT, cachetype TEXT, cachesize TEXT, difficulty TEXT, terrain TEXT,"
					+ " cachestatus INTEGER, gs_ownerid INTEGER, dthidden INTEGER, country TEXT, state TEXT)");
			s.execute("CREATE TABLE geolist (id TEXT, shortdesc BLOB)");
			s.execute("CREATE TABLE waypoint (id TEXT, x REAL, y REAL, wpttype TEXT, name TEXT)");
			s.execute("CREATE TABLE geotag (id TEXT, ptrkat INTEGER, ptrvalue INTEGER)");
			s.execute("CREATE TABLE geotagcategory (key INTEGER, value TEXT)");
			s.execute("CREATE TABLE geotagvalue (key INTEGER, value TEXT)");
			s.execute("INSERT INTO geocache VALUES ('GC00001', 50.1, 14.4, 'První', NULL, 'Traditional Cache', 'Regular', '2', '3', 0, 1, 20200101, 'CZ', 'Praha')");
			s.execute("INSERT INTO waypoint VALUES ('GC00001', 50.11, 14.41, 'Parking Area', 'Parkoviště')");
		}

		final Map<String, Zaznam> nactene = nacti(db);
		Assert.assertTrue(nactene.containsKey("GC00001"));
		try {
			kes(nactene, "GC00001").dotahovac().apply("GC00001");
			Assert.fail("bez sloupce hint se má ohlásit chyba");
		} catch (final java.io.UncheckedIOException e) {
			Assert.assertTrue(e.getCause().getMessage().contains("GC00001"));
		}
		Assert.assertEquals("waypoint se načte i bez prefixu", 2, nactene.size());
	}

	/** Nesmyslná souřadnice jednoho waypointu nesmí zahodit ostatní. */
	@Test
	public void vadnyWaypointNeshodiOstatni() throws Exception {
		final File db = new File(tmp.getRoot(), "wpt.db3");
		try (Connection c = DriverManager.getConnection("jdbc:sqlite:" + db); Statement s = c.createStatement()) {
			vytvorTabulky(s);
			s.execute("INSERT INTO waypoint VALUES ('GC00001', 50.1, 14.4, 'PK', 'Parking Area', 'První')");
			s.execute("INSERT INTO waypoint VALUES ('GC00002', 9e999, 14.4, 'PK', 'Parking Area', 'Nekonečná')");
			s.execute("INSERT INTO waypoint VALUES ('GC00003', 50.3, 14.6, 'PK', 'Parking Area', 'Třetí')");
		}

		Assert.assertEquals(new HashSet<>(Arrays.asList("PK00001", "PK00003")), nacti(db).keySet());
	}

	/** Poškozená tabulka tagů nesmí připravit uživatele o keše. */
	@Test
	public void poskozeneTagyNeshodiKese() throws Exception {
		final File db = new File(tmp.getRoot(), "poskozene.db3");
		final int stranka;
		try (Connection c = DriverManager.getConnection("jdbc:sqlite:" + db); Statement s = c.createStatement()) {
			s.execute("PRAGMA page_size = 1024");
			vytvorTabulky(s);
			s.execute("INSERT INTO geocache VALUES ('GC00001', 50.1, 14.4, 'První', 'autor', 'Traditional Cache', 'Regular', '2', '3', 0, 1, 20200101, 'CZ', 'Praha', 0)");
			s.execute("INSERT INTO geotagcategory VALUES (3, 'favorites')");
			s.execute("INSERT INTO geotagvalue VALUES (2, '7')");
			s.execute("INSERT INTO geotag VALUES ('GC00001', 3, 2)");
			try (ResultSet rs = s.executeQuery("SELECT rootpage FROM sqlite_master WHERE name = 'geotag'")) {
				stranka = rs.getInt(1);
			}
		}
		try (RandomAccessFile f = new RandomAccessFile(db, "rw")) {
			f.seek((stranka - 1) * 1024L);
			final byte[] smeti = new byte[1024];
			Arrays.fill(smeti, (byte) 0x7f);
			f.write(smeti);
		}

		final Map<String, Zaznam> nactene = nacti(db);
		Assert.assertEquals(Collections.singleton("GC00001"), nactene.keySet());
	}

	/** Uživatelské tagy jsou v pořadí čtení z databáze, podle něj se zakládají geny; pořadí nesmí záviset na běhu JVM. */
	@Test
	public void uzivatelskeTagyVPoradiCteni() throws Exception {
		final File db = new File(tmp.getRoot(), "tagy.db3");
		try (Connection c = DriverManager.getConnection("jdbc:sqlite:" + db); Statement s = c.createStatement()) {
			vytvorTabulky(s);
			s.execute("INSERT INTO geocache VALUES ('GC00001', 50.1, 14.4, 'Keš', 'autor', 'Traditional Cache', 'Regular', '2', '3', 0, 1, 20200101, 'CZ', 'Praha', 0)");
			s.execute("INSERT INTO geotagcategory VALUES (1, 'geokuk_zeta'), (2, 'geokuk_alfa'), (3, 'geokuk_mi'), (4, 'geokuk_beta'), (5, 'geokuk_omega'), (6, 'geokuk_gama')");
			s.execute("INSERT INTO geotagvalue VALUES (1, 'a'), (2, 'b'), (3, 'c'), (4, 'd'), (5, 'e'), (6, 'f')");
			s.execute("INSERT INTO geotag VALUES ('GC00001', 1, 1), ('GC00001', 2, 2), ('GC00001', 3, 3), ('GC00001', 4, 4), ('GC00001', 5, 5), ('GC00001', 6, 6)");
		}
		final Map<String, String> tagy = kes(nacti(db), "GC00001").uzivatelskeTagy();
		Assert.assertEquals(Arrays.asList("zeta", "alfa", "mi", "beta", "omega", "gama"), new ArrayList<>(tagy.keySet()));
		Assert.assertThrows(UnsupportedOperationException.class, () -> tagy.put("x", "y"));
	}

	private static void vytvorTabulky(final Statement s) throws SQLException {
		s.execute("CREATE TABLE geocache (id TEXT, x REAL, y REAL, name TEXT, author TEXT, cachetype TEXT, cachesize TEXT, difficulty TEXT, terrain TEXT,"
				+ " cachestatus INTEGER, gs_ownerid INTEGER, dthidden INTEGER, country TEXT, state TEXT, dtfound INTEGER)");
		s.execute("CREATE TABLE geolist (id TEXT, shortdesc BLOB, hint TEXT)");
		s.execute("CREATE TABLE waypoint (id TEXT, x REAL, y REAL, prefixid TEXT, wpttype TEXT, name TEXT)");
		s.execute("CREATE TABLE geotag (id TEXT, ptrkat INTEGER, ptrvalue INTEGER)");
		s.execute("CREATE TABLE geotagcategory (key INTEGER, value TEXT)");
		s.execute("CREATE TABLE geotagvalue (key INTEGER, value TEXT)");
	}

	private static void zapisPopis(final PreparedStatement ps, final String kod, final byte[] popis, final String hint) throws SQLException {
		ps.setString(1, kod);
		ps.setBytes(2, popis);
		ps.setString(3, hint);
		ps.executeUpdate();
	}

	private static byte[] zabal(final String text) throws IOException {
		final ByteArrayOutputStream bos = new ByteArrayOutputStream();
		try (DeflaterOutputStream dos = new DeflaterOutputStream(bos)) {
			dos.write(text.getBytes(StandardCharsets.UTF_8));
		}
		return bos.toByteArray();
	}

	private static GeogetKes kes(final Map<String, Zaznam> nactene, final String kod) {
		return (GeogetKes) nactene.get(kod);
	}

	private static Map<String, Zaznam> nacti(final File db) throws IOException {
		final Map<String, Zaznam> nactene = new LinkedHashMap<>();
		new GeogetLoader().nacti(db, new SbiraciBuilder(nactene), null, progress());
		return nactene;
	}

	/** Builder, který jen posbírá, co loader předal. */
	private static class SbiraciBuilder implements IImportBuilder {

		private final Map<String, Zaznam> nactene;

		SbiraciBuilder(final Map<String, Zaznam> nactene) {
			this.nactene = nactene;
		}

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
			nactene.put(zaznam.bod().jmeno(), zaznam);
		}

		@Override
		public void init() {}

		@Override
		public void done() {}
	}

	private static ProgressModel progress() {
		final ProgressModel progress = new ProgressModel();
		progress.inject(udalost -> {});
		return progress;
	}
}
