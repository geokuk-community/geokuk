package cz.geokuk.plugins.cesty.akce.bod;

import static cz.geokuk.plugins.cesty.akce.ProstrediAkciCest.*;

import org.junit.*;

import cz.geokuk.plugins.cesty.akce.ProstrediAkciCest;
import cz.geokuk.plugins.cesty.data.Cesta;

/** Akce nad bodem cesty: kdy jsou povolené, co říká název a co udělají s cestou. */
public class AkceBoduTest {

	private final ProstrediAkciCest p = new ProstrediAkciCest();

	@After
	public void uklid() throws Exception {
		p.close();
	}

	@Test
	public void rozdelitZachovaObeCasti() {
		final Cesta cesta = p.cesta("Okruh", A, B, C, D);
		final RozdelitCestuVBoduAction akce = p.kontext(new RozdelitCestuVBoduAction(bod(cesta, 1)));
		overNazev(akce, "Rozdělit cestu", "Okruh", bod(cesta, 1).dalkaCestaRozdelenoHtml(null));
		proved(akce);
		Assert.assertEquals(2, p.cesty().size());
		overBody(cesta, A, B);
		overBody(p.cesty().get(1), B, C, D);
		p.overZmenu();
	}

	@Test
	public void uriznoutZahodiZbytekCesty() {
		final Cesta cesta = p.cesta("Okruh", A, B, C, D);
		final UriznoutCestuVBoduAction akce = p.kontext(new UriznoutCestuVBoduAction(bod(cesta, 2)));
		overNazev(akce, "Uříznout cestu", "Okruh", bod(cesta, 2).dalkaCestaRozdelenoHtml(null));
		proved(akce);
		p.overCesty(cesta);
		overBody(cesta, A, B, C);
		p.overZmenu();
	}

	@Test
	public void rozdelitAUriznoutJenUvnitrCesty() {
		final Cesta cesta = p.cesta("Okruh", A, B, C);
		for (final int kraj : new int[] { 0, 2 }) {
			Assert.assertFalse(p.kontext(new RozdelitCestuVBoduAction(bod(cesta, kraj))).isEnabled());
			Assert.assertFalse(p.kontext(new UriznoutCestuVBoduAction(bod(cesta, kraj))).isEnabled());
		}
	}

	@Test
	public void presunoutVychoziBodPootociUzavrenouCestu() {
		final Cesta cesta = p.cesta("Okruh", A, B, C, D, A);
		final PresunoutSemVychoziBodUzavreneCesty akce = p.kontext(new PresunoutSemVychoziBodUzavreneCesty(bod(cesta, 2)));
		overNazev(akce, "Přesunout výchozí bod", "Okruh");
		proved(akce);
		p.overCesty(cesta);
		overBody(cesta, C, D, A, B, C);
		Assert.assertEquals("Okruh", cesta.getNazev());
		p.overZmenu();
	}

	@Test
	public void presunoutVychoziBodJenUvnitrUzavreneCesty() {
		final Cesta okruh = p.cesta("Okruh", A, B, C, A);
		Assert.assertFalse("výchozí bod už tam je", p.kontext(new PresunoutSemVychoziBodUzavreneCesty(bod(okruh, 0))).isEnabled());
		final Cesta otevrena = p.cesta("Tam", A, B, C);
		Assert.assertFalse("otevřená cesta má začátek daný", p.kontext(new PresunoutSemVychoziBodUzavreneCesty(bod(otevrena, 1))).isEnabled());
	}

	@Test
	public void znovuSpojitVCiliPripojiNavazujiciCestu() {
		final Cesta prvni = p.cesta("První", A, B);
		p.cesta("Druhá", B, C, D);
		final ZnovuSpojitCestyAction akce = p.kontext(new ZnovuSpojitCestyAction(bod(prvni, 1)));
		overNazev(akce, "Znovu spojit cesty", "První");
		proved(akce);
		p.overCesty(prvni);
		overBody(prvni, A, B, C, D);
		p.overZmenu();
	}

	@Test
	public void znovuSpojitNaStartuPredradiNavazujiciCestu() {
		p.cesta("První", A, B);
		final Cesta druha = p.cesta("Druhá", B, C, D);
		proved(p.kontext(new ZnovuSpojitCestyAction(bod(druha, 0))));
		p.overCesty(druha);
		overBody(druha, A, B, C, D);
		p.overZmenu();
	}

	@Test
	public void znovuSpojitJenKdyzJinaCestaNavazuje() {
		final Cesta prvni = p.cesta("První", A, B);
		Assert.assertFalse("žádná další cesta není", p.kontext(new ZnovuSpojitCestyAction(bod(prvni, 1))).isEnabled());
		p.cesta("Proti", D, B);
		Assert.assertFalse("v bodě je cíl, ne start", p.kontext(new ZnovuSpojitCestyAction(bod(prvni, 1))).isEnabled());
		p.cesta("Druhá", B, C);
		Assert.assertTrue(p.kontext(new ZnovuSpojitCestyAction(bod(prvni, 1))).isEnabled());
	}

	/** Akce z menu pracuje s bodem, na kterém je pozice, a mění se s ním. */
	@Test
	public void akceZMenuSledujePozici() {
		final Cesta cesta = p.cesta("Okruh", A, B, C, D);
		final RozdelitCestuVBoduAction akce = p.zapoj(new RozdelitCestuVBoduAction(null));
		Assert.assertFalse("bez pozice", akce.isEnabled());
		p.nastavPozici(E);
		Assert.assertFalse("mimo cestu", akce.isEnabled());
		p.nastavPozici(bod(cesta, 0));
		Assert.assertFalse("krajní bod", akce.isEnabled());
		p.nastavPozici(bod(cesta, 1));
		Assert.assertTrue("vnitřní bod", akce.isEnabled());
		p.nastavPozici(E);
		Assert.assertFalse("zase mimo cestu", akce.isEnabled());
		p.nastavPozici(bod(cesta, 2));
		overNazev(akce, "Rozdělit cestu", "Okruh");
		proved(akce);
		overBody(cesta, A, B, C);
		overBody(p.cesty().get(1), C, D);
		Assert.assertFalse("bod je teď krajní", akce.isEnabled());
		Assert.assertEquals("zakázaná akce má zase obecný název", "Rozdělit cestu", nazev(akce));
	}

	@Test
	public void akceZMenuBezBoduNicNeudela() {
		final Cesta cesta = p.cesta("Okruh", A, B, C);
		p.zapoj(new UriznoutCestuVBoduAction(null)).actionPerformed(null);
		overBody(cesta, A, B, C);
		Assert.assertFalse(p.model.getDoc().isChanged());
	}
}
