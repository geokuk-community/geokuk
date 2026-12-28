package cz.geokuk.plugins.kesoid.importek;

import static com.google.common.truth.Truth.assertThat;

import java.io.File;
import java.sql.*;
import java.util.*;

import org.junit.*;
import org.junit.rules.TemporaryFolder;

import cz.geokuk.framework.ProgressModel;

/** Čas nálezu z GeoGetu: {@code dtfoundtime} (HHMM) se přidá ke dni nálezu, nula a nesmyslná hodnota znamenají „bez času“. */
public class GeogetCasNalezuTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	@Test
	public void zapisNalezu() {
		assertThat(GeogetLoader.zapisNalezu(20260601, 1845)).isEqualTo("2026-06-01T18:45");
		assertThat(GeogetLoader.zapisNalezu(20260601, 5)).isEqualTo("2026-06-01T00:05");
		assertThat(GeogetLoader.zapisNalezu(20260601, 0)).isEqualTo("20260601");
		assertThat(GeogetLoader.zapisNalezu(20260601, 2460)).isEqualTo("20260601");
		assertThat(GeogetLoader.zapisNalezu(20260601, 1275)).isEqualTo("20260601");
		assertThat(GeogetLoader.zapisNalezu(2026061, 1845)).isEqualTo("2026061");
	}

	@Test
	public void casZDatabaze() throws Exception {
		final File db = new File(tmp.getRoot(), "nalezy.db3");
		try (Connection c = DriverManager.getConnection("jdbc:sqlite:" + db); Statement s = c.createStatement()) {
			s.execute("CREATE TABLE geocache (id TEXT, x REAL, y REAL, name TEXT, author TEXT, cachetype TEXT, cachesize TEXT, difficulty TEXT, terrain TEXT,"
					+ " cachestatus INTEGER, gs_ownerid INTEGER, dthidden INTEGER, country TEXT, state TEXT, dtfound INTEGER, dtfoundtime INTEGER)");
			s.execute("CREATE TABLE geolist (id TEXT, shortdesc BLOB, hint TEXT)");
			s.execute("CREATE TABLE waypoint (id TEXT, x REAL, y REAL, prefixid TEXT, wpttype TEXT, name TEXT)");
			s.execute("CREATE TABLE geotag (id TEXT, ptrkat INTEGER, ptrvalue INTEGER)");
			s.execute("CREATE TABLE geotagcategory (key INTEGER, value TEXT)");
			s.execute("CREATE TABLE geotagvalue (key INTEGER, value TEXT)");
			s.execute("INSERT INTO geocache VALUES ('GC1', 50.1, 14.4, 'S časem', 'a', 'Traditional Cache', 'Regular', '2', '3', 0, 1, 20200101, 'CZ', 'Praha', 20260601, 1845)");
			s.execute("INSERT INTO geocache VALUES ('GC2', 50.2, 14.5, 'Bez času', 'a', 'Traditional Cache', 'Regular', '1', '1', 0, 1, 20191123, 'CZ', 'Praha', 20260602, 0)");
			s.execute("INSERT INTO geocache VALUES ('GC3', 50.3, 14.6, 'Nenalezená', 'a', 'Traditional Cache', 'Regular', '1', '1', 0, 1, 20191123, 'CZ', 'Praha', 0, 1200)");
		}
		final Map<String, String> nalezy = new HashMap<>();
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
				nalezy.put(k.bod().jmeno(), k.bod().nalez() == null ? "-" : k.bod().nalez().zapis());
			}

			@Override
			public void init() {}

			@Override
			public void done() {}
		};

		final ProgressModel progress = new ProgressModel();
		progress.inject(udalost -> {});
		new GeogetLoader().nacti(db, builder, null, progress);

		assertThat(nalezy).isEqualTo(Map.of("GC1", "2026-06-01T18:45", "GC2", "20260602", "GC3", "-"));
	}
}
