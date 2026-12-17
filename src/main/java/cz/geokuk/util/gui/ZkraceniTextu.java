package cz.geokuk.util.gui;

import java.awt.FontMetrics;

/** Zkrácení textu s koncovkou „…“, aby se vešel do dané šířky. */
public final class ZkraceniTextu {

	private ZkraceniTextu() {}

	/** Text zkrácený o konec s „…“, aby se vešel do {@code sirka}; text, který se vejde, beze změny; vždy zůstane aspoň jeden znak. */
	public static String zkrat(final String text, final FontMetrics fm, final int sirka) {
		if (fm.stringWidth(text) <= sirka) {
			return text;
		}
		int n = text.length();
		while (n > 1 && fm.stringWidth(text.substring(0, n) + "…") > sirka) {
			n--;
		}
		return text.substring(0, n) + "…";
	}

	/**
	 * Text zkrácený uprostřed s „…“, aby se vešel do {@code sirka}: zůstane začátek a delší konec (u cesty k souboru poslední složky). Text, který se vejde, beze
	 * změny; když se nevejde ani „…“, prázdný.
	 */
	public static String zkratUprostred(final String text, final FontMetrics fm, final int sirka) {
		if (fm.stringWidth(text) <= sirka) {
			return text;
		}
		for (int n = text.length() - 1; n > 0; n--) {
			final int zacatek = n / 3;
			final String z = text.substring(0, zacatek) + "…" + text.substring(text.length() - (n - zacatek));
			if (fm.stringWidth(z) <= sirka) {
				return z;
			}
		}
		return fm.stringWidth("…") <= sirka ? "…" : "";
	}
}
