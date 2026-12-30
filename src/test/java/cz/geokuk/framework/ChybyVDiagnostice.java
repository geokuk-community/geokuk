package cz.geokuk.framework;

import java.util.HashSet;
import java.util.Set;

import cz.geokuk.core.napoveda.Diagnostika;

/**
 * Čekání v testech, až se chyba ohlášená na pozadí objeví v diagnostice. Diagnostika drží jen posledních sto chyb, starší hlášení z ní vypadávají; počítají se
 * proto všechna hlášení, která tu kdy byla vidět, každé má vlastní řádek s časem a id výpisu.
 */
public final class ChybyVDiagnostice {

	private static final Set<String> VIDENA = new HashSet<>();

	public static int pocet(final String okolnost) {
		synchronized (VIDENA) {
			for (final String radek : Diagnostika.text().split("\n")) {
				if (radek.contains(okolnost)) {
					VIDENA.add(radek);
				}
			}
			int pocet = 0;
			for (final String radek : VIDENA) {
				for (int i = radek.indexOf(okolnost); i >= 0; i = radek.indexOf(okolnost, i + 1)) {
					pocet++;
				}
			}
			return pocet;
		}
	}

	/** Vrátí true, když počet výskytů okolnosti do 10 s vzroste nad zadaný. */
	public static boolean pribude(final String okolnost, final int puvodne) throws InterruptedException {
		final long konec = System.currentTimeMillis() + 10_000;
		while (System.currentTimeMillis() < konec) {
			if (pocet(okolnost) > puvodne) {
				return true;
			}
			Thread.sleep(50);
		}
		return false;
	}

	private ChybyVDiagnostice() {}
}
