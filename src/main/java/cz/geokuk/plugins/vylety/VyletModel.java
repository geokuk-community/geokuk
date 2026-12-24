/**
 *
 */
package cz.geokuk.plugins.vylety;

import java.awt.datatransfer.Clipboard;
import java.awt.datatransfer.StringSelection;
import java.io.IOException;
import java.net.URL;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;

import cz.geokuk.framework.Model0;
import cz.geokuk.plugins.kesoid.KesBag;
import cz.geokuk.plugins.kesoid.Kesoid;
import cz.geokuk.util.exception.EExceptionSeverity;
import cz.geokuk.util.exception.FExceptionDumper;
import lombok.extern.slf4j.Slf4j;

/**
 * @author Martin Veverka
 *
 */
@Slf4j
public class VyletModel extends Model0 {

	private class Worker extends SwingWorker<Void, Void> {

		private final List<Kesoid> kese;

		public Worker(final List<Kesoid> kese) {
			this.kese = kese;
		}

		/*
		 * (non-Javadoc)
		 *
		 * @see javax.swing.SwingWorker#doInBackground()
		 */
		@Override
		protected Void doInBackground() throws Exception {
			final Clipboard scl = getSystemClipboard();
			// Kešoid bez odkazu (např. prodejní místo známek) GeoGet nepřevezme, přeskočí se.
			for (final URL url : Kesoid.zobrazitelneAdresy(kese)) {
				if (isCancelled()) {
					break;
				}
				scl.setContents(new StringSelection(url.toExternalForm()), null);
				Thread.sleep(100);
			}
			return null;
		}

		@Override
		protected void done() {
			if (isCancelled()) {
				return;
			}
			try {
				get();
			} catch (final InterruptedException e) {
				Thread.currentThread().interrupt();
			} catch (final ExecutionException e) {
				FExceptionDumper.dump(e.getCause(), EExceptionSeverity.DISPLAY, "Kopírování odkazů do schránky");
			}
		}

	}

	private Vylet vylet;

	private VyletovyZperzistentnovac vyletovyZperzistentnovac;

	private Worker worker;

	/** Zápisy i čtení výletu jdou jedno po druhém, aby starší stav nepřepsal novější. */
	private final ExecutorService zapisovac = Executors.newSingleThreadExecutor(r -> {
		final Thread t = new Thread(r, "Zápis výletu");
		t.setDaemon(true);
		return t;
	});
	private final AtomicReference<List<List<String>>> snimekKZapisu = new AtomicReference<>();

	/** Snímek, který se nepodařilo zapsat (i kvůli došlé paměti), nebo null; dopíše se při ukončení programu. */
	private volatile List<List<String>> nezapsany;
	/** Na snímek poslední změny nezbyla paměť, pořídí se až při ukončení programu. */
	private volatile boolean bezSnimku;

	private volatile boolean zapisSelhal;

	/** Do prvního načtení je model prázdný, jeho zápis by soubor vymazal; změny se přehrají po načtení. */
	private List<Consumer<Vylet>> zmenyPredNactenim = new ArrayList<>();
	private KesBag posledniVsechny;
	private int pocetZmen;
	private int generaceNacitani;
	/** Načítání po nezdařené operaci s výlety; chybu té operace už uživatel viděl. */
	private int generacePoChybe = -1;
	private volatile boolean prepina;

	public VyletModel() {
		// Konec programu volá System.exit, rozepsaný výlet by se jinak ztratil.
		Runtime.getRuntime().addShutdownHook(new Thread(() -> dopisNaDisk(10_000), "Dopsání výletu"));
	}

	public void add(final EVylet evyl, final Kesoid kes) {
		if (prepina) {
			return; // výlet se právě přepíná, úprava by patřila neznámému výletu
		}
		final EVylet evylPuvodni = vylet.add(evyl, kes);
		if (evyl != evylPuvodni) {
			ulozit(v -> v.add(evyl, kes));
			onChange(kes, evylPuvodni, evyl);
		}

	}

	public Set<Kesoid> get(final EVylet evyl) {
		return vylet.get(evyl);
	}

	public EVylet get(final Kesoid kes) {
		return vylet.get(kes);
	}

	List<String> vyletKody(final EVylet evyl) {
		return vylet.kody(evyl);
	}

	public void inject(final VyletovyZperzistentnovac vyletovyZperzistentnovac) {
		this.vyletovyZperzistentnovac = vyletovyZperzistentnovac;
	}

	public void nasypVypetDoGeogetu() {
		if (worker != null) {
			worker.cancel(true);
		}
		worker = new Worker(new ArrayList<>(get(EVylet.ANO)));
		worker.execute();
	}

	/** Seznam výletů se čte z disku (malé soubory), volá se při otevření popupu. */
	public List<VyletInfo> getVylety() {
		return vyletovyZperzistentnovac.seznamVyletu();
	}

	/** Text chyby jména výletu, nebo null; {@code id} je přejmenovávaný výlet, u nového null. */
	public String validujJmeno(final String jmeno, final String id) {
		return vyletovyZperzistentnovac.validujJmenoVyletu(jmeno, id);
	}

	/**
	 * Aktivuje výlet: jeho obsah se zkopíruje do lovim.ggt a tedne.ggt a načte se. Všechny operace s výlety běží mimo EDT; budoucnost se
	 * dokončí v EDT, až je hotovo a seznam i výlet jsou aktuální (případná chyba je její výjimka, např. IllegalArgumentException u neplatného jména).
	 */
	public CompletableFuture<Void> aktivovat(final String id) {
		return proved(true, () -> {
			vyletovyZperzistentnovac.aktivujVylet(id);
			return null;
		});
	}

	/** Založí prázdný výlet a vrátí jeho id; s {@code aktivovat} ho hned aktivuje. */
	public CompletableFuture<String> novy(final String jmeno, final boolean aktivovat) {
		return proved(aktivovat, () -> {
			final String id = vyletovyZperzistentnovac.novyVylet(jmeno);
			if (aktivovat) {
				vyletovyZperzistentnovac.aktivujVylet(id);
			}
			return id;
		});
	}

	public CompletableFuture<Void> prejmenovat(final String id, final String jmeno) {
		return proved(false, () -> {
			vyletovyZperzistentnovac.prejmenujVylet(id, jmeno);
			return null;
		});
	}

	/** Smaže výlet; smazání aktivního aktivuje Výchozí, Výchozí smazat nejde. */
	public CompletableFuture<Void> smazat(final String id) {
		return proved(id != null && id.equals(vyletovyZperzistentnovac.aktivniVylet()), () -> {
			vyletovyZperzistentnovac.smazVylet(id);
			return null;
		});
	}

	/**
	 * Přepíná se výlet: od aktivace (nebo smazání aktivního výletu) do načtení nového obsahu. Úpravy výletu ({@code add}, {@code removeAll}) se
	 * v té době ignorují a operace s výlety končí {@link IllegalStateException}; GUI má v té době zakázat ovládání. Po skončení přijde
	 * {@link VyletyZmenenyEvent}.
	 */
	public boolean isPrepina() {
		return prepina;
	}

	/** Vrací false, když chybu hlásit nemá: načítalo se po operaci, jejíž chyba už se ukázala, a v programu zůstává původní výlet. */
	boolean nacitaniSelhalo(final int generace) {
		if (generace == generaceNacitani && prepina) {
			prepina = false;
			fire(new VyletyZmenenyEvent(this));
		}
		return generace != generacePoChybe;
	}

	/** Operace s výlety jdou za rozepsanými zápisy. */
	private <T> CompletableFuture<T> proved(final boolean prenacist, final Callable<T> uloha) {
		final CompletableFuture<T> budoucnost = new CompletableFuture<>();
		if (prepina) {
			budoucnost.completeExceptionally(new IllegalStateException("Výlet se právě přepíná."));
			return budoucnost;
		}
		prepina = prenacist;
		zapisovac.execute(() -> {
			T vysledek = null;
			Throwable chyba = null;
			if (prenacist) {
				// Patří výletu, který se opouští, ten nový nesmí přepsat.
				nezapsany = null;
				snimekKZapisu.set(null);
			}
			try {
				vysledek = uloha.call();
			} catch (final Exception e) {
				chyba = e;
			}
			final T v = vysledek;
			final Throwable ch = chyba;
			SwingUtilities.invokeLater(() -> {
				if (prenacist) {
					startLoadingVylet(posledniVsechny);
					if (ch != null) {
						generacePoChybe = generaceNacitani;
					}
				}
				fire(new VyletyZmenenyEvent(this));
				if (ch == null) {
					budoucnost.complete(v);
				} else {
					budoucnost.completeExceptionally(ch);
				}
			});
		});
		return budoucnost;
	}

	public void removeAll(final EVylet evyl) {
		if (prepina) {
			return;
		}
		vylet.removeAll(evyl);
		ulozit(v -> v.removeAll(evyl));
		onChange(null, null, null);
	}

	public void setNewVylet(final Vylet newvylet) {
		vylet = newvylet;
		fire(new VyletChangeEvent(this, null, null, null));
	}

	/**
	 * @param vsechny
	 */
	public void startLoadingVylet(final KesBag vsechny) {
		posledniVsechny = vsechny;
		final VyletLoadSwingWorker worker = new VyletLoadSwingWorker(this, vsechny, ++generaceNacitani, pocetZmen);
		worker.execute();
	}

	/** Přečte výlet ze souboru až po dokončení všech zápisů, které před ním čekají. */
	Vylet nactiPoZapisech(final KesBag vsechny) throws InterruptedException, ExecutionException {
		return zapisovac.submit(() -> {
			final Vylet nacteny = vyletovyZperzistentnovac.immediatlyNactiVylet(vsechny);
			nezapsany = null; // od teď platí obsah souboru
			return nacteny;
		}).get();
	}

	void prevezmiNactenyVylet(final Vylet nacteny, final int generace, final int pocetZmenPriStartu) {
		if (generace != generaceNacitani) {
			return; // mezitím začalo novější načítání
		}
		if (pocetZmenPriStartu != pocetZmen) {
			// Změny během načítání jsou už zapsané v souboru, načte se znovu i s nimi.
			startLoadingVylet(posledniVsechny);
			return;
		}
		final List<Consumer<Vylet>> odlozene = zmenyPredNactenim;
		zmenyPredNactenim = null;
		if (odlozene != null) {
			odlozene.forEach(zmena -> zmena.accept(nacteny));
		}
		setNewVylet(nacteny);
		bezSnimku = false;
		if (prepina) {
			prepina = false;
			fire(new VyletyZmenenyEvent(this));
		}
		if (odlozene != null && !odlozene.isEmpty()) {
			ulozit(null);
		}
	}

	private void ulozit(final Consumer<Vylet> zmena) {
		if (zmenyPredNactenim != null) {
			zmenyPredNactenim.add(zmena);
			return;
		}
		pocetZmen++;
		bezSnimku = true;
		final List<List<String>> novy = snimek();
		final boolean zapisCeka = snimekKZapisu.getAndSet(novy) != null;
		bezSnimku = false;
		if (!zapisCeka) {
			zapisovac.execute(() -> {
				final List<List<String>> snimek = snimekKZapisu.getAndSet(null);
				if (snimek != null) {
					try {
						zapis(snimek);
						zapisSelhal = false;
					} catch (final RuntimeException e) {
						// Celý výlet se zapíše znovu při další změně, hlásit stačí jednou.
						if (!zapisSelhal) {
							zapisSelhal = true;
							FExceptionDumper.dump(new IOException(e.getMessage() + ": " + e.getCause()
									+ ". Výlet zůstává v programu a zkusí se uložit znovu při další změně nebo při ukončení programu; zkontrolujte, jestli jde do složky zapisovat.", e), EExceptionSeverity.DISPLAY,
									"Zápis výletu");
						}
					}
				}
			});
		}
	}

	private List<List<String>> snimek() {
		return Arrays.asList(vylet.kody(EVylet.ANO), vylet.kody(EVylet.NE));
	}

	private void zapis(final List<List<String>> snimek) {
		nezapsany = snimek;
		vyletovyZperzistentnovac.immediatlyZapisVylet(snimek.get(0), snimek.get(1));
		nezapsany = null;
	}

	/** Při ukončení programu počká na rozepsané zápisy a zkusí znovu ten, který se nepovedl. */
	void dopisNaDisk() {
		dopisNaDisk(10_000);
	}

	void dopisNaDisk(final long nejdeleMs) {
		zapisovac.shutdown();
		try {
			if (!zapisovac.awaitTermination(nejdeleMs, TimeUnit.MILLISECONDS)) {
				log.warn("Zápis výletu se do ukončení programu nestihl.");
				return; // zápis pořád běží, druhý by se s ním překryl
			}
			final List<List<String>> nepredany = snimekKZapisu.getAndSet(null); // předání vláknu selhalo, je novější než nezapsaný
			final List<List<String>> snimek = bezSnimku ? snimek() : nepredany != null ? nepredany : nezapsany;
			if (snimek != null) {
				zapis(snimek);
			}
		} catch (final InterruptedException e) {
			Thread.currentThread().interrupt();
		} catch (final RuntimeException | Error e) {
			// Nezachycená chyba by znovu volala System.exit a ukončování by se zaseklo.
			log.error("Výlet se nepodařilo dopsat při ukončení programu.", e);
		}
	}

	/*
	 * (non-Javadoc)
	 *
	 * @see cz.geokuk.program.Model0#initAndFire()
	 */
	@Override
	protected void initAndFire() {
		setNewVylet(new Vylet());
	}

	private void onChange(final Kesoid kes, final EVylet evylPuvodni, final EVylet evyl) {
		if (!SwingUtilities.isEventDispatchThread()) {
			return;
		}
		fire(new VyletChangeEvent(this, kes, evyl, evylPuvodni));
	}

}
