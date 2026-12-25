package cz.geokuk.core.program;

import java.util.function.Consumer;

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
		zkontroluj(mb, MyPreferences.current().node(FPref.VSEOBECNE_node), NabidkyPoStartu::ukaz,
				() -> Dlg.upozorneni(text(mb, PametProgramuAction.lzeNastavit(), Diagnostika.spustenoPresSpoustec())));
	}

	/** Na každou velikost paměti upozorní jednou. Zapamatuje si ji až při ukázání: okno čeká ve frontě a program se může ukončit dřív. */
	static void zkontroluj(final long mb, final MyPreferences pref, final Consumer<Runnable> fronta, final Runnable upozorneni) {
		if (mb >= DOST_MB || pref.getInt(UPOZORNENO_value, 0) == mb) {
			return;
		}
		fronta.accept(() -> {
			pref.putInt(UPOZORNENO_value, (int) mb);
			upozorneni.run();
		});
	}

	static String text(final long mb, final boolean maSpoustec, final boolean presSpoustec) {
		return "GeoKuk může použít jen " + mb + " MB paměti. Při větším počtu keší nebo s offline mapami může paměť dojít.\n"
				+ (maSpoustec && !presSpoustec ? "Spouštějte GeoKuk přes start.jar, ten paměť nastaví podle počítače." : PametProgramuAction.jakZvysitPamet());
	}
}
