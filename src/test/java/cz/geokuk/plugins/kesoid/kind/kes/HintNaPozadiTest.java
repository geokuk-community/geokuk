package cz.geokuk.plugins.kesoid.kind.kes;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.concurrent.*;
import java.util.function.Supplier;

import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;

import org.junit.*;

import cz.geokuk.plugins.kesoid.Wpt;

/** Hint se čte z databáze jiného programu mimo vlákno událostí. */
public class HintNaPozadiTest {

	private final BlockingQueue<String> zpravy = new LinkedBlockingQueue<>();
	private final CountDownLatch zamek = new CountDownLatch(1);
	private volatile boolean videt = true;
	private JKesDetail detail;

	@Before
	public void setUp() throws Exception {
		SwingUtilities.invokeAndWait(() -> detail = new JKesDetail() {
			private static final long serialVersionUID = 1L;

			@Override
			boolean jeVidet() {
				return videt;
			}

			@Override
			void info(final String text) {
				zpravy.add("info " + text);
			}

			@Override
			void chyba(final String text) {
				zpravy.add("chyba " + text);
			}
		});
	}

	@After
	public void uklid() {
		zamek.countDown();
	}

	private static Wpt kes(final Supplier<String> hint) {
		final Kes kes = new Kes();
		kes.setIdentifier("GC1");
		kes.setSize(EKesSize.REGULAR);
		kes.setDifficulty(EKesDiffTerRating.ONE);
		kes.setTerrain(EKesDiffTerRating.ONE);
		kes.setHintZDatabaze(kod -> hint.get());
		final Wpt wpt = new Wpt();
		wpt.setName("GC1");
		kes.addWpt(wpt);
		return wpt;
	}

	/** Hint, který se přečte, až test uvolní zámek. */
	private String poUvolneni(final String hint) {
		Assert.assertFalse("čte se ve vlákně událostí", SwingUtilities.isEventDispatchThread());
		try {
			Assert.assertTrue(zamek.await(60, TimeUnit.SECONDS));
		} catch (final InterruptedException e) {
			throw new IllegalStateException(e);
		}
		return hint;
	}

	private void vyberAKlikni(final Wpt wpt) throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			detail.napln(wpt);
			detail.tlacitkoHint().doClick();
		});
	}

	private boolean tlacitkoZapnute() throws Exception {
		final boolean[] zapnute = new boolean[1];
		SwingUtilities.invokeAndWait(() -> zapnute[0] = detail.tlacitkoHint().isEnabled());
		return zapnute[0];
	}

	private String zprava() throws Exception {
		return zpravy.poll(60, TimeUnit.SECONDS);
	}

	@Test
	public void behemCekaniNaDatabaziOknoReaguje() throws Exception {
		final Wpt wpt = kes(() -> poUvolneni("Pod <kamenem>"));
		vyberAKlikni(wpt);
		Assert.assertFalse("podruhé se neklikne", tlacitkoZapnute());
		SwingUtilities.invokeAndWait(() -> detail.napln(wpt));
		Assert.assertFalse("stejná keš se dál čte", tlacitkoZapnute());
		Assert.assertTrue(zpravy.isEmpty());
		zamek.countDown();
		Assert.assertEquals("info " + cz.geokuk.util.lang.FString.text("Pod <kamenem>"), zprava());
		Assert.assertTrue(tlacitkoZapnute());
	}

	@Test
	public void kesBezHintu() throws Exception {
		vyberAKlikni(kes(() -> null));
		Assert.assertEquals("info Keš nemá hint.", zprava());
		Assert.assertFalse(tlacitkoZapnute());
	}

	@Test
	public void chybaCteniSeUkazeAJdeZopakovat() throws Exception {
		vyberAKlikni(kes(() -> {
			throw new UncheckedIOException(new IOException("zamčeno"));
		}));
		Assert.assertEquals("chyba zamčeno", zprava());
		Assert.assertTrue(tlacitkoZapnute());
	}

	/** Uživatel mezitím vybral jinou keš: hint první se nad ní neukáže. */
	@Test
	public void hintJineKeseSeZahodi() throws Exception {
		final CompletableFuture<SwingWorker<?, ?>> prvni = new CompletableFuture<>();
		vyberAKlikni(kes(() -> poUvolneni("první")));
		SwingUtilities.invokeAndWait(() -> prvni.complete(detail.cteniHintu()));
		SwingUtilities.invokeAndWait(() -> detail.napln(kes(() -> "druhá")));
		Assert.assertTrue("hint druhé jde zobrazit", tlacitkoZapnute());
		final CountDownLatch dokonceno = new CountDownLatch(1);
		prvni.get().addPropertyChangeListener(e -> {
			if (e.getNewValue() == SwingWorker.StateValue.DONE) {
				dokonceno.countDown();
			}
		});
		zamek.countDown();
		Assert.assertTrue(dokonceno.await(60, TimeUnit.SECONDS));
		SwingUtilities.invokeAndWait(() -> {});
		Assert.assertTrue(zpravy.toString(), zpravy.isEmpty());
	}

	@Test
	public void poZavreniDetailuSeNicNeukaze() throws Exception {
		videt = false;
		final Wpt wpt = kes(() -> "hint");
		vyberAKlikni(wpt);
		while (!tlacitkoZapnute()) {
			Thread.sleep(10);
		}
		Assert.assertTrue(zpravy.toString(), zpravy.isEmpty());
	}
}
