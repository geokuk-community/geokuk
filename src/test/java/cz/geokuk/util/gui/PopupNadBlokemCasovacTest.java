package cz.geokuk.util.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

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
