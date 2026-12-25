package cz.geokuk.util.lang;

import java.nio.charset.StandardCharsets;

/**
 * Text držený jako bajty UTF-8; hlavička objektu {@link String} zabere u krátkých textů víc než jejich obsah.
 */
public final class CompactText {

	private static final int RECENT = 1 << 12;
	/** Poslední texty podle otisku, aby se stejný text nedržel dvakrát; souběh nanejvýš vytvoří kopii. */
	private static final Entry[] recent = new Entry[RECENT];
	/** Otisky textů v {@link #recent}; záznam se čte, jen když otisk sedí, jinak by každý nový text čekal na paměť se starým záznamem. */
	private static final int[] recentHashes = new int[RECENT];

	private record Entry(String text, Object packed) {}

	private CompactText() {}

	/** Podoba k uložení; čte ji {@link #unpack}. */
	public static Object pack(final String text) {
		if (text == null) {
			return null;
		}
		final int h = text.hashCode();
		final int i = (h ^ h >>> 12) & RECENT - 1;
		if (recentHashes[i] == h) {
			final Entry last = recent[i];
			if (last != null && last.text.equals(text)) {
				return last.packed;
			}
		}
		// Osamocenou polovinu znaku mimo BMP UTF-8 nezachová.
		final Object packed = hasLoneSurrogate(text) ? text : text.getBytes(StandardCharsets.UTF_8);
		recent[i] = new Entry(text, packed);
		recentHashes[i] = h;
		return packed;
	}

	private static boolean hasLoneSurrogate(final String text) {
		final int n = text.length();
		for (int i = 0; i < n; i++) {
			final char c = text.charAt(i);
			if (Character.isHighSurrogate(c) && i + 1 < n && Character.isLowSurrogate(text.charAt(i + 1))) {
				i++;
			} else if (Character.isSurrogate(c)) {
				return true;
			}
		}
		return false;
	}

	public static String unpack(final Object packed) {
		return packed instanceof byte[] bytes ? new String(bytes, StandardCharsets.UTF_8) : (String) packed;
	}
}
