package cz.geokuk.plugins.kesoid.kind.photo;

import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

import javax.swing.*;

import lombok.extern.slf4j.Slf4j;

/** Náhledy fotek do bubliny a detailu. Čtou se, až když je někdo chce, na vlastním vlákně a naposledy žádaný první. V paměti zůstávají poslední. */
@Slf4j
class NahledyFotek {

	/** Delší strana náhledu v bodech. */
	static final int STRANA = 240;
	static final int V_PAMETI = 50;
	/** Za jak dlouho se fotka, která nešla přečíst, zkusí znovu; mohl ji držet jiný program nebo byl odpojený disk. */
	static final long ZNOVU_ZA_MS = 10_000;

	/**
	 * @param ikona
	 *            null = náhled z fotky udělat nejde
	 * @param platiDo
	 *            čas podle {@link #hodiny}
	 */
	private record Nahled(Icon ikona, long platiDo) {}

	/**
	 * @param soubor
	 *            zjistí soubor fotky až na vlákně náhledů, null = soubor není
	 */
	private record Pozadavek(String klic, Supplier<File> soubor, int orientace) {}

	LongSupplier hodiny = System::currentTimeMillis;
	private final int strana;
	private final int vPameti;

	/** Podle cesty. */
	private final Map<String, Nahled> hotove = new LinkedHashMap<>(16, 0.75f, true) {
		private static final long serialVersionUID = 1L;

		@Override
		protected boolean removeEldestEntry(final Map.Entry<String, Nahled> nejstarsi) {
			return size() > vPameti;
		}
	};
	private final Map<String, Set<Runnable>> cekajici = new HashMap<>();
	private final Deque<Pozadavek> fronta = new ArrayDeque<>();
	private final ThreadPoolExecutor vlakno;

	NahledyFotek() {
		this(STRANA, V_PAMETI, "Náhledy fotek");
	}

	/**
	 * @param strana
	 *            delší strana náhledu v bodech
	 * @param vPameti
	 *            kolik posledních náhledů zůstává v paměti
	 */
	NahledyFotek(final int strana, final int vPameti, final String jmenoVlakna) {
		this.strana = strana;
		this.vPameti = vPameti;
		vlakno = new ThreadPoolExecutor(1, 1, 10, TimeUnit.SECONDS, new LinkedBlockingQueue<>(), r -> {
			final Thread t = new Thread(r, jmenoVlakna);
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
	Icon najdi(final Photo fotka, final Runnable poNacteni) {
		return najdi(new Pozadavek(fotka.getIdentifier(), fotka::getSourceFile, fotka.getOrientace()), poNacteni);
	}

	/** Náhled fotky podle cesty, i fotky, která na mapě není (nemá polohu); jinak jako {@link #najdi(Photo, Runnable)}. */
	Icon najdi(final String cesta, final int orientace, final Runnable poNacteni) {
		return najdi(new Pozadavek(cesta, () -> {
			final File f = new File(cesta);
			return f.isFile() ? f : null;
		}, orientace), poNacteni);
	}

	private synchronized Icon najdi(final Pozadavek pozadavek, final Runnable poNacteni) {
		final Nahled hotovy = hotove.get(pozadavek.klic());
		if (hotovy != null && hodiny.getAsLong() < hotovy.platiDo) {
			return hotovy.ikona;
		}
		final Set<Runnable> zajemci = cekajici.get(pozadavek.klic());
		if (zajemci != null) {
			zajemci.add(poNacteni);
			return null;
		}
		cekajici.put(pozadavek.klic(), new LinkedHashSet<>(Set.of(poNacteni)));
		fronta.addLast(pozadavek);
		vlakno.execute(this::nactiPosledni);
		return null;
	}

	/** Po novém načtení se náhledy udělají znovu, fotka se mohla změnit. */
	synchronized void zapomen() {
		hotove.clear();
	}

	private void nactiPosledni() {
		final Pozadavek fotka;
		synchronized (this) {
			fotka = fronta.removeLast();
		}
		final Nahled nahled = nacti(fotka);
		final Set<Runnable> zajemci;
		synchronized (this) {
			hotove.put(fotka.klic(), nahled);
			zajemci = cekajici.remove(fotka.klic());
		}
		if (nahled.ikona != null) {
			SwingUtilities.invokeLater(() -> zajemci.forEach(Runnable::run));
		}
	}

	private Nahled nacti(final Pozadavek fotka) {
		final File soubor = fotka.soubor().get();
		if (soubor == null) {
			return new Nahled(null, hodiny.getAsLong() + ZNOVU_ZA_MS);
		}
		try {
			final BufferedImage obrazek = ObrazekFotky.nacti(soubor, fotka.orientace(), strana);
			return new Nahled(obrazek == null ? null : new ImageIcon(obrazek), Long.MAX_VALUE);
		} catch (final IOException | RuntimeException | OutOfMemoryError e) {
			log.warn("Náhled fotky {} nejde udělat: {}", soubor, e.toString());
			return new Nahled(null, hodiny.getAsLong() + ZNOVU_ZA_MS);
		}
	}
}
