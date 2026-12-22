package cz.geokuk.plugins.kesoid;

import cz.geokuk.plugins.kesoid.kind.KesoidPlugin;
import cz.geokuk.util.lang.FString;

/** Formátování názvu kešoidu podle stavu do popisků (detail keše, seznamy souvisejících): neaktivní přeškrtnutý, deaktivovaný šedě, archivovaný červeně. */
public final class FormatKesoidu {

	/** Přípona souvisejícího kešoidu, který neprošel filtrem. */
	public static final String PRIPONA_SKRYTEHO = " (skryté filtrem)";

	private FormatKesoidu() {}

	/**
	 * Řádek souvisejícího kešoidu (oddíl Souvisí, nabídka Přejít na): u seřazených pořadí, kód, název podle stavu kešoidu, stav od pluginu; skrytý filtrem šedý
	 * s příponou.
	 *
	 * @param poradi
	 *            pořadí u seřazeného typu, jinak null
	 * @param popisStavu
	 *            stav od pluginu, null bez stavu
	 */
	public static String souvisejici(final Kesoid k, final Integer poradi, final String popisStavu, final boolean viditelny) {
		final StringBuilder sb = new StringBuilder("<html>");
		if (!viditelny) {
			sb.append("<font color=\"gray\">");
		}
		if (poradi != null) {
			sb.append(poradi).append(". ");
		}
		if (k.getIdentifier() != null) {
			sb.append(FString.html(k.getIdentifier())).append(' ');
		}
		sb.append(html(k.getFirstWpt() == null ? null : k.getNazev(), k.getStatus()));
		if (popisStavu != null) {
			sb.append(" – ").append(FString.html(popisStavu));
		}
		if (!viditelny) {
			sb.append(PRIPONA_SKRYTEHO).append("</font>");
		}
		return sb.toString();
	}

	/** Stav kešoidu od jeho pluginu ({@link KesoidPlugin#popisStavu(Kesoid)}), null bez stavu nebo bez pluginu. */
	public static String popisStavu(final Kesoid k) {
		final Wpt w = k.getMainWpt();
		final KesoidPlugin plugin = w == null ? null : w.getKesoidPluginNeboNull();
		return plugin == null ? null : plugin.popisStavu(k);
	}

	/** Celý HTML text popisku, text je escapovaný. */
	public static String formatuj(final String s, final EKesStatus status) {
		return "<html>" + html(s, status);
	}

	/** Část HTML bez úvodního {@code <html>}, aby šla skládat do delšího textu; text je escapovaný, null jako prázdný. */
	public static String html(final String s, final EKesStatus status) {
		final StringBuilder sb = new StringBuilder();
		if (status != EKesStatus.ACTIVE) {
			sb.append("<strike>");
		}
		if (status == EKesStatus.DISABLED) {
			sb.append("<font color=\"darkgray\">");
		}
		if (status == EKesStatus.ARCHIVED) {
			sb.append("<font color=\"red\">");
		}
		if (s != null) {
			sb.append(FString.html(s));
		}
		if (status == EKesStatus.ARCHIVED) {
			sb.append("</font>");
		}
		if (status == EKesStatus.DISABLED) {
			sb.append("</font>");
		}
		if (status != EKesStatus.ACTIVE) {
			sb.append("</strike>");
		}
		return sb.toString();
	}
}
