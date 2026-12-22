package cz.geokuk.plugins.kesoid.sestaveni;

/**
 * Nález bodu tak, jak je ve zdroji. Datum nálezu může být prázdné (nalezeno, datum neznámé).
 *
 * @param zapis
 *            datum nálezu ve zdroji, nikdy null
 */
public record Nalez(String zapis) {

	public Nalez {
		if (zapis == null) {
			throw new IllegalArgumentException("Zápis nálezu nesmí být null");
		}
	}

	/** Starší ze dvou nálezů podle dne; nečitelné datum prohraje, při shodě zůstává tento. */
	public Nalez starsi(final Nalez jiny) {
		return starsiDatum(zapis, jiny.zapis) == zapis ? this : jiny;
	}

	/** Starší ze dvou dat nálezu podle dne (RRRRMMDD na začátku zápisu); nečitelné prohraje, při shodě vrátí první. */
	public static String starsiDatum(final String a, final String b) {
		final String da = den(a);
		final String db = den(b);
		if (db == null) {
			return a;
		}
		return da == null || db.compareTo(da) < 0 ? b : a;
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
