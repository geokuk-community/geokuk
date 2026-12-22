package cz.geokuk.core.napoveda;

import static cz.geokuk.core.napoveda.ZkontrolovatAktualizaceSwingWorker.jeNovejsi;
import static cz.geokuk.core.napoveda.ZkontrolovatAktualizaceSwingWorker.jePrechodNaStabilni;
import static cz.geokuk.core.napoveda.ZkontrolovatAktualizaceSwingWorker.nabidnout;
import static cz.geokuk.core.napoveda.ZkontrolovatAktualizaceSwingWorker.nejnovejsiVerze;
import static cz.geokuk.core.napoveda.ZkontrolovatAktualizaceSwingWorker.tlacitka;

import org.junit.Assert;
import org.junit.Test;

public class ZkontrolovatAktualizaceSwingWorkerTest {

	@Test
	public void novejsiVerze() {
		Assert.assertTrue(jeNovejsi("6.0.1", "6.0.0"));
		Assert.assertTrue(jeNovejsi("6.1.0", "6.0.9"));
		Assert.assertTrue(jeNovejsi("10.0.0", "9.9.9"));
		Assert.assertTrue(jeNovejsi("6.0.0", "5.1.1c"));
	}

	@Test
	public void stejnaNeboStarsiVerze() {
		Assert.assertFalse(jeNovejsi("6.0.0", "6.0.0"));
		Assert.assertFalse(jeNovejsi("6.0", "6.0.0"));
		Assert.assertFalse(jeNovejsi("5.1.1c", "6.0.0"));
		Assert.assertFalse(jeNovejsi("6.0.0", "6.0.1"));
	}

	@Test
	public void testovaciVerze() {
		Assert.assertTrue(jeNovejsi("6.0.1-beta.1", "6.0.0"));
		Assert.assertTrue(jeNovejsi("6.1.0-beta.1", "6.0.1-beta.5"));
		Assert.assertTrue(jeNovejsi("6.1.0", "6.0.1-beta.5"));
		Assert.assertTrue(jeNovejsi("6.0.1-beta.2", "6.0.1-beta.1"));
		Assert.assertTrue(jeNovejsi("6.0.1-beta.10", "6.0.1-beta.9"));
		Assert.assertTrue(jeNovejsi("6.0.1", "6.0.1-beta.2"));
		Assert.assertFalse(jeNovejsi("6.0.1-beta.2", "6.0.1"));
		Assert.assertFalse(jeNovejsi("6.0.1-beta.1", "6.0.1-beta.1"));
		Assert.assertFalse(jeNovejsi("6.0.0", "6.0.1-beta.1"));
	}

	/** Verze z odpovědi serveru jde do dialogu i do porovnání, neplatná se ignoruje. */
	@Test
	public void neplatneVerzeSeIgnoruji() {
		Assert.assertEquals("6.0.0", nejnovejsiVerze("[{\"tag_name\": \"v<b>9</b>\"}, {\"tag_name\": \"v6.0.0\"}]"));
		Assert.assertEquals("6.0.0", nejnovejsiVerze("[{\"tag_name\": \"v99999999999999999999.0.0\"}, {\"tag_name\": \"v6.0.0\"}]"));
		Assert.assertNull(nejnovejsiVerze("[{\"tag_name\": \"<html>\"}]"));
		Assert.assertEquals("6.3.0-beta.2", nejnovejsiVerze("[{\"tag_name\": \"v6.3.0-beta.2\"}, {\"tag_name\": \"v6.3.0-beta.1\"}]"));
	}

	@Test
	public void obriCisloVeVerziNepadne() {
		Assert.assertTrue(jeNovejsi("6.0.99999999999999999999", "6.0.0"));
	}

	@Test
	public void nejnovejsiZeSeznamu() {
		final String json = "[{\"tag_name\": \"v6.0.1-beta.1\"}, {\"tag_name\": \"v6.0.1-beta.2\"}, {\"tag_name\": \"v6.0.0\"}]";
		Assert.assertEquals("6.0.1-beta.2", nejnovejsiVerze(json));
		Assert.assertEquals("6.0.0", nejnovejsiVerze("{\"tag_name\":\"v6.0.0\",\"name\":\"x\"}"));
		Assert.assertNull(nejnovejsiVerze("[]"));
	}

	@Test
	public void navratZBety() {
		Assert.assertTrue(nabidnout("6.0.0", "6.0.1-beta.2", false, true));
		Assert.assertTrue(nabidnout("6.0.0", "6.0.1-dev.20", false, true));
		Assert.assertFalse(nabidnout("6.0.0", "6.0.1-beta.2", true, true));
		Assert.assertFalse(nabidnout("6.0.0", "6.0.0", false, true));
		Assert.assertTrue(nabidnout("6.0.1", "6.0.0", false, true));
		Assert.assertFalse(nabidnout("5.9.0", "6.0.0", false, true));
	}

	@Test
	public void navratZBetyJenPriRucniKontrole() {
		Assert.assertFalse(nabidnout("6.0.0", "6.2.0-beta.8", false, false));
		Assert.assertTrue(nabidnout("6.2.0", "6.2.0-beta.8", false, false));
		Assert.assertTrue(nabidnout("6.0.1", "6.0.0", false, false));
	}

	@Test
	public void prechodNaStabilni() {
		Assert.assertTrue(jePrechodNaStabilni("6.0.0", "6.2.0-beta.8", false));
		Assert.assertFalse(jePrechodNaStabilni("6.0.0", "6.2.0-beta.8", true));
		Assert.assertFalse(jePrechodNaStabilni("6.2.0", "6.2.0-beta.8", false));
		Assert.assertFalse(jePrechodNaStabilni("6.0.0", "6.0.1", false));
		Assert.assertFalse(jePrechodNaStabilni("6.2.0-beta.7", "6.2.0-beta.8", false));
	}

	@Test
	public void tlacitkaNoveVerze() {
		Assert.assertArrayEquals(new Object[] { "Aktualizovat", "Zobrazit na webu", "Připomenout za týden" }, tlacitka(false));
		Assert.assertArrayEquals(new Object[] { "Přejít na stabilní verzi", "Zobrazit na webu", "Zůstat u testovací verze" }, tlacitka(true));
	}

	@Test
	public void indexyTlacitek() {
		Assert.assertEquals("Aktualizovat", tlacitka(false)[ZkontrolovatAktualizaceSwingWorker.AKTUALIZOVAT]);
		Assert.assertEquals("Zobrazit na webu", tlacitka(false)[ZkontrolovatAktualizaceSwingWorker.WEB]);
		Assert.assertEquals("Připomenout za týden", tlacitka(false)[ZkontrolovatAktualizaceSwingWorker.POZDEJI]);
		Assert.assertEquals("Přejít na stabilní verzi", tlacitka(true)[ZkontrolovatAktualizaceSwingWorker.AKTUALIZOVAT]);
		Assert.assertEquals("Zůstat u testovací verze", tlacitka(true)[ZkontrolovatAktualizaceSwingWorker.POZDEJI]);
	}

	/** Odkaz „Co je nového“ v okně aktualizace jde ovládat i z klávesnice. */
	@Test
	public void odkazCoJeNovehoMaFokus() {
		final javax.swing.JComponent zprava = ZkontrolovatAktualizaceSwingWorker.zpravaSOdkazem("Je nová verze.", "6.5.0", false);
		final javax.swing.JButton odkaz = (javax.swing.JButton) java.util.Arrays.stream(zprava.getComponents()).filter(c -> c instanceof javax.swing.JButton).findFirst().get();
		Assert.assertTrue(odkaz.isFocusable());
		Assert.assertTrue(odkaz.getText().contains("6.5.0"));
	}

	@Test
	public void rucniKontrolaUkazeVysledekHned() {
		final boolean[] ukazano = { false };
		new ZkontrolovatAktualizaceSwingWorker(true, new NapovedaModel()).predej(() -> ukazano[0] = true);
		Assert.assertTrue(ukazano[0]);
	}

	/** Co ukáže ruční kontrola: nabídku nové verze, přechod na stabilní verzi, nebo hlášku bez nabídky. */
	private static String rucniKontrola(final String posledni, final String pouzivana, final boolean betaKanal) {
		if (!nabidnout(posledni, pouzivana, betaKanal, true)) {
			return ZkontrolovatAktualizaceSwingWorker.zpravaBezNabidky(posledni, pouzivana);
		}
		return jePrechodNaStabilni(posledni, pouzivana, betaKanal) ? "přechod" : "nabídka";
	}

	private static final String POSLEDNI = "je poslední distribuovanou verzí.";
	private static final String NOVEJSI = "je novější než poslední vydaná verze ";

	@Test
	public void rucniKontrolaStabilniKanal() {
		Assert.assertEquals("starší", "nabídka", rucniKontrola("6.4.3", "6.4.2", false));
		Assert.assertEquals("starší testovací", "nabídka", rucniKontrola("6.4.3", "6.4.3-beta.5", false));
		Assert.assertTrue("stejná", rucniKontrola("6.4.3", "6.4.3", false).endsWith(POSLEDNI));
		Assert.assertEquals("novější vlastní sestavení", "Používaná verze programu GeoKuk 6.5.0 " + NOVEJSI + "6.4.3.\nPoužíváte testovací verzi.",
				rucniKontrola("6.4.3", "6.5.0", false));
		Assert.assertEquals("novější testovací nabídne přechod na stabilní", "přechod", rucniKontrola("6.4.3", "6.5.0-beta.40", false));
	}

	@Test
	public void rucniKontrolaBetaKanal() {
		Assert.assertEquals("starší", "nabídka", rucniKontrola("6.5.0-beta.40", "6.5.0-beta.39", true));
		Assert.assertEquals("starší stabilní", "nabídka", rucniKontrola("6.5.0-beta.40", "6.4.3", true));
		Assert.assertTrue("stejná", rucniKontrola("6.5.0-beta.40", "6.5.0-beta.40", true).endsWith(POSLEDNI));
		Assert.assertTrue("novější testovací", rucniKontrola("6.5.0-beta.40", "6.5.0-beta.41", true).contains(NOVEJSI + "6.5.0-beta.40."));
		Assert.assertTrue("novější vlastní sestavení", rucniKontrola("6.5.0-beta.40", "6.5.0", true).contains(NOVEJSI + "6.5.0-beta.40."));
	}

	@Test
	public void automatickaKontrolaNabidneJenNovejsi() {
		for (final boolean beta : new boolean[] { false, true }) {
			Assert.assertTrue(nabidnout("6.4.3", "6.4.2", beta, false));
			Assert.assertFalse(nabidnout("6.4.3", "6.4.3", beta, false));
			Assert.assertFalse(nabidnout("6.4.3", "6.5.0", beta, false));
			Assert.assertFalse(nabidnout("6.4.3", "6.5.0-beta.40", beta, false));
		}
	}

	/** Chybějící čísla verze platí jako nuly, na kterékoli straně. */
	@Test
	public void verzeSRuznymPoctemCisel() {
		Assert.assertTrue(jeNovejsi("6.5.1", "6.5"));
		Assert.assertFalse(jeNovejsi("6.5", "6.5.1"));
		Assert.assertFalse(jeNovejsi("6.5.0", "6.5"));
		Assert.assertFalse(jeNovejsi("6.5", "6.5.0"));
		Assert.assertTrue(jeNovejsi("6.5.0-beta.1.1", "6.5.0-beta.1"));
		Assert.assertFalse(jeNovejsi("6.5.0-beta.1", "6.5.0-beta.1.1"));
	}
}
