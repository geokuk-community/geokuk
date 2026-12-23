package cz.geokuk.core.program;

import java.util.ArrayList;
import java.util.List;

import org.junit.*;

import cz.geokuk.framework.MyPreferences;

public class MalaPametTest {

	private MyPreferences pref;

	@Before
	public void setUp() {
		pref = MyPreferences.current().node("testMalaPamet");
	}

	@After
	public void tearDown() throws Exception {
		pref.removeNode();
	}

	/** Kolikrát se upozornění ukáže, když se fronta oken hned vyprázdní. */
	private int upozorneni(final long mb) {
		final int[] ukazano = { 0 };
		MalaPamet.zkontroluj(mb, pref, Runnable::run, () -> ukazano[0]++);
		return ukazano[0];
	}

	@Test
	public void upozorniJednouProKazdouVelikost() {
		Assert.assertEquals(1, upozorneni(512));
		Assert.assertEquals("stejná paměť podruhé", 0, upozorneni(512));
		Assert.assertEquals("jiná malá paměť", 1, upozorneni(256));
	}

	/** Program skončil dřív, než na upozornění ve frontě přišla řada, třeba s otevřeným průvodcem map. */
	@Test
	public void neukazaneUpozorneniPrijdePriDalsimStartu() {
		final List<Runnable> fronta = new ArrayList<>();
		MalaPamet.zkontroluj(512, pref, fronta::add, () -> Assert.fail("fronta čeká"));
		Assert.assertEquals(1, fronta.size());
		Assert.assertEquals(1, upozorneni(512));
	}

	@Test
	public void pametOdSpoustecePostacuje() {
		Assert.assertEquals(0, upozorneni(1024));
		Assert.assertEquals("1 GB, jak ho hlásí sériový sběrač odpadu", 0, upozorneni(989));
	}

	@Test
	public void radaPodleZpusobuSpusteni() {
		final String primo = MalaPamet.text(512, true, false);
		Assert.assertTrue(primo, primo.contains("512 MB") && primo.contains("přes start.jar"));
		Assert.assertFalse("nastavení paměti platí jen pro spouštěč", primo.contains("Paměť programu"));
		final String presSpoustec = MalaPamet.text(512, true, true);
		Assert.assertFalse(presSpoustec, presSpoustec.contains("přes start.jar"));
		final String bezSpoustece = MalaPamet.text(512, false, false);
		Assert.assertFalse(bezSpoustece, bezSpoustece.contains("přes start.jar"));
	}
}
