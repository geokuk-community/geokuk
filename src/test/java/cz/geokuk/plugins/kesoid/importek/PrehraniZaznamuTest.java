package cz.geokuk.plugins.kesoid.importek;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.sql.*;
import java.util.*;
import java.util.concurrent.CompletableFuture;

import org.junit.*;
import org.junit.rules.TemporaryFolder;

import cz.geokuk.core.coordinates.Wgs;
import cz.geokuk.framework.Event0;
import cz.geokuk.framework.ProgressModel;
import cz.geokuk.plugins.kesoid.KesBag;
import cz.geokuk.plugins.kesoid.Kesoid;
import cz.geokuk.plugins.kesoid.genetika.Genom;
import cz.geokuk.plugins.kesoid.kind.KesoidPluginManager;
import cz.geokuk.plugins.kesoid.kind.kes.Kes;
import cz.geokuk.plugins.kesoid.mvc.*;
import cz.geokuk.plugins.kesoid.sestaveni.*;
import cz.geokuk.smoke.SyntetickaDatabazeGsaku;
import cz.geokuk.util.file.*;

/** Změněná databáze ze skupiny se čte sama, ostatní členové se přehrají z paměti a výsledek je stejný jako po plném načtení. */
public class PrehraniZaznamuTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private final Set<File> vypnute = new HashSet<>();
	private static final Zaznam ZAZNAM = new GsakWpt(new BodZdroje("PK0001", false, new Wgs(50, 14), "Parkoviště", Vyska.NEUVEDENA, null, null), "GC0001", null, null);

	private final Genom genom = new Genom();
	private final CasyDatZdroju casy = new CasyDatZdroju();
	private long hodiny = 1_600_000_000_000L;
	private File koren;
	private File gpx;
	private File geoget;
	private File gsak;
	private File opensak;
	private MultiNacitac nacitac;
	private KesBag zobrazene;
	private GccomNick nick = new GccomNick("Ja", 42);

	@Before
	public void setUp() throws Exception {
		koren = tmp.getRoot();
		gpx = new File(tmp.newFolder("gpx"), "pq.gpx");
		geoget = new File(tmp.newFolder("geoget"), "a.db3");
		gsak = new File(tmp.newFolder("gsak", "Test"), "sqlite.db3");
		opensak = new File(tmp.newFolder("opensak"), "o.db");
		try (Connection c = spojeni(geoget); Statement s = c.createStatement();
				InputStream in = PrehraniZaznamuTest.class.getResourceAsStream("/geoget-schema.sql")) {
			for (final String prikaz : new String(in.readAllBytes(), StandardCharsets.UTF_8).split(";")) {
				if (!prikaz.trim().isEmpty()) {
					s.execute(prikaz);
				}
			}
		}
		SyntetickaDatabazeGsaku.zapis(gsak, 0, 0);
		OpensakTestDb.zaloz(opensak, OpensakTestDb.verze());
		zapisGpx("GC0001", "GC0005");
		kesGeogetu("GC0001", 0);
		kesGeogetu("GC0002", 20190101);
		sql(geoget, "INSERT INTO waypoint (id, x, y, name, prefixid, wpttype) VALUES ('GC0003', 50.15, 14.45, 'Parkoviště', 'PK', 'Parking Area')");
		kesGsaku("GC0002");
		kesGsaku("GC0003");
		kesOpensaku(1, "GC0001");
		kesOpensaku(2, "GC0003");
		for (final File f : Arrays.asList(gpx, geoget, gsak, opensak)) {
			dotkniSe(f);
		}
		nacitac = new MultiNacitac(model(() -> zobrazene), casy);
	}

	@Test
	public void zmenenaDatabazeKazdehoProgramuSeCteSama() throws Exception {
		nacti();
		kesGeogetu("GC0010", 0);
		zmenenaSeCteSama(geoget);
		kesGsaku("GC0011");
		zmenenaSeCteSama(gsak);
		kesOpensaku(3, "GC0012");
		zmenenaSeCteSama(opensak);
		zapisGpx("GC0001", "GC0013");
		zmenenaSeCteSama(gpx);
	}

	/** Když změněná databáze keš smaže, ukáže se kopie z jiné databáze, která předtím duplicitu prohrála. */
	@Test
	public void poSmazaniKeseVyhrajeKopieZJineDatabaze() throws Exception {
		dotkniSe(geoget);
		nacti();
		Assert.assertEquals("a.db3", autor("GC0002"));
		sql(geoget, "DELETE FROM geocache WHERE id = 'GC0002'");
		zmenenaSeCteSama(geoget);
		Assert.assertEquals("GSAK", autor("GC0002"));
	}

	@Test
	public void nahodneZmenyDavajiStejnyVysledekJakoPlneNacteni() throws Exception {
		final long seed = Long.getLong("prehrani.seed", System.nanoTime());
		final Random r = new Random(seed);
		final StringBuilder denik = new StringBuilder("-Dprehrani.seed=" + seed);
		final File[] soubory = { geoget, gsak, opensak, gpx };
		nacti();
		for (int i = 0; i < 40; i++) {
			final int kolik = 1 + r.nextInt(2);
			for (int j = 0; j < kolik; j++) {
				final File f = soubory[r.nextInt(4)];
				final String kod = "GC000" + (1 + r.nextInt(8));
				final int op = r.nextInt(4);
				denik.append(", ").append(f.getName()).append(' ').append(op).append(' ').append(kod);
				if (op == 0) {
					if (!vypnute.remove(f)) {
						vypnute.add(f);
					}
					continue;
				}
				if (f == gpx) {
					zapisGpx(kod, "GC000" + (1 + r.nextInt(8)));
				} else if (op == 1) {
					sql(f, "DELETE FROM " + (f == geoget ? "geocache WHERE id" : f == gsak ? "Caches WHERE Code" : "caches WHERE gc_code") + " = ?", kod);
				} else if (f == geoget) {
					sql(f, "DELETE FROM geocache WHERE id = ?", kod);
					kesGeogetu(kod, r.nextBoolean() ? 0 : 20150101 + i % 28);
				} else if (f == gsak) {
					sql(f, "DELETE FROM Caches WHERE Code = ?", kod);
					kesGsaku(kod);
				} else {
					sql(f, "DELETE FROM caches WHERE gc_code = ?", kod);
					kesOpensaku(100 + i * 2 + j, kod);
				}
				dotkniSe(f);
			}
			nacti();
			// Pořadí v bagu se liší i bez přehrání, když se skupina rozpadne a její část se převezme hotová.
			Assert.assertEquals(denik.toString(), bezPoradi(otiskPlneho()), bezPoradi(otisk(nacitac, zobrazene)));
		}
	}

	@Test
	public void coSeNevejdeDoLimituSeCteZeSouboru() throws Exception {
		nacitac.zaznamyZdroju = new ZaznamyZdroju(0);
		nacti();
		kesGeogetu("GC0010", 0);
		dotkniSe(geoget);
		nacti();
		Assert.assertEquals(new HashSet<>(Arrays.asList(geoget, gsak, opensak, gpx)), nacitac.getPosledniPrectene());
		over("bez záznamů");
	}

	/** Nedostatek paměti načítání neukončí: záznamy se uvolní a načte se znovu bez nich. */
	@Test
	public void poNedostatkuPametiSeNacteBezZaznamu() throws Exception {
		final boolean[] dosla = { false };
		nacitac = new MultiNacitac(model(() -> zobrazene), new CasyDatZdroju() {
			@Override
			synchronized long casPoPrecteni(final File zdroj, final long otiskObsahu, final long casZmeny) {
				if (dosla[0]) {
					dosla[0] = false;
					throw new OutOfMemoryError("zkouška");
				}
				return super.casPoPrecteni(zdroj, otiskObsahu, casZmeny);
			}
		});
		nacti();
		kesGeogetu("GC0010", 0);
		dotkniSe(geoget);
		dosla[0] = true;
		Assert.assertNotNull(nacti());
		Assert.assertEquals(new HashSet<>(Arrays.asList(geoget, gsak, opensak, gpx)), nacitac.getPosledniPrectene());
		Assert.assertEquals(Collections.emptySet(), nacitac.zaznamyZdroju.soubory());
		Assert.assertNotNull(autor("GC0010"));

		kesGeogetu("GC0011", 0);
		dotkniSe(geoget);
		dosla[0] = true;
		Assert.assertThrows("bez záznamů už není co uvolnit", OutOfMemoryError.class, this::nacti);
	}

	/** Záznamy, které JVM uvolnila kvůli nedostatku paměti, se přečtou ze souboru a dál se zase pamatují. */
	@Test
	public void uvolneneZaznamySeCtouZeSouboru() throws Exception {
		nacti();
		nacitac.zaznamyZdroju.zdroje.get(gsak).zaznamy.clear();
		kesGeogetu("GC0010", 0);
		dotkniSe(geoget);
		nacti();
		Assert.assertEquals(new HashSet<>(Arrays.asList(geoget, gsak)), nacitac.getPosledniPrectene());
		over("po uvolnění záznamů");
		kesGeogetu("GC0011", 0);
		zmenenaSeCteSama(geoget);
	}

	/** Pravidelná kontrola beze změny souborů vrátí do limitu místo po uvolněných záznamech. */
	@Test
	public void kontrolaBezeZmenyOdebereUvolneneZaznamy() throws Exception {
		nacti();
		nacitac.zaznamyZdroju.zdroje.get(gsak).zaznamy.clear();
		Assert.assertNull(nacitac.nacti(null, genom));
		Assert.assertEquals(new HashSet<>(Arrays.asList(geoget, opensak, gpx)), nacitac.zaznamyZdroju.soubory());
	}

	/** Zamčená databáze se nepřehraje, zámek se musí ohlásit. */
	@Test
	public void zamcenaDatabazeSeNeprehraje() throws Exception {
		nacti();
		kesGeogetu("GC0010", 0);
		dotkniSe(geoget);
		try (Connection c = spojeni(gsak); Statement s = c.createStatement()) {
			s.execute("BEGIN EXCLUSIVE");
			nacti();
			Assert.assertTrue(nacitac.jeZamcena(gsak));
			s.execute("ROLLBACK");
		}
		nacti();
		Assert.assertFalse(nacitac.jeZamcena(gsak));
		over("po uvolnění zámku");
	}

	/** Nick mění vztah ke keším, záznamy ze starého nastavení se nepoužijí. */
	@Test
	public void poZmeneNickuSeCteVse() throws Exception {
		nacti();
		nick = new GccomNick("Jiny", 43);
		nacti();
		Assert.assertEquals(new HashSet<>(Arrays.asList(geoget, gsak, opensak, gpx)), nacitac.getPosledniPrectene());
	}

	/** Den nálezu z logu v GPX zůstane keši i po změně databáze, kdy se GPX nečte. */
	@Test
	public void datumNalezuZLoguPoZmeneDatabaze() throws Exception {
		final String log = "<groundspeak:logs><groundspeak:log id=\"1\"><groundspeak:date>2020-05-06T19:00:00Z</groundspeak:date><groundspeak:type>Found it</groundspeak:type>"
				+ "<groundspeak:finder id=\"42\">Ja</groundspeak:finder></groundspeak:log></groundspeak:logs>";
		final String nalezena = ImportKesiTest.kes("GC0005", "Geocache Found", "Traditional Cache", "GPX", 1, true, false, "2", "");
		Files.writeString(gpx.toPath(), ImportKesiTest.gpx(kesGpx("GC0001"), nalezena.replace("</groundspeak:cache>", log + "</groundspeak:cache>")));
		dotkniSe(gpx);
		nacti();
		Assert.assertEquals("2020-05-06", ((Kes) kesoid("GC0005")).getFountTime());
		kesGeogetu("GC0010", 0);
		zmenenaSeCteSama(geoget);
		Assert.assertEquals("2020-05-06", ((Kes) kesoid("GC0005")).getFountTime());
	}

	/** Záznamy drží jen skupina, ve které se mají po změně databáze komu přehrát. */
	@Test
	public void pamatujiSeJenZaznamySkupinySDatabazi() throws Exception {
		final File samotny = new File(gpx.getParentFile(), "samotny.gpx");
		Files.write(samotny.toPath(), ImportKesiTest.gpx(kesGpx("GC0100")).getBytes(StandardCharsets.UTF_8));
		nacti();
		Assert.assertEquals(new HashSet<>(Arrays.asList(geoget, gsak, opensak, gpx)), nacitac.zaznamyZdroju.soubory());
		vypnute.addAll(Arrays.asList(geoget, gsak, opensak));
		nacti();
		Assert.assertEquals(Collections.emptySet(), nacitac.zaznamyZdroju.soubory());
	}

	/** Samotná databáze se po své změně čte sama a skupinu jen z GPX žádná databáze nezmění, jejich záznamy by jen zabíraly paměť. */
	@Test
	public void samotnaDatabazeASkupinaGpxSeNepamatuji() throws Exception {
		sql(opensak, "DELETE FROM caches");
		kesOpensaku(1, "GC0200");
		final File druhy = new File(gpx.getParentFile(), "druhy.gpx");
		zapisGpx("GC0100", "GC0101");
		Files.write(druhy.toPath(), ImportKesiTest.gpx(kesGpx("GC0101")).getBytes(StandardCharsets.UTF_8));
		nacti();
		Assert.assertEquals(new HashSet<>(Arrays.asList(geoget, gsak)), nacitac.zaznamyZdroju.soubory());
		dotkniSe(opensak);
		Assert.assertNull("obsah se nezměnil", nacti());
		Assert.assertEquals(Collections.singleton(opensak), nacitac.getPosledniPrectene());
		Assert.assertEquals(new HashSet<>(Arrays.asList(geoget, gsak)), nacitac.zaznamyZdroju.soubory());
	}

	/** Skupina, kterou načtení převzalo celou, si záznamy nechá pro svou příští změnu. */
	@Test
	public void prevzataSkupinaSeDalPamatuje() throws Exception {
		sql(geoget, "DELETE FROM geocache WHERE id = 'GC0001'");
		sql(opensak, "DELETE FROM caches WHERE gc_code = 'GC0003'");
		nacti();
		kesGeogetu("GC0010", 0);
		zmenenaSeCteSama(geoget);
		Assert.assertEquals(new HashSet<>(Arrays.asList(geoget, gsak, opensak, gpx)), nacitac.zaznamyZdroju.soubory());
		kesOpensaku(3, "GC0012");
		dotkniSe(opensak);
		nacti();
		Assert.assertEquals(Collections.singleton(opensak), nacitac.getPosledniPrectene());
		Assert.assertEquals("pořadí není dané, první skupina se převzala hotová", bezPoradi(otiskPlneho()), bezPoradi(otisk(nacitac, zobrazene)));
	}

	/** Databáze přečtená znovu beze změny obsahu se po změně jiné ze skupiny přehraje z paměti. */
	@Test
	public void databazeBezZmenyObsahuSeDalPamatuje() throws Exception {
		nacti();
		dotkniSe(geoget);
		Assert.assertNull("obsah se nezměnil", nacti());
		Assert.assertEquals(new HashSet<>(Arrays.asList(geoget, gsak, opensak, gpx)), nacitac.zaznamyZdroju.soubory());
		kesGsaku("GC0011");
		zmenenaSeCteSama(gsak);
	}

	/** Vygenerované jméno platí jen pro jedno načtení, přehraný bod by se srazil s bodem jiného zdroje. */
	@Test
	public void zdrojSBezejmennymBodemSeNeprehraje() throws Exception {
		final File druhy = new File(gpx.getParentFile(), "druhy.gpx");
		for (final File f : Arrays.asList(gpx, druhy)) {
			Files.write(f.toPath(), ImportKesiTest.gpx(kesGpx("GC0001"), "<wpt lat=\"50.3\" lon=\"14.3\"><sym>Waypoint</sym></wpt>\n").getBytes(StandardCharsets.UTF_8));
			dotkniSe(f);
		}
		nacti();
		dotkniSe(gpx);
		nacti();
		over("po změně GPX s bezejmenným bodem");
		Assert.assertTrue(nacitac.getPosledniPrectene().contains(druhy));
	}

	/** Zdroj, který se nepřečetl celý, se po změně jiné databáze čte znovu, jinak by se jeho chyba ztratila. */
	@Test
	public void zdrojSChybouSeNeprehraje() throws Exception {
		zapisGpx("GC0001", "GC0005");
		final String cely = Files.readString(gpx.toPath());
		Files.writeString(gpx.toPath(), cely.substring(0, cely.lastIndexOf("</gpx>")) + "<wpt lat=\"50");
		dotkniSe(gpx);
		nacti();
		Assert.assertFalse(nacitac.zaznamyZdroju.soubory().contains(gpx));
		kesGeogetu("GC0010", 0);
		dotkniSe(geoget);
		nacti();
		Assert.assertEquals(new HashSet<>(Arrays.asList(geoget, gpx)), nacitac.getPosledniPrectene());
	}

	/** Limit platí pro všechny zdroje dohromady a změna zdroje uvolní, co zabíral. */
	@Test
	public void limitPlatiProSoucetZdroju() {
		final ZaznamyZdroju zaznamy = new ZaznamyZdroju(bajtu(5));
		zapamatuj(zaznamy, geoget, 3);
		zapamatuj(zaznamy, gsak, 3);
		Assert.assertEquals(Collections.singleton(geoget), zaznamy.soubory());
		zapamatuj(zaznamy, opensak, 2);
		Assert.assertEquals(new HashSet<>(Arrays.asList(geoget, opensak)), zaznamy.soubory());
		zapamatuj(zaznamy, geoget, 1);
		zapamatuj(zaznamy, gsak, 2);
		Assert.assertEquals(new HashSet<>(Arrays.asList(geoget, gsak, opensak)), zaznamy.soubory());
	}

	/** Záznamy uvolněné až během načítání přestanou zabírat místo v limitu, jakmile se na ně sáhne. */
	@Test
	public void uvolneneZaznamyPriCteniVratiMistoVLimitu() {
		final ZaznamyZdroju zaznamy = new ZaznamyZdroju(bajtu(3));
		zapamatuj(zaznamy, geoget, 2);
		zaznamy.zdroje.get(geoget).zaznamy.clear();
		Assert.assertNull(zaznamy.get(geoget, ""));
		zapamatuj(zaznamy, gsak, 3);
		Assert.assertEquals(Collections.singleton(gsak), zaznamy.soubory());
	}

	@Test
	public void zruseneNacitaniPrehravaniUkonci() throws Exception {
		final KesoidImportBuilder builder = new KesoidImportBuilder(genom, nick, new ProgressModel(), new KesoidPluginManager());
		builder.init();
		final KeFile zdroj = new KeFile(new FileAndTime(gpx, 0), new Root(gpx.getParentFile(), MultiNacitac.FILE_NAME_REGEX_GEOKUK_DIR));
		final CompletableFuture<Void> zrusene = new CompletableFuture<>();
		zrusene.cancel(true);
		// Přidání záznamu by na null skončilo výjimkou.
		builder.prehraj(zdroj, Collections.singletonList(null), zrusene);
		Assert.assertThrows(NullPointerException.class, () -> builder.prehraj(zdroj, Collections.singletonList(null), new CompletableFuture<>()));
	}

	private static void zapamatuj(final ZaznamyZdroju zaznamy, final File soubor, final int pocet) {
		final ZaznamyZdroju.Sber sber = zaznamy.sbirej(soubor, "");
		for (int i = 0; i < pocet; i++) {
			sber.pridej(ZAZNAM);
		}
		sber.hotovo();
	}

	private static long bajtu(final int pocet) {
		final ZabaleneZaznamy.Zapis zapis = new ZabaleneZaznamy.Zapis();
		for (int i = 0; i < pocet; i++) {
			zapis.pridej(ZAZNAM);
		}
		return zapis.bajtu();
	}

	private void zmenenaSeCteSama(final File zmeneny) throws Exception {
		dotkniSe(zmeneny);
		Assert.assertNotNull(nacti());
		Assert.assertEquals(Collections.singleton(zmeneny), nacitac.getPosledniPrectene());
		Assert.assertEquals("změněný zdroj se čte jednou", 1, nacitac.getPosledniPocetCteni());
		over("po změně " + zmeneny.getName());
	}

	private KesBag nacti() throws Exception {
		final KesBag bag = nacti(nacitac);
		if (bag != null) {
			zobrazene = bag;
		}
		return bag;
	}

	private KesBag nacti(final MultiNacitac n) throws Exception {
		n.setRootDirs(true, gpx.getParentFile(), geoget.getParentFile(), gsak.getParentFile().getParentFile(), opensak.getParentFile(), Collections.<File> emptySet());
		return n.nacti(null, genom);
	}

	/** Úplný otisk zobrazených keší je stejný, jako když vše načte nový načítač. */
	private void over(final String kde) throws Exception {
		Assert.assertEquals(kde, otiskPlneho(), otisk(nacitac, zobrazene));
	}

	private String otiskPlneho() throws Exception {
		final MultiNacitac cisty = new MultiNacitac(model(() -> null), casy);
		return otisk(cisty, nacti(cisty));
	}

	private static String bezPoradi(final String otisk) {
		return otisk.substring(0, otisk.indexOf("--- pořadí waypointů v bagu"));
	}

	/** Otisk bez řádků o tom, co se četlo. */
	private String otisk(final MultiNacitac n, final KesBag bag) {
		final OtiskNacteni otisk = new OtiskNacteni(koren);
		otisk.zapis("", n, bag, bag);
		final String text = otisk.text();
		return text.substring(text.indexOf("\n--- "));
	}

	private String autor(final String kod) {
		final Kesoid k = kesoid(kod);
		return k == null ? null : k.getAuthor();
	}

	private Kesoid kesoid(final String kod) {
		for (final Kesoid k : zobrazene.getKesoidy()) {
			if (k.getIdentifier().equals(kod)) {
				return k;
			}
		}
		return null;
	}

	private void dotkniSe(final File f) {
		hodiny += 10_000;
		Assert.assertTrue(f.setLastModified(hodiny));
	}

	private static Connection spojeni(final File db) throws SQLException {
		return DriverManager.getConnection("jdbc:sqlite:" + db);
	}

	private static void sql(final File db, final String prikaz, final Object... hodnoty) throws SQLException {
		try (Connection c = spojeni(db); PreparedStatement ps = c.prepareStatement(prikaz)) {
			for (int i = 0; i < hodnoty.length; i++) {
				ps.setObject(i + 1, hodnoty[i]);
			}
			ps.executeUpdate();
		}
	}

	private void kesGeogetu(final String kod, final int nalezeno) throws SQLException {
		sql(geoget, "INSERT INTO geocache (id, x, y, name, author, cachetype, cachesize, difficulty, terrain, cachestatus, dthidden, dtfound, country, state, gs_ownerid)"
				+ " VALUES (?, 50.1, 14.4, 'Keš', 'a.db3', 'Traditional Cache', 'Regular', '2', '3', 0, 20200101, ?, 'Czech Republic', 'Praha', '1')", kod, nalezeno);
	}

	private void kesGsaku(final String kod) throws SQLException {
		sql(gsak, "INSERT INTO Caches VALUES (?, 'Keš', 'GSAK', 0, 'T', 'Small', 'Brno', 'Czech Republic', '2.5', '', 50.2, 14.2, 9, 'GSAK', '2012-05-07', 'Jihomoravsky kraj', 0,"
				+ " '1.5', 0, 0, 250, 3)", kod);
	}

	private void kesOpensaku(final int id, final String kod) throws SQLException {
		OpensakTestDb.vlozKes(opensak, id, kod, "Multi-cache", 50.3, 14.3);
	}

	private void zapisGpx(final String... kody) throws IOException {
		final String[] wpts = new String[kody.length];
		for (int i = 0; i < kody.length; i++) {
			wpts[i] = kesGpx(kody[i]);
		}
		Files.write(gpx.toPath(), ImportKesiTest.gpx(wpts).getBytes(StandardCharsets.UTF_8));
	}

	private static String kesGpx(final String kod) {
		return ImportKesiTest.kes(kod, "Geocache", "Traditional Cache", "GPX", 1, true, false, "2", "");
	}

	private KesoidModel model(final java.util.function.Supplier<KesBag> zobrazeno) {
		final ProgressModel progress = new ProgressModel();
		progress.inject(udalost -> {});
		final KesoidModel model = new KesoidModel() {
			private Set<String> ulozene = new LinkedHashSet<>();

			@Override
			public GccomNick getGccomNick() {
				return nick;
			}

			@Override
			public GsakParametryNacitani getGsakParametryNacitani() {
				return new GsakParametryNacitani();
			}

			@Override
			public KesBag getVsechnyKesoidy() {
				return zobrazeno.get();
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
			public boolean jeZdrojZapnut(final File zdroj) {
				return !vypnute.contains(zdroj);
			}

			@Override
			public boolean maSeNacist(final File zdroj) {
				return !vypnute.contains(zdroj);
			}

			@Override
			public boolean maSeNacist(final KeFile zdroj) {
				return maSeNacist(zdroj.getFile());
			}

			@Override
			public synchronized Set<String> getCasyDatZdroju() {
				return ulozene;
			}

			@Override
			public synchronized void setCasyDatZdroju(final Set<String> zaznamy) {
				ulozene = new LinkedHashSet<>(zaznamy);
			}
		};
		model.inject(progress);
		model.inject(new KesoidPluginManager());
		return model;
	}
}
