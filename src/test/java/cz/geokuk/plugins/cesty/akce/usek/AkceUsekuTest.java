package cz.geokuk.plugins.cesty.akce.usek;

import static cz.geokuk.plugins.cesty.akce.ProstrediAkciCest.*;

import org.junit.*;

import cz.geokuk.core.coordinates.Mou;
import cz.geokuk.plugins.cesty.akce.ProstrediAkciCest;
import cz.geokuk.plugins.cesty.data.*;

/** Akce nad úsekem cesty: kdy jsou povolené, co říká název a co udělají s cestou. */
public class AkceUsekuTest {

	private final ProstrediAkciCest p = new ProstrediAkciCest();

	@After
	public void uklid() throws Exception {
		p.close();
	}

	private static Mou stred(final Mou m1, final Mou m2) {
		return new Mou((int) (((long) m1.xx + m2.xx) / 2), (int) (((long) m1.yy + m2.yy) / 2));
	}

	/** Místo dělení leží na přímce úseku; zaokrouhlení smí být jen jednotky mou. */
	private static void overBlizko(final Mou cekany, final Mou skutecny) {
		Assert.assertEquals(cekany.xx, skutecny.xx, 2);
		Assert.assertEquals(cekany.yy, skutecny.yy, 2);
	}

	@Test
	public void rozdelitVMisteMysiVytvoriDveCestySeSpolecnymBodem() {
		final Cesta cesta = p.cesta("Okruh", A, B, C);
		final Mou mys = stred(B, C);
		final Usek usek = usek(cesta, 1);
		final RozdelitCestuVUsekuAction akce = p.kontext(new RozdelitCestuVUsekuAction(usek, mys));
		overNazev(akce, "Rozdělit cestu", "Okruh", usek.dalkaCestaRozdelenoHtml(usek.getNejblizsiBodKPrimce(mys)));
		proved(akce);
		Assert.assertEquals(2, p.cesty().size());
		final Cesta nova = p.cesty().get(1);
		Assert.assertEquals(3, body(cesta).size());
		Assert.assertEquals(2, body(nova).size());
		overBlizko(mys, cesta.getCil().getMou());
		Assert.assertEquals(cesta.getCil().getMou(), nova.getStart().getMou());
		Assert.assertEquals(C, nova.getCil().getMou());
		p.overZmenu();
	}

	@Test
	public void uriznoutVMisteMysiZahodiZbytek() {
		final Cesta cesta = p.cesta("Okruh", A, B, C, D);
		final Mou mys = stred(B, C);
		final UriznoutCestuVUsekuAction akce = p.kontext(new UriznoutCestuVUsekuAction(usek(cesta, 1), mys));
		overNazev(akce, "Uříznout cestu", "Okruh");
		proved(akce);
		p.overCesty(cesta);
		Assert.assertEquals(3, body(cesta).size());
		Assert.assertEquals(A, cesta.getStart().getMou());
		overBlizko(mys, cesta.getCil().getMou());
		p.overZmenu();
	}

	@Test
	public void smazatUsekOtevreneCestyJiRozdeli() {
		final Cesta cesta = p.cesta("Okruh", A, B, C, D);
		final SmazatUsekAOtevritNeboRozdelitCestu akce = p.kontext(new SmazatUsekAOtevritNeboRozdelitCestu(usek(cesta, 1), stred(B, C)));
		overNazev(akce, "Smazat úsek", usek(cesta, 1).dalkaHtml(), "a rozdělit cestu", "Okruh");
		proved(akce);
		Assert.assertEquals(2, p.cesty().size());
		overBody(cesta, A, B);
		overBody(p.cesty().get(1), C, D);
		p.overZmenu();
	}

	@Test
	public void smazatUsekUzavreneCestyJiOtevre() {
		final Cesta cesta = p.cesta("Okruh", A, B, C, A);
		final SmazatUsekAOtevritNeboRozdelitCestu akce = p.kontext(new SmazatUsekAOtevritNeboRozdelitCestu(usek(cesta, 1), stred(B, C)));
		overNazev(akce, "Smazat úsek", usek(cesta, 1).dalkaHtml(), "a otevřít cestu", "Okruh");
		proved(akce);
		p.overCesty(cesta);
		overBody(cesta, C, A, B);
		p.overZmenu();
	}

	@Test
	public void typUsekuNastaviJenJinyNezMa() {
		final Cesta cesta = p.cesta("Okruh", A, B, C);
		final Usek usek = usek(cesta, 0);
		p.updator.setTyp(usek, TypUseku.ROVNE);
		p.model.getDoc().resetChanged();
		Assert.assertFalse(p.kontext(new NastavTypUsekuAction(usek, A, TypUseku.ROVNE)).isEnabled());
		final NastavTypUsekuAction poCeste = p.kontext(new NastavTypUsekuAction(usek, A, TypUseku.PO_CESTE));
		overNazev(poCeste, "Vést úsek", usek.dalkaHtml(), "po cestě");
		proved(poCeste);
		Assert.assertEquals(TypUseku.PO_CESTE, usek.getTyp());
		p.overZmenu();
		Assert.assertFalse(p.kontext(new NastavTypUsekuAction(usek, A, TypUseku.PO_CESTE)).isEnabled());
		final NastavTypUsekuAction rovne = p.kontext(new NastavTypUsekuAction(usek, A, TypUseku.ROVNE));
		overNazev(rovne, "Vést úsek", usek.dalkaHtml(), "rovně");
		proved(rovne);
		Assert.assertEquals(TypUseku.ROVNE, usek.getTyp());
	}

	@Test
	public void prepnutiVzdusnostiTamAZpet() {
		final Cesta cesta = p.cesta("Okruh", A, B, C);
		final Usek usek = usek(cesta, 1);
		p.model.setTypNovychUseku(TypUseku.ROVNE);
		final PrepniVzdusnostUseku akce = p.kontext(new PrepniVzdusnostUseku(usek, B));
		proved(akce);
		Assert.assertEquals(TypUseku.VZDUSNY, usek.getTyp());
		p.overZmenu();
		proved(akce);
		Assert.assertEquals(TypUseku.ROVNE, usek.getTyp());
		Assert.assertFalse("sousední úsek se nemění", usek(cesta, 0).isVzdusny());
	}
}
