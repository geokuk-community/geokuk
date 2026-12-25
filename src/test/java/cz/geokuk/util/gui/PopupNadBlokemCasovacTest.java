package cz.geokuk.util.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;

import org.junit.Assume;
import org.junit.Test;

/**
 * Výjimka z obsahu popupu nezasekne skutečný časovač hlídání: koalescující {@link javax.swing.Timer} by po výjimce z akce už netikl a popup by se do restartu
 * neotevřel. Chyba se nahlásí jen jednou. První test potřebuje displej, druhý běží jen bez něj.
 */
public class PopupNadBlokemCasovacTest {

	@Test(timeout = 30000)
	public void vyjimkaZObsahuNezaseknePopupy() throws Exception {
		Assume.assumeFalse("časovač hlídá polohu myši, bez displeje nejde", java.awt.GraphicsEnvironment.isHeadless());
		final List<Throwable> nahlasene = new CopyOnWriteArrayList<>();
		final Thread.UncaughtExceptionHandler puvodni = Thread.getDefaultUncaughtExceptionHandler();
		Thread.setDefaultUncaughtExceptionHandler((vlakno, t) -> nahlasene.add(t));
		final JPanel blok = new JPanel();
		final JPanel obsah = new JPanel();
		final PopupNadBlokem popup = new PopupNadBlokem(blok, () -> {});
		try {
			final AtomicInteger pokusu = new AtomicInteger();
			final CountDownLatch prvni = new CountDownLatch(1);
			final CountDownLatch druhy = new CountDownLatch(1);
			final CountDownLatch treti = new CountDownLatch(1);
			final Runnable vadneUkazani = () -> {
				final int pokus = pokusu.incrementAndGet();
				(pokus == 1 ? prvni : pokus == 2 ? druhy : treti).countDown();
				throw new IllegalStateException("obsah popupu selhal " + pokus);
			};
			SwingUtilities.invokeAndWait(() -> popup.naCil(obsah, vadneUkazani, System.currentTimeMillis()));
			assertTrue("popup se poprvé otevírá", prvni.await(10, TimeUnit.SECONDS));
			SwingUtilities.invokeAndWait(() -> popup.naCil(obsah, vadneUkazani, System.currentTimeMillis()));
			assertTrue("po chybě obsahu se popup otevírá znovu, časovač tiká", druhy.await(10, TimeUnit.SECONDS));
			SwingUtilities.invokeAndWait(() -> popup.naCil(obsah, vadneUkazani, System.currentTimeMillis()));
			assertTrue("i potřetí", treti.await(10, TimeUnit.SECONDS));
			SwingUtilities.invokeAndWait(() -> {});
			assertEquals("chyba se nahlásila jen jednou", 1, nahlasene.size());
			assertEquals("obsah popupu selhal 1", nahlasene.get(0).getMessage());
		} finally {
			SwingUtilities.invokeAndWait(popup::zastav);
			Thread.setDefaultUncaughtExceptionHandler(puvodni);
		}
	}

	/** Výjimka ze zavírací podmínky popup zavře: jinak by zůstal viset a každý tik by výjimku logoval znovu. */
	@Test(timeout = 30000)
	public void vyjimkaZDrzOtevrenyPopupZavre() throws Exception {
		Assume.assumeFalse("popup potřebuje okno a časovač polohu myši, bez displeje nejde", java.awt.GraphicsEnvironment.isHeadless());
		final List<Throwable> nahlasene = new CopyOnWriteArrayList<>();
		final Thread.UncaughtExceptionHandler puvodni = Thread.getDefaultUncaughtExceptionHandler();
		Thread.setDefaultUncaughtExceptionHandler((vlakno, t) -> nahlasene.add(t));
		final JFrame[] okno = new JFrame[1];
		final PopupNadBlokem[] popup = new PopupNadBlokem[1];
		final AtomicInteger dotazu = new AtomicInteger();
		try {
			final JPanel obsah = new JPanel();
			obsah.setPreferredSize(new java.awt.Dimension(50, 30));
			SwingUtilities.invokeAndWait(() -> {
				final JPanel blok = new JPanel();
				okno[0] = new JFrame();
				okno[0].add(blok);
				okno[0].setBounds(400, 400, 200, 100);
				okno[0].setVisible(true);
				popup[0] = new PopupNadBlokem(blok, () -> {});
				popup[0].setDrzOtevreny(() -> {
					dotazu.incrementAndGet();
					throw new IllegalStateException("fokus nejde zjistit");
				});
			});
			new java.awt.Robot().mouseMove(5, 5);
			while (!okno[0].isShowing()) {
				Thread.sleep(10);
			}
			SwingUtilities.invokeAndWait(() -> popup[0].ukaz(obsah, null, false));
			while (dotazu.get() == 0) {
				Thread.sleep(10);
			}
			final int[] poZavreni = new int[1];
			while (true) {
				SwingUtilities.invokeAndWait(() -> poZavreni[0] = popup[0].viditelny() == null ? dotazu.get() : -1);
				if (poZavreni[0] >= 0) {
					break;
				}
				Thread.sleep(10);
			}
			// Záporná podmínka: krátké pozorování, že časovač už podmínku nevolá.
			Thread.sleep(500);
			assertEquals("po zavření se podmínka už nevolá", poZavreni[0], dotazu.get());
			assertEquals("chyba se nahlásila jednou", 1, nahlasene.size());
			assertEquals("fokus nejde zjistit", nahlasene.get(0).getMessage());
		} finally {
			SwingUtilities.invokeAndWait(() -> {
				if (popup[0] != null) {
					popup[0].zastav();
				}
				if (okno[0] != null) {
					okno[0].dispose();
				}
			});
			Thread.setDefaultUncaughtExceptionHandler(puvodni);
		}
	}

	/** Error z akce časovače by ho zasekl stejně jako RuntimeException. */
	@Test(timeout = 30000)
	public void errorZObsahuNezaseknePopupy() throws Exception {
		Assume.assumeFalse("časovač hlídá polohu myši, bez displeje nejde", java.awt.GraphicsEnvironment.isHeadless());
		final List<Throwable> nahlasene = new CopyOnWriteArrayList<>();
		final Thread.UncaughtExceptionHandler puvodni = Thread.getDefaultUncaughtExceptionHandler();
		Thread.setDefaultUncaughtExceptionHandler((vlakno, t) -> nahlasene.add(t));
		final JPanel obsah = new JPanel();
		final PopupNadBlokem popup = new PopupNadBlokem(new JPanel(), () -> {});
		try {
			final CountDownLatch prvni = new CountDownLatch(1);
			final CountDownLatch druhy = new CountDownLatch(1);
			final AtomicInteger pokusu = new AtomicInteger();
			final Runnable vadneUkazani = () -> {
				(pokusu.incrementAndGet() == 1 ? prvni : druhy).countDown();
				throw new ExceptionInInitializerError("obsah popupu selhal");
			};
			SwingUtilities.invokeAndWait(() -> popup.naCil(obsah, vadneUkazani, System.currentTimeMillis()));
			assertTrue(prvni.await(10, TimeUnit.SECONDS));
			SwingUtilities.invokeAndWait(() -> popup.naCil(obsah, vadneUkazani, System.currentTimeMillis()));
			assertTrue("po chybě se popup otevírá znovu, časovač tiká", druhy.await(10, TimeUnit.SECONDS));
			SwingUtilities.invokeAndWait(() -> {});
			assertEquals(1, nahlasene.size());
			assertNull(popup.viditelny());
		} finally {
			SwingUtilities.invokeAndWait(popup::zastav);
			Thread.setDefaultUncaughtExceptionHandler(puvodni);
		}
	}

	/**
	 * Výjimka mimo obsah popupu (bez displeje ji hodí už zjištění polohy myši): nahlásí se jednou, čekající popup se zruší a časovač se zastaví, takže chybu
	 * nehlásí dál dvacetkrát za sekundu. Další chyba po novém najetí na cíl se už jen zaloguje.
	 */
	@Test(timeout = 30000)
	public void vyjimkaMimoObsahZastaviHlidani() throws Exception {
		Assume.assumeTrue("bez displeje hodí výjimku už zjištění polohy myši", java.awt.GraphicsEnvironment.isHeadless());
		final List<Throwable> nahlasene = new CopyOnWriteArrayList<>();
		final Thread.UncaughtExceptionHandler puvodni = Thread.getDefaultUncaughtExceptionHandler();
		Thread.setDefaultUncaughtExceptionHandler((vlakno, t) -> nahlasene.add(t));
		final JPanel blok = new JPanel();
		final JPanel obsah = new JPanel();
		final PopupNadBlokem popup = new PopupNadBlokem(blok, () -> {});
		final java.lang.reflect.Field pole = PopupNadBlokem.class.getDeclaredField("hlidani");
		pole.setAccessible(true);
		final javax.swing.Timer hlidani = (javax.swing.Timer) pole.get(popup);
		try {
			final AtomicInteger ukazani = new AtomicInteger();
			for (int pokus = 1; pokus <= 2; pokus++) {
				SwingUtilities.invokeAndWait(() -> popup.naCil(obsah, ukazani::incrementAndGet, System.currentTimeMillis()));
				final long konec = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
				final boolean[] ceka = { true, true };
				while ((ceka[0] || ceka[1]) && System.nanoTime() < konec) {
					Thread.sleep(10);
					SwingUtilities.invokeAndWait(() -> {
						ceka[0] = popup.otevira(obsah);
						ceka[1] = hlidani.isRunning();
					});
				}
				assertTrue("po chybě se čekající popup zrušil (pokus " + pokus + ")", !ceka[0]);
				assertTrue("po chybě se časovač zastavil (pokus " + pokus + ")", !ceka[1]);
			}
			SwingUtilities.invokeAndWait(() -> {});
			assertEquals("chyba se nahlásila jen jednou", 1, nahlasene.size());
			assertTrue(nahlasene.get(0) instanceof java.awt.HeadlessException);
			assertEquals("obsah se bez polohy myši neukázal", 0, ukazani.get());
		} finally {
			SwingUtilities.invokeAndWait(popup::zastav);
			Thread.setDefaultUncaughtExceptionHandler(puvodni);
		}
	}
}
