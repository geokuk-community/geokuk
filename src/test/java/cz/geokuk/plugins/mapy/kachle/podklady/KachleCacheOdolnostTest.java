package cz.geokuk.plugins.mapy.kachle.podklady;

import static org.junit.Assert.*;

import java.awt.Image;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import java.util.function.LongSupplier;

import javax.imageio.ImageIO;

import org.junit.*;
import org.junit.rules.TemporaryFolder;

import cz.geokuk.plugins.mapy.kachle.data.*;
import cz.geokuk.plugins.mapy.kachle.podklady.KachleManager.ItemToSave;
import cz.geokuk.util.file.Filex;

/** Cache dlaždic ve více souborech při souběžném čtení a zápisu, s poškozeným souborem a na plném disku. */
public class KachleCacheOdolnostTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private static final String TYP = "o0000000a.0000ffff";
	private static final String ZASTARALY = "o0000000b.0000ffff";
	private static final Set<String> PONECHAT = Collections.singleton("o0000000a");
	private static final int POCET = 60;
	private static final LongSupplier POZDE = () -> System.currentTimeMillis() + 3_600_000;

	private File slozka;
	private KachleCacheFolderHolder holder;
	private KachleGeneraceManager manager;

	@Before
	public void setUp() throws Exception {
		slozka = tmp.newFolder("cache");
		holder = new KachleCacheFolderHolder();
		holder.setKachleCacheDir(new Filex(slozka, false, true));
	}

	@After
	public void tearDown() {
		if (manager != null) {
			manager.zavri();
		}
	}

	static Ka online(final int i) {
		return new Ka(misto(i), EKaType.TURIST_M);
	}

	private static Ka offline(final int i) {
		return new Ka(misto(i), EKaType.OFFLINE_MF);
	}

	private static KaLoc misto(final int i) {
		return KaLoc.ofXyz(17000 + i % 100, 11000 + i / 100, 15);
	}

	private static int barva(final int i) {
		return i * 7919 & 0xffffff;
	}

	/** Dlaždice se šumem (asi 25 kB) a pixelem, podle kterého se pozná její číslo. */
	static byte[] png(final int i) throws Exception {
		final BufferedImage img = new BufferedImage(96, 96, BufferedImage.TYPE_INT_RGB);
		final Random r = new Random(i);
		for (int x = 0; x < 96; x++) {
			for (int y = 0; y < 96; y++) {
				img.setRGB(x, y, r.nextInt());
			}
		}
		img.setRGB(0, 0, barva(i));
		final ByteArrayOutputStream out = new ByteArrayOutputStream();
		ImageIO.write(img, "png", out);
		return out.toByteArray();
	}

	static boolean je(final Image img, final int i) {
		return img != null && (((BufferedImage) img).getRGB(0, 0) & 0xffffff) == barva(i);
	}

	private static List<ItemToSave> dlazdice(final int od, final int pocet, final boolean offline, final String typ) throws Exception {
		final List<ItemToSave> v = new ArrayList<>();
		for (int i = od; i < od + pocet; i++) {
			v.add(offline ? new ItemToSave(offline(i), typ, png(i)) : new ItemToSave(online(i), png(i)));
		}
		return v;
	}

	private File soubor(final String jmeno) {
		return new File(slozka, jmeno);
	}

	/**
	 * Cache po rotaci: online dlaždice 0 až POCET−1, offline dlaždice 0 až POCET−1 v původním souboru, další v předchozí a další v aktuální generaci. Všechny
	 * soubory jsou zavřené.
	 */
	private void pripravGenerace() throws Exception {
		final KachleDBManager puvodni = new TichyKachleDBManager(holder);
		assertTrue(puvodni.save(dlazdice(0, POCET, false, null)));
		assertTrue(puvodni.save(dlazdice(0, POCET, true, TYP)));
		puvodni.pozastav();
		KachleGeneraceManager m = new KachleGeneraceManager(holder);
		assertTrue(m.save(dlazdice(POCET, POCET, true, TYP)));
		m.zavri();
		m = new KachleGeneraceManager(holder, 100, POZDE, Runnable::run);
		assertTrue(m.save(dlazdice(2 * POCET, POCET, true, TYP)));
		m.zavri();
		assertTrue(soubor("tiles-offline-1.sqlite").isFile());
		assertTrue(soubor("tiles-offline-2.sqlite").isFile());
	}

	private void otevri() {
		manager = new KachleGeneraceManager(holder);
	}

	private void smeti(final String jmeno) throws Exception {
		final byte[] smeti = new byte[50_000];
		new Random(1).nextBytes(smeti);
		Files.write(soubor(jmeno).toPath(), smeti);
	}

	/** Kolik z dlaždic od–od+POCET−1 je v cache; nalezená dlaždice musí být ta uložená. */
	private int nalezeno(final int od, final boolean offline) {
		int n = 0;
		for (int i = od; i < od + POCET; i++) {
			final Image img = offline ? manager.load(offline(i), TYP) : manager.load(online(i));
			if (img != null) {
				assertTrue("dlaždice " + i + " je jiná, než se uložila", je(img, i));
				n++;
			}
		}
		return n;
	}

	private void ukladaACte() throws Exception {
		assertTrue(manager.save(Arrays.asList(new ItemToSave(online(900), png(900)), new ItemToSave(offline(900), TYP, png(900)))));
		assertTrue(je(manager.load(online(900)), 900));
		assertTrue(je(manager.load(offline(900), TYP), 900));
	}

	private List<String> odlozene() {
		final String[] jmena = slozka.list((d, jmeno) -> jmeno.contains(".vadna"));
		Arrays.sort(jmena);
		return Arrays.asList(jmena);
	}

	/** Čtení ze všech souborů, zápis online i offline dlaždic a úklid zastaralých najednou. */
	@Test(timeout = 120000)
	public void soubezneCteniZapisAUklid() throws Exception {
		pripravGenerace();
		otevri();
		final AtomicBoolean konec = new AtomicBoolean();
		final AtomicInteger precteno = new AtomicInteger();
		final AtomicInteger uklizeno = new AtomicInteger();
		final List<Callable<Void>> ulohy = new ArrayList<>();
		for (int v = 0; v < 4; v++) {
			final Random r = new Random(v);
			ulohy.add(() -> {
				while (!konec.get()) {
					final int i = r.nextInt(3 * POCET);
					assertTrue("offline dlaždice " + i, je(manager.load(offline(i), TYP), i));
					assertTrue("online dlaždice " + i % POCET, je(manager.load(online(i % POCET)), i % POCET));
					precteno.incrementAndGet();
				}
				return null;
			});
		}
		final AtomicInteger ulozeno = new AtomicInteger();
		ulohy.add(() -> {
			for (int od = 1000; !konec.get(); od += 10) {
				assertTrue("zápis online", manager.save(dlazdice(od, 10, false, null)));
				ulozeno.set(od + 10);
			}
			return null;
		});
		ulohy.add(() -> {
			for (int od = 1000; !konec.get(); od += 10) {
				assertTrue("zápis offline", manager.save(dlazdice(od, 10, true, ZASTARALY)));
			}
			return null;
		});
		ulohy.add(() -> {
			while (!konec.get()) {
				final int n = manager.smazOfflineKrome(PONECHAT);
				assertNotEquals("úklid se dokončil", KachleDBManager.NEDOKONCENO, n);
				uklizeno.addAndGet(n);
			}
			return null;
		});
		final ExecutorService vlakna = Executors.newFixedThreadPool(ulohy.size());
		try {
			final List<Future<Void>> beh = new ArrayList<>();
			for (final Callable<Void> uloha : ulohy) {
				beh.add(vlakna.submit(uloha));
			}
			Thread.sleep(2000);
			konec.set(true);
			for (final Future<Void> f : beh) {
				f.get();
			}
		} finally {
			konec.set(true);
			vlakna.shutdownNow();
		}
		assertTrue(precteno.get() > 0);
		assertTrue(uklizeno.get() > 0);
		assertEquals(3 * POCET, nalezeno(0, true) + nalezeno(POCET, true) + nalezeno(2 * POCET, true));
		for (int i = 1000; i < ulozeno.get(); i++) {
			assertTrue("uložená dlaždice " + i, manager.exists(online(i)));
		}
		assertEquals(Collections.emptyList(), odlozene());
	}

	@Test
	public void poskozenaAktualniGeneraceNechaOstatniSoubory() throws Exception {
		pripravGenerace();
		smeti("tiles-offline-2.sqlite");
		otevri();
		assertEquals("poškozená generace", 0, nalezeno(2 * POCET, true));
		assertEquals("předchozí generace", POCET, nalezeno(POCET, true));
		assertEquals("původní soubor", POCET, nalezeno(0, true));
		assertEquals("online", POCET, nalezeno(0, false));
		ukladaACte();
		assertEquals(Collections.singletonList("tiles-offline-2.sqlite.vadna"), odlozene());
	}

	@Test
	public void poskozenaPredchoziGeneraceNechaOstatniSoubory() throws Exception {
		pripravGenerace();
		smeti("tiles-offline-1.sqlite");
		otevri();
		assertEquals("poškozená generace", 0, nalezeno(POCET, true));
		assertEquals("aktuální generace", POCET, nalezeno(2 * POCET, true));
		assertEquals("původní soubor", POCET, nalezeno(0, true));
		assertEquals("online", POCET, nalezeno(0, false));
		ukladaACte();
		assertEquals(Collections.singletonList("tiles-offline-1.sqlite.vadna"), odlozene());
	}

	@Test
	public void poskozenyPuvodniSouborNechaGenerace() throws Exception {
		pripravGenerace();
		smeti("tiles.sqlite");
		otevri();
		assertEquals("online", 0, nalezeno(0, false));
		assertEquals("aktuální generace", POCET, nalezeno(2 * POCET, true));
		assertEquals("předchozí generace", POCET, nalezeno(POCET, true));
		ukladaACte();
		assertEquals(Collections.singletonList("tiles.sqlite.vadna"), odlozene());
	}

	/** Soubor bez konce, třeba po výpadku disku: dlaždice, které v něm nejsou, se berou jako chybějící a cache dál ukládá. */
	@Test
	public void useknutySouborNespadneAUkladaDal() throws Exception {
		pripravGenerace();
		for (final int procent : new int[] { 90, 50, 10 }) {
			final File f = soubor("tiles-offline-2.sqlite");
			final byte[] cela = Files.readAllBytes(f.toPath());
			try (RandomAccessFile r = new RandomAccessFile(f, "rw")) {
				r.setLength(r.length() * procent / 100);
			}
			otevri();
			assertTrue(nalezeno(2 * POCET, true) < POCET);
			assertEquals("online", POCET, nalezeno(0, false));
			// Poškození se může najít až při zápisu, který pak selže a cache odloží.
			manager.save(dlazdice(800, 1, true, TYP));
			ukladaACte();
			manager.zavri();
			Files.write(f.toPath(), cela);
		}
	}

	/** Poškození najde víc vláken při čtení a zápisu najednou; žádné nespadne a cache dál funguje. */
	@Test(timeout = 120000)
	public void poskozeniPriSoubeznemCteniAZapisu() throws Exception {
		pripravGenerace();
		final File f = soubor("tiles.sqlite");
		try (RandomAccessFile r = new RandomAccessFile(f, "rw")) {
			// Stránky od druhé dál, hlavička a schéma zůstanou čitelné.
			final byte[] smeti = new byte[(int) (r.length() / 2)];
			new Random(1).nextBytes(smeti);
			r.seek(4096);
			r.write(smeti);
		}
		otevri();
		final ExecutorService vlakna = Executors.newFixedThreadPool(8);
		try {
			final CountDownLatch start = new CountDownLatch(1);
			final List<Future<Void>> beh = new ArrayList<>();
			for (int v = 0; v < 8; v++) {
				final int vlakno = v;
				beh.add(vlakna.submit(() -> {
					start.await();
					for (int i = 0; i < POCET; i++) {
						if (vlakno % 2 == 0) {
							manager.load(online(i));
						} else if (i % 10 == 0) {
							// Každý zápis čeká na disk, na pomalém by jich 60 na vlákno trvalo minuty.
							manager.save(dlazdice(1000 * vlakno + i, 1, false, null));
						}
						assertTrue(je(manager.load(offline(2 * POCET + i), TYP), 2 * POCET + i));
					}
					return null;
				}));
			}
			start.countDown();
			for (final Future<Void> b : beh) {
				b.get();
			}
		} finally {
			vlakna.shutdownNow();
		}
		assertEquals("odložil se jen poškozený soubor a jen jednou", Collections.singletonList("tiles.sqlite.vadna"), odlozene());
		ukladaACte();
	}

	/** Vlákno otevře spojení těsně před tím, než jiné vlákno poškozenou cache odloží; spojení se starým souborem nesmí odložit i novou cache. */
	@Test(timeout = 60000)
	public void spojeniOtevrenePredOdlozenimNeodloziNovouCache() throws Exception {
		Assume.assumeFalse("ve Windows otevřený soubor odložit nejde", System.getProperty("os.name").startsWith("Windows"));
		pripravGenerace();
		final KachleDBManager spravce = new TichyKachleDBManager(holder);
		try (RandomAccessFile r = new RandomAccessFile(soubor("tiles.sqlite"), "rw")) {
			final byte[] smeti = new byte[(int) (r.length() / 2)];
			new Random(1).nextBytes(smeti);
			r.seek(4096);
			r.write(smeti);
		}
		final ExecutorService jine = Executors.newSingleThreadExecutor();
		try {
			final AtomicBoolean poprve = new AtomicBoolean(true);
			final Thread otevirajici = Thread.currentThread();
			spravce.predRegistraciSpojeni = () -> {
				if (Thread.currentThread() == otevirajici && poprve.getAndSet(false)) {
					try {
						jine.submit(() -> {
							assertNull(spravce.load(online(1)));
							assertTrue(spravce.save(dlazdice(1, 1, false, null)));
							return null;
						}).get();
					} catch (final InterruptedException | ExecutionException e) {
						throw new IllegalStateException(e);
					}
				}
			};
			spravce.load(online(1));
			assertTrue("nová cache zůstala", je(spravce.load(online(1)), 1));
			assertEquals(Collections.singletonList("tiles.sqlite.vadna"), odlozene());
		} finally {
			jine.shutdownNow();
			spravce.pozastav();
		}
	}

	private static final class ZaznamUpozorneni extends UpozorneniCache {
		final List<String> texty = new CopyOnWriteArrayList<>();

		@Override
		void ukaz(final String text) {
			texty.add(text);
		}
	}

	/** Do složky nejde zapisovat pro žádný soubor cache, uživatel to ale uvidí jen jednou. */
	@Test
	public void naNepouzitelnouSlozkuUpozorniJednou() throws Exception {
		holder.setKachleCacheDir(new Filex(new File(tmp.newFile("neni-slozka"), "cache"), false, true));
		final ZaznamUpozorneni upozorneni = new ZaznamUpozorneni();
		manager = new KachleGeneraceManager(holder, 100, POZDE, Runnable::run, upozorneni);
		assertFalse(manager.save(Arrays.asList(new ItemToSave(online(1), png(1)), new ItemToSave(offline(1), TYP, png(1)))));
		assertNull(manager.load(online(1)));
		assertNull(manager.load(offline(1), TYP));
		assertEquals(upozorneni.texty.toString(), 1, upozorneni.texty.size());
	}

	/** Na plný disk upozorní jen první ze správců souborů cache. */
	@Test
	public void naPlnyDiskUpozorniJednou() throws Exception {
		final ZaznamUpozorneni upozorneni = new ZaznamUpozorneni();
		for (final String jmeno : new String[] { "tiles.sqlite", "tiles-offline-1.sqlite" }) {
			final KachleDBManager spravce = new KachleDBManager(holder, jmeno, upozorneni) {
				@Override
				long volneMisto(final File slozka) {
					return 0;
				}
			};
			assertFalse(spravce.save(dlazdice(0, 1, false, null)));
			spravce.pozastav();
		}
		assertEquals(upozorneni.texty.toString(), 1, upozorneni.texty.size());
	}

	/** Zápis selže uprostřed dávky: program nespadne, neukáže špatnou dlaždici a po uvolnění místa ukládá dál. */
	@Test(timeout = 120000)
	public void poSelhaniZapisuUprostredCacheFungujeDal() throws Exception {
		Assume.assumeFalse("omezení velikosti souboru umí jen Unix", System.getProperty("os.name").startsWith("Windows"));
		// Podle místa selhání zůstane soubor použitelný, nebo se odloží; proto různé velikosti.
		for (final int limit : new int[] { 6000, 8200, 8800 }) {
			final Process proces = new ProcessBuilder("sh", "-c", "ulimit -f " + limit + " && exec \"$0\" \"$@\"", new File(System.getProperty("java.home"), "bin/java").getPath(), "-cp",
					System.getProperty("java.class.path"), ZapisDoPlna.class.getName(), slozka.getPath()).redirectErrorStream(true).start();
			final String vystup = new String(proces.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
			assertEquals(vystup, 0, proces.waitFor());
			assertTrue(vystup, vystup.contains("zápis selhal, špatných dlaždic 0"));

			otevri();
			for (int i = 0; i < 100 * ZapisDoPlna.DAVKA; i++) {
				final Image img = manager.load(online(i));
				assertTrue("dlaždice " + i + " je jiná, než se uložila", img == null || je(img, i));
			}
			ukladaACte();
			manager.zavri();
			for (final File f : slozka.listFiles()) {
				assertTrue(f.delete());
			}
		}
	}
}
