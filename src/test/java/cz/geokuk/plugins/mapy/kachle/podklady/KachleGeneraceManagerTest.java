package cz.geokuk.plugins.mapy.kachle.podklady;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import javax.imageio.ImageIO;

import org.junit.*;
import org.junit.rules.TemporaryFolder;

import cz.geokuk.core.coordinates.Mou;
import cz.geokuk.plugins.mapy.kachle.data.*;
import cz.geokuk.plugins.mapy.kachle.podklady.KachleManager.ItemToSave;
import cz.geokuk.util.file.Filex;

public class KachleGeneraceManagerTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private static final Ka ONLINE = new Ka(KaLoc.ofJZ(new Mou(0x40000000, 0x20000000), 13), EKaType.TURIST_M);
	private static final Ka OFFLINE = new Ka(KaLoc.ofJZ(new Mou(0x40000000, 0x20000000), 13), EKaType.OFFLINE_MF);
	private static final String TYP = "o0000002a.0000ffff";

	private File slozka;
	private KachleCacheFolderHolder holder;
	private KachleGeneraceManager manager;

	@Before
	public void setUp() throws Exception {
		slozka = tmp.newFolder("cache");
		holder = new KachleCacheFolderHolder();
		holder.setKachleCacheDir(new Filex(slozka, false, true));
		manager = new KachleGeneraceManager(holder);
	}

	private static byte[] png() throws Exception {
		final ByteArrayOutputStream out = new ByteArrayOutputStream();
		ImageIO.write(new BufferedImage(256, 256, BufferedImage.TYPE_INT_RGB), "png", out);
		return out.toByteArray();
	}

	private File soubor(final String jmeno) {
		return new File(slozka, jmeno);
	}

	@Test
	public void onlineDlazdiceZustavajiVPuvodnimSouboruOfflineJdouDoSveho() throws Exception {
		Assert.assertTrue(manager.save(Arrays.asList(new ItemToSave(ONLINE, png()), new ItemToSave(OFFLINE, TYP, png()))));
		Assert.assertTrue(soubor("tiles.sqlite").isFile());
		Assert.assertTrue(soubor(KachleGeneraceManager.SOUBOR_OFFLINE).isFile());
		Assert.assertFalse("nový online soubor neexistuje", soubor("tiles-online-1.sqlite").exists());
		Assert.assertNotNull(manager.load(ONLINE));
		Assert.assertNotNull(manager.load(OFFLINE, TYP));
		Assert.assertTrue(manager.exists(ONLINE));
		Assert.assertTrue(manager.exists(OFFLINE, TYP));
		final KachleDBManager puvodni = new KachleDBManager(holder);
		final KachleDBManager jenOffline = new KachleDBManager(holder, KachleGeneraceManager.SOUBOR_OFFLINE);
		Assert.assertNotNull(puvodni.load(ONLINE));
		Assert.assertNull("offline dlaždice v původním souboru není", puvodni.load(OFFLINE, TYP));
		Assert.assertNotNull(jenOffline.load(OFFLINE, TYP));
		Assert.assertNull(jenOffline.load(ONLINE));
	}

	@Test
	public void starsiOfflineDlazdiceSeCtouZPuvodnihoSouboruAZapisySeDoNehoNedelaji() throws Exception {
		final KachleDBManager puvodni = new KachleDBManager(holder);
		Assert.assertTrue(puvodni.save(Collections.singleton(new ItemToSave(OFFLINE, TYP, png()))));
		final byte[] pred = Files.readAllBytes(soubor("tiles.sqlite").toPath());
		Assert.assertNotNull(manager.load(OFFLINE, TYP));
		Assert.assertTrue(manager.exists(OFFLINE, TYP));
		final String jiny = "o0000002b.0000ffff";
		Assert.assertNull(manager.load(OFFLINE, jiny));
		Assert.assertTrue(manager.save(Collections.singleton(new ItemToSave(OFFLINE, jiny, png()))));
		Assert.assertNotNull(manager.load(OFFLINE, jiny));
		Assert.assertNull("nová offline dlaždice není v původním souboru", puvodni.load(OFFLINE, jiny));
		manager.predotevri();
		puvodni.pozastav();
		Assert.assertArrayEquals("původní soubor se nezměnil", pred, Files.readAllBytes(soubor("tiles.sqlite").toPath()));
	}

	@Test
	public void novaOfflineDlazdiceMaPrednostPredStarou() throws Exception {
		Assert.assertTrue(new KachleDBManager(holder).save(Collections.singleton(new ItemToSave(OFFLINE, TYP, png()))));
		Assert.assertTrue(manager.save(Collections.singleton(new ItemToSave(OFFLINE, TYP, png()))));
		Assert.assertNotNull(new KachleDBManager(holder, KachleGeneraceManager.SOUBOR_OFFLINE).load(OFFLINE, TYP));
		Assert.assertNotNull(manager.load(OFFLINE, TYP));
	}

	@Test
	public void bezPuvodnihoSouboruSeKvuliOfflineNezaklada() throws Exception {
		Assert.assertNull(manager.load(OFFLINE, TYP));
		Assert.assertFalse(manager.exists(OFFLINE, TYP));
		Assert.assertFalse(soubor("tiles.sqlite").exists());
	}

	@Test
	public void optimalizaceSeTykaPuvodnihoSouboru() throws Exception {
		Assert.assertNotNull(manager.optimalizace());
		Assert.assertEquals(soubor("tiles.sqlite"), new KachleDBManager(holder).souborCache());
	}

	@Test
	public void offlineTypPoznaPodleTvaru() {
		Assert.assertTrue(UklidOfflineCache.jeOffline("o0000002a"));
		Assert.assertTrue(UklidOfflineCache.jeOffline("t0000002a.0000ffff"));
		Assert.assertFalse(UklidOfflineCache.jeOffline("TURIST_M"));
		Assert.assertFalse(UklidOfflineCache.jeOffline("o0000002"));
		Assert.assertFalse(UklidOfflineCache.jeOffline(null));
	}

	@Test
	public void souctySmazanychDlazdicSeSectouANedokonceniVyhraje() {
		Assert.assertEquals(0, KachleGeneraceManager.soucet(0, 0));
		Assert.assertEquals(5, KachleGeneraceManager.soucet(2, 3));
		Assert.assertEquals(3, KachleGeneraceManager.soucet(3, 0));
		Assert.assertEquals(3, KachleGeneraceManager.soucet(0, 3));
		Assert.assertEquals(KachleDBManager.NEDOKONCENO, KachleGeneraceManager.soucet(-1, 3));
		Assert.assertEquals(KachleDBManager.NEDOKONCENO, KachleGeneraceManager.soucet(3, -1));
		Assert.assertEquals(KachleDBManager.NEDOKONCENO, KachleGeneraceManager.soucet(-1, -1));
	}

	@Test
	public void uklidOfflineDlazdicSeTykaObouSouboru() throws Exception {
		final String ponechana = "o0000000a.0000ffff";
		final String stara = "o0000000b.0000ffff";
		final KachleDBManager puvodni = new KachleDBManager(holder);
		Assert.assertTrue(puvodni.save(Arrays.asList(new ItemToSave(OFFLINE, stara, png()), new ItemToSave(OFFLINE, ponechana, png()))));
		Assert.assertTrue(manager.save(Arrays.asList(new ItemToSave(OFFLINE, stara, png()))));
		Assert.assertEquals(2, manager.smazOfflineKrome(Collections.singleton("o0000000a")));
		Assert.assertNotNull(manager.load(OFFLINE, ponechana));
		Assert.assertNull(manager.load(OFFLINE, stara));
	}

	private static final java.util.function.LongSupplier POZDE = () -> System.currentTimeMillis() + 3_600_000;

	@Test
	public void rotaceOfflineGeneraciPriStartuZachovaOnlineAPuvodniSoubor() throws Exception {
		final KachleDBManager puvodni = new KachleDBManager(holder);
		final String starsi = "o0000002b.0000ffff";
		Assert.assertTrue(puvodni.save(Arrays.asList(new ItemToSave(ONLINE, png()), new ItemToSave(OFFLINE, starsi, png()))));
		Assert.assertTrue(manager.save(Collections.singleton(new ItemToSave(OFFLINE, TYP, png()))));
		manager.predotevri();
		manager.zavri();
		// Další start: offline soubor přesahuje limit, generace 1 se stane předchozí.
		final KachleGeneraceManager druhy = new KachleGeneraceManager(holder, 100, POZDE, Runnable::run);
		Assert.assertNotNull("offline z předchozí generace", druhy.load(OFFLINE, TYP));
		Assert.assertNotNull("starší offline z původního souboru", druhy.load(OFFLINE, starsi));
		Assert.assertNotNull("online z původního souboru", druhy.load(ONLINE));
		Assert.assertEquals(Collections.singletonList("offline=2"), Files.readAllLines(soubor("generace.txt").toPath()));
		final String nova = "o0000002c.0000ffff";
		Assert.assertTrue(druhy.save(Collections.singleton(new ItemToSave(OFFLINE, nova, png()))));
		Assert.assertTrue(soubor("tiles-offline-2.sqlite").isFile());
		druhy.predotevri();
		druhy.zavri();
		puvodni.pozastav();
		// Další start: generace 2 je nad limitem, generace 1 se smaže; online a původní soubor zůstávají.
		final KachleGeneraceManager treti = new KachleGeneraceManager(holder, 100, POZDE, Runnable::run);
		Assert.assertNotNull(treti.load(OFFLINE, nova));
		Assert.assertNull("offline z generace 1 zmizela", treti.load(OFFLINE, TYP));
		Assert.assertNotNull("starší offline v původním souboru zůstává", treti.load(OFFLINE, starsi));
		Assert.assertNotNull("online zůstává", treti.load(ONLINE));
		Assert.assertFalse(soubor("tiles-offline-1.sqlite").exists());
		Assert.assertTrue(soubor("tiles.sqlite").isFile());
	}

	/** Správce jednoho souboru uvnitř {@code m}: „puvodni“, „aktualni“ nebo „predchozi“. */
	private static KachleDBManager spravce(final KachleGeneraceManager m, final String jmeno) throws Exception {
		Object vlastnik = m;
		if (!"puvodni".equals(jmeno)) {
			final Field sestava = KachleGeneraceManager.class.getDeclaredField("sestava");
			sestava.setAccessible(true);
			vlastnik = sestava.get(m);
		}
		final Field f = vlastnik.getClass().getDeclaredField(jmeno);
		f.setAccessible(true);
		return (KachleDBManager) f.get(vlastnik);
	}

	private static byte[] png(final int velikost) throws Exception {
		final ByteArrayOutputStream out = new ByteArrayOutputStream();
		ImageIO.write(new BufferedImage(velikost, velikost, BufferedImage.TYPE_INT_RGB), "png", out);
		return out.toByteArray();
	}

	private static int sirka(final java.awt.Image obrazek) {
		return ((BufferedImage) obrazek).getWidth();
	}

	/** Uloží dlaždici offline mapy do generace 1 a vrátí správce po dalším startu, kde je generace 1 předchozí. */
	private KachleGeneraceManager poRotaci(final String typ, final byte[] obrazek) throws Exception {
		Assert.assertTrue(manager.save(Collections.singleton(new ItemToSave(OFFLINE, typ, obrazek))));
		manager.zavri();
		return new KachleGeneraceManager(holder, 100, POZDE, Runnable::run);
	}

	@Test
	public void neuspechJednohoSouboruSeOhlasiADruhySeUlozi() throws Exception {
		final List<ItemToSave> obe = Arrays.asList(new ItemToSave(ONLINE, png()), new ItemToSave(OFFLINE, TYP, png()));
		spravce(manager, "puvodni").pozastav();
		Assert.assertFalse("online dlaždice se neuložila", manager.save(obe));
		Assert.assertNotNull(manager.load(OFFLINE, TYP));
		Assert.assertNull(manager.load(ONLINE));

		manager.zavri();
		final KachleGeneraceManager druhy = new KachleGeneraceManager(holder);
		druhy.predotevri();
		spravce(druhy, "aktualni").pozastav();
		Assert.assertFalse("offline dlaždice se neuložila", druhy.save(obe));
		Assert.assertNotNull(druhy.load(ONLINE));
	}

	@Test
	public void predotevreniOtevreVsechnySoubory() throws Exception {
		final KachleGeneraceManager druhy = poRotaci(TYP, png());
		druhy.predotevri();
		for (final String jmeno : Arrays.asList("puvodni", "aktualni", "predchozi")) {
			Assert.assertEquals(jmeno, 1, spravce(druhy, jmeno).connections.size());
		}
	}

	/** Stejná dlaždice ve všech souborech: platí aktuální generace, pak předchozí a nakonec původní soubor. */
	@Test
	public void prednostMaNovejsiGenerace() throws Exception {
		Assert.assertTrue(new KachleDBManager(holder).save(Collections.singleton(new ItemToSave(OFFLINE, TYP, png(10)))));
		final KachleGeneraceManager druhy = poRotaci(TYP, png(20));
		Assert.assertEquals("předchozí generace před původním souborem", 20, sirka(druhy.load(OFFLINE, TYP)));
		Assert.assertTrue(druhy.save(Collections.singleton(new ItemToSave(OFFLINE, TYP, png(30)))));
		Assert.assertEquals("aktuální generace před předchozí", 30, sirka(druhy.load(OFFLINE, TYP)));
	}

	@Test
	public void zametenSeTykaVsechSouboru() throws Exception {
		final String globalni = TYP.substring(0, 9);
		final String platny = globalni + ".00000001";
		Assert.assertTrue(new KachleDBManager(holder).save(Arrays.asList(new ItemToSave(ONLINE, png()), new ItemToSave(OFFLINE, globalni + ".00000002", png()))));
		final KachleGeneraceManager druhy = poRotaci(globalni + ".00000003", png());
		Assert.assertTrue(druhy.save(Collections.singleton(new ItemToSave(OFFLINE, platny, png()))));

		Assert.assertEquals(2, druhy.smazOfflineNesedici(globalni, loc -> platny));
		Assert.assertNotNull(druhy.load(OFFLINE, platny));
		Assert.assertFalse(druhy.exists(OFFLINE, globalni + ".00000002"));
		Assert.assertFalse(druhy.exists(OFFLINE, globalni + ".00000003"));
		Assert.assertNotNull("online dlaždice zůstává", druhy.load(ONLINE));
	}

	@Test
	public void nedokoncenyUklidJednohoSouboruSeOhlasi() throws Exception {
		final KachleGeneraceManager druhy = poRotaci("o0000000b.0000ffff", png());
		druhy.predotevri();
		spravce(druhy, "puvodni").pozastav();
		Assert.assertEquals(KachleDBManager.NEDOKONCENO, druhy.smazOfflineKrome(Collections.singleton("o0000000a")));
		Assert.assertFalse("ostatní soubory se uklidily", druhy.exists(OFFLINE, "o0000000b.0000ffff"));
	}

	/** Po změně složky cache za běhu se čte a zapisuje v nové složce, po návratu zase v původní. */
	@Test
	public void poZmeneSlozkyPouzivaJejiSoubory() throws Exception {
		Assert.assertTrue(manager.save(Collections.singleton(new ItemToSave(OFFLINE, TYP, png(10)))));
		final File jina = tmp.newFolder("jina");
		holder.setKachleCacheDir(new Filex(jina, false, true));
		Assert.assertNull(manager.load(OFFLINE, TYP));
		Assert.assertTrue(manager.save(Collections.singleton(new ItemToSave(OFFLINE, TYP, png(20)))));
		Assert.assertTrue(new File(jina, KachleGeneraceManager.SOUBOR_OFFLINE).isFile());
		holder.setKachleCacheDir(new Filex(slozka, false, true));
		Assert.assertEquals(10, sirka(manager.load(OFFLINE, TYP)));
	}

	/** První dlaždice žádají víc vláken najednou; generace smí rotovat jen jednou. */
	@Test(timeout = 30000)
	public void soubeznePrvniPouzitiRotujeJednou() throws Exception {
		Assert.assertTrue(manager.save(Collections.singleton(new ItemToSave(OFFLINE, TYP, png()))));
		manager.zavri();
		final AtomicInteger rotaci = new AtomicInteger();
		final AtomicReference<Thread> druheVlakno = new AtomicReference<>();
		final KachleGeneraceManager druhy = new KachleGeneraceManager(holder, 100, () -> {
			if (rotaci.incrementAndGet() == 1) {
				// První vlákno je uvnitř rotace; počká, až druhé čeká na její konec.
				while (druheVlakno.get() == null || druheVlakno.get().getState() != Thread.State.BLOCKED) {
					Thread.onSpinWait();
				}
			}
			return POZDE.getAsLong();
		}, Runnable::run);
		final ExecutorService vlakna = Executors.newFixedThreadPool(2);
		try {
			final Future<Boolean> prvni = vlakna.submit(() -> druhy.exists(OFFLINE, TYP));
			while (rotaci.get() == 0) {
				Thread.onSpinWait();
			}
			final Future<Boolean> druha = vlakna.submit(() -> {
				druheVlakno.set(Thread.currentThread());
				return druhy.exists(OFFLINE, TYP);
			});
			Assert.assertTrue(prvni.get());
			Assert.assertTrue(druha.get());
		} finally {
			vlakna.shutdownNow();
		}
		Assert.assertEquals(1, rotaci.get());
	}

	/** Offline dlaždice z mnoha spuštění drží na disku nejvýš dvě generace, online dlaždice zůstávají. */
	@Test
	public void opakovaneStartyDrziDveGenerace() throws Exception {
		Assert.assertTrue(manager.save(Collections.singleton(new ItemToSave(ONLINE, png()))));
		KachleGeneraceManager m = manager;
		for (int start = 1; start <= 6; start++) {
			Assert.assertTrue(m.save(Collections.singleton(new ItemToSave(OFFLINE, "o0000000" + start + ".0000ffff", png()))));
			m.zavri();
			m = new KachleGeneraceManager(holder, 100, POZDE, Runnable::run);
			m.predotevri();
			final String[] generace = slozka.list((d, jmeno) -> jmeno.startsWith("tiles-offline-"));
			Assert.assertEquals("start " + start + ": " + Arrays.toString(generace), 2, generace.length);
			Assert.assertTrue("dlaždice z minulého spuštění", m.exists(OFFLINE, "o0000000" + start + ".0000ffff"));
			Assert.assertNotNull(m.load(ONLINE));
		}
		Assert.assertFalse("dlaždice ze staršího spuštění", m.exists(OFFLINE, "o00000005.0000ffff"));
	}

	@Test(timeout = 30000)
	public void staraGeneraceSeMazeNaPozadi() throws Exception {
		Files.write(soubor("tiles-offline-1.sqlite").toPath(), new byte[10]);
		Files.write(soubor("tiles-offline-3.sqlite").toPath(), new byte[0]);
		Files.write(soubor("generace.txt").toPath(), Collections.singletonList("offline=3"));
		new KachleGeneraceManager(holder, RotaceGeneraci.LIMIT_OFFLINE, POZDE).predotevri();
		while (soubor("tiles-offline-1.sqlite").exists()) {
			Thread.sleep(10);
		}
	}
}
