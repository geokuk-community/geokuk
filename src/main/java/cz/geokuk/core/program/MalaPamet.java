package cz.geokuk.core.program;

import cz.geokuk.core.napoveda.Diagnostika;
import cz.geokuk.framework.Dlg;
import cz.geokuk.framework.MyPreferences;
import cz.geokuk.framework.NabidkyPoStartu;

/** Upozornění, že program běží s menší pamětí, než jakou dává spouštěč; pro stejnou velikost paměti se ukáže jen jednou. */
final class MalaPamet {

	/** Spouštěč dává nejméně 1024 MB, Java z toho podle sběrače odpadu hlásí o něco méně. */
	static final long DOST_MB = 900;
	private static final String UPOZORNENO_value = "upozornenoPametMb";

	private MalaPamet() {}

	static void zkontroluj() {
		final long mb = Runtime.getRuntime().maxMemory() / (1024 * 1024);
		if (maUpozornit(mb, MyPreferences.current().node(FPref.VSEOBECNE_node))) {
			NabidkyPoStartu.ukaz(() -> Dlg.upozorneni(text(mb, PametProgramuAction.lzeNastavit(), Diagnostika.spustenoPresSpoustec())));
		}
	}

	/** Paměť je malá a na tuto velikost se ještě neupozornilo; zapamatuje si ji. */
	static boolean maUpozornit(final long mb, final MyPreferences pref) {
		if (mb >= DOST_MB || pref.getInt(UPOZORNENO_value, 0) == mb) {
			return false;
		}
		pref.putInt(UPOZORNENO_value, (int) mb);
		return true;
	}

	static String text(final long mb, final boolean maSpoustec, final boolean presSpoustec) {
		return "GeoKuk může použít jen " + mb + " MB paměti. Při větším počtu keší nebo s offline mapami může paměť dojít.\n"
				+ (maSpoustec && !presSpoustec ? "Spouštějte GeoKuk přes start.jar, ten paměť nastaví podle počítače." : PametProgramuAction.jakZvysitPamet());
	}
}
