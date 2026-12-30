package cz.geokuk.plugins.kesoid.sestaveni;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Nález bodu tak, jak je ve zdroji. Datum nálezu může být prázdné (nalezeno, datum neznámé).
 *
 * @param zapis
 *            datum nálezu ve zdroji, nikdy null
 */
public record Nalez(String zapis) {

	private static final Pattern CAS_BEZ_ZONY = Pattern.compile("^\\d{4}-\\d{2}-\\d{2}[T ](\\d{2}):(\\d{2})(?::(\\d{2}))?(?:\\.\\d+)?$");

	public Nalez {
		if (zapis == null) {
			throw new IllegalArgumentException("Zápis nálezu nesmí být null");
		}
	}

	/** Starší ze dvou nálezů podle dne; nečitelné datum prohraje, při shodě dne zůstává tento, jen bez místního času vyhraje jiný s ním. */
	public Nalez starsi(final Nalez jiny) {
		return starsiDatum(zapis, jiny.zapis) == zapis ? this : jiny;
	}

	/**
	 * Starší ze dvou dat nálezu podle dne (RRRRMMDD na začátku zápisu); nečitelné prohraje. Při shodě dne vrátí první, jen když první nemá místní čas a druhé ano,
	 * vrátí druhé: čas nálezu z jiné kopie keše se tak neztratí.
	 */
	public static String starsiDatum(final String a, final String b) {
		final String da = den(a);
		final String db = den(b);
		if (db == null) {
			return a;
		}
		if (da != null && db.equals(da)) {
			return !maMistniCas(a) && maMistniCas(b) ? b : a;
		}
		return da == null || db.compareTo(da) < 0 ? b : a;
	}

	/** Zápis s časem bez pásma, který není půlnoc (půlnoc zdroje píšou u nálezu bez času). */
	static boolean maMistniCas(final String zapis) {
		final Matcher m = CAS_BEZ_ZONY.matcher(zapis.trim());
		return m.matches() && !(m.group(1).equals("00") && m.group(2).equals("00") && (m.group(3) == null || m.group(3).equals("00")));
	}

	private static String den(final String datum) {
		if (datum == null) {
			return null;
		}
		final StringBuilder sb = new StringBuilder(8);
		for (int i = 0; i < datum.length() && sb.length() < 8; i++) {
			final char c = datum.charAt(i);
			if (c >= '0' && c <= '9') {
				sb.append(c);
			} else if (c != '-' && c != '.' && c != '/') {
				break;
			}
		}
		return sb.length() == 8 ? sb.toString() : null;
	}
}
