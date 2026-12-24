package cz.geokuk.util.net;

import static com.google.common.truth.Truth.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.atomic.AtomicReference;
import java.util.zip.GZIPOutputStream;

import org.junit.*;
import org.junit.rules.TemporaryFolder;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

public class ConditionalGetTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private HttpServer server;
	private final AtomicReference<String> posledniIfNoneMatch = new AtomicReference<>();
	private final AtomicReference<String> posledniUserAgent = new AtomicReference<>();

	@Before
	public void setUp() throws IOException {
		server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		server.createContext("/feed.xml", ex -> {
			zapamatuj(ex);
			if ("\"v1\"".equals(ex.getRequestHeaders().getFirst("If-None-Match"))) {
				ex.sendResponseHeaders(304, -1);
				ex.close();
				return;
			}
			ex.getResponseHeaders().add("ETag", "\"v1\"");
			odpovez(ex, 200, "<feed/>");
		});
		server.createContext("/gzip.xml", ex -> {
			zapamatuj(ex);
			final ByteArrayOutputStream bajty = new ByteArrayOutputStream();
			try (GZIPOutputStream gz = new GZIPOutputStream(bajty)) {
				gz.write("<zabaleno/>".getBytes(StandardCharsets.UTF_8));
			}
			ex.getResponseHeaders().add("Content-Encoding", "gzip");
			ex.sendResponseHeaders(200, bajty.size());
			try (OutputStream out = ex.getResponseBody()) {
				out.write(bajty.toByteArray());
			}
		});
		server.createContext("/bezdelky", ex -> {
			ex.sendResponseHeaders(200, 0);
			try (OutputStream out = ex.getResponseBody()) {
				out.write("y".repeat(1000).getBytes(StandardCharsets.UTF_8));
			}
		});
		server.createContext("/gzipvelky", ex -> {
			final ByteArrayOutputStream bajty = new ByteArrayOutputStream();
			try (GZIPOutputStream gz = new GZIPOutputStream(bajty)) {
				gz.write("z".repeat(1000).getBytes(StandardCharsets.UTF_8));
			}
			ex.getResponseHeaders().add("Content-Encoding", "gzip");
			ex.sendResponseHeaders(200, bajty.size());
			try (OutputStream out = ex.getResponseBody()) {
				out.write(bajty.toByteArray());
			}
		});
		server.createContext("/chyba", ex -> odpovez(ex, 500, "chyba"));
		server.createContext("/velky", ex -> odpovez(ex, 200, "x".repeat(1000)));
		server.createContext("/presmerovani", ex -> {
			ex.getResponseHeaders().add("Location", "/feed.xml");
			ex.sendResponseHeaders(302, -1);
			ex.close();
		});
		server.createContext("/pomaly", ex -> {
			try {
				Thread.sleep(2000);
			} catch (final InterruptedException e) {
				Thread.currentThread().interrupt();
			}
			odpovez(ex, 200, "pozde");
		});
		server.start();
	}

	@After
	public void tearDown() {
		server.stop(0);
	}

	private void zapamatuj(final HttpExchange ex) {
		posledniIfNoneMatch.set(ex.getRequestHeaders().getFirst("If-None-Match"));
		posledniUserAgent.set(ex.getRequestHeaders().getFirst("User-Agent"));
	}

	private static void odpovez(final HttpExchange ex, final int kod, final String telo) throws IOException {
		final byte[] bajty = telo.getBytes(StandardCharsets.UTF_8);
		ex.sendResponseHeaders(kod, bajty.length);
		try (OutputStream out = ex.getResponseBody()) {
			out.write(bajty);
		}
	}

	private URI uri(final String cesta) {
		return URI.create("http://127.0.0.1:" + server.getAddress().getPort() + cesta);
	}

	private static ConditionalGet get() {
		return new ConditionalGet("Test/1", Duration.ofSeconds(10), 100);
	}

	@Test
	public void stahneAVratiEtag() throws Exception {
		final Path cil = tmp.getRoot().toPath().resolve("pod/feed.xml");
		final ConditionalGet.Result r = get().fetch(uri("/feed.xml"), null, cil);
		assertThat(r).isEqualTo(new ConditionalGet.Downloaded("\"v1\"", true));
		assertThat(Files.readString(cil)).isEqualTo("<feed/>");
		assertThat(posledniIfNoneMatch.get()).isNull();
		assertThat(posledniUserAgent.get()).isEqualTo("Test/1");
		try (var soubory = Files.list(cil.getParent())) {
			assertThat(soubory.count()).isEqualTo(1);
		}
	}

	@Test
	public void nezmenenySouborSeNesahne() throws Exception {
		final Path cil = tmp.getRoot().toPath().resolve("feed.xml");
		Files.writeString(cil, "stary");
		final ConditionalGet.Result r = get().fetch(uri("/feed.xml"), "\"v1\"", cil);
		assertThat(r).isEqualTo(new ConditionalGet.NotModified());
		assertThat(posledniIfNoneMatch.get()).isEqualTo("\"v1\"");
		assertThat(Files.readString(cil)).isEqualTo("stary");
	}

	@Test
	public void rozbaliGzip() throws Exception {
		final Path cil = tmp.getRoot().toPath().resolve("gzip.xml");
		get().fetch(uri("/gzip.xml"), null, cil);
		assertThat(Files.readString(cil)).isEqualTo("<zabaleno/>");
	}

	@Test
	public void chybaServeruNechaSouborBezeZmeny() throws Exception {
		final Path cil = tmp.getRoot().toPath().resolve("feed.xml");
		Files.writeString(cil, "stary");
		Assert.assertThrows(IOException.class, () -> get().fetch(uri("/chyba"), null, cil));
		assertThat(Files.readString(cil)).isEqualTo("stary");
	}

	@Test
	public void prilisVelkaOdpoved() throws Exception {
		final Path cil = tmp.getRoot().toPath().resolve("velky");
		Assert.assertThrows(IOException.class, () -> get().fetch(uri("/velky"), null, cil));
		assertThat(Files.exists(cil)).isFalse();
		try (var soubory = Files.list(tmp.getRoot().toPath())) {
			assertThat(soubory.count()).isEqualTo(0);
		}
	}

	@Test
	public void nasledujePresmerovani() throws Exception {
		final Path cil = tmp.getRoot().toPath().resolve("feed.xml");
		get().fetch(uri("/presmerovani"), null, cil);
		assertThat(Files.readString(cil)).isEqualTo("<feed/>");
	}

	@Test
	public void casovyLimit() {
		final ConditionalGet kratky = new ConditionalGet("Test/1", Duration.ofMillis(300), 100);
		Assert.assertThrows(IOException.class, () -> kratky.fetch(uri("/pomaly"), null, tmp.getRoot().toPath().resolve("pomaly")));
	}

	@Test
	public void zHttpsNelzePresmerovatNaHttp() throws Exception {
		assertThat(ConditionalGet.redirectAllowed(URI.create("https://a.cz/x").toURL(), URI.create("http://b.cz/y").toURL())).isFalse();
		assertThat(ConditionalGet.redirectAllowed(URI.create("http://a.cz/x").toURL(), URI.create("https://b.cz/y").toURL())).isTrue();
		assertThat(ConditionalGet.redirectAllowed(URI.create("http://a.cz/x").toURL(), URI.create("http://b.cz/y").toURL())).isTrue();
		assertThat(ConditionalGet.redirectAllowed(URI.create("https://a.cz/x").toURL(), URI.create("file:/etc/passwd").toURL())).isFalse();
	}

	@Test
	public void stejnyObsahNemeniSoubor() throws Exception {
		final Path cil = tmp.getRoot().toPath().resolve("feed.xml");
		Files.writeString(cil, "<feed/>");
		final java.nio.file.attribute.FileTime cas = java.nio.file.attribute.FileTime.fromMillis(1_600_000_000_000L);
		Files.setLastModifiedTime(cil, cas);
		final ConditionalGet.Result r = get().fetch(uri("/feed.xml"), null, cil);
		assertThat(r).isEqualTo(new ConditionalGet.Downloaded("\"v1\"", false));
		assertThat(Files.getLastModifiedTime(cil)).isEqualTo(cas);
		try (var soubory = Files.list(tmp.getRoot().toPath())) {
			assertThat(soubory.count()).isEqualTo(1);
		}
	}

	@Test
	public void prilisVelkaOdpovedBezDelky() throws Exception {
		Assert.assertThrows(IOException.class, () -> get().fetch(uri("/bezdelky"), null, tmp.getRoot().toPath().resolve("b")));
		try (var soubory = Files.list(tmp.getRoot().toPath())) {
			assertThat(soubory.count()).isEqualTo(0);
		}
	}

	@Test
	public void prilisVelkyPoRozbaleni() throws Exception {
		Assert.assertThrows(IOException.class, () -> get().fetch(uri("/gzipvelky"), null, tmp.getRoot().toPath().resolve("g")));
	}

	@Test
	public void uklidiStareDocasneSoubory() throws Exception {
		final Path cil = tmp.getRoot().toPath().resolve("feed.xml");
		final Path stary = tmp.getRoot().toPath().resolve("feed.xml.123.tmp");
		Files.writeString(stary, "zbytek");
		Files.setLastModifiedTime(stary, FileTime.from(Instant.now().minus(Duration.ofHours(2))));
		get().fetch(uri("/feed.xml"), null, cil);
		assertThat(Files.exists(stary)).isFalse();
	}

	@Test
	public void cerstvyDocasnySouborJineInstanceZustane() throws Exception {
		final Path cil = tmp.getRoot().toPath().resolve("feed.xml");
		final Path cizi = tmp.getRoot().toPath().resolve("feed.xml.456.tmp");
		Files.writeString(cizi, "rozepsáno");
		get().fetch(uri("/feed.xml"), null, cil);
		assertThat(Files.exists(cizi)).isTrue();
	}

	@Test
	public void presmerovaniPosleEtagA304() throws Exception {
		final Path cil = tmp.getRoot().toPath().resolve("feed.xml");
		Files.writeString(cil, "stary");
		final ConditionalGet.Result r = get().fetch(uri("/presmerovani"), "\"v1\"", cil);
		assertThat(r).isEqualTo(new ConditionalGet.NotModified());
		assertThat(posledniIfNoneMatch.get()).isEqualTo("\"v1\"");
	}
}
