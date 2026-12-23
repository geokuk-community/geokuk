package cz.geokuk.core.ovladani;

import static org.junit.Assert.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.awt.*;
import java.io.*;
import java.net.HttpURLConnection;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;

import javax.swing.*;

import org.junit.*;

import cz.geokuk.core.coord.*;
import cz.geokuk.core.coordinates.Wgs;
import cz.geokuk.core.program.FConst;
import cz.geokuk.plugins.kesoid.*;
import cz.geokuk.plugins.kesoid.mvc.KesoidModel;
import cz.geokuk.plugins.mapy.MapyModel;
import cz.geokuk.plugins.mapy.kachle.data.EKaType;
import cz.geokuk.util.net.Urls;

/** Příkazy dálkového ovládání popsané v README; používají je jiné programy, jejich odpovědi se nesmí změnit. */
public class DalkoveOvladaniPrikazyTest {

	private static final String HLAVNI = "Zkouška ovládání";

	private final VyrezModel vyrez = mock(VyrezModel.class);
	private final PoziceModel pozice = mock(PoziceModel.class);
	private final MapyModel mapy = mock(MapyModel.class);
	private final KesoidModel kesoidy = mock(KesoidModel.class);
	private final DalkoveOvladani ovladani = new DalkoveOvladani();
	private int port;
	private String token;
	private JFrame hlavni;
	private JDialog dialog;

	@Before
	public void setUp() throws Exception {
		when(vyrez.getMoord()).thenReturn(new Coord(14, new Wgs(50, 14).toMou(), new Dimension(400, 300), 0));
		ovladani.inject(vyrez);
		ovladani.inject(pozice);
		ovladani.inject(mapy);
		ovladani.inject(kesoidy);
		ovladani.spust(0, true);
		final Properties p = new Properties();
		try (Reader r = new InputStreamReader(new FileInputStream(DalkoveOvladani.SOUBOR), StandardCharsets.UTF_8)) {
			p.load(r);
		}
		port = Integer.parseInt(p.getProperty("port"));
		token = p.getProperty("token");
	}

	@After
	public void uklid() throws Exception {
		ovladani.zastav();
		SwingUtilities.invokeAndWait(() -> {
			if (dialog != null) {
				dialog.dispose();
			}
			if (hlavni != null) {
				hlavni.dispose();
			}
		});
	}

	/** Odpověď jako „kód tělo“. */
	private String zavolej(final String metoda, final String cesta, final boolean sTokenem) throws IOException {
		final HttpURLConnection c = (HttpURLConnection) Urls.of("http://127.0.0.1:" + port + cesta).openConnection();
		c.setRequestMethod(metoda);
		if (sTokenem) {
			c.setRequestProperty("Authorization", "Bearer " + token);
		}
		final int kod = c.getResponseCode();
		assertEquals("application/json; charset=UTF-8", c.getContentType());
		try (InputStream is = kod < 400 ? c.getInputStream() : c.getErrorStream()) {
			return kod + " " + new String(is.readAllBytes(), StandardCharsets.UTF_8);
		}
	}

	private String post(final String cesta) throws IOException {
		return zavolej("POST", cesta, false);
	}

	private static String url(final String s) throws IOException {
		return URLEncoder.encode(s, "UTF-8");
	}

	private static void obsahuje(final String odpoved, final String... casti) {
		for (final String cast : casti) {
			assertTrue(odpoved, odpoved.contains(cast));
		}
	}

	@Test
	public void stavBezTokenuMaJenVerejneUdaje() throws Exception {
		final String bezKesi = zavolej("GET", "/stav", false);
		obsahuje(bezKesi, "200 {\"verze\":\"" + FConst.VERSION + "\",\"lat\":", "\"meritko\":14", "\"podklad\":null", "\"waypointu\":-1}");
		final KesBag kesBag = mock(KesBag.class, RETURNS_DEEP_STUBS);
		when(kesBag.getWpts().size()).thenReturn(7);
		when(kesoidy.getVsechnyKesoidy()).thenReturn(kesBag);
		when(mapy.getPodklad()).thenReturn(EKaType.TURIST_M);
		obsahuje(zavolej("GET", "/stav", false), "\"podklad\":\"TURIST_M\"", "\"waypointu\":7}");
	}

	@Test
	public void stavSTokenemMaUdajeProVyvoj() throws Exception {
		obsahuje(zavolej("GET", "/stav?gc=ano", true), "\"frontyDlazdic\":", "\"pametMb\":", "\"pocitadla\":[", "\"okna\":[");
	}

	@Test
	public void poziceSMeritkem() throws Exception {
		obsahuje(post("/pozice?lat=50.08&lon=14.42"), "200 {\"verze\"");
		verify(vyrez).presunMapuNaMoustred(new Wgs(50.08, 14.42).toMou());
		verify(vyrez, never()).setMeritkoMapy(anyInt());
		post("/pozice?lat=-85&lon=180&meritko=15");
		verify(vyrez).presunMapuNaMoustred(new Wgs(-85, 180).toMou());
		verify(vyrez).setMeritkoMapy(15);
	}

	@Test
	public void vadnaPoziceMapuNepresune() throws Exception {
		assertEquals("400 {\"chyba\":\"parametr lat musí být číslo\"}", post("/pozice"));
		assertEquals("400 {\"chyba\":\"parametr lon musí být číslo\"}", post("/pozice?lat=50&lon=abc"));
		obsahuje(post("/pozice?lat=50&lon=Infinity"), "400 ", "lon musí být číslo");
		obsahuje(post("/pozice?lat=85.1&lon=14"), "400 ", "v rozsahu");
		obsahuje(post("/pozice?lat=50&lon=-180.1"), "400 ", "v rozsahu");
		verify(vyrez, never()).presunMapuNaMoustred(any());
	}

	@Test
	public void podkladPodleJmena() throws Exception {
		obsahuje(post("/podklad?jmeno=TURIST_M"), "200 ");
		verify(mapy).setPodklad(EKaType.TURIST_M);
		assertEquals("400 {\"chyba\":\"neznámý podklad NENI\"}", post("/podklad?jmeno=NENI"));
		obsahuje(post("/podklad"), "400 ");
		verify(mapy, times(1)).setPodklad(any());
	}

	@Test
	public void kesPodleOdkazu() throws Exception {
		obsahuje(post("/kes?kod=GC1&focus=ne"), "400 ", "keš GC1 není načtená");
		final Wpt wpt = mock(Wpt.class);
		final Kesoid kes = mock(Kesoid.class);
		when(kes.getIdentifier()).thenReturn("GC12345");
		when(kes.getMainWpt()).thenReturn(wpt);
		final KesBag kesBag = mock(KesBag.class);
		when(kesBag.getKesoidy()).thenReturn(Collections.singletonList(kes));
		when(kesBag.getWpts()).thenReturn(Collections.singletonList(wpt));
		when(kesoidy.getVsechnyKesoidy()).thenReturn(kesBag);
		obsahuje(post("/kes?kod=" + url("https://coord.info/GC12345") + "&focus=ne"), "200 ", "\"waypointu\":1}");
		verify(pozice).setPoziceNaObjekt(wpt);
		verify(vyrez).vystredovatNaPozici();
	}

	@Test
	public void prenacteni() throws Exception {
		assertEquals("200 {}", post("/prenacti"));
		verify(kesoidy).prenactiKese();
		obsahuje(zavolej("GET", "/prenacti", false), "400 ", "metodou POST");
		verify(kesoidy, times(1)).prenactiKese();
	}

	/** Chyba uvnitř programu nesmí ovládání shodit. */
	@Test
	public void poChybeOvladaniBeziDal() throws Exception {
		doThrow(new IllegalStateException("porucha")).doNothing().when(kesoidy).prenactiKese();
		obsahuje(post("/prenacti"), "500 ", "porucha");
		assertEquals("200 {}", post("/prenacti"));
	}

	@Test
	public void cestaPolozkyMenuBezHtml() {
		final JMenu soubor = new JMenu("Soubor");
		final JMenu servis = new JMenu("<html><b>Servis</b>");
		final JMenuItem polozka = new JMenuItem("Restart");
		soubor.add(servis);
		servis.add(polozka);
		assertEquals("Soubor > Servis > Restart", DalkoveOvladani.cesta(polozka));
	}

	private void otevriOkna(final AtomicInteger kliknuto) throws Exception {
		Assume.assumeFalse("bez displeje", GraphicsEnvironment.isHeadless());
		SwingUtilities.invokeAndWait(() -> {
			hlavni = new JFrame(HLAVNI);
			final JMenuBar lista = new JMenuBar();
			final JMenu menu = new JMenu("Zkouška");
			final JMenuItem spustit = new JMenuItem("Spustit");
			spustit.setMnemonic('S');
			spustit.setAccelerator(KeyStroke.getKeyStroke("F9"));
			spustit.addActionListener(e -> kliknuto.incrementAndGet());
			final JMenuItem zakazana = new JMenuItem("Zakázaná");
			zakazana.setEnabled(false);
			menu.add(spustit);
			menu.add(zakazana);
			menu.add(new JCheckBoxMenuItem("Volba", true));
			lista.add(menu);
			hlavni.setJMenuBar(lista);
			hlavni.setSize(300, 200);
			hlavni.setVisible(true);
			dialog = new JDialog(hlavni, "Dotaz", false);
			final JPanel obsah = new JPanel();
			final JButton ano = new JButton("Ano");
			ano.addActionListener(e -> kliknuto.addAndGet(10));
			obsah.add(new JOptionPane("Opravdu?", JOptionPane.PLAIN_MESSAGE, JOptionPane.DEFAULT_OPTION, null, new Object[] { ano }));
			dialog.setContentPane(obsah);
			dialog.pack();
			dialog.setVisible(true);
		});
	}

	@Test
	public void menuSeVypiseASpusti() throws Exception {
		final AtomicInteger kliknuto = new AtomicInteger();
		otevriOkna(kliknuto);
		obsahuje(zavolej("GET", "/menu", true), "{\"cesta\":\"Zkouška > Spustit\",\"povoleno\":true,\"zkratka\":\"pressed F9\",\"pismeno\":\"S\"}",
				"{\"cesta\":\"Zkouška > Zakázaná\",\"povoleno\":false,\"zkratka\":null,\"pismeno\":null}", "\"cesta\":\"Zkouška > Volba\"", "\"zaskrtnuto\":true");
		assertEquals("200 {\"spusteno\":\"Zkouška > Spustit\"}", zavolej("POST", "/menu?cesta=" + url("Zkouška > Spustit"), true));
		SwingUtilities.invokeAndWait(() -> {});
		assertEquals(1, kliknuto.get());
		obsahuje(zavolej("POST", "/menu?cesta=" + url("Zkouška > Zakázaná"), true), "400 ", "není povolená");
		obsahuje(zavolej("POST", "/menu?cesta=" + url("Zkouška > Jiná"), true), "400 ", "v menu není");
	}

	@Test
	public void oknaSeVypisouStisknouAZavrou() throws Exception {
		final AtomicInteger kliknuto = new AtomicInteger();
		otevriOkna(kliknuto);
		obsahuje(zavolej("GET", "/okna", true), "\"titulek\":\"" + HLAVNI + "\",\"trida\":\"JFrame\"", "\"titulek\":\"Dotaz\",\"trida\":\"JDialog\"", "\"modalni\":false", "\"text\":\"Opravdu?\"",
				"\"tlacitka\":[\"Ano\"]");
		obsahuje(zavolej("GET", "/stav", true), "\"Dotaz\"");
		assertEquals("200 {\"stisknuto\":\"Ano\"}", zavolej("POST", "/okna/tlacitko?titulek=Dotaz&text=Ano", true));
		SwingUtilities.invokeAndWait(() -> {});
		assertEquals(10, kliknuto.get());
		obsahuje(zavolej("POST", "/okna/tlacitko?titulek=Dotaz&text=Ne", true), "400 ", "není otevřené");
		assertEquals("200 {\"zavreno\":0}", zavolej("POST", "/okna/zavri?titulek=" + url("Jiné"), true));
		assertEquals("200 {\"zavreno\":1}", zavolej("POST", "/okna/zavri?titulek=Dotaz", true));
		SwingUtilities.invokeAndWait(() -> {});
		assertFalse(dialog.isShowing());
		assertTrue("hlavní okno zůstane", hlavni.isShowing());
		assertEquals("200 {\"pozadano\":true}", post("/popredi"));
	}
}
