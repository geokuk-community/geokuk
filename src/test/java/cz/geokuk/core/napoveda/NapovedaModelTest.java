package cz.geokuk.core.napoveda;

import java.util.ArrayList;
import java.util.List;

import org.junit.*;

import cz.geokuk.core.onoffline.OnofflineModelChangeEvent;
import cz.geokuk.core.program.FPref;
import cz.geokuk.framework.MyPreferences;
import cz.geokuk.framework.Prefe;

public class NapovedaModelTest {

	private final List<ZkontrolovatAktualizaceSwingWorker> spustene = new ArrayList<>();
	/** Spuštění kontroly mimo vlákno událostí. */
	private final List<String> mimoEdt = new java.util.concurrent.CopyOnWriteArrayList<>();
	private NapovedaModel model;
	private boolean betaKanal;
	private long odklad;
	private String odlozenaVerze;
	private long posledniKontrola;
	private long ted;

	@Before
	public void setUp() {
		betaKanal = Diagnostika.betaKanal();
		odklad = vseobecne().getLong(FPref.NEXT_UPDATE_CHECK_TIMESTAMP_value, 0L);
		odlozenaVerze = vseobecne().get("odlozenaVerze", null);
		posledniKontrola = vseobecne().getLong(FPref.POSLEDNI_KONTROLA_AKTUALIZACI_value, 0L);
		model = new NapovedaModel() {
			@Override
			void spust(final ZkontrolovatAktualizaceSwingWorker kontrola) {
				if (!javax.swing.SwingUtilities.isEventDispatchThread()) {
					mimoEdt.add(Thread.currentThread().getName());
				}
				spustene.add(kontrola);
			}
		};
		model.inject(new Prefe());
		model.onEvent(new OnofflineModelChangeEvent(true));
		ted = 1_000_000_000_000L;
		model.hodiny = () -> ted;
	}

	private static MyPreferences vseobecne() {
		return MyPreferences.current().node(FPref.VSEOBECNE_node);
	}

	@After
	public void tearDown() {
		Diagnostika.setBetaKanal(betaKanal);
		vseobecne().putLong(FPref.NEXT_UPDATE_CHECK_TIMESTAMP_value, odklad);
		if (odlozenaVerze == null) {
			vseobecne().remove("odlozenaVerze");
		} else {
			vseobecne().put("odlozenaVerze", odlozenaVerze);
		}
		vseobecne().putLong(FPref.POSLEDNI_KONTROLA_AKTUALIZACI_value, posledniKontrola);
	}

	private static final long HODINA = 60L * 60L * 1000L;

	/** Bez odkladu a bez beta kanálu, poslední provedená kontrola před {@code pred} ms. */
	private void kontrolaPred(final long pred) {
		Diagnostika.setBetaKanal(false);
		vseobecne().putLong(FPref.NEXT_UPDATE_CHECK_TIMESTAMP_value, 0L);
		vseobecne().remove("odlozenaVerze");
		vseobecne().putLong(FPref.POSLEDNI_KONTROLA_AKTUALIZACI_value, ted - pred);
	}

	@Test
	public void behemBehuSeKontrolujeNejvysJednouZaDen() {
		Assert.assertEquals(24 * HODINA, NapovedaModel.ODSTUP_KONTROL_MS);
		Assert.assertEquals(HODINA, NapovedaModel.INTERVAL_POROVNANI_MS);
		kontrolaPred(23 * HODINA);
		model.porovnejCasKontroly();
		Assert.assertEquals("den ještě neuběhl", 0, spustene.size());
		ted += HODINA;
		model.porovnejCasKontroly();
		Assert.assertEquals("po dni se kontroluje", 1, spustene.size());
		Assert.assertFalse("automatická kontrola nic neukazuje, když je verze poslední", spustene.get(0).isZobrazitDialogPriPosledniVerzi());
		model.porovnejCasKontroly();
		Assert.assertEquals("běžící kontrola se nezadá podruhé", 1, spustene.size());
	}

	/** Hodiny šly zpět (špatné datum po výměně baterie): uložený čas v budoucnosti kontrolu neblokuje. */
	@Test
	public void casKontrolyVBudoucnostiNeblokuje() {
		kontrolaPred(-365 * 24 * HODINA);
		model.porovnejCasKontroly();
		Assert.assertEquals(1, spustene.size());
	}

	/** Po probuzení z hibernace ukazují hodiny o hodně víc; první krok časovače kontrolu zadá. */
	@Test
	public void poProbuzeniSeKontrolujeHned() {
		kontrolaPred(0);
		ted += 3 * 24 * HODINA;
		model.porovnejCasKontroly();
		Assert.assertEquals(1, spustene.size());
	}

	@Test
	public void casSeUloziJenPoProvedeneKontrole() {
		kontrolaPred(30 * 24 * HODINA);
		final long pred = model.posledniKontrola();
		model.onEvent(new OnofflineModelChangeEvent(false));
		model.porovnejCasKontroly();
		Assert.assertEquals("offline se nekontroluje", 0, spustene.size());
		model.onEvent(new OnofflineModelChangeEvent(true));
		vseobecne().putLong(FPref.NEXT_UPDATE_CHECK_TIMESTAMP_value, Long.MAX_VALUE);
		model.porovnejCasKontroly();
		Assert.assertEquals("trvale vypnutá kontrola se nezadá", 0, spustene.size());
		Assert.assertEquals("bez provedené kontroly se čas neuloží", pred, model.posledniKontrola());
		model.kontrolaProvedena();
		Assert.assertEquals(ted, model.posledniKontrola());
	}

	/** Dokud okno s nabídkou verze visí nebo čeká na zobrazení, druhá automatická kontrola se nezadá. */
	@Test
	public void kdyzNabidkaVisiNezadaSeDalsi() {
		kontrolaPred(30 * 24 * HODINA);
		model.nabidkaZacina();
		model.porovnejCasKontroly();
		Assert.assertEquals(0, spustene.size());
		model.nabidkaSkoncila();
		model.porovnejCasKontroly();
		Assert.assertEquals(1, spustene.size());
	}

	/** Kontrola, která zjistila verzi, uloží čas; než se její výsledek ukáže, další automatická kontrola se nezadá. */
	@Test
	public void dokoncenaKontrolaUloziCasADrziDalsi() throws Exception {
		kontrolaPred(30 * 24 * HODINA);
		final List<Runnable> vysledky = new ArrayList<>();
		final ZkontrolovatAktualizaceSwingWorker kontrola = new ZkontrolovatAktualizaceSwingWorker(false, model) {
			@Override
			protected String doInBackground() {
				return "1.0.0";
			}

			@Override
			void predej(final Runnable ukazani) {
				vysledky.add(ukazani);
			}
		};
		javax.swing.SwingUtilities.invokeAndWait(kontrola::execute);
		final long konec = System.currentTimeMillis() + 5000L;
		while (vysledky.isEmpty() && System.currentTimeMillis() < konec) {
			Thread.sleep(10L);
			javax.swing.SwingUtilities.invokeAndWait(() -> {});
		}
		Assert.assertEquals(1, vysledky.size());
		Assert.assertEquals("provedená kontrola uloží čas", ted, model.posledniKontrola());
		ted += 30 * 24 * HODINA;
		model.porovnejCasKontroly();
		Assert.assertEquals("výsledek ještě čeká na zobrazení", 0, spustene.size());
		vysledky.get(0).run();
		model.porovnejCasKontroly();
		Assert.assertEquals(1, spustene.size());
	}

	@Test
	public void neuspesnaKontrolaCasNeulozi() throws Exception {
		kontrolaPred(30 * 24 * HODINA);
		final long pred = model.posledniKontrola();
		final List<Runnable> vysledky = new ArrayList<>();
		final ZkontrolovatAktualizaceSwingWorker kontrola = new ZkontrolovatAktualizaceSwingWorker(false, model) {
			@Override
			protected String doInBackground() {
				return null;
			}

			@Override
			void predej(final Runnable ukazani) {
				vysledky.add(ukazani);
			}
		};
		javax.swing.SwingUtilities.invokeAndWait(kontrola::execute);
		final long konec = System.currentTimeMillis() + 5000L;
		while (vysledky.isEmpty() && System.currentTimeMillis() < konec) {
			Thread.sleep(10L);
			javax.swing.SwingUtilities.invokeAndWait(() -> {});
		}
		Assert.assertEquals(1, vysledky.size());
		Assert.assertEquals(pred, model.posledniKontrola());
	}

	/** Časovač po kontrole po startu porovnává čas pravidelně a po dni zadá další kontrolu. */
	@Test(timeout = 10000)
	public void casovacPoStartuZadaDalsiKontroluPoDni() throws Exception {
		kontrolaPred(0);
		model.zpozdeniKontrolyPoStartuMs(0L);
		model.intervalPorovnaniMs(20L);
		model.zkontrolujNoveAktualizacePoStartu();
		while (spustene.isEmpty()) {
			Thread.sleep(10L);
		}
		javax.swing.SwingUtilities.invokeAndWait(() -> {
			model.kontrolaSkoncila(spustene.get(0));
			model.kontrolaProvedena();
		});
		Thread.sleep(100L);
		javax.swing.SwingUtilities.invokeAndWait(() -> {});
		Assert.assertEquals("do dne žádná další kontrola", 1, spustene.size());
		ted += 24 * HODINA;
		while (spustene.size() < 2) {
			Thread.sleep(10L);
		}
		Assert.assertEquals("kontrola po startu i krok časovače běží ve vláknu událostí", java.util.Collections.emptyList(), mimoEdt);
	}

	@Test
	public void kontrolaPoStartuSeZadaAzPoProdlevePakJednou() throws Exception {
		Diagnostika.setBetaKanal(true);
		vseobecne().putLong(FPref.NEXT_UPDATE_CHECK_TIMESTAMP_value, 0L);
		vseobecne().remove("odlozenaVerze");
		model.zpozdeniKontrolyPoStartuMs(300L);
		model.zkontrolujNoveAktualizacePoStartu();
		Assert.assertEquals("hned po startu se nic nezadává", 0, spustene.size());
		final long konec = System.currentTimeMillis() + 5000L;
		while (spustene.isEmpty() && System.currentTimeMillis() < konec) {
			Thread.sleep(20L);
		}
		Assert.assertEquals(1, spustene.size());
		Thread.sleep(400L);
		Assert.assertEquals("kontrola po startu proběhne jednou", 1, spustene.size());
	}

	@Test
	public void kontrolaPoStartuMaRozumnouProdlevu() {
		Assert.assertTrue(NapovedaModel.ZPOZDENI_KONTROLY_PO_STARTU_MS >= 30_000L && NapovedaModel.ZPOZDENI_KONTROLY_PO_STARTU_MS <= 60_000L);
	}

	@Test
	public void rucniKontrolaBehemBeziciNeotevreDruhyDialog() {
		Diagnostika.setBetaKanal(true);
		model.zkontrolujNoveAktualizace(true);
		model.zkontrolujNoveAktualizace(true);
		Assert.assertEquals(1, spustene.size());
	}

	@Test
	public void poSkonceniJdeKontrolovatZnovu() {
		Diagnostika.setBetaKanal(true);
		model.zkontrolujNoveAktualizace(true);
		model.kontrolaSkoncila(spustene.get(0));
		model.zkontrolujNoveAktualizace(true);
		Assert.assertEquals(2, spustene.size());
	}

	@Test
	public void poZmeneBetaKanaluSeKontrolujeZnovu() {
		Diagnostika.setBetaKanal(false);
		model.zkontrolujNoveAktualizace(true);
		Diagnostika.setBetaKanal(true);
		model.zkontrolujNoveAktualizace(true);
		Assert.assertEquals(2, spustene.size());
	}

	@Test
	public void rucniKontrolaBehemAutomatickeZapneZobrazeniVysledku() {
		Diagnostika.setBetaKanal(false);
		vseobecne().putLong(FPref.NEXT_UPDATE_CHECK_TIMESTAMP_value, 0L);
		model.zkontrolujNoveAktualizace(false);
		Assert.assertEquals(1, spustene.size());
		Assert.assertFalse(spustene.get(0).isZobrazitDialogPriPosledniVerzi());
		model.zkontrolujNoveAktualizace(true);
		Assert.assertEquals(1, spustene.size());
		Assert.assertTrue(spustene.get(0).isZobrazitDialogPriPosledniVerzi());
	}

	@Test
	public void kontrolaPoPrepnutiBetaKanaluJeZastarala() {
		Diagnostika.setBetaKanal(false);
		final ZkontrolovatAktualizaceSwingWorker kontrola = new ZkontrolovatAktualizaceSwingWorker(false, model);
		Assert.assertFalse(kontrola.jeZastarala());
		Diagnostika.setBetaKanal(true);
		Assert.assertTrue(kontrola.jeZastarala());
	}

	@Test
	public void odkladJeTyden() {
		Assert.assertEquals(7L, NapovedaModel.DNU_ODKLADU);
	}

	@Test
	public void odkladPlatiJenNaOdlozenouVerzi() {
		Assert.assertTrue(NapovedaModel.odlozeno(100, 200, "6.2.0", "6.2.0"));
		Assert.assertTrue(NapovedaModel.odlozeno(100, 200, "6.2.0", "6.2.0-beta.12"));
		Assert.assertFalse(NapovedaModel.odlozeno(100, 200, "6.2.0", "6.2.1"));
		Assert.assertFalse(NapovedaModel.odlozeno(300, 200, "6.2.0", "6.2.0"));
		Assert.assertTrue(NapovedaModel.odlozeno(100, 200, null, "6.2.1"));
	}

	@Test
	public void staryOdkladBezVerzeTrvaNejvysTyden() {
		final long den = 24L * 60L * 60L * 1000L;
		Assert.assertTrue(NapovedaModel.odlozenoVse(0, 7 * den));
		Assert.assertFalse(NapovedaModel.odlozenoVse(0, 30 * den));
		Assert.assertFalse(NapovedaModel.odlozenoVse(10, 5));
		Assert.assertTrue(NapovedaModel.odlozenoVse(0, Long.MAX_VALUE));
	}

	@Test
	public void behemOdkladuSeKontrolujeANovejsiVerzeNabidne() {
		model.odlozKontroluAktualizaci("6.2.0");
		Assert.assertTrue(model.jeOdlozena("6.2.0"));
		Assert.assertFalse(model.jeOdlozena("6.2.1"));
		model.zkontrolujNoveAktualizace(false);
		Assert.assertEquals(1, spustene.size());
	}

	@Test
	public void staryMesicniOdkladKontroluNevynecha() {
		vseobecne().putLong(FPref.NEXT_UPDATE_CHECK_TIMESTAMP_value, System.currentTimeMillis() + 30L * 24 * 60 * 60 * 1000);
		vseobecne().remove("odlozenaVerze");
		model.zkontrolujNoveAktualizace(false);
		Assert.assertEquals(1, spustene.size());
	}

	@Test
	public void odkladBezVerzeKontroluVynecha() {
		vseobecne().putLong(FPref.NEXT_UPDATE_CHECK_TIMESTAMP_value, Long.MAX_VALUE);
		vseobecne().remove("odlozenaVerze");
		model.zkontrolujNoveAktualizace(false);
		Assert.assertEquals(0, spustene.size());
	}
}
