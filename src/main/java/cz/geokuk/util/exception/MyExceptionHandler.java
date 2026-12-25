/**
 *
 */
package cz.geokuk.util.exception;

import java.lang.Thread.UncaughtExceptionHandler;
import java.util.concurrent.Callable;

import javax.swing.JOptionPane;

import cz.geokuk.core.program.PametProgramuAction;

/**
 * @author Martin Veverka
 *
 */
public class MyExceptionHandler implements UncaughtExceptionHandler {

	@SuppressWarnings("unused") // to je jen špunt, aby se daly zobrazot okna
	private static byte[] spunt = new byte[4 * 1024 * 1024];

	private static volatile Callable<String> zachrana = () -> null;

	/** Nastaví, co se má před ukončením programu kvůli došlé paměti zachránit; vrací text pro uživatele, nebo null, když nebylo co. */
	public static void setZachrana(final Callable<String> zachrana) {
		MyExceptionHandler.zachrana = zachrana;
	}

	/*
	 * (non-Javadoc)
	 *
	 * @see java.lang.Thread.UncaughtExceptionHandler#uncaughtException(java.lang.Thread, java.lang.Throwable)
	 */
	@Override
	public void uncaughtException(final Thread vlakno, final Throwable t) {
		try {
			final OutOfMemoryError oome = najdiOom(t);
			if (oome != null) {
				zpracujMaloPameti(oome);
			}
			final AExcId excId = FExceptionDumper.dump(t, EExceptionSeverity.DISPLAY, "Neošetřená chyba ve vlákně " + vlakno.getName());
			System.err.println("Exception: " + excId);
		} catch (final Throwable tt) {
			// Tak když výjimku nešlo ani vypsat
			t.printStackTrace();
			tt.printStackTrace();
		}
	}

	/** Došlá paměť i tehdy, když ji vlákno na pozadí zabalilo do jiné výjimky. */
	public static OutOfMemoryError najdiOom(final Throwable t) {
		// Bez alokace, paměť už došla; limit hloubky chrání před zacyklenými příčinami.
		int hloubka = 0;
		for (Throwable x = t; x != null && hloubka < 100; x = x.getCause(), hloubka++) {
			if (x instanceof OutOfMemoryError) {
				return (OutOfMemoryError) x;
			}
		}
		return null;
	}

	private void zpracujMaloPameti(final OutOfMemoryError oome) {
		spunt = null; // jako první, bez něj už nemusí jít ani vypsat text; stačí na záchranu cest, okno a ukončení programu
		System.err.println("Málo paměti!");
		final Runtime runtime = Runtime.getRuntime();
		final long freeMemory = runtime.freeMemory() / 1024;
		final long totalMemory = runtime.totalMemory() / 1024;
		final String zachraneno = zachran();
		final AExcId excId = FExceptionDumper.dump(oome, EExceptionSeverity.DISPLAY, "Nedostatek paměti");
		System.err.println("Exception: " + excId);
		System.err.println("Paměť: total=" + totalMemory + " KiB, free=" + freeMemory + " KiB");
		ukonci("Programu došla paměť, GeoKuk se ukončí.\n" + (zachraneno == null ? "" : zachraneno + "\n") + PametProgramuAction.jakZvysitPamet() + "\n\nHlášení chyby: " + excId);
	}

	/** Neúspěšná záchrana nesmí zabránit ukončení programu. */
	private static String zachran() {
		try {
			return zachrana.call();
		} catch (final Throwable t) {
			t.printStackTrace();
			return "Neuložené změny v cestách se nepodařilo zachránit.";
		}
	}

	/** Ukáže zprávu a ukončí program; v testech se dá nahradit. */
	void ukonci(final String zprava) {
		JOptionPane.showMessageDialog(null, zprava, "GeoKuk", JOptionPane.ERROR_MESSAGE);
		System.exit(1);
	}

}
