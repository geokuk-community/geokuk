package cz.geokuk.plugins.mapy.kachle.podklady;

import java.awt.image.BufferedImage;
import java.io.*;
import java.net.InetSocketAddress;
import java.net.URL;
import java.nio.ByteBuffer;
import java.util.concurrent.atomic.AtomicLong;
import java.util.zip.CRC32;

import javax.imageio.ImageIO;

import org.junit.*;

import com.sun.net.httpserver.HttpServer;

import cz.geokuk.util.net.Urls;

/** Chybová odpověď a pomalý server při stahování dlaždice. */
public class KachloDownloaderChybyTest {

	private HttpServer server;

	@After
	public void tearDown() {
		if (server != null) {
			server.stop(0);
		}
	}

	@Test
	public void omezeniServeruSePozna() throws Exception {
		server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		server.createContext("/", ex -> {
			ex.getResponseHeaders().add("Retry-After", "120");
			ex.sendResponseHeaders(429, -1);
			ex.close();
		});
		server.start();
		try {
			new KachloDownloader().downloadImage(Urls.of("http://127.0.0.1:" + server.getAddress().getPort() + "/1/2/3.png"));
			Assert.fail();
		} catch (final KachloDownloader.ChybaServeru e) {
			Assert.assertEquals(429, e.getKod());
			Assert.assertTrue(e.jeOmezeni());
		}
	}

	@Test
	public void presmerovaniSeSleduje() throws Exception {
		final java.io.ByteArrayOutputStream png = new java.io.ByteArrayOutputStream();
		javax.imageio.ImageIO.write(new java.awt.image.BufferedImage(256, 256, java.awt.image.BufferedImage.TYPE_INT_RGB), "png", png);
		server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		server.createContext("/stara/", ex -> {
			ex.getResponseHeaders().add("Location", "/nova/1/2/3.png");
			ex.sendResponseHeaders(301, -1);
			ex.close();
		});
		server.createContext("/nova/", ex -> {
			ex.sendResponseHeaders(200, png.size());
			try (OutputStream out = ex.getResponseBody()) {
				png.writeTo(out);
			}
		});
		server.start();
		Assert.assertNotNull(new KachloDownloader().downloadImage(Urls.of("http://127.0.0.1:" + server.getAddress().getPort() + "/stara/1/2/3.png")).getImg());
	}

	@Test(expected = IOException.class)
	public void pomalyServerNeblokujeDonekonecna() throws Exception {
		final InputStream poBajtu = new InputStream() {
			@Override
			public int read() throws IOException {
				try {
					Thread.sleep(20);
				} catch (final InterruptedException e) {
					throw new InterruptedIOException();
				}
				return 0;
			}
		};
		try (InputStream in = new DataHoldingInputStream(poBajtu, 200, 1000)) {
			final byte[] buf = new byte[1];
			for (int i = 0; i < 1000; i++) {
				Assert.assertEquals(1, in.read(buf, 0, 1));
			}
		}
	}

	/** Server, který posílá obrázek a za ním data bez konce; vrací, kolik bajtů odeslal. */
	private AtomicLong serverBezKonce(final byte[] zacatek) throws IOException {
		final AtomicLong odeslano = new AtomicLong();
		server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		server.createContext("/", ex -> {
			ex.sendResponseHeaders(200, 0);
			final byte[] blok = new byte[64 * 1024];
			try (OutputStream out = ex.getResponseBody()) {
				out.write(zacatek);
				while (odeslano.get() < 4L * KachloDownloader.MAX_BAJTU_DLAZDICE) {
					out.write(blok);
					odeslano.addAndGet(blok.length);
				}
			} catch (final IOException e) {
				// klient spojení zavřel
			}
		});
		server.start();
		return odeslano;
	}

	private static byte[] png(final int sirka, final int vyska) throws IOException {
		final ByteArrayOutputStream png = new ByteArrayOutputStream();
		ImageIO.write(new BufferedImage(sirka, vyska, BufferedImage.TYPE_BYTE_BINARY), "png", png);
		return png.toByteArray();
	}

	@Test(timeout = 30000)
	public void prilisVelkeTeloSeNedocte() throws Exception {
		final AtomicLong odeslano = serverBezKonce(png(256, 256));
		try {
			new KachloDownloader().downloadImage(Urls.of("http://127.0.0.1:" + server.getAddress().getPort() + "/1/2/3.png"));
			Assert.fail("velké tělo se mělo odmítnout");
		} catch (final IOException e) {
			Assert.assertEquals("Dlaždice je větší než 10240 kB.", e.getMessage());
		}
		Assert.assertTrue("dočetlo se až do konce: " + odeslano, odeslano.get() < 4L * KachloDownloader.MAX_BAJTU_DLAZDICE);
	}

	@Test
	public void limitTelaPlatiIPriCteniPoBajtu() throws Exception {
		try (DataHoldingInputStream in = new DataHoldingInputStream(new ByteArrayInputStream(new byte[4]), 10_000, 3)) {
			for (int i = 0; i < 3; i++) {
				Assert.assertEquals(0, in.read());
			}
			Assert.assertThrows(IOException.class, in::read);
			Assert.assertEquals(3, in.getData().length);
		}
	}

	/** Rozměry se kontrolují jen z hlavičky: data obrázku v souboru chybí, dekódování by skončilo jinou chybou. */
	@Test
	public void obrazekSObrovskymiRozmerySeNedekoduje() throws Exception {
		final byte[] png = png(1, 1);
		final ByteBuffer hlavicka = ByteBuffer.wrap(png);
		// PNG: 8 bajtů podpis, délka a jméno IHDR, šířka na 16, výška na 20, CRC typu a dat na 29.
		hlavicka.putInt(16, 40_000).putInt(20, 40_000);
		final CRC32 crc = new CRC32();
		crc.update(png, 12, 17);
		hlavicka.putInt(29, (int) crc.getValue());
		final IOException e = Assert.assertThrows(IOException.class, () -> KachloDownloader.precti(new ByteArrayInputStream(png)));
		Assert.assertEquals("Dlaždice je příliš velká: 40000 × 40000 bodů.", e.getMessage());
	}

	@Test
	public void rozmeryNaHraniciProjdou() throws Exception {
		final int max = KachloDownloader.MAX_STRANA_DLAZDICE;
		Assert.assertEquals(max, KachloDownloader.precti(new ByteArrayInputStream(png(max, max))).getWidth(null));
		Assert.assertThrows(IOException.class, () -> KachloDownloader.precti(new ByteArrayInputStream(png(max + 1, 1))));
		Assert.assertThrows(IOException.class, () -> KachloDownloader.precti(new ByteArrayInputStream(png(1, max + 1))));
	}
}
