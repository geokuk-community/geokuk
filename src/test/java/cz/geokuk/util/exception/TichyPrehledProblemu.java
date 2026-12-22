package cz.geokuk.util.exception;

import org.junit.runner.Description;
import org.junit.runner.notification.RunListener;

/**
 * Při testech se hlášení problémů nezobrazují v okně Přehled problémů. Testy, které úmyslně zapisují vadné nastavení nebo jinak vyvolají hlášení, by
 * ho jinak otevřely a okno by zůstalo otevřené po zbytek běhu. Jeho tabulka si drží vzhled, se kterým vznikla; když ji pak deaktivace okna zastihne
 * v testu, který na chvíli přepnul vzhled Swingu (Metal místo Aqua), padá na EDT {@code NullPointerException} v {@code AquaLookAndFeel}. Zaregistrovaný
 * v surefire. Výjimky se dál ukládají a zaznamenávají v diagnostice, test vlastního okna ho otevírá přímo ({@link FError#zobrazPrehled()}).
 */
@RunListener.ThreadSafe
public class TichyPrehledProblemu extends RunListener {

	@Override
	public void testRunStarted(final Description description) {
		FError.prijemce = (text, excid) -> {
		};
	}
}
