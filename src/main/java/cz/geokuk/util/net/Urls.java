package cz.geokuk.util.net;

import java.net.*;

/**
 * Vytváří {@link URL} bez konstruktorů, které jsou od Javy 20 zastaralé. Na rozdíl od {@link URI} přijme i adresy, které přijímal {@code new URL(String)}
 * (mezery, složené závorky, osamocené procento…): znaky, které v URI být nesmějí, nejdřív zakóduje procentem.
 */
public final class Urls {

	private static final String HEX = "0123456789ABCDEF";

	/** Znaky, které {@code new URL(String)} přijal, ale v URI nesmějí být nikde. */
	private static final String ILLEGAL = " \"<>\\^`{|}";

	private Urls() {}

	/** Náhrada za {@code new URL(spec)}. */
	public static URL of(final String spec) throws MalformedURLException {
		if (spec == null) {
			throw new MalformedURLException("null");
		}
		try {
			return toUrl(new URI(encodeIllegal(spec)), spec);
		} catch (final URISyntaxException e) {
			throw malformed(spec, e);
		}
	}

	/** Náhrada za {@code new URL(context, spec)}, například pro hlavičku {@code Location} při přesměrování. */
	public static URL of(final URL context, final String spec) throws MalformedURLException {
		if (spec == null) {
			throw new MalformedURLException("null");
		}
		try {
			final URI relative = new URI(encodeIllegal(spec));
			if (relative.isAbsolute()) {
				return toUrl(relative, spec);
			}
			URI base = context.toURI();
			if (base.getRawAuthority() != null && (base.getRawPath() == null || base.getRawPath().isEmpty())) {
				// URI.resolve by s prázdnou cestou základu přilepil relativní cestu rovnou k serveru.
				base = new URI(base.getScheme() + "://" + base.getRawAuthority() + "/");
			}
			return toUrl(base.resolve(relative), spec);
		} catch (final URISyntaxException e) {
			throw malformed(spec, e);
		}
	}

	private static URL toUrl(final URI uri, final String spec) throws MalformedURLException {
		if (!uri.isAbsolute()) {
			throw new MalformedURLException("no protocol: " + spec);
		}
		try {
			return uri.toURL();
		} catch (final IllegalArgumentException e) {
			throw malformed(spec, e);
		}
	}

	private static MalformedURLException malformed(final String spec, final Exception cause) {
		final MalformedURLException e = new MalformedURLException(cause.getMessage() + ": " + spec);
		e.initCause(cause);
		return e;
	}

	/**
	 * Zakóduje procentem znaky, které v URI nesmějí být: mezery a řídicí znaky, {@code "<>\^`{|}}, procento, za kterým nejsou dvě šestnáctkové číslice, každý
	 * {@code #} kromě prvního a hranaté závorky za adresou serveru. Ostatní znaky, i ne-ASCII, nechá být.
	 */
	static String encodeIllegal(final String spec) {
		final int pathStart = pathStart(spec);
		StringBuilder sb = null;
		boolean inFragment = false;
		for (int i = 0; i < spec.length(); i++) {
			final char c = spec.charAt(i);
			final boolean encode;
			if (c == '%') {
				encode = !(i + 2 < spec.length() && isHex(spec.charAt(i + 1)) && isHex(spec.charAt(i + 2)));
			} else if (c == '#') {
				encode = inFragment;
				inFragment = true;
			} else if (c == '[' || c == ']') {
				encode = i >= pathStart;
			} else {
				encode = c < 0x20 || c == 0x7f || ILLEGAL.indexOf(c) >= 0;
			}
			if (encode) {
				if (sb == null) {
					sb = new StringBuilder(spec.length() + 16).append(spec, 0, i);
				}
				sb.append('%').append(HEX.charAt(c >> 4 & 0xf)).append(HEX.charAt(c & 0xf));
			} else if (sb != null) {
				sb.append(c);
			}
		}
		return sb == null ? spec : sb.toString();
	}

	/** Index, kde za {@code schéma://server:port} začíná cesta. Dál už hranaté závorky (IPv6 adresa serveru) být nesmějí. */
	private static int pathStart(final String spec) {
		final int authority = spec.indexOf("://");
		if (authority < 0) {
			return 0;
		}
		for (int i = authority + 3; i < spec.length(); i++) {
			final char c = spec.charAt(i);
			if (c == '/' || c == '?' || c == '#') {
				return i;
			}
		}
		return spec.length();
	}

	private static boolean isHex(final char c) {
		return c >= '0' && c <= '9' || c >= 'a' && c <= 'f' || c >= 'A' && c <= 'F';
	}
}
