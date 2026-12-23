package cz.geokuk.plugins.mapy.kachle.podklady;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.Assert;
import org.junit.Assume;
import org.junit.Test;

import com.google.common.cache.Cache;

import cz.geokuk.core.coordinates.Mou;
import cz.geokuk.plugins.mapy.kachle.data.*;

/** Skutečná paměťová cache získávače má velikost podle haldy a podle toho, kolik bodů dlaždice má. */
public class KachleVPametiZiskavacTest {

	@SuppressWarnings("unchecked")
	private static Cache<Ka, ?> pametovaCache(final KachleZiskavac ziskavac) throws Exception {
		final Field f = KachleZiskavac.class.getDeclaredField("kachlmap");
		f.setAccessible(true);
		return (Cache<Ka, ?>) f.get(ziskavac);
	}

	/** Halda stačí na víc než nejmenší počet dlaždic; jinak by test nic nerozlišil. */
	private static int ocekavanyPocet() {
		final int ocekavane = KachleZiskavac.maxKachliVPameti(Runtime.getRuntime().maxMemory());
		Assume.assumeTrue("halda je moc malá: " + ocekavane, ocekavane >= 2 * KachleZiskavac.MIN_KACHLI_V_PAMETI);
		return ocekavane;
	}

	/** Zaplní cache dlaždicemi daného typu a zkontroluje, kolik jich v ní zůstane. */
	@SuppressWarnings("unchecked")
	private static void zkontrolujPocet(final KachleZiskavac ziskavac, final EKaType typ, final int ocekavane) throws Exception {
		final Cache<Ka, ?> cache = pametovaCache(ziskavac);
		// Dlaždice se drží silně, aby je neuvolnil GC přes softValues.
		final List<Object> drzene = new ArrayList<>();
		final Map<Ka, Object> mapa = (Map<Ka, Object>) (Map<?, ?>) cache.asMap();
		for (int i = 0; i < ocekavane * 3; i++) {
			final Ka ka = new Ka(KaLoc.ofXyz(i % 4096, i / 4096, 12), typ);
			final Object kachlice = ziskavac.new Kachlice(ka, null, null);
			drzene.add(kachlice);
			mapa.put(ka, kachlice);
		}
		final long velikost = cache.size();
		Assert.assertTrue("v cache je " + velikost + " dlaždic, nejvýš " + ocekavane, velikost <= ocekavane);
		Assert.assertTrue("v cache je jen " + velikost + " dlaždic, má se vejít skoro " + ocekavane, velikost >= ocekavane * 0.9);
		Assert.assertEquals(3L * ocekavane, drzene.size());
	}

	@Test
	public void cacheZiskavaceMaVelikostPodleHaldy() throws Exception {
		zkontrolujPocet(new KachleZiskavac(), EKaType.TURIST_M, ocekavanyPocet());
	}

	/** Na displeji s měřítkem 200 % má dlaždice offline mapy čtyřikrát víc bodů, vejde se jich čtvrtina. */
	@Test
	public void ostrychDlazdicOfflineMapySeVejdeMene() throws Exception {
		final int ocekavane = ocekavanyPocet();
		final KachleZiskavac ziskavac = new KachleZiskavac();
		ziskavac.getOfflineMapy().nastavMeritko(2);
		zkontrolujPocet(ziskavac, EKaType.OFFLINE_MF, ocekavane / 4);
	}

	/** Online dlaždice mají na každém displeji 256 × 256 bodů. */
	@Test
	public void onlineDlazdiceNaMeritkuNezavisi() throws Exception {
		final int ocekavane = ocekavanyPocet();
		final KachleZiskavac ziskavac = new KachleZiskavac();
		ziskavac.getOfflineMapy().nastavMeritko(2);
		zkontrolujPocet(ziskavac, EKaType.TURIST_M, ocekavane);
	}

	@Test
	public void velikostDlazdiceVPameti() {
		Assert.assertEquals(256, KachleZiskavac.kbNaKachli(EKaType.TURIST_M, 2));
		Assert.assertEquals(256, KachleZiskavac.kbNaKachli(EKaType.OFFLINE_MF, 1));
		Assert.assertEquals(576, KachleZiskavac.kbNaKachli(EKaType.OFFLINE_MF, 1.5));
		Assert.assertEquals(1024, KachleZiskavac.kbNaKachli(EKaType.TRASY, 2));
	}
}
