package cz.geokuk.plugins.kesoid.importek;

import java.io.File;
import java.nio.file.Files;
import java.sql.*;
import java.util.*;

import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.Timer;

import org.junit.*;
import org.junit.rules.TemporaryFolder;

import cz.geokuk.framework.Event0;
import cz.geokuk.framework.MyPreferences;
import cz.geokuk.framework.ProgressModel;
import cz.geokuk.plugins.kesoid.KesBag;
import cz.geokuk.plugins.kesoid.genetika.Genom;
import cz.geokuk.plugins.kesoid.kind.KesoidPluginManager;
import cz.geokuk.plugins.kesoid.mvc.GccomNick;
import cz.geokuk.plugins.kesoid.mvc.KesoidModel;
import cz.geokuk.plugins.kesoid.mvc.KesoidUmisteniSouboru;
import cz.geokuk.util.file.Filex;

/** Změna souboru známé databáze se pozná bez průchodu disku. */
public class HlidaniDatabaziTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private final MyPreferences pref = MyPreferences.current().node("test-hlidani-databazi");
	private final Map<File, String> nactene = new HashMap<>();
	private final HlidaniDatabazi hlidani = new HlidaniDatabazi(nactene::get);
	private MultiNacitacLoaderManager manager;
	private int citacKodu = 1000;
	private File slozkaGeogetu;
	private volatile boolean konec;
	private final long puvodniOkno = DatabazeJinehoProgramu.OknoZapisu.zakladniMs;

	@Before
	public void setUp() throws Exception {
		slozkaGeogetu = tmp.newFolder("geoget");
	}

	@After
	public void uklid() throws Exception {
		if (manager != null) {
			SwingUtilities.invokeAndWait(manager::zastav);
		}
		konec = true;
		DatabazeJinehoProgramu.OknoZapisu.zakladniMs = puvodniOkno;
		pref.removeNode();
	}

	private boolean zmenilaSe(final File... databaze) {
		return hlidani.zmenilaSe(HlidaniDatabazi.otisky(Arrays.asList(databaze)));
	}

	private File soubor(final String jmeno) throws Exception {
		final File f = tmp.newFile(jmeno);
		Files.write(f.toPath(), new byte[10]);
		return f;
	}

	@Test
	public void zmenaCasuVelikostiWalIZurnalu() throws Exception {
		final File a = soubor("a.db3");
		Assert.assertFalse("poprvé není s čím porovnat", zmenilaSe(a));
		Assert.assertFalse(zmenilaSe(a));
		Assert.assertTrue(a.setLastModified(1_000_000_000_000L));
		Assert.assertTrue("čas", zmenilaSe(a));
		Assert.assertFalse("ohlásí se jednou", zmenilaSe(a));
		Files.write(a.toPath(), new byte[20]);
		Assert.assertTrue(a.setLastModified(1_000_000_000_000L));
		Assert.assertTrue("velikost při stejném čase", zmenilaSe(a));
		final File wal = soubor("a.db3-wal");
		Assert.assertTrue("-wal", zmenilaSe(a));
		Files.write(wal.toPath(), new byte[30]);
		Assert.assertTrue("velikost -wal", zmenilaSe(a));
		final File zurnal = soubor("a.db3-journal");
		Assert.assertTrue("začátek zápisu", zmenilaSe(a));
		Assert.assertTrue(zurnal.delete());
		Assert.assertTrue("konec zápisu", zmenilaSe(a));
		Assert.assertFalse(zmenilaSe(a));
	}

	/** Změna mezi načtením a první kontrolou se neztratí. */
	@Test
	public void prvniKontrolaPorovnavaSNactenim() throws Exception {
		final File a = soubor("a.db3");
		final File b = soubor("b.db3");
		nactene.put(a, DatabazeJinehoProgramu.otisk(a));
		nactene.put(b, "jiný");
		Assert.assertFalse(zmenilaSe(a));
		Assert.assertTrue(zmenilaSe(a, b));
		Assert.assertFalse("ohlásí se jednou", zmenilaSe(a, b));
	}

	@Test
	public void hlidajiSeJenNacitaneDatabaze() {
		final RegistrStavuZdroju registr = new RegistrStavuZdroju();
		final File gpx = new File("a.gpx");
		final File db = new File("a.db3");
		final File vypnuta = new File("b.db3");
		registr.prepis(Arrays.asList(gpx, db, vypnuta), f -> f == gpx ? TypZdroje.GPX : TypZdroje.GEOGET, File::getName, f -> f != vypnuta, t -> false, f -> 0L);
		Assert.assertEquals(Collections.singletonList(db), HlidaniDatabazi.hlidane(registr.getSnimek(), f -> false));
	}

	/** Během dlouhého zápisu by každá změna spustila průchod disku. */
	@Test
	public void cekajiciAZamcenaDatabazeSeNehlida() {
		final RegistrStavuZdroju registr = new RegistrStavuZdroju();
		final File klid = new File("a.db3");
		final File ceka = new File("b.db3");
		final File zapisuje = new File("c.db3");
		final File zamcena = new File("d.db3");
		registr.prepis(Arrays.asList(klid, ceka, zapisuje, zamcena), f -> TypZdroje.GEOGET, File::getName, f -> true, t -> false, f -> 0L);
		final Map<File, Long> zmeny = new HashMap<>();
		zmeny.put(ceka, 1_000L);
		zmeny.put(zapisuje, Long.MAX_VALUE);
		registr.setZmeny(zmeny);
		Assert.assertEquals(Collections.singletonList(klid), HlidaniDatabazi.hlidane(registr.getSnimek(), zamcena::equals));
		registr.setZmeny(Collections.emptyMap());
		Assert.assertEquals("po načtení se hlídá zase", Arrays.asList(klid, ceka, zapisuje, zamcena), HlidaniDatabazi.hlidane(registr.getSnimek(), f -> false));
	}

	/** Změna databáze začne odpočet, aniž by na ni přišel průchod disku. */
	@Test
	public void zmenaZacneOdpocet() throws Exception {
		final File a = zalozGeoget("a.db3", 5);
		final Genom genom = new Genom();
		DatabazeJinehoProgramu.OknoZapisu.zakladniMs = 600_000;
		final KesoidUmisteniSouboru u = umisteni();
		manager = new MultiNacitacLoaderManager(model(u));
		SwingUtilities.invokeAndWait(() -> manager.startLoad(true, genom));
		pockej("načteno", 20, () -> manager.getRegistr().getSnimek().getPolozky().stream().anyMatch(p -> p.getStav() == StavZdroje.NACTENO), () -> {});
		try (Connection c = DriverManager.getConnection("jdbc:sqlite:" + a); Statement s = c.createStatement()) {
			s.execute(insertKese("GCNOVA"));
		}
		// Průchod disku přijde na změnu nejdřív za 10 s.
		pockej("odpočet", 8, () -> manager.getRegistr().getSnimek().getZmena(a) != null, () -> manager.zkontrolujDatabaze(genom));
		Assert.assertEquals("další zápis už průchod disku nespustí", Collections.emptyList(), HlidaniDatabazi.hlidane(manager.getRegistr().getSnimek(), manager::jeZamcena));
	}

	/** Nová fotka začne odpočet, aniž by na ni přišel průchod disku, a načte se. */
	@Test
	public void novaFotkaZacneOdpocet() throws Exception {
		final KesoidUmisteniSouboru u = umisteni();
		final File slozka = new File(u.getKesDir().getEffectiveFile(), "leto");
		Assert.assertTrue(slozka.mkdir());
		Files.write(new File(slozka, "a.nef").toPath(), VzorkyFotek.tiff(10));
		final Genom genom = new Genom();
		manager = new MultiNacitacLoaderManager(model(u));
		SwingUtilities.invokeAndWait(() -> manager.startLoad(true, genom));
		pockej("načteno", 20, () -> manager.getRegistr().getSnimek().getPolozky().stream().anyMatch(p -> p.getStav() == StavZdroje.NACTENO), () -> {});
		// První dokončená kontrola si zapamatuje otisk složky, průchod disku přijde nejdřív za 10 s.
		final java.util.concurrent.atomic.AtomicBoolean zna = new java.util.concurrent.atomic.AtomicBoolean();
		pockej("první kontrola", 20, zna::get, () -> {
			manager.zkontrolujDatabaze(genom);
			zna.set(manager.hlidani().zna(slozka));
		});
		Files.write(new File(slozka, "b.nef").toPath(), VzorkyFotek.tiff(10));
		pockej("odpočet", 6, () -> manager.getRegistr().getSnimek().getZmena(slozka) != null, () -> manager.zkontrolujDatabaze(genom));
		pockej("nová fotka", 20, () -> manager.getRegistr().getSnimek().getPolozky().stream().filter(p -> p.getStav() == StavZdroje.NACTENO).count() == 2, () -> {});
	}

	/** Časovač kontroluje databáze sám a dřív, než začne průchod disku. */
	@Test
	public void casovacKontrolujeDatabazePredPruchodemDisku() throws Exception {
		final Genom genom = new Genom();
		final List<String> kroky = Collections.synchronizedList(new ArrayList<>());
		final java.util.concurrent.CountDownLatch kontrola = new java.util.concurrent.CountDownLatch(1);
		manager = new MultiNacitacLoaderManager(model(umisteni())) {
			@Override
			public void startLoad(final boolean prenacti, final Genom g) {
				kroky.add("průchod disku");
				super.startLoad(prenacti, g);
			}

			@Override
			void zkontrolujDatabaze(final Genom g) {
				kroky.add("databáze");
				kontrola.countDown();
			}
		};
		SwingUtilities.invokeAndWait(() -> manager.startLoad(true, genom));
		Assert.assertTrue("časovač databáze nekontroluje", kontrola.await(60, java.util.concurrent.TimeUnit.SECONDS));
		Assert.assertEquals(Arrays.asList("průchod disku", "databáze"), new ArrayList<>(kroky).subList(0, 2));
	}

	/** Dokud předchozí zjišťování běží (pomalý síťový disk) nebo se načítá, další se nespustí. */
	@Test
	public void dalsiZjistovaniNezacneBehemPredchozihoAniNacitani() throws Exception {
		final PomalyDisk disk = new PomalyDisk();
		SwingUtilities.invokeAndWait(() -> {
			disk.zkontroluj();
			final SwingWorker<?, ?> prvni = disk.zjistovani();
			Assert.assertNotNull(prvni);
			disk.zkontroluj();
			Assert.assertSame("předchozí ještě běží", prvni, disk.zjistovani());
		});
		disk.dokonci();
		SwingUtilities.invokeAndWait(() -> {
			final SwingWorker<?, ?> prvni = disk.zjistovani();
			disk.nacitani(true);
			disk.zkontroluj();
			Assert.assertSame("načítá se", prvni, disk.zjistovani());
			disk.nacitani(false);
			disk.zkontroluj();
			Assert.assertNotSame(prvni, disk.zjistovani());
		});
		disk.dokonci();
	}

	/** Výsledek zjišťování se zahodí, když mezitím začalo načítání nebo se hlídání zastavilo; změnu najde až další kontrola. */
	@Test
	public void vysledekZjistovaniSeZahodiKdyzMezitimZacaloNacitani() throws Exception {
		final PomalyDisk disk = new PomalyDisk();
		SwingUtilities.invokeAndWait(disk::zkontroluj);
		disk.dokonci();
		Assert.assertEquals("poprvé není s čím porovnat", 0, disk.nacteni);

		Assert.assertTrue(disk.databaze.setLastModified(1_000_000_000_000L));
		SwingUtilities.invokeAndWait(() -> {
			disk.zkontroluj();
			disk.nacitani(true);
		});
		disk.dokonci();
		Assert.assertEquals("mezitím začalo načítání", 0, disk.nacteni);

		SwingUtilities.invokeAndWait(() -> {
			disk.nacitani(false);
			disk.zkontroluj();
			disk.casovac.stop();
		});
		disk.dokonci();
		Assert.assertEquals("hlídání se zastavilo", 0, disk.nacteni);

		SwingUtilities.invokeAndWait(() -> {
			disk.casovac.start();
			disk.zkontroluj();
		});
		disk.dokonci();
		Assert.assertEquals("změna se neztratila", 1, disk.nacteni);
	}

	/** Správce načítání nad databází, jejíž čas změny disk vrátí, až mu to test dovolí. */
	private class PomalyDisk {
		private final java.util.concurrent.Semaphore odpoved = new java.util.concurrent.Semaphore(0);
		final File databaze;
		final Timer casovac = new Timer(3_600_000, e -> {});
		int nacteni;

		PomalyDisk() throws Exception {
			databaze = new File(soubor("pomala.db3").getPath()) {
				private static final long serialVersionUID = 1L;

				@Override
				public long lastModified() {
					odpoved.acquireUninterruptibly();
					return super.lastModified();
				}
			};
			manager = new MultiNacitacLoaderManager(model(umisteni())) {
				@Override
				public void startLoad(final boolean prenacti, final Genom g) {
					nacteni++;
				}
			};
			manager.getRegistr().prepis(Collections.singletonList(databaze), f -> TypZdroje.GEOGET, File::getName, f -> true, t -> false, f -> 0L);
			casovac.start();
			pole("iTimer").set(manager, casovac);
		}

		void zkontroluj() {
			manager.zkontrolujDatabaze(new Genom());
		}

		SwingWorker<?, ?> zjistovani() {
			try {
				return (SwingWorker<?, ?>) pole("zjistovani").get(manager);
			} catch (final ReflectiveOperationException e) {
				throw new AssertionError(e);
			}
		}

		void nacitani(final boolean bezi) {
			try {
				pole("klsw").set(manager, bezi ? new MultiNacitacSwingWorker(null, new Genom(), model(new KesoidUmisteniSouboru())) : null);
			} catch (final ReflectiveOperationException e) {
				throw new AssertionError(e);
			}
		}

		/** Nechá disk odpovědět a počká, až se výsledek zpracuje na EDT. */
		void dokonci() throws Exception {
			final java.util.concurrent.CountDownLatch zpracovano = new java.util.concurrent.CountDownLatch(1);
			SwingUtilities.invokeAndWait(() -> zjistovani().addPropertyChangeListener(e -> {
				if (e.getNewValue() == SwingWorker.StateValue.DONE) {
					zpracovano.countDown();
				}
			}));
			odpoved.release();
			Assert.assertTrue(zpracovano.await(60, java.util.concurrent.TimeUnit.SECONDS));
		}

		private java.lang.reflect.Field pole(final String jmeno) throws ReflectiveOperationException {
			final java.lang.reflect.Field f = MultiNacitacLoaderManager.class.getDeclaredField(jmeno);
			f.setAccessible(true);
			return f;
		}
	}

	private KesoidUmisteniSouboru umisteni() throws Exception {
		final KesoidUmisteniSouboru u = new KesoidUmisteniSouboru();
		u.setKesDir(new Filex(tmp.newFolder("gpx"), false, true));
		u.setGeogetDataDir(new Filex(slozkaGeogetu, false, true));
		u.setGsakDataDir(new Filex(tmp.newFolder("gsak"), false, false));
		u.setCestyDir(new Filex(tmp.newFolder("cesty"), false, true));
		u.setImage3rdPartyDir(new Filex(tmp.newFolder("i1"), false, true));
		u.setImageMyDir(new Filex(tmp.newFolder("i2"), false, true));
		return u;
	}

	private static void pockej(final String co, final int limitS, final java.util.function.BooleanSupplier hotovo, final Runnable naEdt) throws Exception {
		final long konec = System.nanoTime() + limitS * 1_000_000_000L;
		while (!hotovo.getAsBoolean()) {
			Assert.assertTrue(co, System.nanoTime() < konec);
			SwingUtilities.invokeAndWait(naEdt);
			Thread.sleep(50);
		}
	}

	private File zalozGeoget(final String jmeno, final int pocet) throws SQLException {
		final File db = new File(slozkaGeogetu, jmeno);
		try (Connection c = DriverManager.getConnection("jdbc:sqlite:" + db); Statement s = c.createStatement()) {
			s.execute("CREATE TABLE geocache (id TEXT, x REAL, y REAL, name TEXT, author TEXT, cachetype TEXT, cachesize TEXT, difficulty TEXT, terrain TEXT,"
					+ " cachestatus INTEGER, gs_ownerid INTEGER, dthidden INTEGER, country TEXT, state TEXT, dtfound INTEGER)");
			s.execute("CREATE TABLE geolist (id TEXT, shortdesc BLOB, hint TEXT)");
			s.execute("CREATE TABLE waypoint (id TEXT, x REAL, y REAL, prefixid TEXT, wpttype TEXT, name TEXT)");
			s.execute("CREATE TABLE geotag (id TEXT, ptrkat INTEGER, ptrvalue INTEGER)");
			s.execute("CREATE TABLE geotagcategory (key INTEGER, value TEXT)");
			s.execute("CREATE TABLE geotagvalue (key INTEGER, value TEXT)");
			s.execute("BEGIN");
			for (int i = 0; i < pocet; i++) {
				s.execute(insertKese("GC" + Integer.toString(++citacKodu, 36).toUpperCase()));
			}
			s.execute("COMMIT");
		}
		return db;
	}

	private static String insertKese(final String kod) {
		return "INSERT INTO geocache VALUES ('" + kod + "', 50.1, 14.4, 'Keš', 'autor', 'Traditional Cache', 'Regular', '2', '3', 0, 1, 20200101, 'CZ', 'Praha', 0)";
	}

	private KesoidModel model(final KesoidUmisteniSouboru u) {
		final ProgressModel progress = new ProgressModel();
		progress.inject(udalost -> {});
		final KesoidModel m = new KesoidModel() {
			@Override
			protected MyPreferences currPrefe() {
				return pref;
			}

			@Override
			public KesoidUmisteniSouboru getUmisteniSouboru() {
				return konec ? null : u;
			}

			@Override
			public GccomNick getGccomNick() {
				return new GccomNick("Ja", 42);
			}

			@Override
			public KesBag getVsechnyKesoidy() {
				return null;
			}

			@Override
			public void setVsechnyKesoidy(final KesBag bag) {}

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
