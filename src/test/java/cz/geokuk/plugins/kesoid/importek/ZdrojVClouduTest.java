package cz.geokuk.plugins.kesoid.importek;

import static org.junit.Assert.*;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.sql.*;
import java.util.*;

import org.junit.*;
import org.junit.rules.TemporaryFolder;

import cz.geokuk.framework.Event0;
import cz.geokuk.framework.ProgressModel;
import cz.geokuk.plugins.kesoid.KesBag;
import cz.geokuk.plugins.kesoid.Kesoid;
import cz.geokuk.plugins.kesoid.genetika.Genom;
import cz.geokuk.plugins.kesoid.kind.KesoidPluginManager;
import cz.geokuk.plugins.kesoid.mvc.GccomNick;
import cz.geokuk.plugins.kesoid.mvc.KesoidModel;
import cz.geokuk.util.exception.*;

/** Zdroj, který je jen v cloudu, se stáhne na pozadí, ostatní na něj nečekají a po stažení se načte sám. */
public class ZdrojVClouduTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private final Genom genom = new Genom();
	private final Set<File> vCloudu = new HashSet<>();
	private final Set<File> vypnute = new HashSet<>();
	private final Set<File> dotazovane = new HashSet<>();
	private final Deque<Runnable> stahovani = new ArrayDeque<>();
	private final List<String> hlaseni = new ArrayList<>();
	private long ted = 1_000;
	private File slozka;
	private File slozkaGeogetu;
	private File slozkaFotek;
	private File naDisku;
	private File cloudovy;
	private MultiNacitac nacitac;
	private KesBag zobrazene;

	@Before
	public void setUp() throws Exception {
		slozka = tmp.newFolder("gpx");
		naDisku = gpx("disk.gpx", "GC0001");
		cloudovy = gpx("cloud.gpx", "GC0002");
		vCloudu.add(cloudovy);
		nacitac = new MultiNacitac(model());
		nacitac.cloud = new StahovaniZCloudu(soubory -> {
			dotazovane.addAll(soubory);
			final Set<File> vysledek = new HashSet<>(soubory);
			vysledek.retainAll(vCloudu);
			return vysledek;
		}, () -> ted, stahovani::add);
		FExceptionDumper.setExceptionDumper(new ExceptionDumper() {
			@Override
			public synchronized AExcId dump(final Throwable t, final EExceptionSeverity s, final String okolnost, final ExceptionDumperRepositorySpi r) {
				hlaseni.add(s + ": " + okolnost + ": " + t.getMessage());
				return null;
			}
		});
	}

	@After
	public void obnovDumper() {
		FExceptionDumper.setExceptionDumper(null);
	}

	private File gpx(final String jmeno, final String kod) throws Exception {
		final File f = new File(slozka, jmeno);
		Files.write(f.toPath(), ImportKesiTest.gpx(ImportKesiTest.kes(kod, "Geocache", "Traditional Cache", "Cizí", 1, true, false, "2", "")).getBytes(StandardCharsets.UTF_8));
		assertTrue(f.setLastModified(1_000_000_000_000L));
		return f;
	}

	/** Načtení po spuštění nebo změně nastavení. */
	private Set<String> nacti() throws Exception {
		nacitac.setRootDirs(true, slozka, slozkaGeogetu, null, null, null, slozkaFotek, PriponyFotek.VYCHOZI, Collections.emptySet());
		return dalsiKontrola();
	}

	/** Pravidelná kontrola změn; null, když se nic nenačetlo. */
	private Set<String> dalsiKontrola() throws Exception {
		final KesBag bag = nacitac.nacti(null, genom);
		if (bag == null) {
			return null;
		}
		zobrazene = bag;
		final Set<String> kody = new HashSet<>();
		for (final Kesoid k : bag.getKesoidy()) {
			kody.add(k.getIdentifier());
		}
		return kody;
	}

	private StavPolozky polozka(final File soubor) {
		return nacitac.getRegistr().getSnimek().getPolozky().stream().filter(p -> p.getSoubor().equals(soubor)).findFirst().get();
	}

	@Test
	public void ostatniSeNactouHnedACloudovyPoStazeni() throws Exception {
		assertEquals(Set.of("GC0001"), nacti());
		assertEquals(StavZdroje.NACTENO, polozka(naDisku).getStav());
		assertEquals(StavZdroje.STAHUJE_SE, polozka(cloudovy).getStav());
		assertEquals(StavZdroje.STAHUJE_SE, nacitac.getRegistr().getSnimek().getStavTypu(TypZdroje.GPX));
		assertEquals(1, stahovani.size());

		assertNull("dokud se stahuje, nic se nenačítá", dalsiKontrola());
		assertEquals("stahuje se jen jednou", 1, stahovani.size());

		stahovani.remove().run();
		vCloudu.clear();
		assertEquals("stažení nezmění čas souboru", Set.of("GC0001", "GC0002"), dalsiKontrola());
		assertEquals(StavZdroje.NACTENO, polozka(cloudovy).getStav());
		assertEquals(List.of(), hlaseni);
	}

	@Test
	public void kdyzSeNestahujeOhlasiToAPoStazeniNacte() throws Exception {
		nacti();
		assertTrue(cloudovy.renameTo(new File(tmp.getRoot(), "pryc")));
		stahovani.remove().run();
		assertTrue(new File(tmp.getRoot(), "pryc").renameTo(cloudovy));
		assertNull(dalsiKontrola());
		assertEquals("nezdařené stahování se zkusí znovu", 1, stahovani.size());
		assertEquals(StavZdroje.STAHUJE_SE, polozka(cloudovy).getStav());

		ted += StahovaniZCloudu.NESTAHUJE_SE_MS;
		assertEquals(Set.of("GC0001"), dalsiKontrola());
		assertEquals(StavZdroje.CHYBA, polozka(cloudovy).getStav());
		assertEquals(StahovaniZCloudu.NESTAHUJE_SE, polozka(cloudovy).getChyba());
		assertNull("ohlásí se jednou", dalsiKontrola());
		assertEquals(List.of(), hlaseni);

		vCloudu.clear();
		assertEquals(Set.of("GC0001", "GC0002"), dalsiKontrola());
		assertEquals(StavZdroje.NACTENO, polozka(cloudovy).getStav());
	}

	private File fotka(final String jmeno) throws Exception {
		final File f = new File(slozkaFotek, jmeno);
		Files.write(f.toPath(), VzorkyFotek.tiff(100));
		assertTrue(f.setLastModified(1_000_000_000_000L));
		return f;
	}

	/** Fotka jen v cloudu se nestahuje; zdroj se načte hned s fotkami na disku a ve stavu je, kolik fotek je jen v cloudu. */
	@Test
	public void zdrojSFotkouJenVClouduSeNacteBezStahovani() throws Exception {
		vCloudu.clear();
		slozkaFotek = tmp.newFolder("fotky");
		final File vCloudu1 = fotka("a.tif");
		fotka("b.tif");
		vCloudu.add(vCloudu1);
		final Set<String> nactene = nacti();
		assertEquals(3, nactene.size());
		assertTrue(nactene.stream().anyMatch(k -> k.endsWith("b.tif")));
		assertFalse(nactene.stream().anyMatch(k -> k.endsWith("a.tif")));
		assertFalse("na složku se cloudu neptá", dotazovane.contains(slozkaFotek));
		assertTrue(dotazovane.contains(vCloudu1));
		assertEquals("nic se nestahuje", 0, stahovani.size());
		assertFalse(nacitac.cloud.sleduje(slozkaFotek));
		assertEquals(StavZdroje.CAST_JEN_V_CLOUDU, polozka(slozkaFotek).getStav());
		assertEquals(MultiNacitac.popisFotekVCloudu(1), polozka(slozkaFotek).getChyba());
		assertEquals(List.of(vCloudu1), polozka(slozkaFotek).getFotkyVCloudu());
		assertEquals(List.of(), hlaseni);

		vCloudu.clear();
		fotka("c.tif");
		// Se změnou GPX se na klid ve složce fotek nečeká.
		gpx("dalsi.gpx", "GC0003");
		final Set<String> poZmene = nacti();
		assertEquals("fotka stažená mimo GeoKuk se načte s dalším čtením zdroje", 6, poZmene.size());
		assertTrue(poZmene.stream().anyMatch(k -> k.endsWith("a.tif")));
		assertEquals(StavZdroje.NACTENO, polozka(slozkaFotek).getStav());
		assertEquals(List.of(), polozka(slozkaFotek).getFotkyVCloudu());
	}

	/** Nečitelná fotka je chyba zdroje i s fotkami jen v cloudu; popis uvede obojí. */
	@Test
	public void chybaFotkyMaPrednostPredFotkamiVCloudu() throws Exception {
		vCloudu.clear();
		slozkaFotek = tmp.newFolder("fotky");
		final File a = fotka("a.tif");
		vCloudu.add(a);
		fotka("b.tif");
		final File vadna = new File(slozkaFotek, "c.cr3");
		Files.write(vadna.toPath(), Arrays.copyOf(VzorkyFotek.cr3(), 60));
		assertEquals(3, nacti().size());
		assertEquals(StavZdroje.CHYBA, polozka(slozkaFotek).getStav());
		assertEquals(MultiNacitac.popisNeprectenych(List.of("c.cr3")) + "; " + MultiNacitac.popisFotekVCloudu(1), polozka(slozkaFotek).getChyba());
		assertEquals(List.of(a), polozka(slozkaFotek).getFotkyVCloudu());
		assertEquals(0, stahovani.size());
	}

	/** Fotka z indexu se nečte, stahovat ji nemá smysl. */
	@Test
	public void fotkaZIndexuSeNestahuje() throws Exception {
		vCloudu.clear();
		slozkaFotek = tmp.newFolder("fotky");
		final File a = fotka("a.tif");
		assertEquals(3, nacti().size());
		vCloudu.add(a);
		final File b = fotka("b.tif");
		// Se změnou GPX se na klid ve složce fotek nečeká.
		gpx("dalsi.gpx", "GC0003");
		dotazovane.clear();
		assertEquals(5, nacti().size());
		assertTrue(dotazovane.contains(b));
		assertFalse(dotazovane.contains(a));
		assertEquals(0, stahovani.size());
	}

	/** Fotka jen v cloudu přibude během stahování; staré stahování ji nezná, a nesmí proto zdroj označit za přečtený. */
	@Test
	public void novaFotkaVClouduBehemStahovaniNahradiStahovani() throws Exception {
		slozkaFotek = tmp.newFolder("fotky");
		final File a = fotka("a.tif");
		final StahovaniZCloudu cloud = nacitac.cloud;
		vCloudu.add(a);
		assertEquals(Set.of(slozkaFotek), cloud.jenVCloudu(Set.of(slozkaFotek), z -> List.of(a)));
		cloud.stahni(slozkaFotek);
		assertEquals(1, stahovani.size());

		final File b = fotka("b.tif");
		vCloudu.add(b);
		assertEquals(Set.of(slozkaFotek), cloud.jenVCloudu(Set.of(slozkaFotek), z -> List.of(a, b)));
		final Runnable stare = stahovani.remove();
		stare.run();
		assertEquals("staré stahování nestáhlo novou fotku", Set.of(slozkaFotek), cloud.jenVCloudu(Set.of(slozkaFotek), z -> List.of(a, b)));

		cloud.stahni(slozkaFotek);
		assertEquals("stahuje se znovu i s novou fotkou", 1, stahovani.size());
		stahovani.remove().run();
		assertEquals(Set.of(), cloud.jenVCloudu(Set.of(slozkaFotek), z -> List.of(a, b)));
	}

	/** Fotka jen v cloudu zmizí během stahování; stahování na ni nesmí čekat. */
	@Test
	public void smazanaFotkaVClouduBehemStahovaniNahradiStahovani() throws Exception {
		slozkaFotek = tmp.newFolder("fotky");
		final File a = fotka("a.tif");
		final File b = fotka("b.tif");
		final StahovaniZCloudu cloud = nacitac.cloud;
		vCloudu.add(a);
		vCloudu.add(b);
		assertEquals(Set.of(slozkaFotek), cloud.jenVCloudu(Set.of(slozkaFotek), z -> List.of(a, b)));
		cloud.stahni(slozkaFotek);
		assertEquals(1, stahovani.size());

		assertTrue(b.delete());
		vCloudu.remove(b);
		assertEquals(Set.of(slozkaFotek), cloud.jenVCloudu(Set.of(slozkaFotek), z -> List.of(a)));
		cloud.stahni(slozkaFotek);
		assertEquals("stahování pokračuje", 1, stahovani.size());
		stahovani.remove().run();
		assertEquals("smazanou fotku přeskočí", Set.of(), cloud.jenVCloudu(Set.of(slozkaFotek), z -> List.of(a)));
	}

	/** Fotka, která existuje, ale nejde otevřít, se nepřeskočí; zdroj se nesmí považovat za stažený. */
	@Test
	public void neotevrenaFotkaStahovaniNedokonci() throws Exception {
		slozkaFotek = tmp.newFolder("fotky");
		// Adresář existuje a FileInputStream ho neotevře na žádném systému, ani pod rootem.
		final File a = new File(slozkaFotek, "a.tif");
		assertTrue(a.mkdir());
		final StahovaniZCloudu cloud = nacitac.cloud;
		vCloudu.add(a);
		assertEquals(Set.of(slozkaFotek), cloud.jenVCloudu(Set.of(slozkaFotek), z -> List.of(a)));
		cloud.stahni(slozkaFotek);
		stahovani.remove().run();
		assertEquals(Set.of(slozkaFotek), cloud.jenVCloudu(Set.of(slozkaFotek), z -> List.of(a)));
	}

	/** Stažená fotka už není jen v cloudu; běžící stahování se kvůli tomu nesmí začít znovu. */
	@Test
	public void stazenaFotkaStahovaniNerestartuje() throws Exception {
		slozkaFotek = tmp.newFolder("fotky");
		final File a = fotka("a.tif");
		final File b = fotka("b.tif");
		final StahovaniZCloudu cloud = nacitac.cloud;
		vCloudu.add(a);
		vCloudu.add(b);
		assertEquals(Set.of(slozkaFotek), cloud.jenVCloudu(Set.of(slozkaFotek), z -> List.of(a, b)));
		cloud.stahni(slozkaFotek);
		assertEquals(1, stahovani.size());

		vCloudu.remove(a);
		assertEquals(Set.of(slozkaFotek), cloud.jenVCloudu(Set.of(slozkaFotek), z -> List.of(a, b)));
		cloud.stahni(slozkaFotek);
		assertEquals("stahování se nezačne znovu", 1, stahovani.size());
		stahovani.remove().run();
		assertEquals(Set.of(), cloud.jenVCloudu(Set.of(slozkaFotek), z -> List.of(a, b)));
	}

	@Test
	public void vypnutySeNestahuje() throws Exception {
		vypnute.add(cloudovy);
		assertEquals(Set.of("GC0001"), nacti());
		assertEquals(0, stahovani.size());
		assertFalse(dotazovane.contains(cloudovy));
	}

	@Test
	public void vypnutySeAniNeotevre() throws Exception {
		vypnute.add(cloudovy);
		Assume.assumeTrue(cloudovy.setReadable(false) && !Files.isReadable(cloudovy.toPath()));
		assertEquals(Set.of("GC0001"), nacti());
		assertEquals(List.of(), hlaseni);
	}

	@Test
	public void vypnutiBehemStahovaniHoUkonci() throws Exception {
		nacti();
		vypnute.add(cloudovy);
		assertEquals(Set.of("GC0001"), nacti());
		assertFalse(nacitac.cloud.sleduje(cloudovy));
		assertNull(dalsiKontrola());
		assertEquals(1, stahovani.size());
	}

	/** Archivní úložiště nechává příznak i u souboru, který jde číst. */
	@Test
	public void precteniStaciIKdyzPriznakZustane() throws Exception {
		nacti();
		stahovani.remove().run();
		assertEquals(Set.of("GC0001", "GC0002"), dalsiKontrola());
		assertEquals(Set.of("GC0001", "GC0002"), nacti());
		assertEquals(0, stahovani.size());
	}

	@Test
	public void nactenyZdrojUvolnenyDoClouduZustaneBezStahovani() throws Exception {
		vCloudu.clear();
		assertEquals(Set.of("GC0001", "GC0002"), nacti());
		vCloudu.add(cloudovy);
		gpx("dalsi.gpx", "GC0003");
		assertEquals(Set.of("GC0001", "GC0002", "GC0003"), nacti());
		assertEquals(0, stahovani.size());
	}

	/** Zkouška zámku databázi otevírá, a tím by ji stáhla. */
	@Test
	public void uDatabazeUvolneneDoClouduSeNezkousiZamek() throws Exception {
		vCloudu.clear();
		slozkaGeogetu = tmp.newFolder("geoget");
		final File db = new File(slozkaGeogetu, "geoget.db3");
		ZamcenaDatabazeNezdrziTest.zalozGeoget(db);
		assertEquals(Set.of("GC0001", "GC0002", "GC00001"), nacti());

		vCloudu.add(db);
		gpx("dalsi.gpx", "GC0003");
		try (Connection c = DriverManager.getConnection("jdbc:sqlite:" + db); Statement s = c.createStatement()) {
			s.execute("BEGIN EXCLUSIVE");
			assertEquals(Set.of("GC0001", "GC0002", "GC0003", "GC00001"), nacti());
			s.execute("ROLLBACK");
		}
		assertEquals("databáze načtená z dřívějška se nestahuje", 0, stahovani.size());
		assertEquals(StavZdroje.NACTENO, polozka(db).getStav());
	}

	/** Zdroj vypnutý uprostřed stahování se nedočte do konce. */
	@Test
	public void rozbehnuteStahovaniPoVypnutiSkonci() throws Exception {
		final File velky = tmp.newFile("velky.gpx");
		Files.write(velky.toPath(), new byte[1 << 20]);
		final StahovaniZCloudu[] cloud = new StahovaniZCloudu[1];
		final int[] dotazuNaCas = new int[1];
		// Na čas se ptá začátek čtení a pak každá přečtená část.
		cloud[0] = new StahovaniZCloudu(HashSet::new, () -> {
			if (++dotazuNaCas[0] == 2) {
				cloud[0].jenVCloudu(Set.of());
			}
			return ted;
		}, stahovani::add);
		cloud[0].stahni(velky);
		dotazuNaCas[0] = 0;
		stahovani.remove().run();
		assertEquals("po vypnutí se už nečte", 2, dotazuNaCas[0]);
	}

	private KesoidModel model() {
		final ProgressModel progress = new ProgressModel();
		progress.inject(udalost -> {});
		final KesoidModel model = new KesoidModel() {
			@Override
			public GccomNick getGccomNick() {
				return new GccomNick("Ja", 42);
			}

			@Override
			public KesBag getVsechnyKesoidy() {
				return zobrazene;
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

			@Override
			public boolean maSeNacist(final File zdroj) {
				return !vypnute.contains(zdroj);
			}

			@Override
			public boolean maSeNacist(final cz.geokuk.util.file.KeFile zdroj) {
				return !vypnute.contains(zdroj.getFile());
			}
		};
		model.inject(progress);
		model.inject(new KesoidPluginManager());
		return model;
	}}
