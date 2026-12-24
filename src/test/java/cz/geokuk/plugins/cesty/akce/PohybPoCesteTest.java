package cz.geokuk.plugins.cesty.akce;

import static cz.geokuk.plugins.cesty.akce.ProstrediAkciCest.*;

import java.util.List;
import java.util.Map;

import javax.swing.*;

import org.junit.*;

import cz.geokuk.core.coordinates.Wgs;
import cz.geokuk.plugins.cesty.data.Cesta;
import cz.geokuk.plugins.kesoid.Wpt;
import cz.geokuk.plugins.kesoid.kind.kes.Kes;

/** Pohyb pozice po bodech cesty, přidání a odebrání bodu a přepínač panelu cesty. */
public class PohybPoCesteTest {

	private final ProstrediAkciCest p = new ProstrediAkciCest();

	@After
	public void uklid() throws Exception {
		p.close();
	}

	@Test
	public void bezCestSeNenabizi() {
		for (final CestyAction0 akce : List.of(new BezNaBodVpredAction(), new BezNaBodVzadAction(), new BezNaZacatekCestyAction(), new BezNaKonecCestyAction())) {
			Assert.assertFalse(p.zapoj(akce).isEnabled());
		}
		p.cesta("Tam", A, B);
		for (final CestyAction0 akce : List.of(new BezNaBodVpredAction(), new BezNaBodVzadAction(), new BezNaZacatekCestyAction(), new BezNaKonecCestyAction())) {
			Assert.assertTrue(p.zapoj(akce).isEnabled());
		}
	}

	@Test
	public void vpredAVzadPoBodechAZaKrajNe() {
		final Cesta cesta = p.cesta("Tam", A, B, C);
		final BezNaBodVpredAction vpred = p.zapoj(new BezNaBodVpredAction());
		final BezNaBodVzadAction vzad = p.zapoj(new BezNaBodVzadAction());
		p.vyber(cesta);
		proved(vpred);
		Assert.assertEquals(B, p.pozice());
		proved(vpred);
		Assert.assertEquals(C, p.pozice());
		proved(vpred);
		Assert.assertEquals("za cílem už bod není", C, p.pozice());
		proved(vzad);
		Assert.assertEquals(B, p.pozice());
		proved(vzad);
		proved(vzad);
		Assert.assertEquals("před startem už bod není", A, p.pozice());
		Assert.assertEquals("mapa jde za pozicí", 6, p.pocetVystredeni);
	}

	@Test
	public void mimoBodVpredZacneNaZacatkuAVzadNaKonciVybraneCesty() {
		final Cesta cesta = p.cesta("Tam", A, B, C);
		p.vyber(cesta);
		p.nastavPozici(E);
		proved(p.zapoj(new BezNaBodVpredAction()));
		Assert.assertEquals(A, p.pozice());
		p.nastavPozici(E);
		proved(p.zapoj(new BezNaBodVzadAction()));
		Assert.assertEquals(C, p.pozice());
	}

	@Test
	public void naZacatekANaKonecVybraneCesty() {
		p.cesta("Jiná", D, E);
		final Cesta cesta = p.cesta("Tam", A, B, C);
		p.vyber(cesta);
		proved(p.zapoj(new BezNaKonecCestyAction()));
		Assert.assertEquals(C, p.pozice());
		proved(p.zapoj(new BezNaZacatekCestyAction()));
		Assert.assertEquals(A, p.pozice());
		Assert.assertEquals("mapa jde za pozicí", 2, p.pocetVystredeni);
	}

	@Test
	public void odebratZCestyOdebereBodPodPozici() {
		final Cesta cesta = p.cesta("Tam", A, B, C);
		final OdebratZCestyAction akce = p.zapoj(new OdebratZCestyAction(null));
		Assert.assertFalse("bez pozice", akce.isEnabled());
		p.nastavPozici(E);
		Assert.assertFalse("mimo cestu", akce.isEnabled());
		p.nastavPozici(bod(cesta, 1));
		proved(akce);
		overBody(cesta, A, C);
		p.overZmenu();
		Assert.assertFalse("bod už na cestě není", akce.isEnabled());
	}

	@Test
	public void odebratZCestyNadBodemZKontextovehoMenu() {
		final Cesta cesta = p.cesta("Tam", A, B, C);
		p.nastavPozici(bod(cesta, 0));
		proved(p.kontext(new OdebratZCestyAction(bod(cesta, 2))));
		overBody(cesta, A, B);
	}

	private static Wpt waypoint(final double lat, final double lon) {
		final Wpt wpt = new Wpt();
		wpt.setWgs(new Wgs(lat, lon));
		new Kes().addWpt(wpt);
		return wpt;
	}

	@Test
	public void odebratZCestyWaypointKeseZKontextovehoMenu() {
		final Wpt wpt = waypoint(50.02, 14.01);
		final Cesta cesta = p.cesta("Tam", A, B);
		p.updator.pridejNaKonec(cesta, wpt);
		Assert.assertFalse("jiná keš na cestě není", p.kontext(new OdebratZCestyAction(waypoint(50.05, 14.01))).isEnabled());
		proved(p.kontext(new OdebratZCestyAction(wpt)));
		overBody(cesta, A, B);
	}

	@Test
	public void pridatDoCestyPridaPoziciAKesZMenu() {
		final Cesta cesta = p.cesta("Tam", A, B);
		p.vyber(cesta);
		p.nastavPozici(E);
		final PridatDoCestyAction akce = p.zapoj(new PridatDoCestyAction(null));
		proved(akce);
		Assert.assertEquals(3, body(cesta).size());
		Assert.assertTrue(body(cesta).contains(E));
		p.overZmenu();
		Assert.assertFalse("na tomtéž místě už bod je", akce.isEnabled());
		final Wpt wpt = waypoint(50.02, 14.01);
		proved(p.kontext(new PridatDoCestyAction(wpt)));
		Assert.assertTrue(p.model.isOnVylet(wpt));
		Assert.assertFalse("keš už na cestě je", p.kontext(new PridatDoCestyAction(wpt)).isEnabled());
	}

	@Test
	public void pridatDoCestyBezPoziceNejde() {
		p.cesta("Tam", A, B);
		Assert.assertFalse(p.zapoj(new PridatDoCestyAction(null)).isEnabled());
	}

	@Test
	public void poslatDoGeogetuJenKdyzJeNaCesteKes() {
		final Cesta cesta = p.cesta("Tam", A, B);
		final CestyPresClipboardDoGeogetuAction akce = p.zapoj(new CestyPresClipboardDoGeogetuAction());
		Assert.assertFalse("jen body, žádná keš", akce.isEnabled());
		p.updator.pridejNaKonec(cesta, waypoint(50.02, 14.01));
		p.obnov();
		Assert.assertTrue(akce.isEnabled());
	}

	@Test
	public void klavesoveZkratky() {
		final Map<Action, String> zkratky = Map.of(new BezNaZacatekCestyAction(), "HOME", new BezNaKonecCestyAction(), "END", new BezNaBodVpredAction(), "alt RIGHT",
		        new BezNaBodVzadAction(), "alt LEFT", new OdebratZCestyAction(null), "DELETE");
		zkratky.forEach((akce, zkratka) -> Assert.assertEquals(nazev(akce), KeyStroke.getKeyStroke(zkratka), akce.getValue(Action.ACCELERATOR_KEY)));
	}

	@Test
	public void panelCestySePrepinaTlacitkemIModelem() {
		final PanelCestyAction akce = new PanelCestyAction();
		akce.inject(p.model);
		p.panel = akce;
		final JCheckBox tlacitko = new JCheckBox();
		akce.join(tlacitko);
		Assert.assertTrue("panel je na začátku zapnutý", p.model.isPanelCesty());
		p.model.setPanelCesty(false);
		p.model.setPanelCesty(true);
		Assert.assertTrue("tlačítko převezme stav modelu", tlacitko.isSelected());
		tlacitko.setSelected(false);
		Assert.assertFalse("vypnutí tlačítkem se uloží do modelu", p.model.isPanelCesty());
		tlacitko.setSelected(true);
		Assert.assertTrue(p.model.isPanelCesty());
	}
}
