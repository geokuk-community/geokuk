package cz.geokuk.plugins.kesoid.genetika;

import java.util.*;
import java.util.concurrent.*;
import java.util.function.Consumer;

import org.junit.*;

/** Genotypy zakládá načítání keší, vlákno ikon i EDT zároveň. */
public class SoubehGenotypuTest {

	private final Genom genom = new Genom();
	private final ExecutorService vlakna = Executors.newFixedThreadPool(4);

	@After
	public void tearDown() {
		vlakna.shutdownNow();
	}

	/** Druhé vlákno chce jiný genotyp téhož druhu přesně ve chvíli, kdy první svůj zakládá. */
	@Test
	public void dveVlaknaZakladajiGenotypTehozDruhu() throws Exception {
		final Druh druh = genom.UNIVERZALNI_DRUH;
		final List<Future<Genotyp>> druhe = new ArrayList<>();
		final Set<Alela> alely = new HashSet<>(Collections.singleton(genom.ALELA_fnd)) {
			private static final long serialVersionUID = 1L;

			@Override
			public void forEach(final Consumer<? super Alela> akce) {
				final Future<Genotyp> f = vlakna.submit(() -> druh.genotyp(Collections.singleton(genom.ALELA_own)));
				druhe.add(f);
				try {
					f.get(300, TimeUnit.MILLISECONDS);
					Assert.fail("druhé vlákno nečekalo, až první genotyp vznikne");
				} catch (final TimeoutException e) {
					// Druhé vlákno správně čeká.
				} catch (final InterruptedException | ExecutionException e) {
					throw new IllegalStateException(e);
				}
				super.forEach(akce);
			}
		};
		final Genotyp prvni = druh.genotyp(alely);
		final Genotyp druhy = druhe.get(0).get(10, TimeUnit.SECONDS);
		Assert.assertNotEquals("každý genotyp má svůj index", prvni.getIndex(), druhy.getIndex());
		Assert.assertSame(prvni, druh.genotyp(Collections.singleton(genom.ALELA_fnd)));
		Assert.assertSame(druhy, druh.genotyp(Collections.singleton(genom.ALELA_own)));
	}

	/** Pole přechodů roste, nový přechod se proto ukládá celý pod zámkem druhu; uložený se čte bez zámku. */
	@Test
	public void novyPrechodCekaNaZamekDruhu() throws Exception {
		final Druh druh = genom.UNIVERZALNI_DRUH;
		final Genotyp vychozi = druh.genotypVychozi();
		final Genotyp ulozeny = vychozi.with(genom.ALELA_fnd);
		final FutureTask<Genotyp> novy = new FutureTask<>(() -> vychozi.with(genom.ALELA_own));
		final Thread vlakno = new Thread(novy, "nový přechod");
		synchronized (druh) {
			Assert.assertSame(ulozeny, vlakna.submit(() -> vychozi.with(genom.ALELA_fnd)).get(10, TimeUnit.SECONDS));
			vlakno.start();
			for (int i = 0; i < 1000 && vlakno.getState() != Thread.State.BLOCKED; i++) {
				Thread.sleep(10);
			}
			final StackTraceElement ceka = vlakno.getStackTrace()[0];
			Assert.assertEquals("na zámek se čeká před výpočtem i uložením přechodu", "Genotyp.with", ceka.getClassName().replaceAll(".*\\.", "") + "." + ceka.getMethodName());
		}
		Assert.assertSame(druh.genotyp(Collections.singleton(genom.ALELA_own)), novy.get(10, TimeUnit.SECONDS));
	}

	@Test
	public void stejneAlelyDajiVeVsechVlaknechTentyzGenotyp() throws Exception {
		for (int kolo = 0; kolo < 300; kolo++) {
			final Genom g = new Genom();
			final List<Alela> alely = Arrays.asList(g.ALELA_gc, g.ALELA_fnd, g.ALELA_arch, g.ALELA_other, g.ALELA_mouseon, g.ALELA_v);
			final CyclicBarrier start = new CyclicBarrier(4);
			final List<Future<Genotyp>> vysledky = new ArrayList<>();
			for (int i = 0; i < 4; i++) {
				final List<Alela> poradi = new ArrayList<>(alely);
				Collections.rotate(poradi, i);
				vysledky.add(vlakna.submit(() -> {
					start.await();
					return g.UNIVERZALNI_DRUH.genotypVychozi().with(poradi);
				}));
			}
			final Genotyp prvni = vysledky.get(0).get(10, TimeUnit.SECONDS);
			for (final Future<Genotyp> f : vysledky) {
				Assert.assertSame(prvni, f.get(10, TimeUnit.SECONDS));
			}
		}
	}
}
