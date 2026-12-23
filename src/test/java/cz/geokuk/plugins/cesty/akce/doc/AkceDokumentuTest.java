package cz.geokuk.plugins.cesty.akce.doc;

import static cz.geokuk.plugins.cesty.akce.ProstrediAkciCest.*;

import org.junit.*;

import cz.geokuk.plugins.cesty.akce.ProstrediAkciCest;
import cz.geokuk.plugins.cesty.data.*;
import cz.geokuk.plugins.cesty.routovani.Trasa;

/** Akce nad všemi cestami dokumentu. */
public class AkceDokumentuTest {

	private final ProstrediAkciCest p = new ProstrediAkciCest();

	@After
	public void uklid() throws Exception {
		p.close();
	}

	@Test
	public void zoomUkazeVsechnyCestySOkrajem() {
		final CestyZoomAction akce = p.zapoj(new CestyZoomAction(null));
		Assert.assertFalse("žádné cesty", akce.isEnabled());
		p.cesta("První", A, B);
		p.cesta("Druhá", C, E);
		proved(akce);
		Assert.assertEquals(1, p.zoomy.size());
		overSoucasti(p.zoomy.get(0), A, B, C, E);
	}

	@Test
	public void promazatNechaJenCestySUsekem() {
		final PromazatJednobodoveAPrazdneCesty akce = p.zapoj(new PromazatJednobodoveAPrazdneCesty(null));
		final Cesta prvni = p.cesta("První", A, B);
		Assert.assertFalse("není co promazat", akce.isEnabled());
		p.cesta("Bod", C);
		p.cesta("Prázdná");
		final Cesta druha = p.cesta("Druhá", C, D);
		overNazev(akce, "Promazat jednobodové cesty (2)");
		proved(akce);
		p.overCesty(prvni, druha);
		p.overZmenu();
		Assert.assertFalse(akce.isEnabled());
	}

	@Test
	public void prepocitatNabidneJenUsekyPoCesteBezTrasy() {
		final PrepocitatUsekyPoCesteAction akce = p.zapoj(new PrepocitatUsekyPoCesteAction(null));
		final Cesta cesta = p.cesta("Tam", A, B, C);
		Assert.assertFalse("úseky vedou rovně", akce.isEnabled());
		for (int i = 0; i < 2; i++) {
			p.updator.setTyp(usek(cesta, i), TypUseku.PO_CESTE);
		}
		p.obnov();
		Assert.assertFalse("trasy se ještě nehledaly", akce.isEnabled());
		p.updator.setTrasa(usek(cesta, 0), A, B, Trasa.bez(Trasa.Stav.BEZ_MAPY));
		p.updator.setTrasa(usek(cesta, 1), B, C, Trasa.bez(Trasa.Stav.BEZ_MAPY));
		p.obnov();
		overNazev(akce, "Přepočítat úseky po cestě (2)");
		proved(akce);
		Assert.assertEquals(1, p.pocetPrepoctu);
	}

	/** Akce z kontextového menu pracuje s dokumentem, nad kterým vznikla. */
	@Test
	public void kontextovyDokumentMaPrednost() {
		p.cesta("První", A, B);
		final Doc jiny = new Doc();
		final Cesta cesta = Cesta.create();
		p.updator.xadd(jiny, cesta);
		p.updator.pridejNaKonec(cesta, D);
		p.updator.pridejNaKonec(cesta, E);
		proved(p.kontext(new CestyZoomAction(jiny)));
		overSoucasti(p.zoomy.get(0), D, E);
	}
}
