package cz.geokuk.plugins.mapy.sprava;

import static org.junit.Assert.*;

import java.io.*;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.*;
import org.junit.rules.TemporaryFolder;

import com.sun.net.httpserver.HttpServer;

import cz.geokuk.plugins.mapy.sprava.StavMapy.*;

/** Stahování mapy ze serveru, který neposílá všechny údaje, a na disk, na kterém mapu nejde nahradit. */
public class StahovacMapyKrajniPripadyTest {

	private static final String LM = "Thu, 15 Oct 2026 10:00:00 GMT";

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private HttpServer server;
	private File slozka;
	private KatalogovaMapa mapa;
	private StahovacMapy stahovac;
	private byte[] data;
	/** Server neuvede velikost. */
	private volatile boolean bezVelikosti;
	private volatile int kod = 200;
	private final AtomicInteger uvolneni = new AtomicInteger();
	private final List<String> pozadavky = new CopyOnWriteArrayList<>();

	@Before
	public void setUp() throws Exception {
		data = StahovacMapyTest.kukov();
		server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		server.createContext("/", ex -> {
			pozadavky.add(ex.getRequestMethod() + " " + ex.getRequestURI().getPath() + " " + ex.getRequestHeaders().getFirst("If-None-Match") + " "
					+ ex.getRequestHeaders().getFirst("If-Modified-Since") + " " + ex.getRequestHeaders().getFirst("Range"));
			final boolean head = "HEAD".equals(ex.getRequestMethod());
			if (kod != 200 || ex.getRequestURI().getPath().startsWith("/vypadek/")) {
				ex.sendResponseHeaders(kod == 200 ? 410 : kod, -1);
			} else {
				ex.getResponseHeaders().add("Last-Modified", LM);
				if (head) {
					if (!bezVelikosti) {
						ex.getResponseHeaders().add("Content-Length", Integer.toString(data.length));
					}
					ex.sendResponseHeaders(200, -1);
				} else {
					ex.sendResponseHeaders(200, bezVelikosti ? 0 : data.length);
					ex.getResponseBody().write(data);
				}
			}
			ex.close();
		});
		server.start();
		slozka = tmp.newFolder("offline-mapy").getAbsoluteFile();
		mapa = mapa("\"" + zaklad() + "/maps/\"");
		stahovac = new StahovacMapy("GeoKuk/test", uvolneni::incrementAndGet);
		stahovac.casovyLimitMs = 10_000;
		stahovac.pauzaPresunuMs = 1;
	}

	@After
	public void tearDown() {
		server.stop(0);
	}

	private String zaklad() {
		return "http://127.0.0.1:" + server.getAddress().getPort();
	}

	private static KatalogovaMapa mapa(final String adresy) throws IOException {
		return KatalogMap.nacti("{\"zdroj\": \"t\", \"licence\": \"l\", \"atribuce\": \"a\", \"mapy\": [" + adresy
				+ "], \"polygony\": \"https://example.org/p/\", \"polozky\": [{\"id\": \"europe/kukov\", \"nazev\": \"K\", \"velikost\": 1, \"obdelnik\": [49, 14, 51, 15]}]}", id -> null)
				.getMapy().get(0);
	}

	private StavMapy stahni() {
		return stahovac.stahni(StavMapy.novy(mapa), slozka, () -> false, s -> {});
	}

	private StavMapy zkontroluj(final StavMapy stav) {
		return stahovac.zkontroluj(stav, slozka, s -> {});
	}

	private File cil() {
		return StahovacMapy.cil(slozka, mapa);
	}

	private File cast() {
		return StahovacMapy.rozpracovany(slozka, mapa);
	}

	/** Bez velikosti by se nepoznalo, že je mapa stažená celá. */
	@Test
	public void bezVelikostiSeNestahuje() {
		bezVelikosti = true;
		final StavMapy s = stahni();
		assertEquals(Faze.CHYBA, s.getFaze());
		assertEquals("Server neuvedl velikost mapy.", s.getChyba());
		assertFalse(cil().exists());
		assertEquals(Server.NEZNAMY, zkontroluj(StavMapy.novy(mapa)).getServer());
	}

	@Test
	public void bezEtaguSeKontrolujePodleData() throws IOException {
		Files.write(cil().toPath(), data);
		StavMapy s = zkontroluj(StavMapy.novy(mapa));
		assertEquals(Server.AKTUALNI, s.getServer());
		kod = 304;
		s = zkontroluj(s);
		assertEquals("HEAD /maps/europe/kukov.map null " + LM + " null", pozadavky.get(1));
		assertEquals(Server.AKTUALNI, s.getServer());
		assertEquals(Faze.NIC, s.getFaze());
		assertEquals(data.length, s.getVelikostNaServeru());
	}

	@Test
	public void kontrolaPriChybeServeru() {
		kod = 500;
		final StavMapy s = zkontroluj(StavMapy.novy(mapa));
		assertEquals(Server.NEDOSTUPNY, s.getServer());
		assertEquals("Server odpověděl 500.", s.getChyba());
		kod = 410;
		assertEquals(Server.CHYBI, zkontroluj(StavMapy.novy(mapa)).getServer());
		assertEquals("Mapa na serveru není.", stahni().getChyba());
	}

	@Test
	public void zrusenaMapaNaZrcadleSeStahneZeZalohy() throws IOException {
		mapa = mapa("\"" + zaklad() + "/vypadek/\", \"" + zaklad() + "/maps/\"");
		final StavMapy s = stahni();
		assertEquals(s.toString(), Faze.HOTOVO, s.getFaze());
		assertTrue(pozadavky.get(0), pozadavky.get(0).startsWith("GET /vypadek/"));
		assertArrayEquals(data, Files.readAllBytes(cil().toPath()));
	}

	/** Mapu drží jiný program: stažená data zůstanou a příště se už nestahují. */
	@Test
	public void starouMapuNejdeNahradit() throws IOException {
		assertTrue(cil().mkdir());
		final File uvnitr = new File(cil(), "x");
		Files.write(uvnitr.toPath(), data);
		StavMapy s = stahni();
		assertEquals(Faze.CHYBA, s.getFaze());
		assertTrue(s.getChyba(), s.getChyba().contains("kukov.map nejde nahradit"));
		assertEquals("před každým pokusem se mapa uvolní", 5, uvolneni.get());
		assertTrue(s.isRozpracovano());
		assertArrayEquals(data, Files.readAllBytes(cast().toPath()));

		Files.delete(uvnitr.toPath());
		Files.delete(cil().toPath());
		pozadavky.clear();
		s = stahni();
		assertEquals(s.toString(), Faze.HOTOVO, s.getFaze());
		assertTrue("nic se nestahuje znovu", pozadavky.isEmpty());
		assertFalse(cast().exists());
		assertFalse(StahovacMapy.info(slozka, mapa).exists());
	}

	@Test
	public void preruseneCekaniNaPresunSkonci() throws IOException {
		assertTrue(cil().mkdir());
		Files.write(new File(cil(), "x").toPath(), data);
		Files.write(cast().toPath(), data);
		stahovac.pauzaPresunuMs = 60_000;
		Thread.currentThread().interrupt();
		assertNotNull(stahovac.presun(cast(), cil()));
		assertTrue("přerušení se předá dál", Thread.interrupted());
		assertEquals(1, uvolneni.get());
		assertTrue(cast().isFile());
	}

	@Test
	public void poskozeneUdajeORozpracovaneMapeSeZahodi() throws IOException {
		Files.write(cast().toPath(), new byte[] { 1, 2, 3 });
		for (final String udaje : new String[] { "url=" + zaklad() + "/maps/europe/kukov.map\ncelkem=abc\n", "url=\\u12\n" }) {
			Files.write(StahovacMapy.info(slozka, mapa).toPath(), udaje.getBytes(StandardCharsets.UTF_8));
			final StahovacMapy.Info info = StahovacMapy.nactiInfo(slozka, mapa);
			assertNull(info.url);
			assertEquals(-1, info.celkem);
		}
		final StavMapy s = stahni();
		assertEquals(s.toString(), Faze.HOTOVO, s.getFaze());
		assertTrue(pozadavky.get(0), pozadavky.get(0).endsWith(" null"));
		assertArrayEquals(data, Files.readAllBytes(cil().toPath()));
	}

	@Test
	public void smazaniNeexistujicihoANesmazatelneho() throws IOException {
		StahovacMapy.smaz(cast());
		final File plna = tmp.newFolder("plna");
		Files.write(new File(plna, "x").toPath(), data);
		StahovacMapy.smaz(plna);
		assertTrue(plna.isDirectory());
	}
}
