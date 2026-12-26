package cz.geokuk.plugins.kesoid.importek;

/** Zda uživatel oddíl zdrojů chce. Název konstanty se ukládá do nastavení. */
public enum ZapnutiOddilu {
	/** Uživatel se ještě nerozhodl: nic se nečte, panel zdrojů nabízí zapnutí zástupným symbolem. */
	NEZVOLENO,
	/** Oddíl se čte a má v panelu zdrojů své zdroje. */
	ZAPNUTO,
	/** Uživatel nabídku odmítl: nic se nečte ani nenabízí, zapnout jde v Umístění souborů. */
	SKRYTO;

	/**
	 * Uložené zapnutí; bez uložené hodnoty je oddíl zapnutý, když má zapnutý některý zdroj, jinak nezvolený.
	 *
	 * @param ulozene
	 *            název konstanty z nastavení, nebo null
	 */
	public static ZapnutiOddilu z(final String ulozene, final boolean maZapnutyZdroj) {
		if (ulozene != null) {
			for (final ZapnutiOddilu z : values()) {
				if (z.name().equals(ulozene)) {
					return z;
				}
			}
		}
		return maZapnutyZdroj ? ZAPNUTO : NEZVOLENO;
	}
}
