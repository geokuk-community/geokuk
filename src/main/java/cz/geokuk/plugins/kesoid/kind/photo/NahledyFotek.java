package cz.geokuk.plugins.kesoid.kind.photo;

import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.*;

import javax.swing.*;

import lombok.extern.slf4j.Slf4j;

/** Náhledy fotek do bubliny a detailu. Čtou se, až když je někdo chce, na vlastním vlákně a naposledy žádaný první. V paměti zůstávají poslední. */
@Slf4j
class NahledyFotek {

	/** Delší strana náhledu v bodech. */
	static final int STRANA = 240;
	static final int V_PAMETI = 50;

	/** Podle cesty; prázdný = náhled z fotky udělat nejde. */
	private final Map<String, Optional<Icon>> hotove = new LinkedHashMap<>(16, 0.75f, true) {
		private static final long serialVersionUID = 1L;

		@Override
		protected boolean removeEldestEntry(final Map.Entry<String, Optional<Icon>> nejstarsi) {
			return size() > V_PAMETI;
		}
	};
	private final Map<String, Set<Runnable>> cekajici = new HashMap<>();
	private final Deque<Photo> fronta = new ArrayDeque<>();
	private final ThreadPoolExecutor vlakno;

	NahledyFotek() {
		vlakno = new ThreadPoolExecutor(1, 1, 10, TimeUnit.SECONDS, new LinkedBlockingQueue<>(), r -> {
			final Thread t = new Thread(r, "Nahledy fotek");
			t.setDaemon(true);
			return t;
		});
		vlakno.allowCoreThreadTimeOut(true);
	}

	/**
	 * Náhled, který už je v paměti; jinak null a náhled se začne číst. Na disk se tu nesahá.
	 *
	 * @param poNacteni
	 *            spustí se ve vlákně Swingu, až náhled bude; tatáž instance se k jedné fotce přidá jen jednou
	 */
	synchronized Icon najdi(final Photo fotka, final Runnable poNacteni) {
		final Optional<Icon> hotovy = hotove.get(fotka.getIdentifier());
		if (hotovy != null) {
			return hotovy.orElse(null);
		}
		final Set<Runnable> zajemci = cekajici.get(fotka.getIdentifier());
		if (zajemci != null) {
			zajemci.add(poNacteni);
			return null;
		}
		cekajici.put(fotka.getIdentifier(), new LinkedHashSet<>(Set.of(poNacteni)));
		fronta.addLast(fotka);
		vlakno.execute(this::nactiPosledni);
		return null;
	}

	/** Po novém načtení se náhledy udělají znovu, fotka se mohla změnit. */
	synchronized void zapomen() {
		hotove.clear();
	}

	private void nactiPosledni() {
		final Photo fotka;
		synchronized (this) {
			fotka = fronta.removeLast();
		}
		final Icon nahled = nacti(fotka);
		final Set<Runnable> zajemci;
		synchronized (this) {
			hotove.put(fotka.getIdentifier(), Optional.ofNullable(nahled));
			zajemci = cekajici.remove(fotka.getIdentifier());
		}
		if (nahled != null) {
			SwingUtilities.invokeLater(() -> zajemci.forEach(Runnable::run));
		}
	}

	private static Icon nacti(final Photo fotka) {
		final File soubor = fotka.getSourceFile();
		if (soubor == null) {
			return null;
		}
		try {
			final BufferedImage obrazek = ObrazekFotky.nacti(soubor, fotka.getOrientace(), STRANA);
			return obrazek == null ? null : new ImageIcon(obrazek);
		} catch (final IOException | RuntimeException | OutOfMemoryError e) {
			log.warn("Náhled fotky {} nejde udělat: {}", soubor, e.toString());
			return null;
		}
	}
}
