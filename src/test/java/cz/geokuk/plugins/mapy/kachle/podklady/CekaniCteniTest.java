package cz.geokuk.plugins.mapy.kachle.podklady;

import java.util.concurrent.TimeUnit;

import org.junit.Assert;
import org.junit.Test;
import org.tmatesoft.sqljet.core.table.ISqlJetBusyHandler;

import cz.geokuk.plugins.mapy.kachle.podklady.KachleDBManager.CekaniCteni;

/** Čtení z cache dlaždic čeká na zámek jiného programu celkem nejvýš {@link KachleDBManager#CEKANI_CTENI_MS}. */
public class CekaniCteniTest {

	private static final long CEKANI = KachleDBManager.CEKANI_CTENI_MS;

	/** Projde fáze zámku tak, jak je SqlJet zkouší: každou od pokusu 0, dokud handler nevzdá. */
	private static long cekejFaze(final ISqlJetBusyHandler handler, final int fazi) {
		final long zacatek = System.nanoTime();
		for (int faze = 0; faze < fazi; faze++) {
			for (int pokus = 0; handler.call(pokus); pokus++) {
				Assert.assertTrue("handler vzdá", pokus < 10_000);
			}
		}
		return TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - zacatek);
	}

	@Test(timeout = 10_000)
	public void viceFaziZamkuCekaCelkemJednou() {
		final long trvalo = cekejFaze(new CekaniCteni(CEKANI, Thread::sleep), 3);
		Assert.assertTrue("na zámek se čeká: " + trvalo + " ms", trvalo >= CEKANI - 10);
		Assert.assertTrue("tři fáze zámku nečekají třikrát: " + trvalo + " ms", trvalo < 2 * CEKANI);
	}

	@Test(timeout = 10_000)
	public void protazeneUspaniNeprodlouziCekani() {
		final long trvalo = cekejFaze(new CekaniCteni(CEKANI, ms -> Thread.sleep(ms + 40)), 1);
		Assert.assertTrue("protažené uspání nezmnoží čekání: " + trvalo + " ms", trvalo < 2 * CEKANI);
	}

	@Test(timeout = 10_000)
	public void preruseniCekaniUkonci() {
		final CekaniCteni handler = new CekaniCteni(CEKANI, ms -> {
			throw new InterruptedException();
		});
		Assert.assertFalse(handler.call(0));
	}
}
