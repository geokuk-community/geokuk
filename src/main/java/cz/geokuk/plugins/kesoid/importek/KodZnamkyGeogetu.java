package cz.geokuk.plugins.kesoid.importek;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Kód řádku turistické známky v databázi GeoGetu (doplněk Tznamky, data z k8): {@code TA<číslo 4 místa><podoba>} pro české turistické známky, podobně {@code PA}
 * (putovní), {@code VT} (výroční), {@code SK}, {@code GE} a {@code TALS} (Labská stezka). Podoba jsou dvě malá písmena podle k8.
 */
public final class KodZnamkyGeogetu {

	private static final Pattern ZNAMKA = Pattern.compile("(TA|PA|VT|SK|GE)(\\d{4})([a-z]{2})|TALS\\d{1,4}[a-z]{0,2}");
	private static final Pattern CESKA = Pattern.compile("TA(\\d{4})([a-z]{2})");

	private KodZnamkyGeogetu() {}

	/** Kód je řádek turistické známky, ne keš. */
	public static boolean je(final String kod) {
		return kod != null && kod.length() >= 5 && moznyPrefix(kod) && ZNAMKA.matcher(kod).matches();
	}

	/** Rychlé odmítnutí většiny kódů bez regulárního výrazu (volá se pro každý řádek databáze). */
	private static boolean moznyPrefix(final String kod) {
		final char a = kod.charAt(0);
		final char b = kod.charAt(1);
		return a == 'T' && b == 'A' || a == 'P' && b == 'A' || a == 'V' && b == 'T' || a == 'S' && b == 'K' || a == 'G' && b == 'E';
	}

	/** Číslo české turistické známky z kódu {@code TA0001ac}, 0 u jiného kódu. */
	public static int cisloCeske(final String kod) {
		final Matcher m = ceska(kod);
		return m == null ? 0 : Integer.parseInt(m.group(1));
	}

	/** Podoba české turistické známky podle k8 ({@code ac} z {@code TA0001ac}), null u jiného kódu. */
	public static String podobaCeske(final String kod) {
		final Matcher m = ceska(kod);
		return m == null ? null : m.group(2);
	}

	private static Matcher ceska(final String kod) {
		if (kod == null || !kod.startsWith("TA")) {
			return null;
		}
		final Matcher m = CESKA.matcher(kod);
		return m.matches() ? m : null;
	}
}
