package cz.geokuk.plugins.kesoid.importek;

import static com.google.common.truth.Truth.assertThat;

import java.io.File;
import java.sql.*;
import java.util.*;

import org.junit.*;
import org.junit.rules.TemporaryFolder;

import cz.geokuk.framework.ProgressModel;
import cz.geokuk.plugins.kesoid.*;
import cz.geokuk.plugins.kesoid.genetika.Genom;
import cz.geokuk.plugins.kesoid.kind.KesoidPluginManager;
import cz.geokuk.plugins.kesoid.kind.munzee.Munzee;
import cz.geokuk.plugins.kesoid.mvc.GccomNick;
import cz.geokuk.util.file.*;

/** Druh kešoidu z databáze GeoGetu určuje kód, ne nález. */
public class DruhyKesoiduGeogetuTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	@Test
	public void munzeeMzAMuJeMunzeeNalezenaINenalezena() throws Exception {
		final Map<String, Kesoid> kesoidy = nacti(
				"('MZ0001', 50.1, 14.1, 'MZ nenalezená', 'Autor', 'Munzee', '', '1', '1', 0, 1, 20200101, 'CZ', 'Praha', 0)",
				"('MZ0002', 50.2, 14.2, 'MZ nalezená', 'Autor', 'Munzee', '', '1', '1', 0, 1, 20200101, 'CZ', 'Praha', 20210303)",
				"('MU0003', 50.3, 14.3, 'MU nenalezená', 'Autor', 'Munzee', '', '1', '1', 0, 1, 20200101, 'CZ', 'Praha', 0)");
		assertThat(kesoidy.get("MZ0001")).isInstanceOf(Munzee.class);
		assertThat(kesoidy.get("MZ0001").getVztah()).isEqualTo(EKesVztah.NORMAL);
		assertThat(kesoidy.get("MZ0002")).isInstanceOf(Munzee.class);
		assertThat(kesoidy.get("MZ0002").getVztah()).isEqualTo(EKesVztah.FOUND);
		assertThat(kesoidy.get("MU0003")).isInstanceOf(Munzee.class);
	}

	private Map<String, Kesoid> nacti(final String... kese) throws Exception {
		final File db = new File(tmp.getRoot(), "geoget.db3");
		try (Connection c = DriverManager.getConnection("jdbc:sqlite:" + db); Statement s = c.createStatement()) {
			s.execute("CREATE TABLE geocache (id TEXT, x REAL, y REAL, name TEXT, author TEXT, cachetype TEXT, cachesize TEXT, difficulty TEXT, terrain TEXT,"
					+ " cachestatus INTEGER, gs_ownerid INTEGER, dthidden INTEGER, country TEXT, state TEXT, dtfound INTEGER)");
			s.execute("CREATE TABLE geolist (id TEXT, shortdesc BLOB, hint TEXT)");
			s.execute("CREATE TABLE waypoint (id TEXT, x REAL, y REAL, prefixid TEXT, wpttype TEXT, name TEXT)");
			s.execute("CREATE TABLE geotag (id TEXT, ptrkat INTEGER, ptrvalue INTEGER)");
			s.execute("CREATE TABLE geotagcategory (key INTEGER, value TEXT)");
			s.execute("CREATE TABLE geotagvalue (key INTEGER, value TEXT)");
			for (final String kes : kese) {
				s.execute("INSERT INTO geocache VALUES " + kes);
			}
		}
		final ProgressModel progress = new ProgressModel();
		progress.inject(u -> {});
		final KesoidImportBuilder builder = new KesoidImportBuilder(new Genom(), new GccomNick("Ja", 42), progress, new KesoidPluginManager());
		builder.init();
		builder.setCurrentlyLoading(new KeFile(new FileAndTime(db, 0), new Root(tmp.getRoot(), new Root.Def(0, null, null))), true);
		new GeogetLoader().nacti(db, builder, null, progress);
		builder.done();
		final Map<String, Kesoid> vysledek = new HashMap<>();
		for (final Kesoid k : builder.getKesBag().getKesoidy()) {
			vysledek.put(k.getIdentifier(), k);
		}
		return vysledek;
	}
}
