package cz.geokuk.core.program;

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

	@Test
	public void upozorniJednouProKazdouVelikost() {
		Assert.assertTrue(MalaPamet.maUpozornit(512, pref));
		Assert.assertFalse("stejná paměť podruhé", MalaPamet.maUpozornit(512, pref));
		Assert.assertTrue("jiná malá paměť", MalaPamet.maUpozornit(256, pref));
	}

	@Test
	public void pametOdSpoustecePostacuje() {
		Assert.assertFalse(MalaPamet.maUpozornit(1024, pref));
		Assert.assertFalse("1 GB, jak ho hlásí sériový sběrač odpadu", MalaPamet.maUpozornit(989, pref));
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
