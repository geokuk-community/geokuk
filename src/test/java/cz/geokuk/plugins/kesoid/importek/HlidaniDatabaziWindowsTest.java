package cz.geokuk.plugins.kesoid.importek;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import java.util.stream.Collectors;

import javax.swing.SwingUtilities;

import org.junit.*;
import org.junit.rules.TemporaryFolder;

import cz.geokuk.framework.Event0;
import cz.geokuk.framework.MyPreferences;
import cz.geokuk.framework.ProgressModel;
import cz.geokuk.plugins.kesoid.KesBag;
import cz.geokuk.plugins.kesoid.Kesoid;
import cz.geokuk.plugins.kesoid.genetika.Genom;
import cz.geokuk.plugins.kesoid.kind.KesoidPluginManager;
import cz.geokuk.plugins.kesoid.mvc.GccomNick;
import cz.geokuk.plugins.kesoid.mvc.KesoidModel;
import cz.geokuk.plugins.kesoid.mvc.KesoidUmisteniSouboru;
import cz.geokuk.util.file.Filex;

/**
 * GeoKuk běží a GeoGet v jiném procesu zapisuje do databáze. Celé hlídání včetně časovače, skutečných zámků a sdílení souborů Windows; nahrazuje část ruční zkoušky.
 */
public class HlidaniDatabaziWindowsTest {

	/** Rezerva pro pomalý runner; hlídání změnu najde do 5 s, průchod složek do 10 s. */
	private static final int LIMIT_S = 60;
	private static final int OKNO_MS = 1_000;

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private final MyPreferences pref = MyPreferences.current().node("test-hlidani-databazi-windows");
	private final long puvodniOkno = DatabazeJinehoProgramu.OknoZapisu.zakladniMs;
	private final Set<String> chyby = Collections.synchronizedSet(new TreeSet<>());
	private volatile KesBag zobrazene;
	/** KesoidModel si na EDT sám spouští i načítání ikon; bez umístění souborů ho vynechá. */
	private boolean zacinaNacitani;
	private File databaze;
	private MultiNacitacLoaderManager manager;

	@Before
	public void setUp() throws Exception {
		Assume.assumeTrue("zámky a sdílení souborů jen ve Windows", System.getProperty("os.name").startsWith("Windows"));
		DatabazeJinehoProgramu.OknoZapisu.zakladniMs = OKNO_MS;
		databaze = new File(tmp.newFolder("geoget"), "geoget.db3");
	}

	@After
	public void uklid() throws Exception {
		if (manager != null) {
			SwingUtilities.invokeAndWait(manager::zastav);
		}
		DatabazeJinehoProgramu.OknoZapisu.zakladniMs = puvodniOkno;
		pref.removeNode();
	}

	/** GeoGet má žurnál v režimu DELETE. Rozepsaná transakce se nenačte, potvrzená ano. */
	@Test
	public void zapisSeZurnalem() throws Exception {
		try (JinyProgram geoget = zalozDatabazi("DELETE", "GC0001")) {
			spustGeokuk();
			pockejNaKese("GC0001");

			// Malá mezipaměť zapíše změněné stránky do souboru ještě před potvrzením.
			geoget.proved("PRAGMA cache_size=1", "BEGIN IMMEDIATE");
			for (int i = 0; i < 200; i++) {
				geoget.proved(insertKese("GCX" + i));
			}
			geoget.proved("DELETE FROM geocache WHERE id LIKE 'GCX%'", insertKese("GC0002"));
			Assert.assertTrue("žurnál při zápisu", new File(databaze.getPath() + "-journal").length() > 0);
			pockej("GeoKuk poznal rozepsaný zápis", () -> Objects.equals(StavZdroju.ZMENA_ZAPIS, manager.getRegistr().getSnimek().getZmena(databaze)));
			Assert.assertEquals("rozepsaný zápis se neukáže", kody("GC0001"), zobrazeneKody());

			geoget.proved("COMMIT");
			pockejNaKese("GC0001", "GC0002");
		}
		bezChyb();
	}

	/** Databáze ve WAL: potvrzený zápis je jen v souboru -wal a program, který zapsal, má databázi pořád otevřenou. */
	@Test
	public void zapisDoWal() throws Exception {
		try (JinyProgram geoget = zalozDatabazi("WAL", "GC0001")) {
			geoget.proved("PRAGMA wal_checkpoint(TRUNCATE)");
			spustGeokuk();
			pockejNaKese("GC0001");

			final long cas = databaze.lastModified();
			final long velikost = databaze.length();
			geoget.proved(insertKese("GC0002"));
			pockejNaKese("GC0001", "GC0002");
			Assert.assertEquals("změna je jen ve -wal", cas + ":" + velikost, databaze.lastModified() + ":" + databaze.length());

			geoget.proved("BEGIN IMMEDIATE", insertKese("GC0003"));
			Thread.sleep(TimeUnit.SECONDS.toMillis(6));
			Assert.assertEquals("rozepsaný zápis se neukáže", kody("GC0001", "GC0002"), zobrazeneKody());
			geoget.proved("COMMIT", "PRAGMA wal_checkpoint(TRUNCATE)");
			pockejNaKese("GC0001", "GC0002", "GC0003");
		}
		bezChyb();
	}

	/** GeoKuk se spustí, když má GeoGet databázi zamčenou: ohlásí to a načte ji po uvolnění. */
	@Test
	public void zamcenaPriSpusteni() throws Exception {
		try (JinyProgram geoget = zalozDatabazi("DELETE", "GC0001")) {
			geoget.proved("BEGIN EXCLUSIVE", insertKese("GC0002"));
			spustGeokuk();
			pockej("zamčená databáze v přehledu zdrojů", () -> manager.jeZamcena(databaze) && stav() == StavZdroje.CEKA_NA_ZAPIS);
			Assert.assertEquals(kody(), zobrazeneKody());

			geoget.proved("COMMIT");
			pockejNaKese("GC0001", "GC0002");
			Assert.assertFalse(manager.jeZamcena(databaze));
		}
		bezChyb();
	}

	/** Import po malých transakcích, při kterém GeoKuk opakovaně načítá: GeoGetu žádný zápis neselže a nakonec je načtené vše. */
	@Test
	public void serieZapisuBehemNacitani() throws Exception {
		DatabazeJinehoProgramu.OknoZapisu.zakladniMs = 0;
		final Set<String> vse = new TreeSet<>();
		try (JinyProgram geoget = zalozDatabazi("DELETE", "GC0001")) {
			vse.add("GC0001");
			spustGeokuk();
			pockejNaKese("GC0001");
			for (int i = 0; i < 50; i++) {
				final String kod = "GCS" + i;
				geoget.proved(insertKese(kod));
				vse.add(kod);
				Thread.sleep(150);
			}
			pockejNaKese(vse.toArray(new String[0]));
		}
		bezChyb();
	}

	/** GeoKuk po načtení soubor nedrží: GeoGet ho při údržbě může nahradit jiným a ten se načte. */
	@Test
	public void vymenaSouboru() throws Exception {
		zalozDatabazi("DELETE", "GC0001").close();
		final File puvodni = databaze;
		databaze = new File(tmp.newFolder("nova"), "geoget.db3");
		zalozDatabazi("DELETE", "GC0001", "GC0002").close();
		final File nova = databaze;
		databaze = puvodni;
		spustGeokuk();
		pockejNaKese("GC0001");

		Files.move(nova.toPath(), databaze.toPath(), StandardCopyOption.REPLACE_EXISTING);
		pockejNaKese("GC0001", "GC0002");
		bezChyb();
	}

	/** Soubor po zápisu na chvíli drží antivir nebo zálohování, GeoKuk ho nemůže otevřít. Po uvolnění se změna načte. */
	@Test
	public void souborBezSdileni() throws Exception {
		DatabazeJinehoProgramu.OknoZapisu.zakladniMs = 10_000;
		zalozDatabazi("DELETE", "GC0001").close();
		spustGeokuk();
		pockejNaKese("GC0001");
		try (JinyProgram geoget = new JinyProgram(databaze)) {
			geoget.proved(insertKese("GC0002"));
		}
		try (JinyProgram antivir = JinyProgram.drziSouborBezSdileni(databaze)) {
			Assert.assertEquals("okno po zápisu ještě běží", kody("GC0001"), zobrazeneKody());
			pockej("soubor držený jiným programem se bere jako zamčený", () -> manager.jeZamcena(databaze) && stav() == StavZdroje.CEKA_NA_ZAPIS);
			// Další průchod složek nesmí keše schovat ani ohlásit chybu.
			Thread.sleep(TimeUnit.SECONDS.toMillis(11));
			Assert.assertTrue(manager.jeZamcena(databaze));
			Assert.assertEquals("keše zůstanou zobrazené", kody("GC0001"), zobrazeneKody());
		}
		pockejNaKese("GC0001", "GC0002");
		bezChyb();
	}

	private JinyProgram zalozDatabazi(final String zurnal, final String... kody) throws Exception {
		final JinyProgram geoget = new JinyProgram(databaze);
		geoget.proved("PRAGMA journal_mode=" + zurnal,
				"CREATE TABLE geocache (id TEXT, x REAL, y REAL, name TEXT, author TEXT, cachetype TEXT, cachesize TEXT, difficulty TEXT, terrain TEXT,"
						+ " cachestatus INTEGER, gs_ownerid INTEGER, dthidden INTEGER, country TEXT, state TEXT, dtfound INTEGER)",
				"CREATE TABLE geolist (id TEXT, shortdesc BLOB, hint TEXT)", "CREATE TABLE waypoint (id TEXT, x REAL, y REAL, prefixid TEXT, wpttype TEXT, name TEXT)",
				"CREATE TABLE geotag (id TEXT, ptrkat INTEGER, ptrvalue INTEGER)", "CREATE TABLE geotagcategory (key INTEGER, value TEXT)",
				"CREATE TABLE geotagvalue (key INTEGER, value TEXT)");
		for (final String kod : kody) {
			geoget.proved(insertKese(kod));
		}
		return geoget;
	}

	private static String insertKese(final String kod) {
		return "INSERT INTO geocache VALUES ('" + kod + "', 50.1, 14.4, 'Keš', 'autor', 'Traditional Cache', 'Regular', '2', '3', 0, 1, 20200101, 'CZ', 'Praha', 0)";
	}

	private void spustGeokuk() throws Exception {
		manager = new MultiNacitacLoaderManager(model()) {
			@Override
			public void startLoad(final boolean prenacti, final Genom genom) {
				zacinaNacitani = true;
				super.startLoad(prenacti, genom);
				zacinaNacitani = false;
			}
		};
		SwingUtilities.invokeAndWait(() -> manager.startLoad(true, new Genom()));
	}

	private void pockejNaKese(final String... kody) throws Exception {
		pockej("načtou se " + kody.length + " keše, poslední " + kody[kody.length - 1], () -> zobrazeneKody().equals(kody(kody)));
	}

	private void pockej(final String co, final BooleanSupplier hotovo) throws Exception {
		final long limit = System.nanoTime() + TimeUnit.SECONDS.toNanos(LIMIT_S);
		while (!hotovo.getAsBoolean()) {
			zapisChyby();
			Assert.assertTrue(co + "; zobrazené " + zobrazeneKody() + ", stav " + stav() + ", chyby " + chyby, System.nanoTime() < limit);
			Thread.sleep(50);
		}
	}

	private void zapisChyby() {
		manager.getRegistr().getSnimek().getPolozky().stream().filter(p -> p.getStav() == StavZdroje.CHYBA).forEach(p -> chyby.add(p.getNazev() + ": " + p.getChyba()));
	}

	private void bezChyb() {
		zapisChyby();
		Assert.assertEquals("chyby čtení", Collections.emptySet(), chyby);
	}

	private StavZdroje stav() {
		return manager.getRegistr().getSnimek().getPolozky().stream().filter(p -> p.getSoubor().equals(databaze)).map(StavPolozky::getStav).findFirst().orElse(null);
	}

	private static Set<String> kody(final String... kody) {
		return new TreeSet<>(Arrays.asList(kody));
	}

	private Set<String> zobrazeneKody() {
		final KesBag bag = zobrazene;
		return bag == null ? kody() : bag.getKesoidy().stream().map(Kesoid::getIdentifier).collect(Collectors.toCollection(TreeSet::new));
	}

	private KesoidUmisteniSouboru umisteni() throws Exception {
		final KesoidUmisteniSouboru u = new KesoidUmisteniSouboru();
		u.setKesDir(new Filex(tmp.newFolder("gpx"), false, true));
		u.setGeogetDataDir(new Filex(databaze.getParentFile(), false, true));
		u.setGsakDataDir(new Filex(tmp.newFolder("gsak"), false, false));
		u.setCestyDir(new Filex(tmp.newFolder("cesty"), false, true));
		u.setImage3rdPartyDir(new Filex(tmp.newFolder("i1"), false, true));
		u.setImageMyDir(new Filex(tmp.newFolder("i2"), false, true));
		return u;
	}

	private KesoidModel model() throws Exception {
		final KesoidUmisteniSouboru u = umisteni();
		final ProgressModel progress = new ProgressModel();
		progress.inject(udalost -> {});
		final KesoidModel m = new KesoidModel() {
			@Override
			protected MyPreferences currPrefe() {
				return pref;
			}

			@Override
			public KesoidUmisteniSouboru getUmisteniSouboru() {
				return zacinaNacitani ? u : null;
			}

			@Override
			public GccomNick getGccomNick() {
				return new GccomNick("Ja", 42);
			}

			@Override
			public KesBag getVsechnyKesoidy() {
				return zobrazene;
			}

			@Override
			public void setVsechnyKesoidy(final KesBag bag) {
				zobrazene = bag;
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
		};
		m.inject(progress);
		m.inject(new KesoidPluginManager());
		return m;
	}
}
