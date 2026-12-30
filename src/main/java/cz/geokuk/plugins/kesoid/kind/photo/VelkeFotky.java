package cz.geokuk.plugins.kesoid.kind.photo;

import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.*;

import javax.swing.SwingUtilities;

import lombok.extern.slf4j.Slf4j;

/**
 * Fotky v okénku fotek z nálezu ve velikosti plátna. Čte se na vlastním vlákně, vždy jen poslední požadavek, aby se při rychlém listování fronta velkých fotek
 * neucpala; v paměti zůstávají jen poslední dvě, velká fotka zabere desítky MB.
 */
@Slf4j
class VelkeFotky {

	/** Krok, po kterém se strana načítané fotky zaokrouhluje nahoru, aby se při tažení okna nečetla znovu po každém bodu. */
	static final int KROK = 512;
	static final int NEJVIC = 4096;
	static final int V_PAMETI = 2;

	/**
	 * @param strana
	 *            o jakou delší stranu se žádalo; obrázek s kratší delší stranou je celá fotka nebo největší náhled v RAW
	 */
	private record Velka(BufferedImage obrazek, int strana, int puvodniDelsi) {
		boolean staci(final int potreba) {
			return strana >= potreba || Math.max(obrazek.getWidth(), obrazek.getHeight()) < strana;
		}
	}

	private record Pozadavek(String cesta, int orientace, int strana, Runnable poNacteni) {}

	private final Map<String, Velka> hotove = new LinkedHashMap<>(4, 0.75f, true) {
		private static final long serialVersionUID = 1L;

		@Override
		protected boolean removeEldestEntry(final Map.Entry<String, Velka> nejstarsi) {
			return size() > V_PAMETI;
		}
	};
	/** Fotky, které nejdou přečíst ve větší velikosti; zkouší se znovu až s jiným otevřením okénka. */
	private final Set<String> nejdou = new HashSet<>();
	private Pozadavek cekajici;
	/** Právě čtená fotka, null mimo čtení. */
	private Pozadavek ctena;
	private boolean cte;

	/**
	 * Fotka, která už je v paměti a stačí na zadanou stranu, jinak null a začne se číst; dosud načtená menší se vrátí, dokud nebude větší.
	 *
	 * @param poNacteni
	 *            spustí se ve vlákně Swingu, až fotka bude
	 */
	synchronized BufferedImage najdi(final String cesta, final int orientace, final int strana, final Runnable poNacteni) {
		final Velka hotova = hotove.get(cesta);
		if (hotova != null && hotova.staci(strana) || nejdou.contains(cesta) || ctena != null && ctena.cesta().equals(cesta) && ctena.strana() >= strana) {
			if (ctena != null && ctena.cesta().equals(cesta)) {
				cekajici = null;
			}
			return hotova == null ? null : hotova.obrazek;
		}
		cekajici = new Pozadavek(cesta, orientace, strana, poNacteni);
		if (!cte) {
			cte = true;
			final Thread t = new Thread(this::cti, "Velké fotky");
			t.setDaemon(true);
			t.start();
		}
		return hotova == null ? null : hotova.obrazek;
	}

	/** S novým otevřením okénka se fotky čtou znovu, mohly se mezitím změnit. */
	synchronized void zapomen() {
		hotove.clear();
		nejdou.clear();
	}

	private void cti() {
		while (true) {
			final Pozadavek p;
			synchronized (this) {
				p = cekajici;
				cekajici = null;
				ctena = p;
				if (p == null) {
					cte = false;
					return;
				}
			}
			ObrazekFotky.Nacteny obrazek = null;
			try {
				obrazek = nacti(new File(p.cesta()), p.orientace(), p.strana());
			} catch (final IOException | RuntimeException | OutOfMemoryError e) {
				log.warn("Fotku {} nejde zobrazit ve velikosti {}: {}", p.cesta(), p.strana(), e.toString());
			}
			synchronized (this) {
				if (obrazek == null) {
					nejdou.add(p.cesta());
				} else {
					hotove.put(p.cesta(), new Velka(obrazek.obrazek(), p.strana(), obrazek.puvodniDelsi()));
				}
				ctena = null;
			}
			if (obrazek != null) {
				SwingUtilities.invokeLater(p.poNacteni());
			}
		}
	}

	/** Pro testy: některá fotka čeká na čtení nebo se čte. */
	synchronized boolean cteSe() {
		return cekajici != null || ctena != null;
	}

	/** Pro testy jde čtení nahradit. */
	ObrazekFotky.Nacteny nacti(final File soubor, final int orientace, final int strana) throws IOException {
		return soubor.isFile() ? ObrazekFotky.nactiSPuvodni(soubor, orientace, strana) : null;
	}

	/** Delší strana fotky v souboru, 0, když fotka v paměti není. */
	synchronized int puvodniDelsi(final String cesta) {
		final Velka v = hotove.get(cesta);
		return v == null ? 0 : v.puvodniDelsi();
	}

	/** Delší strana načítané fotky, aby se dala ukázat {@code bodu} body obrazovky, zaokrouhlená nahoru na {@link #KROK}, nejvýš {@link #NEJVIC}. */
	static int zaokrouhli(final int bodu) {
		return Math.min(NEJVIC, Math.max(KROK, (bodu + KROK - 1) / KROK * KROK));
	}

	/** Delší strana fotky, která vyplní plátno {@code sirka × vyska} v bodech obrazovky, zaokrouhlená nahoru na {@link #KROK}, nejvýš {@link #NEJVIC}. */
	static int strana(final int sirka, final int vyska, final double meritkoObrazovky) {
		return zaokrouhli((int) Math.ceil(Math.max(sirka, vyska) * meritkoObrazovky));
	}
}
