package cz.geokuk.util.lang;

import java.nio.charset.StandardCharsets;

/**
 * Text držený jako bajty UTF-8. Objekt {@link String} má navíc 24 bajtů hlavičky, u statisíců krátkých textů víc než jejich obsah; {@link String} se skládá až při čtení.
 */
public final class CompactText {

	private static final int RECENT = 1 << 12;
	/** Poslední texty podle otisku: stejný text použitý vícekrát po sobě je v paměti jednou. Souběh nevadí, nanejvýš vznikne kopie. */
	private static final Entry[] recent = new Entry[RECENT];

	private record Entry(String text, Object packed) {}

	private CompactText() {}

	/** Podoba k uložení; čte ji {@link #unpack}. */
	public static Object pack(final String text) {
		if (text == null) {
			return null;
		}
		final int h = text.hashCode();
		final int i = (h ^ h >>> 12) & RECENT - 1;
		final Entry last = recent[i];
		if (last != null && last.text.equals(text)) {
			return last.packed;
		}
		final byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
		// Osamocenou polovinu znaku mimo BMP UTF-8 nezachová.
		final Object packed = text.equals(new String(bytes, StandardCharsets.UTF_8)) ? bytes : text;
		recent[i] = new Entry(text, packed);
		return packed;
	}

	public static String unpack(final Object packed) {
		return packed instanceof byte[] bytes ? new String(bytes, StandardCharsets.UTF_8) : (String) packed;
	}
}
