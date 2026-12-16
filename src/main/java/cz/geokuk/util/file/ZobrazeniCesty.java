package cz.geokuk.util.file;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/** Cesta k souboru pro zobrazení uživateli: domovská složka jako „~“, dlouhá cesta zalomená za oddělovači složek. Na disk nesahá. */
public final class ZobrazeniCesty {

	private ZobrazeniCesty() {}

	/** Cesta s domovskou složkou uživatele jako „~“. */
	public static String sVlnovkou(final File soubor) {
		return sVlnovkou(soubor.getPath(), System.getProperty("user.home", ""));
	}

	static String sVlnovkou(final String cesta, final String domov) {
		if (!domov.isEmpty() && (cesta.equals(domov) || cesta.startsWith(domov + File.separator))) {
			return "~" + cesta.substring(domov.length());
		}
		return cesta;
	}

	/**
	 * Cesta rozdělená na řádky: řádek se zalomí za prvním oddělovačem složek ({@code /} nebo {@code \}) po dosažení {@code delkaRadku} znaků. Úsek bez
	 * oddělovače se nedělí. Spojení řádků dá původní cestu.
	 */
	public static List<String> zalom(final String cesta, final int delkaRadku) {
		final List<String> radky = new ArrayList<>();
		int zacatekRadku = 0;
		for (int i = 0; i < cesta.length(); i++) {
			final char ch = cesta.charAt(i);
			if ((ch == '/' || ch == '\\') && i + 1 - zacatekRadku >= delkaRadku && i + 1 < cesta.length()) {
				radky.add(cesta.substring(zacatekRadku, i + 1));
				zacatekRadku = i + 1;
			}
		}
		radky.add(cesta.substring(zacatekRadku));
		return radky;
	}
}
