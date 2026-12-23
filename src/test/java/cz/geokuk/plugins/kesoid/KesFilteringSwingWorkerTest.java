package cz.geokuk.plugins.kesoid;

import java.util.*;
import java.util.concurrent.*;
import java.util.function.Predicate;

import org.junit.*;

import cz.geokuk.framework.Event0;
import cz.geokuk.framework.ProgressModel;
import cz.geokuk.plugins.kesoid.importek.ImportKesiTestPristup;
import cz.geokuk.plugins.kesoid.mvc.*;

/** Filtrování na pozadí: výsledek přijde událostí, zrušené filtrování neohlásí nic. */
public class KesFilteringSwingWorkerTest {

	private static final long LIMIT_S = 20;

	private final BlockingQueue<KeskyVyfiltrovanyEvent> vysledky = new LinkedBlockingQueue<>();
	private final KesoidFilterModel filtr = new KesoidFilterModel();
	private final ProgressModel prubeh = new ProgressModel() {
		@Override
		public void fire(final Event0<?> udalost) {}
	};
	private final KesoidModel model = new KesoidModel() {
		@Override
		public void fire(final Event0<?> udalost) {
			if (udalost instanceof KeskyVyfiltrovanyEvent) {
				vysledky.add((KeskyVyfiltrovanyEvent) udalost);
			}
		}

		/** Časovač ikon v modelu by po nastavení umístění začal načítat ikony. */
		@Override
		public KesoidUmisteniSouboru getUmisteniSouboru() {
			return null;
		}
	};
	private KesBag vsechny;

	@Before
	public void setUp() throws Exception {
		vsechny = ImportKesiTestPristup.importuj(ImportKesiTestPristup.kesBezHodnoceni("GC1111"), ImportKesiTestPristup.kesBezHodnoceni("GC2222"),
				ImportKesiTestPristup.kesBezHodnoceni("GC3333"));
		filtr.setFilterDefinition(new FilterDefinition());
	}

	/** Filtrování, které dá vědět, že je vyřízené i na EDT. */
	private final class Filtrovani extends KesFilteringSwingWorker {
		private final CountDownLatch vyrizeno = new CountDownLatch(1);

		private Filtrovani() {
			super(vsechny, filtr, model, prubeh);
		}

		@Override
		protected void donex() throws InterruptedException, ExecutionException {
			try {
				super.donex();
			} finally {
				vyrizeno.countDown();
			}
		}
	}

	private Filtrovani spust(final Predicate<Kesoid> podminka) {
		filtr.setDoplnkovyFiltr(podminka);
		final Filtrovani filtrovani = new Filtrovani();
		filtrovani.execute();
		return filtrovani;
	}

	private static Set<String> kody(final KesBag bag) {
		final Set<String> kody = new TreeSet<>();
		for (final Kesoid kesoid : bag.getKesoidy()) {
			kody.add(kesoid.getIdentifier());
		}
		return kody;
	}

	@Test
	public void ohlasiVyhovujiciIVsechny() throws Exception {
		spust(k -> !k.getIdentifier().equals("GC2222"));
		final KeskyVyfiltrovanyEvent udalost = vysledky.poll(LIMIT_S, TimeUnit.SECONDS);
		Assert.assertNotNull("výsledek nepřišel", udalost);
		Assert.assertEquals(new TreeSet<>(Arrays.asList("GC1111", "GC3333")), kody(udalost.getFiltrovane()));
		Assert.assertSame(vsechny, udalost.getVsechny());
		Assert.assertEquals("zdroj se filtrováním nemění", 3, vsechny.getKesoidy().size());
		Assert.assertEquals("výsledek jde hledat v mapě", 2, udalost.getFiltrovane().getIndexator().count(cz.geokuk.util.index2d.BoundingRect.ALL));
	}

	@Test
	public void nicNevyhovujeJePrazdnyVysledek() throws Exception {
		spust(k -> false);
		final KeskyVyfiltrovanyEvent udalost = vysledky.poll(LIMIT_S, TimeUnit.SECONDS);
		Assert.assertNotNull("výsledek nepřišel", udalost);
		Assert.assertEquals(Collections.emptySet(), kody(udalost.getFiltrovane()));
	}

	/** Zrušené filtrování skončí u první další keše a jeho výsledek by přepsal novější. */
	@Test
	public void zruseneNicNeohlasiADalNefiltruje() throws Exception {
		final CountDownLatch bezi = new CountDownLatch(1);
		final CountDownLatch pokracuj = new CountDownLatch(1);
		final Set<String> posouzene = ConcurrentHashMap.newKeySet();
		final Filtrovani filtrovani = spust(k -> {
			posouzene.add(k.getIdentifier());
			bezi.countDown();
			try {
				return pokracuj.await(LIMIT_S, TimeUnit.SECONDS);
			} catch (final InterruptedException e) {
				return true;
			}
		});
		Assert.assertTrue(bezi.await(LIMIT_S, TimeUnit.SECONDS));
		filtrovani.cancel(false);
		pokracuj.countDown();
		Assert.assertTrue(filtrovani.vyrizeno.await(LIMIT_S, TimeUnit.SECONDS));
		Assert.assertTrue(vysledky.isEmpty());
		Assert.assertEquals(posouzene.toString(), 1, posouzene.size());
	}
}
