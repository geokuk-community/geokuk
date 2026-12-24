package cz.geokuk.plugins.vylety;

import java.awt.datatransfer.*;
import java.util.*;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import org.junit.Assert;
import org.junit.Test;
import org.slf4j.LoggerFactory;

import ch.qos.logback.classic.*;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import cz.geokuk.core.program.MainFrameHolder;
import cz.geokuk.framework.ChybyVDiagnostice;
import cz.geokuk.plugins.kesoid.KesBag;
import cz.geokuk.plugins.kesoid.Kesoid;
import cz.geokuk.plugins.kesoid.kind.kes.Kes;

/** Výlet v souborech lovim.ggt a tedne.ggt musí odpovídat modelu a nesmí ztrácet kódy. */
public class VyletModelTest {

	/** Místo souborů si pamatuje poslední zápis. */
	private static class Soubory extends VyletovyZperzistentnovac {
		volatile List<String> ano = new ArrayList<>(Arrays.asList("GCNEZNAMA", "GC1"));
		volatile List<String> ne = new ArrayList<>();
		int zapisu;
		/** Příští zápis skončí touto chybou. */
		volatile Throwable chyba;

		@Override
		public synchronized void aktivujVylet(final String id) {}

		@Override
		public synchronized void immediatlyZapisVylet(final List<String> ano, final List<String> ne) {
			final Throwable t = chyba;
			chyba = null;
			if (t instanceof Error) {
				throw (Error) t;
			}
			if (t != null) {
				throw (RuntimeException) t;
			}
			this.ano = new ArrayList<>(ano);
			this.ne = new ArrayList<>(ne);
			zapisu++;
		}

		@Override
		public Vylet immediatlyNactiVylet(final KesBag vsechny) {
			final Vylet v = new Vylet();
			v.pridejNezname(EVylet.ANO, ano);
			v.pridejNezname(EVylet.NE, ne);
			return v;
		}
	}

	private final Soubory soubory = new Soubory();

	private VyletModel model() {
		return pripoj(new VyletModel());
	}

	private VyletModel pripoj(final VyletModel model) {
		model.inject(soubory);
		model.inject(event -> {});
		model.initAfterInject();
		return model;
	}

	private static Kesoid kes(final String kod) {
		final Kes kes = new Kes();
		kes.setIdentifier(kod);
		return kes;
	}

	private void nacti(final VyletModel model) throws Exception {
		model.prevezmiNactenyVylet(model.nactiPoZapisech(null), 0, 0);
	}

	/** Počká, až doběhnou všechny zápisy. */
	private void dopis(final VyletModel model) throws Exception {
		model.nactiPoZapisech(null);
	}

	@Test
	public void neznameKodyZustanou() throws Exception {
		final VyletModel model = model();
		nacti(model);
		model.add(EVylet.NE, kes("GC2"));
		dopis(model);
		Assert.assertEquals(Arrays.asList("GCNEZNAMA", "GC1"), soubory.ano);
		Assert.assertEquals(Collections.singletonList("GC2"), soubory.ne);
	}

	@Test
	public void souborOdpovidaPosledniZmene() throws Exception {
		final VyletModel model = model();
		nacti(model);
		final List<Kesoid> kese = new ArrayList<>();
		for (int i = 0; i < 200; i++) {
			kese.add(kes("GCX" + i));
		}
		final Random rnd = new Random(1);
		for (int i = 0; i < 3000; i++) {
			model.add(EVylet.values()[rnd.nextInt(3)], kese.get(rnd.nextInt(kese.size())));
		}
		dopis(model);
		Assert.assertEquals(new HashSet<>(model.vyletKody(EVylet.ANO)), new HashSet<>(soubory.ano));
		Assert.assertEquals(new HashSet<>(model.vyletKody(EVylet.NE)), new HashSet<>(soubory.ne));
	}

	@Test
	public void zmenaPredNactenimSeNeztrati() throws Exception {
		final VyletModel model = model();
		model.add(EVylet.ANO, kes("GC3"));
		dopis(model);
		Assert.assertEquals("před načtením se nezapisuje", 0, soubory.zapisu);
		nacti(model);
		dopis(model);
		Assert.assertEquals(Arrays.asList("GCNEZNAMA", "GC1", "GC3"), soubory.ano);
	}

	@Test
	public void zmenaBehemNacitaniVyvolaNoveNacteni() throws Exception {
		final VyletModel model = model();
		nacti(model);
		final Vylet stary = model.nactiPoZapisech(null);
		model.add(EVylet.ANO, kes("GC4"));
		model.prevezmiNactenyVylet(stary, 0, 0);
		Assert.assertTrue("model nesmí přepsat změnu starším čtením", model.vyletKody(EVylet.ANO).contains("GC4"));
	}

	@Test
	public void chybaKopirovaniDoSchrankySeOhlasi() throws Exception {
		final VyletModel model = model();
		nacti(model);
		model.inject(new MainFrameHolder()); // bez hlavního okna schránka selže
		final String okolnost = "Kopírování odkazů do schránky";
		final int puvodne = ChybyVDiagnostice.pocet(okolnost);
		model.nasypVypetDoGeogetu();
		Assert.assertTrue(ChybyVDiagnostice.pribude(okolnost, puvodne));
	}

	/** Nasypání do GeoGetu přeskočí kešoid bez odkazu (prodejní místo známek) a zkopíruje ostatní. */
	@Test
	public void nasypaniPreskociKesoidBezOdkazu() throws Exception {
		final List<String> zkopirovano = Collections.synchronizedList(new ArrayList<>());
		final Clipboard schranka = new Clipboard("test") {
			@Override
			public synchronized void setContents(final Transferable obsah, final ClipboardOwner vlastnik) {
				try {
					zkopirovano.add((String) obsah.getTransferData(DataFlavor.stringFlavor));
				} catch (final Exception e) {
					throw new IllegalStateException(e);
				}
			}
		};
		final VyletModel model = new VyletModel() {
			@Override
			protected Clipboard getSystemClipboard() {
				return schranka;
			}
		};
		model.inject(soubory);
		model.inject(event -> {});
		model.initAfterInject();
		nacti(model);
		final Kesoid bezOdkazu = new cz.geokuk.plugins.kesoid.kind.simplewaypoint.SimpleWaypoint();
		bezOdkazu.setIdentifier("TZP35");
		final Kesoid sOdkazem = kes("GC5");
		sOdkazem.setUrl("https://example.test/gc5");
		model.add(EVylet.ANO, bezOdkazu);
		model.add(EVylet.ANO, sOdkazem);
		final String okolnost = "Kopírování odkazů do schránky";
		final int chybPred = ChybyVDiagnostice.pocet(okolnost);
		model.nasypVypetDoGeogetu();
		final long konec = System.currentTimeMillis() + 10_000;
		while (zkopirovano.isEmpty() && System.currentTimeMillis() < konec) {
			Thread.sleep(20);
		}
		// Pořadí kešoidů ve výletu není dané: kešoid bez odkazu může přijít i po zkopírovaném, chyba by pak přišla až po něm.
		Thread.sleep(1000);
		Assert.assertEquals(Collections.singletonList("https://example.test/gc5"), zkopirovano);
		Assert.assertEquals("žádná chyba kopírování", chybPred, ChybyVDiagnostice.pocet(okolnost));
	}

	/** Jako v programu: došlá paměť při zápisu vede na ukončení programu z vlákna, ve kterém došla. */
	@Test(timeout = 60_000)
	public void dosloPametiPriZapisuVyletSeDopisePriUkonceni() throws Exception {
		final VyletModel model = model();
		nacti(model);
		final java.util.concurrent.CountDownLatch ukonceno = new java.util.concurrent.CountDownLatch(1);
		final Thread.UncaughtExceptionHandler puvodni = Thread.getDefaultUncaughtExceptionHandler();
		Thread.setDefaultUncaughtExceptionHandler((vlakno, t) -> {
			model.dopisNaDisk();
			ukonceno.countDown();
		});
		try {
			soubory.chyba = new OutOfMemoryError("Java heap space");
			model.add(EVylet.ANO, kes("GC6"));
			ukonceno.await();
		} finally {
			Thread.setDefaultUncaughtExceptionHandler(puvodni);
		}
		Assert.assertEquals(Arrays.asList("GCNEZNAMA", "GC1", "GC6"), soubory.ano);
	}

	/** Paměť může dojít i dřív, než se změna předá k zápisu. */
	@Test
	public void dosloPametiPredZapisemVyletSeDopisePriUkonceni() throws Exception {
		final VyletModel model = model();
		final boolean[] doslo = new boolean[1];
		final Vylet vylet = new Vylet() {
			@Override
			public List<String> kody(final EVylet evyl) {
				if (!doslo[0]) {
					doslo[0] = true;
					throw new OutOfMemoryError("Java heap space");
				}
				return super.kody(evyl);
			}
		};
		model.prevezmiNactenyVylet(vylet, 0, 0);
		Assert.assertThrows(OutOfMemoryError.class, () -> model.add(EVylet.ANO, kes("GC7")));
		model.dopisNaDisk();
		Assert.assertEquals(Collections.singletonList("GC7"), soubory.ano);
	}

	@Test
	public void nezdarenyZapisSeZkusiZnovuPriUkonceni() throws Exception {
		final VyletModel model = model();
		nacti(model);
		final int puvodne = ChybyVDiagnostice.pocet("Zápis výletu");
		soubory.chyba = new IllegalStateException("disk je plný");
		model.add(EVylet.NE, kes("GC8"));
		model.dopisNaDisk();
		Assert.assertTrue(ChybyVDiagnostice.pribude("Zápis výletu", puvodne));
		Assert.assertEquals(Collections.singletonList("GC8"), soubory.ne);
	}

	/** Po novém načtení platí soubor, starší nezdařený zápis ho nesmí při ukončení přepsat. */
	@Test
	public void nezdarenyZapisNeprepiseNacteny() throws Exception {
		final VyletModel model = model();
		nacti(model);
		final int puvodne = ChybyVDiagnostice.pocet("Zápis výletu");
		soubory.chyba = new IllegalStateException("disk je plný");
		model.add(EVylet.NE, kes("GC8"));
		dopis(model);
		Assert.assertTrue(ChybyVDiagnostice.pribude("Zápis výletu", puvodne));
		model.dopisNaDisk();
		Assert.assertEquals(Collections.emptyList(), soubory.ne);
		Assert.assertEquals("nic se nezapsalo", 0, soubory.zapisu);
	}

	/** Chyba při ukončování se nesmí dostat ven, obsluha výjimek by volala System.exit podruhé. */
	@Test
	public void chybaPriDopsaniNezastaviUkonceni() throws Exception {
		final VyletModel model = model();
		nacti(model);
		final int puvodne = ChybyVDiagnostice.pocet("Zápis výletu");
		soubory.chyba = new IllegalStateException("disk je plný");
		model.add(EVylet.NE, kes("GC9"));
		Assert.assertTrue(ChybyVDiagnostice.pribude("Zápis výletu", puvodne));
		soubory.chyba = new OutOfMemoryError("Java heap space");
		model.dopisNaDisk();
		Assert.assertEquals(0, soubory.zapisu);
	}

	/** Když zápis nejde předat vláknu, změna se při ukončení dopíše. */
	@Test
	public void nepredanyZapisSeDopisePriUkonceni() throws Exception {
		final VyletModel model = model();
		nacti(model);
		model.dopisNaDisk(); // vlákno zápisu skončilo, další zápis odmítne
		Assert.assertThrows(java.util.concurrent.RejectedExecutionException.class, () -> model.add(EVylet.NE, kes("GC10")));
		model.dopisNaDisk();
		Assert.assertEquals(Collections.singletonList("GC10"), soubory.ne);
	}

	/** Soubory mezitím mohl změnit GeoGet. */
	@Test
	public void povedenyZapisSePriUkonceniNeopakuje() throws Exception {
		final VyletModel model = model();
		nacti(model);
		model.add(EVylet.NE, kes("GC11"));
		model.dopisNaDisk();
		Assert.assertEquals(1, soubory.zapisu);
	}

	/** Program skončí po přepnutí výletu dřív, než se nový výlet načte. */
	@Test
	public void nezdarenyZapisNeprepisePrepnutyVylet() throws Exception {
		final boolean[] prepnuto = new boolean[1];
		final VyletModel model = pripoj(new VyletModel() {
			@Override
			public void startLoadingVylet(final cz.geokuk.plugins.kesoid.KesBag vsechny) {
				if (!prepnuto[0]) {
					super.startLoadingVylet(vsechny);
				}
			}
		});
		nacti(model);
		final int puvodne = ChybyVDiagnostice.pocet("Zápis výletu");
		soubory.chyba = new IllegalStateException("disk je plný");
		model.add(EVylet.NE, kes("GC12"));
		Assert.assertTrue(ChybyVDiagnostice.pribude("Zápis výletu", puvodne));
		javax.swing.SwingUtilities.invokeAndWait(() -> {
			prepnuto[0] = true;
			model.aktivovat("jiny");
			model.dopisNaDisk();
		});
		Assert.assertEquals(0, soubory.zapisu);
	}

	/** Zápis čekající při ukončení programu se dokončí; když se do limitu nestihne, zůstane o tom záznam v logu. */
	@Test
	public void ukonceniPockaNaZapisNeboOhlasiZeSeNestihl() throws Exception {
		final ListAppender<ILoggingEvent> log = new ListAppender<>();
		log.start();
		final Logger logger = (Logger) LoggerFactory.getLogger(VyletModel.class);
		logger.addAppender(log);
		final CountDownLatch pustit = new CountDownLatch(1);
		try {
			final Soubory pomale = new Soubory() {
				@Override
				public synchronized void immediatlyZapisVylet(final List<String> ano, final List<String> ne) {
					try {
						pustit.await(20, TimeUnit.SECONDS);
					} catch (final InterruptedException e) {
						throw new IllegalStateException(e);
					}
					super.immediatlyZapisVylet(ano, ne);
				}
			};
			final VyletModel model = new VyletModel();
			model.inject(pomale);
			model.inject(event -> {});
			model.initAfterInject();
			nacti(model);
			model.add(EVylet.ANO, kes("GC9"));
			model.dopisNaDisk(50);
			Assert.assertEquals(1, log.list.size());
			Assert.assertEquals(Level.WARN, log.list.get(0).getLevel());
			pustit.countDown();
			model.dopisNaDisk(20_000);
			Assert.assertTrue("zápis se dokončil", pomale.ano.contains("GC9"));
			Assert.assertEquals("podruhé se stihl", 1, log.list.size());
		} finally {
			pustit.countDown();
			logger.detachAppender(log);
		}
	}
}
