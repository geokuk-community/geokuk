package cz.geokuk.plugins.kesoid.importek;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;

import cz.geokuk.plugins.kesoid.sestaveni.Zdroj;

/**
 * Vstup načítání pro velké databáze: záznamy z vlákna načítání předává po dávkách pomocnému vláknu, takže se další řádky čtou, zatímco se předchozí zpracovávají.
 * Pořadí záznamů zůstává. Do cílového vstupu sahá vždy jen jedno vlákno: pomocné od první předané dávky do {@link #dokonci} nebo {@link #close}, jinak vlákno
 * načítání. Databáze menší než jedna dávka se zpracuje celá na vlákně načítání.
 */
final class ZpracovaniNaPozadi implements IImportBuilder, AutoCloseable {

	private static final int VELIKOST_DAVKY = 1000;
	/** Kolik dávek smí čekat; víc by jen zabíralo paměť. */
	private static final int MAX_DAVEK = 16;

	/** Práce pro pomocné vlákno; {@code hotovo} se uvolní po zpracování, {@code konec} vlákno ukončí. */
	private record Davka(List<Zaznam> zaznamy, CountDownLatch hotovo, boolean konec) {}

	private final IImportBuilder cil;
	private final int velikostDavky;
	private final boolean naPozadi;
	private final BlockingQueue<Davka> fronta = new ArrayBlockingQueue<>(MAX_DAVEK);
	private List<Zaznam> rozdelana = new ArrayList<>();
	private Thread vlakno;

	/** Záznamy, které cílový vstup odmítl výjimkou, a první z nich; čte se až po doběhnutí dávek. */
	private int pocetChyb;
	private String prvniChybny;
	private RuntimeException prvniChyba;
	private volatile Error zavazna;

	ZpracovaniNaPozadi(final IImportBuilder cil) {
		this(cil, VELIKOST_DAVKY, Runtime.getRuntime().availableProcessors() > 1);
	}

	ZpracovaniNaPozadi(final IImportBuilder cil, final int velikostDavky, final boolean naPozadi) {
		this.cil = cil;
		this.velikostDavky = velikostDavky;
		this.naPozadi = naPozadi;
	}

	@Override
	public void init() {
		throw new UnsupportedOperationException("Cílový vstup zakládá ten, kdo ho vlastní");
	}

	@Override
	public void done() {
		throw new UnsupportedOperationException("Cílový vstup dokončí ten, kdo ho vlastní");
	}

	/** Výjimku cílového vstupu nevyhodí, vadný záznam ohlásí až {@link #dokonci}. */
	@Override
	public void pridej(final Zaznam zaznam) {
		rozdelana.add(zaznam);
		if (rozdelana.size() >= velikostDavky) {
			vyhodZavaznou();
			if (naPozadi) {
				predej(null, false);
			} else {
				zpracujRozdelanou();
			}
		}
	}

	/** Během čtení jedné databáze se nemění. */
	@Override
	public Zdroj zdroj() {
		return cil.zdroj();
	}

	/** Bezejmenných záznamů je v databázích málo, proto se na rozpracované dávky prostě počká. */
	@Override
	public String vygenerujJmeno() {
		dobehni();
		return cil.vygenerujJmeno();
	}

	/**
	 * Počká, až se zpracují všechny přidané záznamy, a vadné předá do přehledu přeskočených.
	 *
	 * @return počet vadných záznamů od minulého volání
	 */
	int dokonci(final Preskocene preskocene) {
		dobehni();
		vyhodZavaznou();
		final int pocet = pocetChyb;
		if (pocet > 0) {
			preskocene.preskoc(pocet, prvniChybny, prvniChyba);
			pocetChyb = 0;
			prvniChybny = null;
			prvniChyba = null;
		}
		return pocet;
	}

	/** Zpracuje, co se stihlo přidat (i když čtení skončilo chybou), a ukončí pomocné vlákno. */
	@Override
	public void close() {
		dobehni();
		if (vlakno != null) {
			predej(null, true);
			bezPreruseni(() -> {
				vlakno.join();
				return null;
			});
			vlakno = null;
		}
	}

	private void dobehni() {
		if (vlakno == null) {
			zpracujRozdelanou();
			return;
		}
		final CountDownLatch hotovo = new CountDownLatch(1);
		predej(hotovo, false);
		bezPreruseni(() -> {
			hotovo.await();
			return null;
		});
	}

	private void zpracujRozdelanou() {
		final List<Zaznam> davka = rozdelana;
		rozdelana = new ArrayList<>();
		zpracuj(davka);
	}

	private void predej(final CountDownLatch hotovo, final boolean konec) {
		final Davka davka = new Davka(rozdelana, hotovo, konec);
		rozdelana = new ArrayList<>();
		if (vlakno == null) {
			vlakno = new Thread(this::zpracovavej, "Zpracování kešoidů");
			vlakno.setDaemon(true);
			vlakno.start();
		}
		bezPreruseni(() -> {
			fronta.put(davka);
			return null;
		});
	}

	private void zpracovavej() {
		boolean konec = false;
		while (!konec) {
			final Davka davka = bezPreruseni(fronta::take);
			zpracuj(davka.zaznamy());
			if (davka.hotovo() != null) {
				davka.hotovo().countDown();
			}
			konec = davka.konec();
		}
	}

	/** Po závažné chybě (paměť) se zbytek jen zahazuje, aby vlákno načítání nezůstalo čekat; chybu vyhodí ono. */
	private void zpracuj(final List<Zaznam> davka) {
		for (final Zaznam zaznam : davka) {
			if (zavazna != null) {
				return;
			}
			try {
				cil.pridej(zaznam);
			} catch (final RuntimeException e) {
				if (pocetChyb++ == 0) {
					prvniChybny = zaznam.bod().jmeno();
					prvniChyba = e;
				}
			} catch (final Error e) {
				zavazna = e;
			}
		}
	}

	private void vyhodZavaznou() {
		if (zavazna != null) {
			throw zavazna;
		}
	}

	/** Dokončí čekání i při přerušení vlákna, přerušení nechá nastavené. */
	private static <T> T bezPreruseni(final Callable<T> cekani) {
		boolean preruseno = false;
		try {
			while (true) {
				try {
					return cekani.call();
				} catch (final InterruptedException e) {
					preruseno = true;
				} catch (final Exception e) {
					throw new IllegalStateException(e);
				}
			}
		} finally {
			if (preruseno) {
				Thread.currentThread().interrupt();
			}
		}
	}
}
