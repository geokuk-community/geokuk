package cz.geokuk.plugins.kesoid.importek;

import java.io.File;
import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;
import java.util.concurrent.Future;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

import org.junit.*;
import org.junit.rules.TemporaryFolder;

import cz.geokuk.framework.Event0;
import cz.geokuk.framework.ProgressModel;
import cz.geokuk.plugins.kesoid.KesBag;
import cz.geokuk.plugins.kesoid.Kesoid;
import cz.geokuk.plugins.kesoid.Wpt;
import cz.geokuk.plugins.kesoid.genetika.Genom;
import cz.geokuk.plugins.kesoid.mvc.GccomNick;
import cz.geokuk.plugins.kesoid.mvc.KesoidModel;
import cz.geokuk.util.file.KeFile;

/**
 * Souvislosti po částečném přenačtení: ohlášení převzatých zdrojů se vrátí sestavovači a vyřeší proti celému novému bagu, takže po každém kroku je výsledek stejný jako
 * plné načtení týchž zdrojů novým načítačem. Kešoidy {@code SV…} a ohlášení dává {@link TestovaciPluginSouvislosti}.
 */
public class SouvislostiPrenacteniTest {

	private static final String SV_GC0001 = "test.souvisi SVA1 -> GC0001 [0]";

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private final Set<File> vypnute = new HashSet<>();
	private final Genom genom = new Genom();
	private final GccomNick nick = new GccomNick("Ja", 42);
	private final CasyDatZdroju casy = new CasyDatZdroju();
	private File gpx;
	private File geoget;
	private MultiNacitac nacitac;
	private KesBag zobrazene;
	private boolean pozde;
	/** Kolikrát ještě otevření zamykaného souboru selže jako ve Windows, když ho drží jiný program. */
	private int zamceno;
	private File zamykany;
	/** Časy souborů řídí test, aby pořadí zdrojů nezáviselo na rychlosti disku. */
	private long hodiny = 1_700_000_000_000L;

	@Before
	public void setUp() throws Exception {
		gpx = tmp.newFolder("gpx");
		geoget = tmp.newFolder("geoget");
		nacitac = new MultiNacitac(model(() -> zobrazene), casy);
	}

	@Test
	public void zmenaNesouvisejicihoZdrojeSouvislostPrevezme() throws Exception {
		gpx("a.gpx", sv("SVA1", "GC0001"));
		gpxKesi("b.gpx", "GC0001");
		final File c = gpxKesi("c.gpx", "GC0100");
		nacti();
		Assert.assertEquals(List.of(SV_GC0001), souvislosti());
		over("start");

		gpxKesi("c.gpx", "GC0101");
		nacti();
		Assert.assertEquals("a.gpx ani b.gpx se nečtou", Set.of(c), nacitac.getPosledniPrectene());
		Assert.assertEquals(List.of(SV_GC0001), souvislosti());
		over("změna c.gpx");
	}

	/** Ohlášení až v allDone (jako u známek) se uloží ke zdroji stejně a převezme se se skupinou. */
	@Test
	public void ohlaseniVAllDoneSePrevezme() throws Exception {
		pozde = true;
		nacitac = new MultiNacitac(model(() -> zobrazene), casy);
		gpx("a.gpx", sv("SVA1", "GC0001"));
		final File b = gpxKesi("b.gpx", "GC0001");
		nacti();
		Assert.assertEquals(List.of(SV_GC0001), souvislosti());
		over("start");
		gpxKesi("b.gpx", "GC0001", "GC0002");
		nacti();
		Assert.assertEquals(Set.of(b), nacitac.getPosledniPrectene());
		Assert.assertEquals(List.of(SV_GC0001), souvislosti());
		over("změna b.gpx");
	}

	@Test
	public void zmenaJenZdrojeDruhehoKoncePoznaBezCteniZdrojeOhlaseni() throws Exception {
		gpx("a.gpx", sv("SVA1", "GC0001"));
		final File b = gpxKesi("b.gpx", "GC0001");
		nacti();
		over("start");

		gpxKesi("b.gpx", "GC0002");
		nacti();
		Assert.assertEquals(Set.of(b), nacitac.getPosledniPrectene());
		Assert.assertEquals(List.of(), souvislosti());
		over("druhý zmizel");

		gpxKesi("b.gpx", "GC0001");
		nacti();
		Assert.assertEquals("a.gpx se nečte", Set.of(b), nacitac.getPosledniPrectene());
		Assert.assertEquals(List.of(SV_GC0001), souvislosti());
		over("druhý se vrátil");
	}

	@Test
	public void druhyPribudeVNovemZdroji() throws Exception {
		gpx("a.gpx", sv("SVA1", "GC0005"));
		gpxKesi("b.gpx", "GC0001");
		nacti();
		Assert.assertEquals(List.of(), souvislosti());
		final File d = gpxKesi("d.gpx", "GC0005");
		nacti();
		Assert.assertEquals(Set.of(d), nacitac.getPosledniPrectene());
		Assert.assertEquals(List.of("test.souvisi SVA1 -> GC0005 [0]"), souvislosti());
		over("nový zdroj s druhým koncem");
	}

	@Test
	public void vypnutiAZapnutiZdrojeDruhehoKonce() throws Exception {
		final File a = gpx("a.gpx", sv("SVA1", "GC0001"));
		final File b = gpxKesi("b.gpx", "GC0001");
		nacti();
		vypnute.add(b);
		nacti();
		Assert.assertFalse(nacitac.getPosledniPrectene().contains(a));
		Assert.assertEquals(List.of(), souvislosti());
		over("vypnutý");
		vypnute.clear();
		nacti();
		Assert.assertFalse(nacitac.getPosledniPrectene().contains(a));
		Assert.assertEquals(List.of(SV_GC0001), souvislosti());
		over("zapnutý");
	}

	@Test
	public void zdrojOhlaseniJinyNezPrvniBodStarsiZdrojOhlaseni() throws Exception {
		zdrojOhlaseniJinyNezPrvniBod(false);
	}

	@Test
	public void zdrojOhlaseniJinyNezPrvniBodNovejsiZdrojOhlaseni() throws Exception {
		zdrojOhlaseniJinyNezPrvniBod(true);
	}

	/** {@code e.gpx} ohlašuje souvislost kešoidu z {@code a.gpx}; změna {@code a.gpx} přečte i {@code e.gpx} díky vazbě, kterou plugin ohlásil při prvním process. */
	private void zdrojOhlaseniJinyNezPrvniBod(final boolean ohlaseniNovejsi) throws Exception {
		final File a = gpx("a.gpx", sv("SVA1", null));
		final File e = gpx("e.gpx", sd("SDZ9", "SVA1 GC0001:4"));
		gpxKesi("b.gpx", "GC0001");
		final File c = gpxKesi("c.gpx", "GC0100");
		nastavCasy(a, e, ohlaseniNovejsi);
		nacti();
		Assert.assertEquals(List.of("test.souvisi SVA1 -> GC0001 [4]"), souvislosti());
		over("start, ohlášení novější " + ohlaseniNovejsi);

		gpx("a.gpx", sv("SVA1", null, 50.2));
		zmenCas(a, e, ohlaseniNovejsi);
		nacti();
		Assert.assertTrue("zdroj ohlášení se čte se zdrojem prvního bodu", nacitac.getPosledniPrectene().containsAll(List.of(a, e)));
		Assert.assertEquals(List.of("test.souvisi SVA1 -> GC0001 [4]"), souvislosti());
		over("změna a.gpx, ohlášení novější " + ohlaseniNovejsi);

		gpxKesi("c.gpx", "GC0101");
		nacti();
		Assert.assertEquals("skupina a.gpx + e.gpx se převezme", Set.of(c), nacitac.getPosledniPrectene());
		Assert.assertEquals(List.of("test.souvisi SVA1 -> GC0001 [4]"), souvislosti());
		over("změna c.gpx, ohlášení novější " + ohlaseniNovejsi);
	}

	/**
	 * Dva kešoidy se stejným identifikátorem ve dvou zdrojích: druhý konec se vybere podle jména prvního waypointu, ne podle pořadí bagu, které se mezi plným a
	 * částečným načtením liší.
	 */
	@Test
	public void stejnyIdentifikatorVeDvouZdrojich() throws Exception {
		gpx("a.gpx", svId("SVB2", "X1", 50.2));
		gpx("b.gpx", svId("SVA1", "X1", 50.2));
		gpx("c.gpx", sv("SVC3", "X1"));
		nacti();
		Assert.assertEquals(List.of("test.souvisi SVC3 -> X1 [0]"), souvislosti());
		Assert.assertEquals("SVA1", zobrazene.getSouvislosti().vsechny().get(0).druhy().getFirstWpt().getName());
		over("start");
		// změna obsahu udělá zdroj nejnovějším, jeho kešoid je v bagu první
		gpx("a.gpx", svId("SVB2", "X1", 50.21));
		nacti();
		Assert.assertEquals("SVA1", zobrazene.getSouvislosti().vsechny().get(0).druhy().getFirstWpt().getName());
		over("změna a.gpx");
		gpx("b.gpx", svId("SVA1", "X1", 50.22));
		nacti();
		Assert.assertEquals("SVA1", zobrazene.getSouvislosti().vsechny().get(0).druhy().getFirstWpt().getName());
		over("změna b.gpx");
	}

	@Test
	public void zamcenyZdrojOhlaseniDvakratPoSobe() throws Exception {
		zamykejGpx();
		final File a = gpx("a.gpx", sv("SVA1", "GC0001"));
		gpxKesi("b.gpx", "GC0001");
		gpxKesi("c.gpx", "GC0100");
		nacti();
		over("start");

		zamykany = a;
		zamceno = 2;
		dotkniSe(a);
		nacti();
		Assert.assertEquals("první načtení se zamčeným", 1, zamceno);
		Assert.assertEquals(List.of(SV_GC0001), souvislosti());

		gpxKesi("c.gpx", "GC0101");
		nacti();
		Assert.assertEquals("druhé načtení se zamčeným", 0, zamceno);
		Assert.assertEquals(List.of(SV_GC0001), souvislosti());

		nacti();
		Assert.assertTrue("po uvolnění se přečte", nacitac.getPosledniPrectene().contains(a));
		Assert.assertEquals(List.of(SV_GC0001), souvislosti());
		over("po uvolnění");
	}

	@Test
	public void opakovanyBehDaSouvislostJednou() throws Exception {
		gpx("a.gpx", sv("SVA1", "GC0001"), kes("GC0001"));
		gpxKesi("b.gpx", "GC0002");
		nacti();
		// b nově obsahuje i GC0001: o překryvu se ví až po přečtení, běh se zopakuje se skupinou a.gpx
		gpxKesi("b.gpx", "GC0001", "GC0002");
		nacti();
		Assert.assertTrue("běh se opakoval: čteno " + nacitac.getPosledniPocetCteni(), nacitac.getPosledniPocetCteni() > nacitac.getPosledniPrectene().size());
		Assert.assertEquals(List.of(SV_GC0001), souvislosti());
		over("opakovaný běh");
	}

	// ---------- porovnání ----------

	private List<String> souvislosti() {
		return OtiskNacteni.souvislosti(zobrazene);
	}

	/** Porovná poslední výsledek s plným načtením stejných zdrojů novým načítačem. */
	private void over(final String kde) throws Exception {
		final KesBag[] plne = new KesBag[1];
		final MultiNacitac cisty = new MultiNacitac(model(() -> plne[0]), casy);
		cisty.setRootDirs(true, gpx, geoget, null, Collections.<File> emptySet());
		plne[0] = cisty.nacti(null, new Genom());
		Assert.assertEquals(kde, popis(plne[0]), popis(zobrazene));
	}

	private static SortedMap<String, String> popis(final KesBag bag) {
		final SortedMap<String, String> vysledek = new TreeMap<>();
		for (final Kesoid k : bag.getKesoidy()) {
			final List<String> wpty = new ArrayList<>();
			for (final Wpt w : k.getWpts()) {
				wpty.add(w.getName() + "|" + w.getNazev() + "|" + w.getWgs() + "|" + w.getSym());
			}
			Collections.sort(wpty);
			// kešoidy se stejným identifikátorem seřazené, pořadí v bagu nehraje roli
			vysledek.merge(k.getClass().getSimpleName() + ":" + k.getIdentifier(), "hlavní=" + k.getMainWpt().getName() + " autor=" + k.getAuthor() + " " + wpty,
					(x, y) -> x.compareTo(y) < 0 ? x + " || " + y : y + " || " + x);
		}
		vysledek.put("~waypointů v bagu", String.valueOf(bag.getWpts().size()));
		vysledek.put("~souvislosti", String.join("; ", OtiskNacteni.souvislosti(bag)));
		return vysledek;
	}

	// ---------- data ----------

	private KesBag nacti() throws Exception {
		nacitac.setRootDirs(true, gpx, geoget, null, Collections.<File> emptySet());
		final KesBag bag = nacitac.nacti(null, genom);
		if (bag != null) {
			zobrazene = bag;
		}
		return zobrazene;
	}

	private void dotkniSe(final File f) {
		hodiny += 10_000;
		Assert.assertTrue(f.setLastModified(hodiny));
	}

	/** Zdroj ohlášení {@code e} je novější, nebo starší než zdroj prvního bodu {@code a}; obojí nejnovější ze všech. */
	private void nastavCasy(final File a, final File e, final boolean ohlaseniNovejsi) {
		hodiny += 10_000;
		Assert.assertTrue(a.setLastModified(ohlaseniNovejsi ? hodiny : hodiny + 5_000));
		Assert.assertTrue(e.setLastModified(ohlaseniNovejsi ? hodiny + 5_000 : hodiny));
		hodiny += 5_000;
	}

	/** Po změně obsahu {@code a}: jiný čas než minule a pořadí vůči {@code e} jako předtím; {@code e} se nedotkne, aby se nečetl kvůli vlastní změně. */
	private static void zmenCas(final File a, final File e, final boolean ohlaseniNovejsi) {
		Assert.assertTrue(a.setLastModified(e.lastModified() + (ohlaseniNovejsi ? -2_000 : 7_000)));
	}

	private static String sv(final String jmeno, final String cile) {
		return sv(jmeno, cile, 50.1);
	}

	private static String sv(final String jmeno, final String cile, final double lat) {
		return "<wpt lat=\"" + lat + "\" lon=\"14.4\"><name>" + jmeno + "</name>" + (cile == null ? "" : "<cmt>" + cile + "</cmt>") + "<sym>Waypoint</sym></wpt>\n";
	}

	/** Kešoid {@code SV…} s identifikátorem jiným než jméno, bez ohlášení. */
	private static String svId(final String jmeno, final String id, final double lat) {
		return "<wpt lat=\"" + lat + "\" lon=\"14.4\"><name>" + jmeno + "</name><desc>" + id + "</desc><sym>Waypoint</sym></wpt>\n";
	}

	private static String sd(final String jmeno, final String cmt) {
		return "<wpt lat=\"50.3\" lon=\"14.4\"><name>" + jmeno + "</name><cmt>" + cmt + "</cmt><sym>Waypoint</sym></wpt>\n";
	}

	private static String kes(final String kod) {
		return ImportKesiTest.kes(kod, "Geocache", "Traditional Cache", "autor", 1, true, false, "2", "");
	}

	private File gpxKesi(final String jmeno, final String... kody) throws Exception {
		final String[] wpts = new String[kody.length];
		for (int i = 0; i < kody.length; i++) {
			wpts[i] = kes(kody[i]);
		}
		return gpx(jmeno, wpts);
	}

	private File gpx(final String jmeno, final String... wpts) throws Exception {
		final File f = new File(gpx, jmeno);
		Files.write(f.toPath(), ImportKesiTest.gpx(wpts).getBytes(StandardCharsets.UTF_8));
		dotkniSe(f);
		return f;
	}

	/** GPX čte jako {@link NacitacGpx}, ale zamykaný soubor, dokud je „zamčený“, neotevře, stejnou výjimkou jako ve Windows (vzor {@code ZamcenyGpxTest}). */
	@SuppressWarnings("unchecked")
	private void zamykejGpx() throws Exception {
		final Field f = MultiNacitac.class.getDeclaredField("nacitace");
		f.setAccessible(true);
		final List<Nacitac0> nacitace = (List<Nacitac0>) f.get(nacitac);
		nacitace.replaceAll(n -> n instanceof NacitacGpx ? new ZamykanyGpx() : n);
	}

	private class ZamykanyGpx extends Nacitac0 {
		private final NacitacGpx gpx = new NacitacGpx();

		@Override
		protected void nacti(final File file, final IImportBuilder builder, final Future<?> future, final ProgressModel p) throws IOException {
			if (zamceno > 0 && file.equals(zamykany)) {
				zamceno--;
				throw new java.io.FileNotFoundException(file + " (The process cannot access the file because it is being used by another process)");
			}
			gpx.nacti(file, builder, future, p);
		}

		@Override
		protected void nacti(final ZipFile zipFile, final ZipEntry zipEntry, final IImportBuilder builder, final Future<?> future, final ProgressModel p) throws IOException {
			gpx.nacti(zipFile, zipEntry, builder, future, p);
		}

		@Override
		boolean umiNacist(final File file) {
			return gpx.umiNacist(file);
		}

		@Override
		boolean umiNacist(final ZipEntry zipEntry) {
			return gpx.umiNacist(zipEntry);
		}
	}

	private KesoidModel model(final java.util.function.Supplier<KesBag> zobrazeno) {
		final ProgressModel progress = new ProgressModel();
		progress.inject(udalost -> {});
		final KesoidModel model = new KesoidModel() {
			@Override
			public GccomNick getGccomNick() {
				return nick;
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
			public boolean maSeNacist(final File zdroj) {
				return !vypnute.contains(zdroj);
			}

			@Override
			public boolean maSeNacist(final KeFile zdroj) {
				return maSeNacist(zdroj.getFile());
			}

			@Override
			public synchronized Set<String> getCasyDatZdroju() {
				return new LinkedHashSet<>();
			}

			@Override
			public synchronized void setCasyDatZdroju(final Set<String> zaznamy) {}
		};
		model.inject(progress);
		model.inject(new KesoidPluginManagerSTestovacimPluginem(pozde));
		return model;
	}
}
