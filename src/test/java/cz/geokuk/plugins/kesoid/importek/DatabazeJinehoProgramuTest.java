package cz.geokuk.plugins.kesoid.importek;

import java.io.File;
import java.io.IOException;
import java.sql.*;

import org.junit.*;
import org.junit.rules.TemporaryFolder;
import org.sqlite.SQLiteErrorCode;
import org.sqlite.SQLiteException;

/** Databázi GeoGetu nebo GSAKu Geokuk jen čte. */
public class DatabazeJinehoProgramuTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	@Test
	public void otiskPoznaZmenuCasuBezZmenyVelikosti() throws Exception {
		final File db = zapis("geoget.db3", 4096);
		Assert.assertTrue(db.setLastModified(1_000_000_000_000L));
		final String pred = DatabazeJinehoProgramu.otisk(db);
		Assert.assertTrue(db.setLastModified(1_000_000_001_000L));
		Assert.assertNotEquals(pred, DatabazeJinehoProgramu.otisk(db));
	}

	@Test
	public void otiskPoznaZmenuWalAleNeZurnalu() throws Exception {
		final File db = zapis("Default.db", 4096);
		final String bezWal = DatabazeJinehoProgramu.otisk(db);
		final File journal = zapis("Default.db-journal", 512);
		Assert.assertEquals("žurnál do otisku nepatří", bezWal, DatabazeJinehoProgramu.otisk(db));
		Assert.assertTrue(journal.delete());
		final File wal = zapis("Default.db-wal", 0);
		Assert.assertTrue(wal.setLastModified(1_000_000_000_000L));
		final String sWal = DatabazeJinehoProgramu.otisk(db);
		Assert.assertNotEquals(bezWal, sWal);
		Assert.assertTrue(wal.setLastModified(1_000_000_001_000L));
		Assert.assertNotEquals("čas změny WAL", sWal, DatabazeJinehoProgramu.otisk(db));
		final String casWal = DatabazeJinehoProgramu.otisk(db);
		java.nio.file.Files.write(wal.toPath(), new byte[100]);
		Assert.assertTrue(wal.setLastModified(1_000_000_001_000L));
		Assert.assertNotEquals("velikost WAL", casWal, DatabazeJinehoProgramu.otisk(db));
	}

	@Test
	public void posledniZapisZDatabazeAWal() throws Exception {
		final long t = 1_000_000_000_000L;
		final File db = zapis("geoget.db3", 4096);
		Assert.assertTrue(db.setLastModified(t));
		Assert.assertEquals(t, DatabazeJinehoProgramu.posledniZapis(db));
		final File wal = zapis("geoget.db3-wal", 100);
		Assert.assertTrue(wal.setLastModified(t + 1_000));
		Assert.assertEquals(t + 1_000, DatabazeJinehoProgramu.posledniZapis(db));
	}

	@Test
	public void zapisProbihaSRozepsanymZurnalem() throws Exception {
		final long t = 1_000_000_000_000L;
		final File db = zapis("geoget.db3", 4096);
		Assert.assertFalse(DatabazeJinehoProgramu.probihaZapis(db, t));
		final File journal = zapis("geoget.db3-journal", 512);
		Assert.assertTrue(journal.setLastModified(t));
		Assert.assertTrue(DatabazeJinehoProgramu.probihaZapis(db, t + 30_000));
		Assert.assertFalse("opuštěný žurnál", DatabazeJinehoProgramu.probihaZapis(db, t + DatabazeJinehoProgramu.OknoZapisu.opustenyZurnalMs));
		zapis("geoget.db3-journal", 0);
		Assert.assertTrue(journal.setLastModified(t));
		Assert.assertFalse("prázdný žurnál", DatabazeJinehoProgramu.probihaZapis(db, t + 1_000));
	}

	private File zapis(final String jmeno, final int bajtu) throws Exception {
		final File f = new File(tmp.getRoot(), jmeno);
		java.nio.file.Files.write(f.toPath(), new byte[bajtu]);
		return f;
	}

	@Test
	public void chybejiciDatabazeSeNezalozi() throws Exception {
		final File db = new File(tmp.getRoot(), "geoget.db3");
		try (Connection c = DatabazeJinehoProgramu.otevri(db); Statement s = c.createStatement()) {
			s.executeQuery("select 1").close();
		} catch (final SQLException e) {
			// neexistující databáze se smí ohlásit jako chyba
		}
		Assert.assertFalse(db.exists());
	}

	@Test(expected = SQLException.class)
	public void doDatabazeNejdeZapsat() throws Exception {
		final File db = new File(tmp.getRoot(), "geoget.db3");
		try (Connection c = DriverManager.getConnection("jdbc:sqlite:" + db); Statement s = c.createStatement()) {
			s.execute("create table geocache (id text)");
		}
		try (Connection c = DatabazeJinehoProgramu.otevri(db); Statement s = c.createStatement()) {
			s.execute("insert into geocache values ('GC1')");
		}
	}

	@Test
	public void zamceniSePoznaVRetezciPricin() {
		final Exception e = new RuntimeException(new java.io.IOException(new org.sqlite.SQLiteException("zamčeno", org.sqlite.SQLiteErrorCode.SQLITE_BUSY)));
		Assert.assertTrue(DatabazeJinehoProgramu.jeZamcena(e));
		Assert.assertFalse(DatabazeJinehoProgramu.jeZamcena(new RuntimeException("jiná chyba")));
	}

	@Test
	public void souborCoNeniDatabazeSePopiseCesky() throws Exception {
		final File db = new File(tmp.getRoot(), "geoget.db3");
		java.nio.file.Files.write(db.toPath(), new byte[4096]);
		java.nio.file.Files.write(db.toPath(), "tohle není databáze, jen text dost dlouhý na hlavičku".getBytes("UTF-8"));
		try (Connection c = DatabazeJinehoProgramu.otevri(db); Statement s = c.createStatement()) {
			s.executeQuery("SELECT name FROM sqlite_master").close();
			Assert.fail();
		} catch (final SQLException e) {
			final String popis = DatabazeJinehoProgramu.popisChyby(db, e);
			Assert.assertTrue(popis, popis.contains("není databáze"));
		}
	}

	/** GeoGet nebo GSAK spadl uprostřed zápisu: vedle databáze zůstal rozepsaný žurnál. */
	@Test
	public void nedokoncenyZapisRadiOtevritDatabaziVGeogetu() throws Exception {
		final File zdroj = new File(tmp.newFolder("zdroj"), "geoget.db3");
		final File db = new File(tmp.newFolder("kopie"), "geoget.db3");
		try (Connection c = DriverManager.getConnection("jdbc:sqlite:" + zdroj); Statement s = c.createStatement()) {
			s.execute("PRAGMA journal_mode=DELETE");
			s.execute("CREATE TABLE geocache (id TEXT)");
			c.setAutoCommit(false);
			for (int i = 0; i < 2000; i++) {
				s.execute("INSERT INTO geocache VALUES ('GC" + i + "')");
			}
			s.execute("PRAGMA cache_size=1"); // stránky se zapíší do souboru ještě před commitem
			s.execute("UPDATE geocache SET id = id || 'x'");
			// Kopie v půli transakce = stav po pádu programu, který zapisoval.
			java.nio.file.Files.copy(zdroj.toPath(), db.toPath());
			java.nio.file.Files.copy(new File(zdroj.getPath() + "-journal").toPath(), new File(db.getPath() + "-journal").toPath());
			c.rollback();
		}
		try (Connection c = DatabazeJinehoProgramu.otevri(db); Statement s = c.createStatement()) {
			s.executeQuery("SELECT count(*) FROM geocache").close();
			Assert.fail("databáze s rozepsaným žurnálem se jen pro čtení otevřít nemá");
		} catch (final SQLException e) {
			final String popis = DatabazeJinehoProgramu.popisChyby(db, e);
			Assert.assertTrue(popis, popis.contains("Otevřete ji v GeoGetu nebo GSAKu"));
			Assert.assertFalse(popis, popis.contains("smíte zapisovat"));
		}
	}

	/** WAL databáze v nezapisovatelné složce: rada o právech, ne o nedokončeném zápisu. */
	@Test
	public void nezapisovatelnaSlozkaRadiKontroluPrav() {
		final String popis = DatabazeJinehoProgramu.popisChyby(new File("geoget.db3"),
				new SQLiteException("attempt to write a readonly database", SQLiteErrorCode.SQLITE_READONLY_DIRECTORY));
		Assert.assertTrue(popis, popis.contains("smíte zapisovat"));
		Assert.assertFalse(popis, popis.contains("nedokončený zápis"));
	}

	/** Databáze GSAKu se ohlásí jménem složky, ne společným sqlite.db3. */
	@Test
	public void zamcenaDatabazeGsakuJmenemSlozky() {
		Assert.assertTrue(new DatabazeJinehoProgramu.Zamcena(new File("/data/gsak/data/Default/sqlite.db3"), null).getMessage().startsWith("Databáze \"Default\" je zamčená"));
		Assert.assertTrue(new DatabazeJinehoProgramu.Zamcena(new File("/data/geoget/Germany.db3"), null).getMessage().startsWith("Databáze \"Germany.db3\" je zamčená"));
	}

	/** Odkaz v kruhu skončí stejnou obecnou výjimkou jako držený soubor, ale nejdou z něj zjistit ani vlastnosti. */
	@Test
	public void souborBezCitelnychVlastnostiNedrziJinyProces() throws Exception {
		final java.nio.file.Path odkaz = tmp.getRoot().toPath().resolve("kruh.db3");
		try {
			java.nio.file.Files.createSymbolicLink(odkaz, odkaz);
		} catch (final IOException | UnsupportedOperationException e) {
			Assume.assumeNoException("symbolický odkaz nejde založit", e);
		}
		Assert.assertFalse(DatabazeJinehoProgramu.drziJinyProces(odkaz.toFile()));
	}

	/** Jen sdílení souboru se řeší čekáním; chybějící soubor a běžně čitelná databáze ne. */
	@Test
	public void citelnyAniChybejiciSouborNedrziJinyProces() throws Exception {
		Assert.assertFalse(DatabazeJinehoProgramu.drziJinyProces(tmp.newFile("geoget.db3")));
		Assert.assertFalse(DatabazeJinehoProgramu.drziJinyProces(new File(tmp.getRoot(), "neni.db3")));
	}
}
