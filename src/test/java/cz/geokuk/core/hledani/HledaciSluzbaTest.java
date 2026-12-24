package cz.geokuk.core.hledani;

import static com.google.common.truth.Truth.assertThat;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import java.util.regex.PatternSyntaxException;

import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;

import org.junit.Assert;
import org.junit.Test;

import cz.geokuk.core.coordinates.Wgs;

/**
 * Rychlé psaní do Najdi keš spouští hledání po každém znaku. Výsledek staršího hledání nesmí přepsat výsledek novějšího.
 */
public class HledaciSluzbaTest {

	private static final long CEKANI_S = 10;

	/** Nalezenec, který si pamatuje vzorek, kterým byl nalezen. */
	private static class Nalez extends Nalezenec0 {
		final String vzorek;

		Nalez(final String vzorek) {
			this.vzorek = vzorek;
		}

		@Override
		public Wgs getWgs() {
			return new Wgs(50, 14);
		}
	}

	private static class Podminka extends HledaciPodminka0 {
		Podminka(final String vzorek) {
			setVzorek(vzorek);
		}
	}

	/** Hledač, jehož hledání pro daný vzorek skončí, až ho test pustí; přerušení (cancel) ignoruje jako dlouhý průchod keší. */
	private final Map<String, CountDownLatch> pusteni = new ConcurrentHashMap<>();

	private Hledac0<Nalez> hledac() {
		return new Hledac0<>() {
			@Override
			public List<Nalez> hledej(final HledaciPodminka0 podm) {
				final String vzorek = podm.getVzorek();
				final CountDownLatch latch = pusteni.get(vzorek);
				boolean preruseno = false;
				while (true) {
					try {
						latch.await();
						break;
					} catch (final InterruptedException e) {
						preruseno = true;
					}
				}
				final List<Nalez> list = new ArrayList<>(Collections.singletonList(new Nalez(vzorek)));
				if (preruseno) {
					Thread.currentThread().interrupt();
				}
				return list;
			}
		};
	}

	private void pripravVzorek(final String vzorek) {
		pusteni.put(vzorek, new CountDownLatch(1));
	}

	/**
	 * Latch, který se uvolní, až EDT zpracuje dokončení hledání. Stav DONE nastaví SwingWorker hned po doběhnutí, ale done() i oznámení o změně stavu
	 * posílá na EDT později a v tomto pořadí. Volat na EDT po spuštění hledání.
	 */
	private static CountDownLatch poDokonceni(final Hledac0<?> hledac) {
		cekej(() -> hledac.getFuture() != null); // Future dostane hledač až na začátku hledání na pozadí
		final CountDownLatch latch = new CountDownLatch(1);
		((SwingWorker<?, ?>) hledac.getFuture()).addPropertyChangeListener(ev -> {
			if ("state".equals(ev.getPropertyName()) && ev.getNewValue() == SwingWorker.StateValue.DONE) {
				latch.countDown();
			}
		});
		return latch;
	}

	private static void cekej(final BooleanSupplier podminka) {
		final long konec = System.nanoTime() + TimeUnit.SECONDS.toNanos(CEKANI_S);
		while (!podminka.getAsBoolean() && System.nanoTime() < konec) {
			Thread.onSpinWait();
		}
		assertThat(podminka.getAsBoolean()).isTrue();
	}

	@Test
	public void zastaralyVysledekNeprepiseNovejsi() throws Exception {
		final HledaciSluzba sluzba = new HledaciSluzba();
		final List<String> doruceno = Collections.synchronizedList(new ArrayList<>());
		final CountDownLatch dorucenoPosledni = new CountDownLatch(1);
		final RefreshorVysledkuHledani<Nalez> refreshor = vysledek -> {
			final String vzorek = vysledek.nalezenci.get(0).vzorek;
			doruceno.add(vzorek);
			if (vzorek.equals("GC1")) {
				dorucenoPosledni.countDown();
			}
		};
		for (final String vzorek : new String[] { "G", "GC", "GC1" }) {
			pripravVzorek(vzorek);
		}

		// Psaní po znacích: každý znak spustí nové hledání a zruší předchozí.
		// Hledání „G“ doběhne na pozadí dřív, než EDT zpracuje jeho dokončení, takže už nejde zrušit.
		final Hledac0<Nalez> hledacG = hledac();
		final Hledac0<Nalez> hledacGC = hledac();
		final CountDownLatch[] dokonceno = new CountDownLatch[2];
		SwingUtilities.invokeAndWait(() -> {
			sluzba.spustHledani(hledacG, new Podminka("G"), refreshor);
			dokonceno[0] = poDokonceni(hledacG);
			pusteni.get("G").countDown();
			cekej(() -> hledacG.getFuture().isDone());
			sluzba.spustHledani(hledacGC, new Podminka("GC"), refreshor);
			dokonceno[1] = poDokonceni(hledacGC);
		});
		assertThat(dokonceno[0].await(CEKANI_S, TimeUnit.SECONDS)).isTrue(); // EDT zpracoval dokončení hledání „G“
		SwingUtilities.invokeAndWait(() -> sluzba.spustHledani(hledac(), new Podminka("GC1"), refreshor));

		// Nejnovější hledání doběhne první, starší „GC“ (víc nálezů se déle řadí) až po něm.
		pusteni.get("GC1").countDown();
		assertThat(dorucenoPosledni.await(CEKANI_S, TimeUnit.SECONDS)).isTrue();
		pusteni.get("GC").countDown();
		assertThat(dokonceno[1].await(CEKANI_S, TimeUnit.SECONDS)).isTrue();

		assertThat(doruceno).containsExactly("GC1");
	}

	/** Hledání, které čeká na povolení, a přerušení nedbá, jako dlouhé porovnávání jednoho textu. */
	private static final class Cekajici extends Hledac0<Nalezenec0> {
		private final Wgs[] mista;
		private final CountDownLatch bezi = new CountDownLatch(1);
		private final CountDownLatch dokonci = new CountDownLatch(1);
		private volatile RuntimeException chyba;

		private Cekajici(final Wgs... mista) {
			this.mista = mista;
		}

		@Override
		public List<Nalezenec0> hledej(final HledaciPodminka0 podm) {
			bezi.countDown();
			boolean cekat = true;
			while (cekat) {
				try {
					Assert.assertTrue(dokonci.await(CEKANI_S, TimeUnit.SECONDS));
					cekat = false;
				} catch (final InterruptedException e) {
					// zrušené hledání doběhne až na povolení
				}
			}
			if (chyba != null) {
				throw chyba;
			}
			final List<Nalezenec0> nalezene = new ArrayList<>();
			for (final Wgs wgs : mista) {
				nalezene.add(new Nalezenec0() {
					@Override
					public Wgs getWgs() {
						return wgs;
					}
				});
			}
			return nalezene;
		}
	}

	private final HledaciSluzba sluzba = new HledaciSluzba();
	private final BlockingQueue<VysledekHledani<Nalezenec0>> vysledky = new LinkedBlockingQueue<>();
	private final RefreshorVysledkuHledani<Nalezenec0> okno = vysledky::add;

	private Cekajici spust(final RefreshorVysledkuHledani<Nalezenec0> komu, final Wgs... mista) throws Exception {
		final Cekajici hledac = new Cekajici(mista);
		SwingUtilities.invokeAndWait(() -> {
			final HledaciPodminka0 podm = new HledaciPodminka0() {};
			podm.setStredHledani(new Wgs(50, 14));
			sluzba.spustHledani(hledac, podm, komu);
		});
		Assert.assertTrue(hledac.bezi.await(CEKANI_S, TimeUnit.SECONDS));
		return hledac;
	}

	private VysledekHledani<Nalezenec0> vysledek() throws Exception {
		final VysledekHledani<Nalezenec0> v = vysledky.poll(CEKANI_S, TimeUnit.SECONDS);
		Assert.assertNotNull("výsledek nepřišel", v);
		return v;
	}

	@Test
	public void vysledekJeSerazenyOdStredu() throws Exception {
		final Wgs daleko = new Wgs(51, 14);
		final Wgs blizko = new Wgs(50.1, 14);
		spust(okno, daleko, blizko).dokonci.countDown();
		final List<Nalezenec0> nalezenci = vysledek().nalezenci;
		Assert.assertEquals(blizko, nalezenci.get(0).getWgs());
		Assert.assertEquals(daleko, nalezenci.get(1).getWgs());
		Assert.assertEquals("na sever", 0, nalezenci.get(1).getAzimut(), 0.01);
		Assert.assertEquals(111_000, nalezenci.get(1).getVzdalenost(), 1000);
	}

	@Test
	public void vadnyVyrazSePredaJakoChyba() throws Exception {
		final Cekajici hledac = spust(okno);
		hledac.chyba = new PatternSyntaxException("zkouška", "(", 0);
		hledac.dokonci.countDown();
		final VysledekHledani<Nalezenec0> v = vysledek();
		Assert.assertSame(hledac.chyba, v.exception);
		Assert.assertNull(v.nalezenci);
	}

	@Test
	public void hledaniJinehoOknaSeNezrusi() throws Exception {
		final BlockingQueue<VysledekHledani<Nalezenec0>> jineVysledky = new LinkedBlockingQueue<>();
		final Cekajici prvni = spust(okno, new Wgs(50, 14));
		final Cekajici jine = spust(jineVysledky::add);
		Assert.assertFalse(prvni.getFuture().isCancelled());
		prvni.dokonci.countDown();
		Assert.assertEquals(1, vysledek().nalezenci.size());
		jine.dokonci.countDown();
		Assert.assertNotNull(jineVysledky.poll(CEKANI_S, TimeUnit.SECONDS));
	}
}
