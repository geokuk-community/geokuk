package cz.geokuk.core.program;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Při startu načítá vedle hlavního vlákna a EDT třídy, které okno potřebuje. Pomáhá hlavně bez archivu tříd: při spuštění samotného {@code geokuk.jar} a při prvním startu po
 * aktualizaci.
 * <p>
 * Třídy se jen načtou, jejich statická inicializace se nespouští, takže nehrozí uváznutí s EDT. Seznam vyrábí {@code vykon/seznam_trid.py}; zastaralý seznam nevadí, chybějící
 * třída se přeskočí a neuvedená se načte, až bude potřeba.
 */
final class NacteniTrid {

	static final String SEZNAM = "/start-tridy.txt";

	/** Vlastnost pro výrobu seznamu a měření: seznam by jinak obsahoval sám sebe. */
	static final String VYPNUTO = "geokuk.bezNacteniTrid";

	private NacteniTrid() {}

	static void spust() {
		final Thread vlakno = new Thread(() -> nacti(seznam()), "Načtení tříd");
		vlakno.setDaemon(true);
		vlakno.start();
	}

	static List<String> seznam() {
		try (InputStream in = NacteniTrid.class.getResourceAsStream(SEZNAM)) {
			return in == null ? List.of() : new String(in.readAllBytes(), StandardCharsets.US_ASCII).lines().toList();
		} catch (final IOException e) {
			return List.of(); // bez seznamu se třídy načtou, až budou potřeba
		}
	}

	/** Vrátí počet načtených tříd. */
	static int nacti(final List<String> tridy) {
		int nacteno = 0;
		for (final String trida : tridy) {
			try {
				Class.forName(trida, false, NacteniTrid.class.getClassLoader());
				nacteno++;
			} catch (final ClassNotFoundException | LinkageError e) {
				continue; // jiná Java, jiný systém nebo přejmenovaná třída
			}
		}
		return nacteno;
	}
}
