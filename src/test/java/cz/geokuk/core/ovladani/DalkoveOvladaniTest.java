package cz.geokuk.core.ovladani;

import static org.junit.Assert.*;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Collections;
import java.util.Properties;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.Test;

import cz.geokuk.core.coord.PoziceModel;
import cz.geokuk.core.coord.VyrezModel;
import cz.geokuk.plugins.kesoid.KesBag;
import cz.geokuk.plugins.kesoid.Kesoid;
import cz.geokuk.plugins.kesoid.Wpt;
import cz.geokuk.plugins.kesoid.mvc.KesoidModel;
import cz.geokuk.util.net.Urls;

public class DalkoveOvladaniTest {

	@Test
	public void portZParametru() {
		assertNull(DalkoveOvladani.portZParametru(new String[] { "--reset" }));
		assertEquals(Integer.valueOf(DalkoveOvladani.VYCHOZI_PORT), DalkoveOvladani.portZParametru(new String[] { "--ovladani" }));
		assertEquals(Integer.valueOf(5000), DalkoveOvladani.portZParametru(new String[] { "--reset", "--ovladani=5000" }));
		assertNull(DalkoveOvladani.portZParametru(new String[] { "--ovladani=abc" }));
		assertNull(DalkoveOvladani.portZParametru(new String[] { "--ovladani=" }));
		assertNull(DalkoveOvladani.portZParametru(new String[] { "--ovladani=70000" }));
	}

	@Test
	public void json() {
		assertEquals("\"a\\\"b\\\\c\\nd\\u0001\"", DalkoveOvladani.json("a\"b\\c\nd\u0001"));
		assertEquals("null", DalkoveOvladani.json(null));
	}

	@Test
	public void cizihoHostaOriginASpatnyTokenOdmitne() throws Exception {
		final DalkoveOvladani ovladani = new DalkoveOvladani();
		ovladani.spust(0, true);
		try {
			final Properties p = nactiSoubor();
			final int port = Integer.parseInt(p.getProperty("port"));
			final String token = p.getProperty("token");
			final String host = "127.0.0.1:" + port;
			assertEquals("veřejná část bez tokenu", 404, zavolej(port, "/neznamy", null, host, null));
			assertEquals("vývojová část bez tokenu", 401, zavolej(port, "/menu", null, host, null));
			assertEquals(401, zavolej(port, "/neznamy", "Bearer spatny", host, null));
			assertEquals("webová stránka přes DNS rebinding", 403, zavolej(port, "/neznamy", "Bearer " + token, "zlo.example:" + port, null));
			assertEquals("webová stránka (CSRF)", 403, zavolej(port, "/neznamy", null, host, "https://zlo.example"));
			assertEquals(404, zavolej(port, "/neznamy", "Bearer " + token, host, null));
		} finally {
			ovladani.zastav();
		}
	}

	@Test
	public void bezVyvojoveCastiNeniTokenAniSoubor() throws Exception {
		Files.deleteIfExists(DalkoveOvladani.SOUBOR.toPath());
		final DalkoveOvladani ovladani = new DalkoveOvladani();
		ovladani.spust(0);
		try {
			assertFalse(DalkoveOvladani.SOUBOR.exists());
		} finally {
			ovladani.zastav();
		}
	}

	@Test
	public void souborJeJenProVlastnika() throws Exception {
		final DalkoveOvladani ovladani = new DalkoveOvladani();
		ovladani.spust(0, true);
		try {
			if (java.nio.file.FileSystems.getDefault().supportedFileAttributeViews().contains("posix")) {
				assertEquals("rw-------", java.nio.file.attribute.PosixFilePermissions.toString(java.nio.file.Files.getPosixFilePermissions(DalkoveOvladani.SOUBOR.toPath())));
			}
		} finally {
			ovladani.zastav();
		}
		assertFalse(DalkoveOvladani.SOUBOR.exists());
	}

	@Test
	public void souborDruheInstanceSeNesmaze() throws Exception {
		final DalkoveOvladani prvni = new DalkoveOvladani();
		final DalkoveOvladani druha = new DalkoveOvladani();
		prvni.spust(0, true);
		druha.spust(0, true);
		try {
			final String tokenDruhe = nactiSoubor().getProperty("token");
			prvni.zastav();
			assertEquals(tokenDruhe, nactiSoubor().getProperty("token"));
		} finally {
			prvni.zastav();
			druha.zastav();
		}
	}

	@Test
	public void neplatnaPoziceSeOdmitne() throws Exception {
		final DalkoveOvladani ovladani = new DalkoveOvladani();
		ovladani.spust(0, true);
		try {
			final Properties p = nactiSoubor();
			final HttpURLConnection c = (HttpURLConnection) Urls.of("http://127.0.0.1:" + p.getProperty("port") + "/pozice?lat=NaN&lon=0").openConnection();
			c.setRequestMethod("POST");
			c.setRequestProperty("Authorization", "Bearer " + p.getProperty("token"));
			assertEquals(400, c.getResponseCode());
		} finally {
			ovladani.zastav();
		}
	}

	@Test
	public void prikazPresGetSeOdmitne() throws Exception {
		final DalkoveOvladani ovladani = new DalkoveOvladani();
		ovladani.spust(0, true);
		try {
			final Properties p = nactiSoubor();
			final int port = Integer.parseInt(p.getProperty("port"));
			assertEquals(400, zavolej(port, "/pozice?lat=50&lon=14", "Bearer " + p.getProperty("token"), "127.0.0.1:" + port, null));
		} finally {
			ovladani.zastav();
		}
	}

	@Test
	public void vykonBezTokenuVynulovaniJenSTokenem() throws Exception {
		final DalkoveOvladani ovladani = new DalkoveOvladani();
		ovladani.spust(0, true);
		try {
			final Properties p = nactiSoubor();
			final int port = Integer.parseInt(p.getProperty("port"));
			final String host = "127.0.0.1:" + port;
			assertEquals(200, zavolej(port, "/vykon", null, host, null));
			assertEquals("vynulování jen s tokenem", 401, zavolej(port, "/vykon/vynuluj", null, host, null));
			cz.geokuk.core.napoveda.Vykon.zaznamenej(cz.geokuk.core.napoveda.Vykon.Velicina.PREKRESLENI, 5_000_000);
			final HttpURLConnection c = (HttpURLConnection) Urls.of("http://" + host + "/vykon/vynuluj").openConnection();
			c.setRequestMethod("POST");
			c.setRequestProperty("Authorization", "Bearer " + p.getProperty("token"));
			assertEquals(200, c.getResponseCode());
			assertEquals(0, cz.geokuk.core.napoveda.Vykon.souhrn(cz.geokuk.core.napoveda.Vykon.Velicina.PREKRESLENI).pocet);
		} finally {
			ovladani.zastav();
		}
	}

	private static Properties nactiSoubor() throws IOException {
		final Properties p = new Properties();
		try (Reader r = new InputStreamReader(new FileInputStream(DalkoveOvladani.SOUBOR), StandardCharsets.UTF_8)) {
			p.load(r);
		}
		return p;
	}

	private static int zavolej(final int port, final String cesta, final String autorizace, final String host, final String origin) throws IOException {
		// HttpURLConnection hlavičky Host a Origin nastavit nedovolí, pošleme je ručně.
		try (Socket s = new Socket(InetAddress.getLoopbackAddress(), port)) {
			final OutputStream os = s.getOutputStream();
			os.write(("GET " + cesta + " HTTP/1.1\r\nHost: " + host + "\r\n" + (autorizace == null ? "" : "Authorization: " + autorizace + "\r\n")
					+ (origin == null ? "" : "Origin: " + origin + "\r\n") + "Connection: close\r\n\r\n").getBytes(StandardCharsets.US_ASCII));
			os.flush();
			try (BufferedReader rdr = new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.US_ASCII))) {
				final String radek = rdr.readLine();
				try {
					return Integer.parseInt(radek.split(" ")[1]);
				} catch (final NumberFormatException e) {
					throw new AssertionError("Odpověď bez stavového kódu: " + radek, e);
				}
			}
		}
	}

	@Test
	public void obsazenyPortCeskyBezTechnickychPodrobnosti() {
		final String text = DalkoveOvladani.popisChyby(48321, new java.net.BindException("Address already in use"));
		assertTrue(text, text.startsWith("Dálkové ovládání nejde spustit."));
		assertTrue(text, text.contains("Port 48321 už používá jiný program"));
		assertFalse(text, text.contains("Address already in use"));
	}

	@Test
	public void nezapisovatelnySouborCesky() {
		final String text = DalkoveOvladani.popisChyby(0, new java.nio.file.AccessDeniedException("C:\\Program Files\\GeoKuk\\data"));
		assertEquals("Dálkové ovládání nejde spustit. Nejde zapsat soubor C:\\Program Files\\GeoKuk\\data.", text);
	}

	private static java.nio.file.Path posixSlozka(final String prava) throws IOException {
		org.junit.Assume.assumeTrue(java.nio.file.FileSystems.getDefault().supportedFileAttributeViews().contains("posix"));
		final java.nio.file.Path d = java.nio.file.Files.createTempDirectory("geokuk-ovladani");
		java.nio.file.Files.setPosixFilePermissions(d, java.nio.file.attribute.PosixFilePermissions.fromString(prava));
		return d;
	}

	@Test
	public void vlastniSlozkaProjde() throws Exception {
		DalkoveOvladani.overSlozku(posixSlozka("rwx------"));
	}

	@Test
	public void uzivatelBezJmenaVlastniSlozkuPozna() throws Exception {
		final java.nio.file.Path d = posixSlozka("rwx------");
		final String jmeno = System.getProperty("user.name");
		System.setProperty("user.name", "?");
		try {
			DalkoveOvladani.overSlozku(d);
		} finally {
			System.setProperty("user.name", jmeno);
		}
	}

	@Test
	public void slozkaBezPravaZapisuMaSrozumitelnouHlasku() throws Exception {
		final java.nio.file.Path d = posixSlozka("r-x------");
		org.junit.Assume.assumeFalse("složku smí zapisovat i vlastník (root)", java.nio.file.Files.isWritable(d));
		try {
			DalkoveOvladani.overSlozku(d);
			org.junit.Assert.fail();
		} catch (final IOException e) {
			org.junit.Assert.assertTrue(e.getMessage(), e.getMessage().contains("patří jinému uživateli"));
		}
	}

	@Test(expected = IOException.class)
	public void slozkaZapisovatelnaVsemiSeOdmitne() throws Exception {
		DalkoveOvladani.overSlozku(posixSlozka("rwxrwxrwx"));
	}

	@Test(expected = IOException.class)
	public void odkazNaSlozkuSeOdmitne() throws Exception {
		final java.nio.file.Path cil = posixSlozka("rwx------");
		final java.nio.file.Path odkaz = cil.resolveSibling(cil.getFileName() + "-odkaz");
		java.nio.file.Files.createSymbolicLink(odkaz, cil);
		DalkoveOvladani.overSlozku(odkaz);
	}

	@Test(expected = IOException.class)
	public void ciziSlozkaSeOdmitne() throws Exception {
		final java.nio.file.Path d = posixSlozka("rwx------");
		// Změnit vlastníka smí jen root.
		org.junit.Assume.assumeTrue("root".equals(System.getProperty("user.name")));
		java.nio.file.Files.setOwner(d, d.getFileSystem().getUserPrincipalLookupService().lookupPrincipalByName("nobody"));
		DalkoveOvladani.overSlozku(d);
	}

	/** Celá odpověď na GET bez tokenu: stavový řádek a tělo. */
	private static String odpoved(final int port, final String cesta, final String host) throws IOException {
		try (Socket s = new Socket(InetAddress.getLoopbackAddress(), port)) {
			s.getOutputStream().write(("GET " + cesta + " HTTP/1.1\r\nHost: " + host + "\r\nConnection: close\r\n\r\n").getBytes(StandardCharsets.US_ASCII));
			s.getOutputStream().flush();
			final ByteArrayOutputStream bos = new ByteArrayOutputStream();
			final byte[] buf = new byte[1024];
			for (int n; (n = s.getInputStream().read(buf)) > 0;) {
				bos.write(buf, 0, n);
			}
			return new String(bos.toByteArray(), StandardCharsets.UTF_8);
		}
	}

	private static Kesoid kesoid(final String identifier) {
		final Kesoid k = mock(Kesoid.class);
		when(k.getIdentifier()).thenReturn(identifier);
		return k;
	}

	@Test
	public void kesSeHledaPodleKoduOdkazuNeboTextuSKodem() {
		final Kesoid a = kesoid("GC19ACP");
		final Kesoid b = kesoid("GCBZJGC");
		final Kesoid bezPredpony = kesoid("12345");
		final java.util.List<Kesoid> data = Arrays.asList(a, b, bezPredpony);
		assertSame(a, DalkoveOvladani.najdiKesoid("GC19ACP", data));
		assertSame("velikost písmen nezáleží a okolní mezery se ořežou", a, DalkoveOvladani.najdiKesoid("  gc19acp \n", data));
		assertSame("identifikátor bez písmenné předpony se hledá jako dosud", bezPredpony, DalkoveOvladani.najdiKesoid("12345", data));
		assertSame(b, DalkoveOvladani.najdiKesoid("https://coord.info/GCBZJGC_nazev-cache", data));
		assertSame(a, DalkoveOvladani.najdiKesoid("https://www.geocaching.com/seek/cache_details.aspx?wp=GC19ACP&log=y", data));
		assertSame(b, DalkoveOvladani.najdiKesoid("Mrkni na GCBZJGC, je pěkná", data));
		assertNull(DalkoveOvladani.najdiKesoid("https://coord.info/GCZZZZZ", data));
		assertNull(DalkoveOvladani.najdiKesoid("obyčejný text", data));
		assertNull(DalkoveOvladani.najdiKesoid(null, data));
	}

	@Test
	public void kesVystredujeMapuAJenNaZadostPrenesOknoDoPopredi() {
		final Kesoid kes = kesoid("GC19ACP");
		final Wpt wpt = mock(Wpt.class);
		when(kes.getMainWpt()).thenReturn(wpt);
		final KesBag bag = mock(KesBag.class);
		when(bag.getKesoidy()).thenReturn(Arrays.asList(kes));
		final KesoidModel kesoidModel = mock(KesoidModel.class);
		when(kesoidModel.getVsechnyKesoidy()).thenReturn(bag);
		final PoziceModel pozice = mock(PoziceModel.class);
		final VyrezModel vyrez = mock(VyrezModel.class);
		final DalkoveOvladani ovladani = new DalkoveOvladani();
		ovladani.inject(kesoidModel);
		ovladani.inject(pozice);
		ovladani.inject(vyrez);
		final int[] popredi = { 0 };

		ovladani.prejdiNaKes("https://coord.info/GC19ACP_nazev", true, () -> popredi[0]++);
		verify(pozice).setPoziceNaObjekt(wpt);
		verify(vyrez).vystredovatNaPozici();
		assertEquals("na žádost se okno přenese do popředí", 1, popredi[0]);

		ovladani.prejdiNaKes("GC19ACP", false, () -> popredi[0]++);
		assertEquals("s focus=ne se okno nepřenáší", 1, popredi[0]);

		try {
			ovladani.prejdiNaKes("GCZZZZZ", true, () -> popredi[0]++);
			fail("neznámý kešoid je chyba");
		} catch (final IllegalArgumentException e) {
			assertTrue(e.getMessage().contains("GCZZZZZ"));
		}
		assertEquals("při chybě se okno nepřenáší", 1, popredi[0]);
	}

	@Test
	public void focusSeVypneHodnotouNeBezOhleduNaVelikostPismen() {
		for (final String hodnota : new String[] { "ne", "NE", "Ne", "false", "FALSE", "0", "no", "off", " ne " }) {
			assertFalse(hodnota, DalkoveOvladani.predniOkno(Collections.singletonMap("focus", hodnota)));
		}
		for (final String hodnota : new String[] { "ano", "1", "true", "" }) {
			assertTrue(hodnota, DalkoveOvladani.predniOkno(Collections.singletonMap("focus", hodnota)));
		}
		assertTrue(DalkoveOvladani.predniOkno(Collections.<String, String>emptyMap()));
	}

	@Test
	public void popredAKesVyzadujiPostABezTokenuSeNeodmitaji() throws Exception {
		final DalkoveOvladani ovladani = new DalkoveOvladani();
		ovladani.spust(0, true);
		try {
			final int port = Integer.parseInt(nactiSoubor().getProperty("port"));
			final String host = "127.0.0.1:" + port;
			assertTrue(odpoved(port, "/popredi", host).contains("metodou POST"));
			assertTrue(odpoved(port, "/kes?kod=GC19ACP", host).contains("metodou POST"));
			assertEquals("webová stránka příkaz nespustí", 403, zavolej(port, "/popredi", null, host, "https://zlo.example"));
		} finally {
			ovladani.zastav();
		}
	}
}
