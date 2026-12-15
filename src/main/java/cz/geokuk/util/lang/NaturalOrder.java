package cz.geokuk.util.lang;

import java.text.CollationKey;
import java.text.Collator;
import java.util.Comparator;
import java.util.Locale;

/**
 * Natural order of texts: runs of digits compare by their numeric value ("No. 2" before "No. 10"), everything else by the given {@link Collator}. Texts equal for the
 * collator are ordered by {@link String#compareTo}, so the order is total and consistent with equals. Null is not allowed, wrap with
 * {@link Comparator#nullsLast(Comparator)}.
 */
public final class NaturalOrder implements Comparator<String> {

	/** Digit runs up to this length are padded with zeros, so that the collator sees them in numeric order; longer runs stay as they are. */
	private static final int PAD = 20;

	private final Collator collator;

	public NaturalOrder(final Collator collator) {
		this.collator = (Collator) collator.clone();
	}

	/** Natural order with the collator of the given locale. */
	public static NaturalOrder of(final Locale locale) {
		return new NaturalOrder(Collator.getInstance(locale));
	}

	@Override
	public int compare(final String a, final String b) {
		final int c;
		synchronized (collator) {
			c = collator.compare(padNumbers(a), padNumbers(b));
		}
		return c != 0 ? c : a.compareTo(b);
	}

	/**
	 * Collation key of the text in this order, for sorting many texts: computed once per text, keys compare faster than texts. Texts with equal keys must be ordered
	 * by {@link String#compareTo} to get the same order as {@link #compare}.
	 */
	public CollationKey key(final String s) {
		synchronized (collator) {
			return collator.getCollationKey(padNumbers(s));
		}
	}

	/** Every run of ASCII digits left-padded with zeros to {@link #PAD} characters. */
	static String padNumbers(final String s) {
		final int n = s.length();
		final StringBuilder sb = new StringBuilder(n + PAD);
		int i = 0;
		while (i < n) {
			if (!isDigit(s.charAt(i))) {
				sb.append(s.charAt(i++));
				continue;
			}
			int end = i;
			while (end < n && isDigit(s.charAt(end))) {
				end++;
			}
			for (int k = end - i; k < PAD; k++) {
				sb.append('0');
			}
			sb.append(s, i, end);
			i = end;
		}
		return sb.toString();
	}

	private static boolean isDigit(final char c) {
		return c >= '0' && c <= '9';
	}
}
