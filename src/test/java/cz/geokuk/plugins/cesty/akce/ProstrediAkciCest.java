package cz.geokuk.plugins.cesty.akce;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import javax.swing.Action;

import org.junit.Assert;

import cz.geokuk.core.coord.*;
import cz.geokuk.core.coordinates.*;
import cz.geokuk.framework.*;
import cz.geokuk.plugins.cesty.CestyChangedEvent;
import cz.geokuk.plugins.cesty.CestyModel;
import cz.geokuk.plugins.cesty.PanelCestyEvent;
import cz.geokuk.plugins.cesty.akce.bod.BodAction0;
import cz.geokuk.plugins.cesty.data.*;

/**
 * Skutečný model cest a pozice s dokumentem v paměti; akce dostávají události jako v programu. Výřez jen zaznamenává, co po něm akce chtěla.
 */
public class ProstrediAkciCest implements AutoCloseable {

	public static final Mou A = new Wgs(50.00, 14.00).toMou();
	public static final Mou B = new Wgs(50.01, 14.00).toMou();
	public static final Mou C = new Wgs(50.01, 14.02).toMou();
	public static final Mou D = new Wgs(50.00, 14.02).toMou();
	public static final Mou E = new Wgs(50.03, 14.07).toMou();

	public final Updator updator = new Updator();
	public final List<MouRect> zoomy = new ArrayList<>();
	public int pocetVystredeni;
	public int pocetPrepoctu;
	/** Přepínač panelu cesty, který dostává události modelu. */
	public PanelCestyAction panel;

	private final MyPreferences pref = MyPreferences.current().node("test-akce-cest");
	private final List<CestyAction0> akce = new ArrayList<>();
	private PoziceChangedEvent posledniPozice;

	public final CestyModel model = new CestyModel() {
		@Override
		protected MyPreferences currPrefe() {
			return pref;
		}

		@Override
		public void prepocitejUsekyPoCeste() {
			pocetPrepoctu++;
		}
	};

	private final PoziceModel pozice = new PoziceModel();

	private final VyrezModel vyrez = new VyrezModel() {
		@Override
		public void vystredovatNaPozici() {
			pocetVystredeni++;
		}

		@Override
		public void zoomTo(final MouRect mourect) {
			zoomy.add(mourect);
		}
	};

	public ProstrediAkciCest() {
		final EventFirer posluchaci = this::rozesli;
		model.inject(posluchaci);
		pozice.inject(posluchaci);
		model.inject(pozice);
		pozice.initAndFire();
	}

	private void rozesli(final Event0<?> event) {
		if (event instanceof final PoziceSeMaMenitEvent e) {
			model.onEvent(e);
		} else if (event instanceof final PoziceChangedEvent e) {
			posledniPozice = e;
			akce.forEach(a -> posliPozici(a, e));
		} else if (event instanceof final CestyChangedEvent e) {
			akce.forEach(a -> a.onEvent(e));
		} else if (event instanceof final PanelCestyEvent e && panel != null) {
			panel.onEvent(e);
		}
	}

	private static void posliPozici(final CestyAction0 a, final PoziceChangedEvent e) {
		if (a instanceof final BodAction0 b) {
			b.onEvent(e);
		} else if (a instanceof final CestyActionIndividual0 i) {
			i.onEvent(e);
		} else if (a instanceof final PridatDoCestyAction d) {
			d.onEvent(e);
		}
	}

	/** Zapojí akci hlavního menu: dostane modely, současný stav pozice a cest a potom každou změnu. */
	public <T extends CestyAction0> T zapoj(final T a) {
		a.inject(model);
		a.inject(pozice);
		a.inject(vyrez);
		a.initAfterInject();
		akce.add(a);
		posliPozici(a, posledniPozice);
		obnov();
		return a;
	}

	/** Akce kontextového menu nad daným objektem: stav pozice a cest dostane jen jednou, při otevření menu. */
	public <T extends CestyAction0> T kontext(final T a) {
		zapoj(a);
		akce.remove(a);
		return a;
	}

	/** Pošle akcím hlavního menu současný stav cest. */
	public void obnov() {
		final CestyChangedEvent e = new CestyChangedEvent(model.getDoc(), model.getCurta());
		akce.forEach(a -> a.onEvent(e));
	}

	public Cesta cesta(final String nazev, final Mou... body) {
		final Cesta cesta = Cesta.create();
		updator.xadd(model.getDoc(), cesta);
		updator.setNazev(cesta, nazev);
		for (final Mou mou : body) {
			updator.pridejNaKonec(cesta, mou);
		}
		model.getDoc().resetChanged();
		obnov();
		return cesta;
	}

	/** Vybere cestu a nastaví pozici na její začátek. */
	public void vyber(final Cesta cesta) {
		model.bezNaZacatekCesty(cesta);
		obnov();
	}

	public void nastavPozici(final Mouable mouable) {
		pozice.setPozice(mouable);
	}

	public Mou pozice() {
		return pozice.getPoziceq().getPoziceMou();
	}

	public static Bod bod(final Cesta cesta, final int index) {
		final List<Bod> body = new ArrayList<>();
		cesta.getBody().forEach(body::add);
		return body.get(index);
	}

	public static Usek usek(final Cesta cesta, final int index) {
		final List<Usek> useky = new ArrayList<>();
		cesta.getUseky().forEach(useky::add);
		return useky.get(index);
	}

	public static List<Mou> body(final Cesta cesta) {
		final List<Mou> vysledek = new ArrayList<>();
		cesta.getBody().forEach(bod -> vysledek.add(bod.getMou()));
		return vysledek;
	}

	public List<Cesta> cesty() {
		final List<Cesta> vysledek = new ArrayList<>();
		model.getDoc().getCesty().forEach(vysledek::add);
		return vysledek;
	}

	public static void overBody(final Cesta cesta, final Mou... ocekavane) {
		Assert.assertEquals(List.of(ocekavane), body(cesta));
	}

	public void overCesty(final Cesta... ocekavane) {
		Assert.assertEquals(List.of(ocekavane), cesty());
		model.getDoc().kontrolaKonzistence();
	}

	/** Bez příznaku změny by program při zavření nenabídl uložení a změna by se ztratila. */
	public void overZmenu() {
		Assert.assertTrue("dokument má neuložené změny", model.getDoc().isChanged());
		model.getDoc().kontrolaKonzistence();
	}

	public static String nazev(final Action akce) {
		return (String) akce.getValue(Action.NAME);
	}

	public static void overNazev(final Action akce, final String... casti) {
		int od = 0;
		for (final String cast : casti) {
			final int kde = nazev(akce).indexOf(cast, od);
			Assert.assertTrue("„" + cast + "“ v názvu „" + nazev(akce) + "“", kde >= 0);
			od = kde + cast.length();
		}
	}

	public static void proved(final Action akce) {
		Assert.assertTrue("akce je povolená", akce.isEnabled());
		akce.actionPerformed(null);
	}

	public static void overSoucasti(final MouRect obdelnik, final Mou... body) {
		final MouRect cekany = new MouRect();
		for (final Mou mou : body) {
			cekany.add(mou);
		}
		cekany.resize(1.2);
		Assert.assertEquals(cekany, obdelnik);
	}

	@Override
	public void close() throws Exception {
		pref.removeNode();
	}

	public static List<Mou> pozpatku(final List<Mou> body) {
		final List<Mou> vysledek = new ArrayList<>(body);
		Collections.reverse(vysledek);
		return vysledek;
	}
}
