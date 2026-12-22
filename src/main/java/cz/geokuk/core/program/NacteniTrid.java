package cz.geokuk.core.program;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Při startu načítá vedle hlavního vlákna a EDT třídy, které okno potřebuje. Pomáhá hlavně bez archivu tříd: při spuštění samotného {@code geokuk.jar} a při prvním startu po
 * aktualizaci.
 * <p>
 * Třídy se jen načtou, jejich statická inicializace se nespouští, takže nehrozí uváznutí s EDT. Seznam vyrábí {@code vykon/seznam_trid.py}; zastaralý seznam nevadí, chybějící
 * třída se přeskočí a neuvedená se načte jako dosud.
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
		final List<String> tridy = new ArrayList<>();
		try (InputStream in = NacteniTrid.class.getResourceAsStream(SEZNAM)) {
			if (in != null) {
				final BufferedReader radky = new BufferedReader(new InputStreamReader(in, StandardCharsets.US_ASCII));
				for (String radek; (radek = radky.readLine()) != null;) {
					tridy.add(radek);
				}
			}
		} catch (final IOException e) {
			tridy.clear(); // bez seznamu se třídy načtou, až budou potřeba
		}
		return tridy;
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
