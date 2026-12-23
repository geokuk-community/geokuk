package cz.geokuk.plugins.cesty.akce.cesta;

import static cz.geokuk.plugins.cesty.akce.ProstrediAkciCest.*;

import java.awt.Color;
import java.util.List;

import org.junit.*;

import cz.geokuk.core.coordinates.FGeoKonvertor;
import cz.geokuk.core.coordinates.Mou;
import cz.geokuk.plugins.cesty.akce.ProstrediAkciCest;
import cz.geokuk.plugins.cesty.data.Cesta;
import cz.geokuk.plugins.cesty.data.TypUseku;

/** Akce nad celou cestou: kdy jsou povolené, co říká název a co udělají s cestou. */
public class AkceCestyTest {

	private final ProstrediAkciCest p = new ProstrediAkciCest();

	@After
	public void uklid() throws Exception {
		p.close();
	}

	private static String dalka(final Mou m1, final Mou m2) {
		return Cesta.dalkaHtml(FGeoKonvertor.dalka(m1, m2), Color.BLACK);
	}

	@Test
	public void obratitOtociPoradiBodu() {
		final Cesta cesta = p.cesta("Tam", A, B, C, D);
		final List<Mou> pred = body(cesta);
		final ObratitCestuAction akce = p.kontext(new ObratitCestuAction(cesta));
		overNazev(akce, "Obrátit cestu", "Tam", cesta.dalkaHtml());
		proved(akce);
		Assert.assertEquals(pozpatku(pred), body(cesta));
		p.overZmenu();
	}

	@Test
	public void obratitJednobodovouNejde() {
		Assert.assertFalse(p.kontext(new ObratitCestuAction(p.cesta("Bod", A))).isEnabled());
	}

	@Test
	public void uzavritSpojiCilSeStartem() {
		final Cesta cesta = p.cesta("Tam", A, B, C);
		final UzavritCestuAction akce = p.kontext(new UzavritCestuAction(cesta));
		overNazev(akce, "Uzavřít cestu", "Tam", cesta.dalkaHtml(), "+" + dalka(C, A));
		proved(akce);
		overBody(cesta, A, B, C, A);
		Assert.assertTrue(cesta.isKruh());
		p.overZmenu();
		Assert.assertFalse("uzavřená cesta se znovu nezavírá", p.kontext(new UzavritCestuAction(cesta)).isEnabled());
	}

	@Test
	public void smazatOdstraniJenSvouCestu() {
		final Cesta prvni = p.cesta("První", A, B);
		final Cesta druha = p.cesta("Druhá", C, D);
		final SmazatCestuAction akce = p.kontext(new SmazatCestuAction(prvni));
		overNazev(akce, "Smazat cestu", "První", prvni.dalkaHtml());
		proved(akce);
		p.overCesty(druha);
		p.overZmenu();
	}

	@Test
	public void pripojitPrilepiVybranouZaCestu() {
		final Cesta cesta = p.cesta("Základ", A, B);
		final Cesta vybrana = p.cesta("Vybraná", C, D);
		p.vyber(vybrana);
		final PripojitVybranouCestu akce = p.kontext(new PripojitVybranouCestu(cesta));
		overNazev(akce, "Připojit k", "Základ", "vybranou cestu", "Vybraná", dalka(B, C));
		proved(akce);
		p.overCesty(cesta);
		overBody(cesta, A, B, C, D);
		Assert.assertSame("vybraná je výsledná cesta", cesta, p.model.getCurta());
		p.overZmenu();
	}

	@Test
	public void predraditDaVybranouPredCestu() {
		final Cesta cesta = p.cesta("Základ", A, B);
		final Cesta vybrana = p.cesta("Vybraná", E, C, D);
		p.vyber(vybrana);
		final PredraditVybranouCestu akce = p.kontext(new PredraditVybranouCestu(cesta));
		overNazev(akce, "Předřadit před", "Základ", "vybranou cestu", "Vybraná");
		proved(akce);
		p.overCesty(cesta);
		overBody(cesta, E, C, D, A, B);
		Assert.assertSame("vybraná je výsledná cesta", cesta, p.model.getCurta());
		p.overZmenu();
	}

	@Test
	public void pripojitAPredraditPotrebujiJinouVybranouCestu() {
		final Cesta cesta = p.cesta("Základ", A, B);
		final PripojitVybranouCestu pripojit = p.kontext(new PripojitVybranouCestu(cesta));
		final PredraditVybranouCestu predradit = p.kontext(new PredraditVybranouCestu(cesta));
		Assert.assertFalse("nic není vybrané", pripojit.isEnabled());
		Assert.assertFalse("nic není vybrané", predradit.isEnabled());
		p.vyber(cesta);
		Assert.assertFalse("vybraná je tatáž cesta", pripojit.isEnabled());
		Assert.assertFalse("vybraná je tatáž cesta", predradit.isEnabled());
	}

	@Test
	public void pospojovatNechaZeSousednichVzdusnychUsekuJeden() {
		final Cesta cesta = p.cesta("Vzduchem", A, B, C, D);
		p.updator.setTyp(usek(cesta, 1), TypUseku.VZDUSNY);
		Assert.assertFalse("jeden vzdušný úsek není s čím spojit", p.kontext(new PospojovatVzdusneUseky(cesta)).isEnabled());
		p.updator.setTyp(usek(cesta, 2), TypUseku.VZDUSNY);
		p.model.getDoc().resetChanged();
		final PospojovatVzdusneUseky akce = p.kontext(new PospojovatVzdusneUseky(cesta));
		overNazev(akce, "Pospojovat vzdušné úseky", "2 => 1");
		proved(akce);
		overBody(cesta, A, B, D);
		Assert.assertFalse(usek(cesta, 0).isVzdusny());
		Assert.assertTrue(usek(cesta, 1).isVzdusny());
		p.overZmenu();
		Assert.assertFalse("už není co spojit", p.kontext(new PospojovatVzdusneUseky(cesta)).isEnabled());
	}

	@Test
	public void pospojovatOddeleneVzdusneUsekyNejde() {
		final Cesta cesta = p.cesta("Vzduchem", A, B, C, D);
		p.updator.setTyp(usek(cesta, 0), TypUseku.VZDUSNY);
		p.updator.setTyp(usek(cesta, 2), TypUseku.VZDUSNY);
		Assert.assertFalse(p.kontext(new PospojovatVzdusneUseky(cesta)).isEnabled());
	}

	@Test
	public void zoomUkazeCelouCestuSOkrajem() {
		final Cesta cesta = p.cesta("Tam", A, C, D);
		p.cesta("Jinde", E);
		final ZoomovatCestuAction akce = p.kontext(new ZoomovatCestuAction(cesta));
		overNazev(akce, "Zoom cestu", "Tam", cesta.dalkaHtml());
		proved(akce);
		Assert.assertEquals(1, p.zoomy.size());
		overSoucasti(p.zoomy.get(0), A, C, D);
		Assert.assertFalse("zoom cestu nemění", p.model.getDoc().isChanged());
	}

	@Test
	public void zoomPrazdneCestyNejde() {
		Assert.assertFalse(p.kontext(new ZoomovatCestuAction(p.cesta("Prázdná"))).isEnabled());
	}

	@Test
	public void akceZMenuSeZakazeKdyzVybranaCestaNevyhovuje() {
		final UzavritCestuAction akce = p.zapoj(new UzavritCestuAction(null));
		p.vyber(p.cesta("Tam", A, B, C));
		proved(akce);
		Assert.assertFalse("cesta už je uzavřená", akce.isEnabled());
	}

	/** Akce z menu pracuje s vybranou cestou. */
	@Test
	public void akceZMenuPracujeSVybranouCestou() {
		final Cesta prvni = p.cesta("První", A, B);
		final Cesta druha = p.cesta("Druhá", C, D);
		final SmazatCestuAction akce = p.zapoj(new SmazatCestuAction(null));
		Assert.assertFalse("nic není vybrané", akce.isEnabled());
		akce.actionPerformed(null);
		p.overCesty(prvni, druha);
		p.vyber(druha);
		overNazev(akce, "Smazat cestu", "Druhá");
		proved(akce);
		p.overCesty(prvni);
		Assert.assertFalse("smazaná cesta už není vybraná", akce.isEnabled());
		Assert.assertEquals("Smazat cestu", nazev(akce));
	}
}
