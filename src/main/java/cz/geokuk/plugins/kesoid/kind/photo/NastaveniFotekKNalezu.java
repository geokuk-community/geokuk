package cz.geokuk.plugins.kesoid.kind.photo;

import java.time.Duration;

/**
 * Jak se k nálezu keše hledají fotky.
 *
 * @param podleCasu
 *            když zdroj zná čas nálezu, jen fotky pořízené {@code hodin} hodin kolem něj; bez času a při {@code false} celý den nálezu
 * @param hodin
 *            jeden z {@link #INTERVALY_HODIN}
 */
public record NastaveniFotekKNalezu(boolean podleCasu, int hodin) {

	/** Nabízené intervaly kolem času nálezu. */
	public static final int[] INTERVALY_HODIN = { 1, 2, 4, 8 };
	private static final int VYCHOZI_HODIN = 2;
	public static final NastaveniFotekKNalezu VYCHOZI = new NastaveniFotekKNalezu(true, VYCHOZI_HODIN);

	public NastaveniFotekKNalezu {
		if (!jeInterval(hodin)) {
			hodin = VYCHOZI_HODIN;
		}
	}

	public Duration okoli() {
		return Duration.ofHours(hodin);
	}

	private static boolean jeInterval(final int hodin) {
		for (final int h : INTERVALY_HODIN) {
			if (h == hodin) {
				return true;
			}
		}
		return false;
	}
}
