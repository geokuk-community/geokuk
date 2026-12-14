package cz.geokuk.util.net;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.util.zip.GZIPInputStream;

/**
 * HTTP GET with {@code If-None-Match}: downloads a file only when it changed since the version with the given ETag. The file is written to a temporary file next
 * to the target and moved into place only when complete, so readers never see a partial file.
 */
public final class ConditionalGet {

	private static final int MAX_REDIRECTS = 5;

	/** Outcome of {@link ConditionalGet#fetch}. */
	public sealed interface Result {}

	/** The server says the copy with the given ETag is still current. The target file was not touched. */
	public record NotModified() implements Result {}

	/** The target file was replaced. The ETag may be null when the server does not send one. */
	public record Downloaded(String etag) implements Result {}

	private final String userAgent;
	private final int timeoutMs;
	private final long maxBytes;

	public ConditionalGet(final String userAgent, final Duration timeout, final long maxBytes) {
		this.userAgent = userAgent;
		timeoutMs = (int) Math.min(Integer.MAX_VALUE, timeout.toMillis());
		this.maxBytes = maxBytes;
	}

	/**
	 * Downloads the resource to the target file unless it is unchanged.
	 *
	 * @param etag
	 *            ETag of the copy we have, null to download unconditionally
	 * @throws IOException
	 *             on network error, HTTP status other than 200 and 304, too large body or a redirect from https to http
	 */
	public Result fetch(final URI uri, final String etag, final Path target) throws IOException {
		final HttpURLConnection c = connect(uri, etag);
		try {
			final int code = c.getResponseCode();
			if (code == HttpURLConnection.HTTP_NOT_MODIFIED && etag != null) {
				return new NotModified();
			}
			if (code != HttpURLConnection.HTTP_OK) {
				throw new IOException("HTTP " + code + " from " + c.getURL());
			}
			final long length = c.getContentLengthLong();
			if (length > maxBytes) {
				throw new IOException("Response too large: " + length + " B from " + c.getURL());
			}
			final Path dir = target.toAbsolutePath().getParent();
			Files.createDirectories(dir);
			final Path tmp = Files.createTempFile(dir, target.getFileName().toString(), ".tmp");
			try {
				try (InputStream raw = c.getInputStream();
						InputStream in = "gzip".equalsIgnoreCase(c.getContentEncoding()) ? new GZIPInputStream(raw) : raw;
						OutputStream out = Files.newOutputStream(tmp)) {
					copy(in, out, c.getURL());
				}
				move(tmp, target);
			} finally {
				Files.deleteIfExists(tmp);
			}
			return new Downloaded(c.getHeaderField("ETag"));
		} finally {
			c.disconnect();
		}
	}

	private void copy(final InputStream in, final OutputStream out, final URL url) throws IOException {
		final byte[] buf = new byte[64 * 1024];
		long total = 0;
		for (int n; (n = in.read(buf)) > 0;) {
			total += n;
			if (total > maxBytes) {
				throw new IOException("Response too large: more than " + maxBytes + " B from " + url);
			}
			out.write(buf, 0, n);
		}
	}

	private static void move(final Path tmp, final Path target) throws IOException {
		try {
			Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
		} catch (final IOException e) {
			Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING);
		}
	}

	private HttpURLConnection connect(final URI uri, final String etag) throws IOException {
		URL url = uri.toURL();
		for (int i = 0;; i++) {
			final HttpURLConnection c = (HttpURLConnection) url.openConnection();
			c.setInstanceFollowRedirects(false);
			c.setConnectTimeout(timeoutMs);
			c.setReadTimeout(timeoutMs);
			c.setUseCaches(false);
			c.setRequestProperty("User-Agent", userAgent);
			c.setRequestProperty("Accept-Encoding", "gzip");
			if (etag != null) {
				c.setRequestProperty("If-None-Match", etag);
			}
			final int code = c.getResponseCode();
			final String location = c.getHeaderField("Location");
			if (code < 300 || code > 308 || code == HttpURLConnection.HTTP_NOT_MODIFIED || location == null) {
				return c;
			}
			c.disconnect();
			final URL next = resolve(url, location);
			if (i >= MAX_REDIRECTS) {
				throw new IOException("Too many redirects from " + uri);
			}
			if (!redirectAllowed(url, next)) {
				throw new IOException("Redirect not allowed: " + url + " -> " + next);
			}
			url = next;
		}
	}

	/** From https only to https, from http to http or https. */
	static boolean redirectAllowed(final URL from, final URL to) {
		final String p = to.getProtocol();
		return "https".equals(p) || "http".equals(p) && "http".equals(from.getProtocol());
	}

	private static URL resolve(final URL base, final String location) throws IOException {
		try {
			return base.toURI().resolve(location).toURL();
		} catch (final URISyntaxException | IllegalArgumentException e) {
			throw new IOException("Bad redirect location: " + location, e);
		}
	}
}
