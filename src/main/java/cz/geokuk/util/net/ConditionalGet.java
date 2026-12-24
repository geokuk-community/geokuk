package cz.geokuk.util.net;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.time.Instant;
import java.util.zip.GZIPInputStream;

/**
 * HTTP GET with {@code If-None-Match}: downloads a file only when it changed since the version with the given ETag. The body goes to a temporary file next to
 * the target, which is replaced only when the download is complete and the content differs, so readers never see a partial file and an unchanged file keeps its
 * modification time.
 */
public final class ConditionalGet {

	private static final int MAX_REDIRECTS = 5;
	private static final int MOVE_ATTEMPTS = 5;
	private static final String TMP_SUFFIX = ".tmp";
	/** No download takes this long; a younger temporary file may belong to another running process. */
	private static final Duration TMP_MAX_AGE = Duration.ofHours(1);

	/** Outcome of {@link ConditionalGet#fetch}. */
	public sealed interface Result {}

	/** The server says the copy with the given ETag is still current. The target file was not touched. */
	public record NotModified() implements Result {}

	/**
	 * The server sent the resource.
	 *
	 * @param etag
	 *            ETag of the downloaded version, null when the server does not send one
	 * @param changed
	 *            the target file was replaced; false when the downloaded content equals the existing file, which was left untouched
	 */
	public record Downloaded(String etag, boolean changed) implements Result {}

	private final String userAgent;
	private final int timeoutMs;
	private final long maxBytes;

	/**
	 * @param timeout
	 *            limit for connecting, for each read and for the whole download
	 */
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
	 *             on network error, HTTP status other than 200 and 304, too large body, timeout or a redirect from https to http
	 */
	public Result fetch(final URI uri, final String etag, final Path target) throws IOException {
		final Path absolute = target.toAbsolutePath();
		final Path dir = absolute.getParent();
		final Path name = absolute.getFileName();
		if (dir == null || name == null) {
			throw new IOException("Target must be a file in a directory: " + target);
		}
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
			Files.createDirectories(dir);
			final String prefix = name.toString() + ".";
			deleteStaleTemporaries(dir, prefix);
			final Path tmp = Files.createTempFile(dir, prefix, TMP_SUFFIX);
			try {
				try (InputStream raw = c.getInputStream();
						InputStream in = "gzip".equalsIgnoreCase(c.getContentEncoding()) ? new GZIPInputStream(raw) : raw;
						OutputStream out = Files.newOutputStream(tmp)) {
					copy(in, out, c.getURL());
				}
				if (Files.isRegularFile(absolute) && Files.mismatch(tmp, absolute) == -1) {
					return new Downloaded(c.getHeaderField("ETag"), false);
				}
				move(tmp, absolute);
			} finally {
				Files.deleteIfExists(tmp);
			}
			return new Downloaded(c.getHeaderField("ETag"), true);
		} finally {
			c.disconnect();
		}
	}

	private void copy(final InputStream in, final OutputStream out, final URL url) throws IOException {
		final long deadline = System.nanoTime() + timeoutMs * 1_000_000L;
		final byte[] buf = new byte[64 * 1024];
		long total = 0;
		for (int n; (n = in.read(buf)) > 0;) {
			total += n;
			if (total > maxBytes) {
				throw new IOException("Response too large: more than " + maxBytes + " B from " + url);
			}
			if (System.nanoTime() - deadline > 0) {
				throw new IOException("Download took longer than " + timeoutMs + " ms: " + url);
			}
			out.write(buf, 0, n);
		}
	}

	/** Deletes temporary files left behind by a killed process. */
	private static void deleteStaleTemporaries(final Path dir, final String prefix) {
		try (DirectoryStream<Path> files = Files.newDirectoryStream(dir, path -> {
			final Path n = path.getFileName();
			return n != null && n.toString().startsWith(prefix) && n.toString().endsWith(TMP_SUFFIX);
		})) {
			final Instant limit = Instant.now().minus(TMP_MAX_AGE);
			for (final Path f : files) {
				try {
					if (Files.getLastModifiedTime(f).toInstant().isBefore(limit)) {
						Files.deleteIfExists(f);
					}
				} catch (final IOException e) {
					// Maybe another download in progress; it will clean up itself.
				}
			}
		} catch (final IOException e) {
			// Cleaning is best effort.
		}
	}

	/** On Windows the target cannot be replaced while someone reads it; try a few times. */
	private static void move(final Path tmp, final Path target) throws IOException {
		for (int attempt = 1;; attempt++) {
			try {
				try {
					Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
				} catch (final java.nio.file.AtomicMoveNotSupportedException e) {
					Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING);
				}
				return;
			} catch (final IOException e) {
				if (attempt >= MOVE_ATTEMPTS) {
					throw e;
				}
				try {
					Thread.sleep(200L * attempt);
				} catch (final InterruptedException ie) {
					Thread.currentThread().interrupt();
					throw e;
				}
			}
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
