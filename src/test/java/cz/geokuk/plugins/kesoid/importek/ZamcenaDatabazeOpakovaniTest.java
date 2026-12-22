package cz.geokuk.plugins.kesoid.importek;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.sql.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.*;
import org.junit.rules.TemporaryFolder;

import javax.swing.SwingUtilities;

import cz.geokuk.framework.Event0;
import cz.geokuk.framework.ProgressModel;
import cz.geokuk.plugins.kesoid.KesBag;
import cz.geokuk.plugins.kesoid.Kesoid;
import cz.geokuk.plugins.kesoid.Wpt;
import cz.geokuk.plugins.kesoid.genetika.Genom;
import cz.geokuk.plugins.kesoid.kind.KesoidPluginManager;
import cz.geokuk.plugins.kesoid.mvc.GccomNick;
import cz.geokuk.plugins.kesoid.mvc.KesoidModel;
import cz.geokuk.plugins.kesoid.mvc.ZamceneDatabazeEvent;
import cz.geokuk.util.file.KeFile;

/** Opakované načítání, když jiný program drží některou databázi zamčenou. */
public class ZamcenaDatabazeOpakovaniTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private final ExecutorService geoget = Executors.newCachedThreadPool();
	private final List<CountDownLatch> zamky = new ArrayList<>();
	private KesBag zobrazene;
	private File gpx;
	private File slozkaGeogetu;
	private MultiNacitac nacitac;
	private volatile File zamknoutPriNacitani;
	private final List<List<String>> ohlasenaZamceni = new CopyOnWriteArrayList<>();
	private final AtomicInteger zpracovanychSouboru = new AtomicInteger();
	private final List<InformaceOZdrojich> predbezneZdroje = new CopyOnWriteArrayList<>();
	private final Set<File> vypnute = new HashSet<>();
	private final Genom genom = new Genom();
	private volatile GccomNick nick = new GccomNick("Ja", 42);

	@Before
	public void setUp() throws Exception {
		gpx = tmp.newFolder("gpx");
		slozkaGeogetu = tmp.newFolder("geoget");
		zapisGpx("a.gpx", "GC1111");
		nacitac = new MultiNacitac(model());
	}

	@After
	public void uklid() {
		zamky.forEach(CountDownLatch::countDown);
		geoget.shutdown();
	}

	/** Každá databáze se načte, jakmile ji jiný program pustí, i když jiná je pořád zamčená. */
	@Test
	public void dveDatabazeSeUvolniSamostatne() throws Exception {
		final File a = zalozGeoget("a.db3", "GC000A");
		final File b = zalozGeoget("b.db3", "GC000B");
		final CountDownLatch pustitA = zamkni(a);
		zamkni(b);
		start();
		Assert.assertEquals(set("GC1111"), kody(nacti()));

		pustitA.countDown();
		Assert.assertEquals(set("GC1111", "GC000A"), kody(nacti()));
		Assert.assertTrue(nacitac.jeZamcena(b));
	}

	/** Změna jiného zdroje se ukáže hned, když zamčená databáze ještě nic nezobrazila. */
	@Test
	public void zmenaJinehoZdrojeNecekaNaZamek() throws Exception {
		zamkni(zalozGeoget("a.db3", "GC000A"));
		start();
		Assert.assertEquals(set("GC1111"), kody(nacti()));

		zapisGpx("b.gpx", "GC2222");
		Assert.assertEquals(set("GC1111", "GC2222"), kody(nacti()));
	}

	/** Keše ze zamčené databáze, které už jsou zobrazené, nezmizí a změna jiného zdroje se ukáže hned. */
	@Test
	public void zobrazeneKeseZamceneDatabazeZustanou() throws Exception {
		final File a = zalozGeoget("a.db3", "GC000A");
		try (Connection c = DriverManager.getConnection("jdbc:sqlite:" + a); Statement s = c.createStatement()) {
			s.execute("INSERT INTO waypoint VALUES ('GC000A', 50.2, 14.5, 'PK', 'Parking Area', 'Parkoviště')");
		}
		start();
		final KesBag puvodni = nacti();
		Assert.assertEquals(set("GC1111", "GC000A"), kody(puvodni));
		final Set<String> waypointy = jmenaWaypointu(puvodni);
		Assert.assertEquals(3, waypointy.size());

		zamkni(a);
		zapisGpx("b.gpx", "GC2222");
		final KesBag bag = nacti();
		Assert.assertEquals(set("GC1111", "GC000A", "GC2222"), kody(bag));
		Assert.assertTrue("převezmou se i přídavné waypointy", jmenaWaypointu(bag).containsAll(waypointy));
		Assert.assertTrue(nacitac.jeZamcena(a));
		Assert.assertEquals("Přehled zdrojů ukazuje počty z minula", informace(puvodni, "a.db3").pocetWaypointuBranych, informace(bag, "a.db3").pocetWaypointuBranych);

		zapisGpx("c.gpx", "GC3333");
		Assert.assertEquals("převzaté keše se převezmou i podruhé", set("GC1111", "GC000A", "GC2222", "GC3333"), kody(nacti()));
	}

	/** Po změně nicku se keše zamčené databáze nepřevezmou se starým stavem „moje/nalezené“; zůstane zobrazené vše, dokud ji program nepustí. */
	@Test
	public void poZmeneNickuSeZamcenaNeprevezme() throws Exception {
		final File a = zalozGeoget("a.db3", "GC000A");
		start();
		Assert.assertEquals(set("GC1111", "GC000A"), kody(nacti()));

		final CountDownLatch pustit = zamkni(a);
		nick = new GccomNick("Jiny", 7);
		zapisGpx("b.gpx", "GC2222");
		Assert.assertNull("se starým nickem se nic nepřevezme, zobrazení zůstává", nacti());

		pustit.countDown();
		Assert.assertEquals(set("GC1111", "GC000A", "GC2222"), kody(nacti()));
	}

	/** Dvě zobrazené zamčené databáze: uvolněná se načte znovu, i když druhá je pořád zamčená. */
	@Test
	public void dveZobrazeneDatabazeSeUvolniSamostatne() throws Exception {
		final File a = zalozGeoget("a.db3", "GC000A");
		final File b = zalozGeoget("b.db3", "GC000B");
		start();
		Assert.assertEquals(set("GC1111", "GC000A", "GC000B"), kody(nacti()));

		final CountDownLatch pustitA = zamkni(a, "GC000C");
		zamkni(b);
		zapisGpx("b.gpx", "GC2222");
		Assert.assertEquals(set("GC1111", "GC000A", "GC000B", "GC2222"), kody(nacti()));

		pustitA.countDown();
		Assert.assertEquals(set("GC1111", "GC000A", "GC000C", "GC000B", "GC2222"), kody(nacti()));
		Assert.assertTrue(nacitac.jeZamcena(b));
		Assert.assertFalse(nacitac.jeZamcena(a));
	}

	/** Po změně sady ikon nejde staré keše převzít; zůstane zobrazené všechno, jak bylo. */
	@Test
	public void jinyGenomNechaZobrazene() throws Exception {
		final File a = zalozGeoget("a.db3", "GC000A");
		start();
		nacti();

		zamkni(a);
		zapisGpx("b.gpx", "GC2222");
		Assert.assertNull(nacitac.nacti(null, new Genom()));
	}

	/** Vypnutý zdroj se nepřevezme, i když je zamčený. */
	@Test
	public void vypnutaZamcenaDatabazeSeNeprevezme() throws Exception {
		final File a = zalozGeoget("a.db3", "GC000A");
		start();
		nacti();

		zamkni(a);
		vypnute.add(a);
		zapisGpx("b.gpx", "GC2222");
		Assert.assertEquals(set("GC1111", "GC2222"), kody(nacti()));
	}

	private static Set<String> jmenaWaypointu(final KesBag bag) {
		final Set<String> jmena = new HashSet<>();
		for (final Wpt w : bag.getWpts()) {
			jmena.add(w.getName());
		}
		return jmena;
	}

	private static InformaceOZdroji informace(final KesBag bag, final String jmeno) {
		for (final InformaceOZdroji i : bag.getInformaceOZdrojich().getSetInformaciOZdrojich()) {
			if (i.jmenoZdroje.getFile().getName().equals(jmeno)) {
				return i;
			}
		}
		throw new AssertionError("zdroj " + jmeno + " chybí");
	}

	/** Zamčené databáze se ohlásí jednou při změně, po uvolnění prázdným seznamem. */
	@Test
	public void zamceneDatabazeSeOhlasi() throws Exception {
		final File a = zalozGeoget("a.db3", "GC000A");
		final CountDownLatch pustitA = zamkni(a);
		start();
		nacti();
		Assert.assertEquals(Collections.singletonList(Collections.singletonList("a.db3")), ohlasenaZamceni());

		zapisGpx("b.gpx", "GC2222");
		nacti();
		Assert.assertEquals("beze změny se neohlašuje znovu", 1, ohlasenaZamceni().size());

		pustitA.countDown();
		nacti();
		Assert.assertEquals(Collections.emptyList(), ohlasenaZamceni().get(1));
	}

	private List<List<String>> ohlasenaZamceni() throws Exception {
		SwingUtilities.invokeAndWait(() -> {});
		return ohlasenaZamceni;
	}

	/** Import ve více transakcích: načte-li se databáze v mezeře mezi nimi, po dokončení zápisu se načte znovu. */
	@Test
	public void rozpracovanyImportSeNactePoDokonceni() throws Exception {
		final File a = zalozGeoget("a.db3", "GC000A");
		final CountDownLatch pustitA = zamkni(a);
		start();
		Assert.assertEquals(set("GC1111"), kody(nacti()));

		pustitA.countDown();
		Assert.assertEquals(set("GC1111", "GC000A"), kody(nacti()));

		pridejKes(a, "GC000B");
		Assert.assertEquals(set("GC1111", "GC000A", "GC000B"), kody(nacti()));
		Assert.assertNull("beze změny se znovu nenačítá", nacti());
	}

	/** Databázi, kterou jiný program přepsal mezi kontrolami, načtení pozná samo; ostatní zdroje se nečtou. */
	@Test
	public void prepsanaDatabazeSeZnovuNacteSama() throws Exception {
		final File a = zalozGeoget("a.db3", "GC000A");
		zalozGeoget("b.db3", "GC000C");
		start();
		nacti();
		pridejKes(a, "GC000B");
		Assert.assertEquals(set("GC1111", "GC000A", "GC000B", "GC000C"), kody(nacti()));
		Assert.assertEquals("ostatní zdroje se nečtou", Collections.singleton(a), nacitac.getPosledniPrectene());
		Assert.assertNull(nacti());
	}

	/** Po zápisu do zobrazené databáze se načítá, až od posledního zápisu uplyne okno; pak se čte jen ta databáze. */
	@Test
	public void zmenenaDatabazeSeCteAzPoOknu() throws Exception {
		final File a = zalozGeoget("a.db3", "GC000A");
		zalozGeoget("b.db3", "GC000C");
		start();
		nacti();
		final long t = hodiny(15_000, 60_000, 75_000);
		final List<String> stavyA = new CopyOnWriteArrayList<>();
		nacitac.getRegistr().setPosluchac(() -> {
			final StavZdroju s = nacitac.getRegistr().getSnimek();
			for (final StavPolozky p : s.getPolozky()) {
				if (p.getSoubor().equals(a)) {
					final Long z = s.getZmena(a);
					final String stav = z == null ? p.getStav().name() : z == StavZdroju.ZMENA_KONTROLA ? "KONTROLA" : z == StavZdroju.ZMENA_ZAPIS ? "ZAPIS" : "ODPOCET";
					if (stavyA.isEmpty() || !stavyA.get(stavyA.size() - 1).equals(stav)) {
						stavyA.add(stav);
					}
				}
			}
		});
		try {
			zapis(a, "GC000B", t);
			Assert.assertNull("během okna se nenačítá", nactiV(t + 10_000));
			Assert.assertNull(nactiV(t + 14_000));
			Assert.assertEquals("přehled zdrojů ví, kdy se načte", Long.valueOf(t + 15_000), nacitac.getRegistr().getSnimek().getZmena(a));
			Assert.assertTrue("během okna se nic nehlásí jako zamčené", ohlasenaZamceni.stream().allMatch(List::isEmpty));
			Assert.assertEquals(set("GC1111", "GC000A", "GC000B", "GC000C"), kody(nactiV(t + 16_000)));
			Assert.assertEquals("čte se jen změněná databáze", Collections.singleton(a), nacitac.getPosledniPrectene());
			Assert.assertEquals("jedno načtení", 1, nacitac.getPosledniPocetCteni());
			Assert.assertFalse(nacitac.getRegistr().getSnimek().maZmeny());
			Assert.assertEquals("mezi kontrolou a čtením se neukáže Načteno", Arrays.asList("ODPOCET", "KONTROLA", "NACITA_SE", "NACTENO"), stavyA);
			Assert.assertNull("bez načtení navíc", nactiV(t + 30_000));
		} finally {
			obnovOkna();
		}
	}

	/** Databáze, kterou jiný program dřív zamkl: po shodě obsahu se v dalším běhu nic nepřestavuje a čekající změna zmizí z přehledu zdrojů. */
	@Test
	public void poShodeObsahuDrivZamceneDatabazeSeNicNeprestavuje() throws Exception {
		final File a = zalozGeoget("a.db3", "GC000A");
		final CountDownLatch pustitA = zamkni(a);
		start();
		nacti();
		pustitA.countDown();
		Assert.assertNotNull(nacti());
		Assert.assertNull(nacti());
		Assert.assertTrue(a.setLastModified(a.lastModified() + 5_000));
		Assert.assertNull("obsah se nezměnil", nacti());
		Assert.assertEquals(1, nacitac.getPosledniPocetCteni());
		Assert.assertFalse("po shodě obsahu nic nečeká", nacitac.getRegistr().getSnimek().maZmeny());
		Assert.assertNull(nacitac.getRegistr().getSnimek().getZmena(a));
		Assert.assertNull("nový bag nevznikne", nacti());
	}

	/** Série zápisů delší než minuta (aktualizace po dávkách s pauzou) dostane delší okno; každý zápis okno posune. */
	@Test
	public void dlouhaSerieZapisuMaDelsiOkno() throws Exception {
		final File a = zalozGeoget("a.db3", "GC000A");
		start();
		nacti();
		final long t = hodiny(15_000, 60_000, 75_000);
		try {
			zapis(a, "GC000B", t);
			for (int i = 1; i <= 5; i++) {
				Assert.assertNull(nactiV(t + i * 12_000 - 2_000));
				zapis(a, "GC00B" + i, t + i * 12_000);
			}
			final long posledni = t + 60_000;
			zapis(a, "GC00B6", posledni + 2_000);
			Assert.assertNull("série přes minutu: delší okno", nactiV(posledni + 2_000 + 20_000));
			Assert.assertNull(nactiV(posledni + 2_000 + 74_000));
			Assert.assertNotNull(nactiV(posledni + 2_000 + 76_000));
			Assert.assertEquals(1, nacitac.getPosledniPocetCteni());
		} finally {
			obnovOkna();
		}
	}

	/** Dokud existuje rozepsaný žurnál, okno neběží; transakce může trvat déle, než okno, beze změny času databáze. */
	@Test
	public void rozepsanyZurnalOknoPozastavi() throws Exception {
		final File a = zalozGeoget("a.db3", "GC000A");
		start();
		nacti();
		final long t = hodiny(15_000, 60_000, 75_000);
		final File journal = new File(a.getPath() + "-journal");
		try {
			zapis(a, "GC000B", t);
			Files.write(journal.toPath(), new byte[512]);
			Assert.assertTrue(journal.setLastModified(t + 5_000));
			Assert.assertNull("rozepsaný žurnál", nactiV(t + 30_000));
			Assert.assertEquals("probíhá zápis", Long.valueOf(Long.MAX_VALUE), nacitac.getRegistr().getSnimek().getZmena(a));
			Assert.assertNull(nactiV(t + 50_000));
			Assert.assertTrue(journal.delete());
			Assert.assertTrue(a.setLastModified(t + 55_000));
			Assert.assertNull(nactiV(t + 65_000));
			Assert.assertEquals(set("GC1111", "GC000A", "GC000B"), kody(nactiV(t + 71_000)));
		} finally {
			obnovOkna();
			Files.deleteIfExists(journal.toPath());
		}
	}

	/** Načíst hned přeskočí okno po zápisu. */
	@Test
	public void nacistHnedPreskociOkno() throws Exception {
		final File a = zalozGeoget("a.db3", "GC000A");
		start();
		nacti();
		final long t = hodiny(15_000, 60_000, 75_000);
		try {
			zapis(a, "GC000B", t);
			Assert.assertNull(nactiV(t + 1_000));
			nacitac.nactiHned();
			Assert.assertEquals(set("GC1111", "GC000A", "GC000B"), kody(nactiV(t + 2_000)));
			zapis(a, "GC000D", t + 3_000);
			Assert.assertNull("Načíst hned platí jen jednou", nactiV(t + 4_000));
		} finally {
			obnovOkna();
		}
	}

	/** Načíst hned bez čekající změny neplatí pro pozdější zápis. */
	@Test
	public void nacistHnedBezZmenyNezrusiPristiOkno() throws Exception {
		final File a = zalozGeoget("a.db3", "GC000A");
		start();
		nacti();
		final long t = hodiny(15_000, 60_000, 75_000);
		try {
			nacitac.nactiHned();
			Assert.assertNull(nactiV(t));
			zapis(a, "GC000B", t + 100_000);
			Assert.assertNull("okno po zápisu platí", nactiV(t + 101_000));
			Assert.assertNotNull(nactiV(t + 116_000));
		} finally {
			obnovOkna();
		}
	}

	/** Druhé Načíst hned přišlo, když se ještě načítá po prvním: platí pro další změnu. */
	@Test
	public void nacistHnedBehemNacitaniPlatiProDalsiZmenu() throws Exception {
		final File a = zalozGeoget("a.db3", "GC000A");
		final File b = zalozGeoget("b.db3", "GC000C");
		start();
		nacti();
		final long t = hodiny(15_000, 60_000, 75_000);
		try {
			zapis(a, "GC000B", t);
			nacitac.nactiHned();
			ted[0] = t + 1_000;
			final int[] kliku = { 0 };
			zobrazene = nacitac.nacti(new FutureTask<Void>(() -> null) {
				@Override
				public boolean isCancelled() {
					if (kliku[0]++ == 0) {
						nacitac.nactiHned();
					}
					return false;
				}
			}, genom);
			Assert.assertEquals(set("GC1111", "GC000A", "GC000B", "GC000C"), kody(zobrazene));
			Assert.assertTrue("klik přišel během načítání", kliku[0] > 0);
			zapis(b, "GC000D", t + 2_000);
			Assert.assertEquals(set("GC1111", "GC000A", "GC000B", "GC000C", "GC000D"), kody(nactiV(t + 3_000)));
		} finally {
			obnovOkna();
		}
	}

	/** Dvě změněné databáze: dokud jedné běží okno, termín kontroly je v budoucnosti, i když druhé už uplynulo. */
	@Test
	public void uplynuleOknoJedneDatabazeNespoustiKontroluPorad() throws Exception {
		final File a = zalozGeoget("a.db3", "GC000A");
		final File b = zalozGeoget("b.db3", "GC000C");
		start();
		nacti();
		final long t = hodiny(15_000, 60_000, 75_000);
		final File journal = new File(b.getPath() + "-journal");
		try {
			zapis(a, "GC000B", t);
			zapis(b, "GC000D", t + 10_000);
			for (long cas = t + 16_000; cas < t + 25_000; cas += 1_000) {
				Assert.assertNull(nactiV(cas));
				Assert.assertFalse(MultiNacitacLoaderManager.kontrolaVTerminu(nacitac.getRegistr().getSnimek(), cas));
			}
			Assert.assertTrue(MultiNacitacLoaderManager.kontrolaVTerminu(nacitac.getRegistr().getSnimek(), t + 25_000));
			Files.write(journal.toPath(), new byte[512]);
			Assert.assertTrue(journal.setLastModified(t + 24_000));
			Assert.assertNull(nactiV(t + 200_000));
			Assert.assertFalse("do druhé se zapisuje", MultiNacitacLoaderManager.kontrolaVTerminu(nacitac.getRegistr().getSnimek(), t + 200_000));
			Assert.assertTrue(journal.delete());
			Assert.assertEquals(set("GC1111", "GC000A", "GC000B", "GC000C", "GC000D"), kody(nactiV(t + 201_000)));
		} finally {
			obnovOkna();
			Files.deleteIfExists(journal.toPath());
		}
	}

	/** Přepsaný soubor se načte, i když je jiná databáze pořád zamčená. */
	@Test
	public void prepsanyGpxNecekaNaZamcenouDatabazi() throws Exception {
		final File a = zalozGeoget("a.db3", "GC000A");
		zamkni(a);
		start();
		Assert.assertEquals(set("GC1111"), kody(nacti()));
		zapisGpx("a.gpx", "GC2222");
		final File prepsany = new File(gpx, "a.gpx");
		Assert.assertTrue(prepsany.setLastModified(prepsany.lastModified() - 10_000));
		Assert.assertEquals(set("GC2222"), kody(nacti()));
		Assert.assertTrue(nacitac.jeZamcena(a));
		Assert.assertNull("beze změny se znovu nenačítá", nacti());
	}

	/** Přepsaný soubor při zamčené databázi nečeká na okno další databáze, načte se i ona a její série zápisů tím skončí. */
	@Test
	public void prepsanyGpxNacteICekajiciDatabaziAUkonciSerii() throws Exception {
		final File a = zalozGeoget("a.db3", "GC000A");
		final File b = zalozGeoget("b.db3", "GC000C");
		zamkni(a);
		start();
		Assert.assertEquals(set("GC1111", "GC000C"), kody(nacti()));
		final long t = hodiny(15_000, 60_000, 75_000);
		try {
			zapis(b, "GC000D", t);
			Assert.assertNull("během okna se nenačítá", nactiV(t + 10_000));
			zapisGpx("a.gpx", "GC2222");
			Assert.assertTrue(new File(gpx, "a.gpx").setLastModified(t));
			Assert.assertEquals(set("GC2222", "GC000C", "GC000D"), kody(nactiV(t + 12_000)));
			zapis(b, "GC000E", t + 100_000);
			Assert.assertNull(nactiV(t + 110_000));
			Assert.assertEquals("samostatný zápis čeká základní okno", set("GC2222", "GC000C", "GC000D", "GC000E"), kody(nactiV(t + 116_000)));
			Assert.assertTrue(nacitac.jeZamcena(a));
		} finally {
			obnovOkna();
		}
	}

	/** Změněná databáze při zamčené jiné: počká na své okno a pak se načte. */
	@Test
	public void zmenenaDatabazeNecekaNaZamcenouJinou() throws Exception {
		final File a = zalozGeoget("a.db3", "GC000A");
		final File b = zalozGeoget("b.db3", "GC000C");
		zamkni(a);
		start();
		Assert.assertEquals(set("GC1111", "GC000C"), kody(nacti()));
		final long t = hodiny(15_000, 60_000, 75_000);
		try {
			zapis(b, "GC000D", t);
			Assert.assertNull("během okna se nenačítá", nactiV(t + 10_000));
			Assert.assertEquals(Long.valueOf(t + 15_000), nacitac.getRegistr().getSnimek().getZmena(b));
			Assert.assertEquals(set("GC1111", "GC000C", "GC000D"), kody(nactiV(t + 16_000)));
			Assert.assertNull(nactiV(t + 30_000));
			zapis(b, "GC000E", t + 40_000);
			nacitac.nactiHned();
			Assert.assertEquals("Načíst hned", set("GC1111", "GC000C", "GC000D", "GC000E"), kody(nactiV(t + 41_000)));
			Assert.assertTrue(nacitac.jeZamcena(a));
		} finally {
			obnovOkna();
		}
	}

	private final long[] ted = { 0 };
	private long[] puvodniOkna;

	/** Nahradí hodiny načítání a nastaví okna; vrátí čas, od kterého test počítá. */
	private long hodiny(final long zakladni, final long dlouhaSerie, final long poDlouheSerii) {
		puvodniOkna = new long[] { DatabazeJinehoProgramu.OknoZapisu.zakladniMs, DatabazeJinehoProgramu.OknoZapisu.dlouhaSerieMs, DatabazeJinehoProgramu.OknoZapisu.poDlouheSeriiMs };
		DatabazeJinehoProgramu.OknoZapisu.zakladniMs = zakladni;
		DatabazeJinehoProgramu.OknoZapisu.dlouhaSerieMs = dlouhaSerie;
		DatabazeJinehoProgramu.OknoZapisu.poDlouheSeriiMs = poDlouheSerii;
		// Čas zápisu nastavuje test sám, celé sekundy kvůli souborovým systémům s hrubším časem.
		ted[0] = (System.currentTimeMillis() / 1000 - 3600) * 1000;
		nacitac.hodiny = () -> ted[0];
		return ted[0];
	}

	private void obnovOkna() {
		DatabazeJinehoProgramu.OknoZapisu.zakladniMs = puvodniOkna[0];
		DatabazeJinehoProgramu.OknoZapisu.dlouhaSerieMs = puvodniOkna[1];
		DatabazeJinehoProgramu.OknoZapisu.poDlouheSeriiMs = puvodniOkna[2];
	}

	private KesBag nactiV(final long cas) throws Exception {
		ted[0] = cas;
		return nacti();
	}

	/** Zápis jiného programu v daném čase. */
	private static void zapis(final File db, final String kod, final long cas) throws Exception {
		try (Connection c = DriverManager.getConnection("jdbc:sqlite:" + db); Statement s = c.createStatement()) {
			s.execute(insertKese(kod));
		}
		Assert.assertTrue(db.setLastModified(cas));
	}

	/** Sledovaná databáze, která na chvíli zmizí (odpojený disk), se po návratu načte. */
	@Test
	public void sledovanaDatabazeSePoNavratuNacte() throws Exception {
		final File a = zalozGeoget("a.db3", "GC000A");
		final CountDownLatch pustitA = zamkni(a);
		start();
		nacti();
		pustitA.countDown();
		Assert.assertEquals(set("GC1111", "GC000A"), kody(nacti()));

		final File jinde = new File(tmp.getRoot(), "a.db3");
		Files.move(a.toPath(), jinde.toPath());
		Assert.assertEquals(set("GC1111"), kody(nacti()));
		Assert.assertNull("chybějící databáze se nenačítá pořád dokola", nacti());
		Files.move(jinde.toPath(), a.toPath());
		Assert.assertEquals(set("GC1111", "GC000A"), kody(nacti()));
		pridejKes(a, "GC000B");
		Assert.assertEquals(set("GC1111", "GC000A", "GC000B"), kody(nacti()));
	}

	/** Databáze, která přestala být ve zdrojích, se po změně jiným programem nenačítá pořád dokola. */
	@Test
	public void sledovanaDatabazeMimoZdrojeSeNesleduje() throws Exception {
		final File a = zalozGeoget("a.db3", "GC000A");
		final CountDownLatch pustitA = zamkni(a);
		start();
		nacti();
		pustitA.countDown();
		Assert.assertEquals(set("GC1111", "GC000A"), kody(nacti()));

		nacitac.setRootDirs(true, gpx, null, null, Collections.emptySet());
		Assert.assertEquals(set("GC1111"), kody(nacti()));
		pridejKes(a, "GC000B");
		Assert.assertNull(nacti());
	}

	private void pridejKes(final File db, final String kod) throws Exception {
		final long pred = db.lastModified();
		Thread.sleep(50);
		try (Connection c = DriverManager.getConnection("jdbc:sqlite:" + db); Statement s = c.createStatement()) {
			s.execute(insertKese(kod));
		}
		if (db.lastModified() == pred) {
			Assert.assertTrue(db.setLastModified(pred + 2000));
		}
	}

	/** Před prvním načtením se zdroje ohlásí, aby šly v Přehledu zdrojů vypnout; pak už ne. */
	@Test
	public void zdrojeSeOhlasiPredPrvnimNactenim() throws Exception {
		zalozGeoget("a.db3", "GC000A");
		start();
		nacti();
		Assert.assertEquals(1, predbezneZdroje.size());
		Assert.assertTrue(predbezneZdroje.get(0).getJmenaZdroju().contains(new File(slozkaGeogetu, "a.db3")));

		zapisGpx("b.gpx", "GC2222");
		nacti();
		Assert.assertEquals("po načtení se ukazují načtené zdroje", 1, predbezneZdroje.size());
	}

	/** Zrušené načítání se při dalším pokusu zopakuje celé. */
	@Test
	public void zruseneNacitaniSeZopakuje() throws Exception {
		start();
		final CompletableFuture<Void> zruseno = new CompletableFuture<>();
		zruseno.cancel(false);
		Assert.assertNull(nacitac.nacti(zruseno, new Genom()));
		Assert.assertEquals("zrušené načítání nemá číst další soubory", 0, zpracovanychSouboru.get());
		Assert.assertEquals(set("GC1111"), kody(nacti()));
	}

	/** Zrušení načítání ukončí čekání na zámek databáze, která se zamkla až po zjištění, že ji umíme načíst. */
	@Test
	public void zruseniPrerusiCekaniNaZamek() throws Exception {
		Assert.assertTrue(new File(gpx, "a.gpx").delete());
		zamknoutPriNacitani = zalozGeoget("a.db3", "GC000A");
		start();
		final CompletableFuture<Void> future = new CompletableFuture<>();
		final Future<KesBag> nacitani = geoget.submit(() -> nacitac.nacti(future, new Genom()));
		Thread.sleep(300);
		future.cancel(false);
		try {
			nacitani.get(20, TimeUnit.SECONDS);
		} catch (final TimeoutException e) {
			Assert.fail("načítání se po zrušení nepřerušilo");
		}
	}

	private void start() {
		nacitac.setRootDirs(true, gpx, slozkaGeogetu, null, Collections.emptySet());
	}

	private KesBag nacti() throws Exception {
		final KesBag bag = nacitac.nacti(null, genom);
		if (bag != null) {
			zobrazene = bag;
		}
		return bag;
	}

	private CountDownLatch zamkni(final File db) throws Exception {
		return zamkni(db, null);
	}

	/** Zamkne databázi; když je zadaný kód, jiný program do ní během zámku přidá keš. */
	private CountDownLatch zamkni(final File db, final String novaKes) throws Exception {
		final CountDownLatch zamceno = new CountDownLatch(1);
		final Zamek pustit = new Zamek();
		zamky.add(pustit);
		pustit.drzitel = geoget.submit(() -> {
			try (Connection c = DriverManager.getConnection("jdbc:sqlite:" + db); Statement s = c.createStatement()) {
				s.execute("BEGIN EXCLUSIVE");
				if (novaKes != null) {
					s.execute(insertKese(novaKes));
				}
				zamceno.countDown();
				pustit.await();
				s.execute("COMMIT");
			}
			return null;
		});
		zamceno.await();
		return pustit;
	}

	/** Uvolnění zámku počká, až „jiný program“ zápis dokončí a databázi zavře; pevné čekání na pomalém stroji nestačilo. */
	private static final class Zamek extends CountDownLatch {
		volatile Future<?> drzitel;

		Zamek() {
			super(1);
		}

		@Override
		public void countDown() {
			super.countDown();
			try {
				drzitel.get(30, TimeUnit.SECONDS);
			} catch (final Exception e) {
				throw new AssertionError("zámek databáze se neuvolnil", e);
			}
		}
	}

	private void zapisGpx(final String jmeno, final String kod) throws Exception {
		Files.write(new File(gpx, jmeno).toPath(), ImportKesiTest.gpx(ImportKesiTest.kes(kod, "Geocache", "Traditional Cache", "Cizí", 1, true, false, "2", "")).getBytes(StandardCharsets.UTF_8));
	}

	private File zalozGeoget(final String jmeno, final String kod) throws SQLException {
		final File db = new File(slozkaGeogetu, jmeno);
		try (Connection c = DriverManager.getConnection("jdbc:sqlite:" + db); Statement s = c.createStatement()) {
			s.execute("CREATE TABLE geocache (id TEXT, x REAL, y REAL, name TEXT, author TEXT, cachetype TEXT, cachesize TEXT, difficulty TEXT, terrain TEXT,"
					+ " cachestatus INTEGER, gs_ownerid INTEGER, dthidden INTEGER, country TEXT, state TEXT, dtfound INTEGER)");
			s.execute("CREATE TABLE geolist (id TEXT, shortdesc BLOB, hint TEXT)");
			s.execute("CREATE TABLE waypoint (id TEXT, x REAL, y REAL, prefixid TEXT, wpttype TEXT, name TEXT)");
			s.execute("CREATE TABLE geotag (id TEXT, ptrkat INTEGER, ptrvalue INTEGER)");
			s.execute("CREATE TABLE geotagcategory (key INTEGER, value TEXT)");
			s.execute("CREATE TABLE geotagvalue (key INTEGER, value TEXT)");
			s.execute(insertKese(kod));
		}
		return db;
	}

	private static String insertKese(final String kod) {
		return "INSERT INTO geocache VALUES ('" + kod + "', 50.1, 14.4, 'Keš', 'autor', 'Traditional Cache', 'Regular', '2', '3', 0, 1, 20200101, 'CZ', 'Praha', 0)";
	}

	private static Set<String> set(final String... kody) {
		return new HashSet<>(Arrays.asList(kody));
	}

	private static Set<String> kody(final KesBag bag) {
		Assert.assertNotNull("má se načíst a zobrazit", bag);
		final Set<String> kody = new HashSet<>();
		for (final Kesoid k : bag.getKesoidy()) {
			kody.add(k.getIdentifier());
		}
		return kody;
	}

	private KesoidModel model() {
		final ProgressModel progress = new ProgressModel();
		progress.inject(udalost -> {});
		final KesoidModel model = new KesoidModel() {
			@Override
			public GccomNick getGccomNick() {
				return nick;
			}

			@Override
			public KesBag getVsechnyKesoidy() {
				return zobrazene;
			}

			@Override
			public ProgressModel getProgressModel() {
				final File db = zamknoutPriNacitani;
				// Zavolá se až po rozpoznání souboru, těsně před čtením.
				if (db != null && Arrays.stream(new Throwable().getStackTrace()).anyMatch(e -> "zpracujJedenFile".equals(e.getMethodName()))) {
					zamknoutPriNacitani = null;
					try {
						zamkni(db);
					} catch (final Exception e) {
						throw new IllegalStateException(e);
					}
				}
				return super.getProgressModel();
			}

			@Override
			public void fire(final Event0<?> udalost) {
				if (udalost instanceof ZamceneDatabazeEvent) {
					ohlasenaZamceni.add(((ZamceneDatabazeEvent) udalost).getJmena());
				}
			}

			@Override
			public void setNacitaneZdroje(final InformaceOZdrojich zdroje) {
				predbezneZdroje.add(zdroje);
			}

			@Override
			public void zaradGsakDatabaze(final Set<File> databaze, final Set<File> nedostupne) {}

			@Override
			public void zaradOpensakDatabaze(final Set<File> databaze, final Set<File> nedostupne) {}
			@Override
			public void zaradGeogetDatabaze(final Set<File> databaze, final Set<File> nedostupne) {}

			@Override
			public boolean maSeNacist(final KeFile soubor) {
				zpracovanychSouboru.incrementAndGet();
				return !vypnute.contains(soubor.getFile()) && super.maSeNacist(soubor);
			}
		};
		model.inject(progress);
		model.inject(new KesoidPluginManager());
		return model;
	}
}
