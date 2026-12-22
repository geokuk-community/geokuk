package cz.geokuk.plugins.kesoid.mapicon;

import java.io.UnsupportedEncodingException;
import java.net.URLDecoder;

import org.junit.*;

import cz.geokuk.plugins.kesoid.EKesVztah;
import cz.geokuk.plugins.kesoid.Wpt;
import cz.geokuk.plugins.kesoid.genetika.Genom;
import cz.geokuk.plugins.kesoid.genetika.Genotyp;
import cz.geokuk.plugins.kesoid.kind.znamka.ProdejniMisto;
import cz.geokuk.plugins.kesoid.kind.znamka.Znamka;

/** Turistická známka a prodejní místo mají v sadě Standard vlastní ikonu: nemám (p4), mám a byl jsem zde (p7, přebijí obecné ikony vztahu). */
public class IkonaZnamkyTest {

	private static IkonBag bag;

	@BeforeClass
	public static void nactiSadu() throws Exception {
		bag = new IkonNacitacLoader().nacti(true, ASada.STANDARD, Zvyrazneni.VYCHOZI);
	}

	@Test
	public void nemam() throws Exception {
		Assert.assertEquals("_druh-tz_p4.png", ikona(znamka(0, false)));
	}

	@Test
	public void mam() throws Exception {
		Assert.assertEquals("_h_druh-tz_vztah-fnd_p7.png", ikona(znamka(2, false)));
		Assert.assertEquals("„mám“ má přednost před „byl jsem zde“", "_h_druh-tz_vztah-fnd_p7.png", ikona(znamka(1, true)));
	}

	@Test
	public void bylJsemZde() throws Exception {
		Assert.assertEquals("_h_druh-tz_vztah-byl_p7.png", ikona(znamka(0, true)));
	}

	/** Přepínače alel ve filtru hledají ikonu pro genotyp s jedinou alelou; nesmí to být obecná tečka. */
	@Test
	public void ikonyPrepinacu() throws Exception {
		final Genom genom = bag.getGenom();
		final Genotyp vychozi = genom.UNIVERZALNI_DRUH.genotypVychozi();
		Assert.assertEquals("_druh-tz_p4.png", soubor(vychozi.with(genom.ALELA_tz)));
		Assert.assertEquals("_h_vztah-byl_p6.png", soubor(vychozi.with(genom.ALELA_byl)));
		Assert.assertEquals("_druh-tzp_p4.png", soubor(vychozi.with(genom.ALELA_tzp)));
	}

	@Test
	public void mistoNemam() throws Exception {
		Assert.assertEquals("_druh-tzp_p4.png", ikona(misto(EKesVztah.NORMAL)));
	}

	/** Místo, kde mám všechno: p7 přebije obecnou ikonu nalezeného (p6). */
	@Test
	public void mistoMamVse() throws Exception {
		Assert.assertEquals("_h_druh-tzp_vztah-fnd_p7.png", ikona(misto(EKesVztah.FOUND)));
	}

	private static Wpt misto(final EKesVztah vztah) {
		final ProdejniMisto m = new ProdejniMisto();
		m.setVztahx(vztah);
		final Wpt wpt = new Wpt();
		wpt.setSym("Prodejní místo");
		m.addWpt(wpt);
		wpt.computeGenotypIfNotExistsForAllRing(bag.getGenom());
		return wpt;
	}

	private static Wpt znamka(final int pocetPodob, final boolean byl) {
		final Znamka z = new Znamka();
		z.setPocetPodob(pocetPodob);
		z.setBylJsemZde(byl);
		final Wpt wpt = new Wpt();
		wpt.setSym("Turistická známka");
		z.addWpt(wpt);
		wpt.computeGenotypIfNotExistsForAllRing(bag.getGenom());
		return wpt;
	}

	private static String ikona(final Wpt wpt) throws UnsupportedEncodingException {
		return soubor(wpt.getGenotyp());
	}

	private static String soubor(final Genotyp genotyp) throws UnsupportedEncodingException {
		for (final SkloAplikant aplikant : bag.getSada().getSkloAplikanti()) {
			for (final Vrstva vrstva : aplikant.sklo.vrstvy) {
				if ("5typy".equals(vrstva.nazev)) {
					final IconDef def = vrstva.locate(genotyp);
					Assert.assertNotNull("ikona pro " + genotyp, def);
					final String cesta = URLDecoder.decode(def.idp.url.getPath(), "UTF-8");
					return cesta.substring(cesta.lastIndexOf('/') + 1);
				}
			}
		}
		throw new AssertionError("sada nemá vrstvu 5typy");
	}
}
