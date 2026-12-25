package cz.geokuk.plugins.cesty.akce.cesta;

import java.awt.Color;

import javax.swing.Action;

import org.junit.Assert;
import org.junit.Test;

import cz.geokuk.core.coordinates.*;
import cz.geokuk.plugins.cesty.CestyModel;
import cz.geokuk.plugins.cesty.data.*;

/** Název akcí, které spojují cesty, říká délku úseku, jenž spojením vznikne. */
public class DelkaSpojovacihoUsekuTest {

	private static final Mou A = new Wgs(50.00, 14.00).toMou();
	private static final Mou B = new Wgs(50.01, 14.00).toMou();
	private static final Mou C = new Wgs(50.03, 14.07).toMou();
	private static final Mou D = new Wgs(50.00, 14.02).toMou();

	private final Updator updator = new Updator();
	private final Doc doc = new Doc();
	private final Cesta zaklad = cesta(A, B);
	private final Cesta vybrana = cesta(C, D);

	private Cesta cesta(final Mou... body) {
		final Cesta cesta = Cesta.create();
		updator.xadd(doc, cesta);
		for (final Mou mou : body) {
			updator.pridejNaKonec(cesta, mou);
		}
		return cesta;
	}

	private void overDelku(final CestaAction0 akce, final Mou odkud, final Mou kam) {
		akce.inject(new CestyModel() {
			@Override
			public Cesta getCurta() {
				return vybrana;
			}
		});
		akce.nastavJmenoAkce(zaklad, true);
		final String nazev = (String) akce.getValue(Action.NAME);
		Assert.assertTrue(nazev, nazev.endsWith(" úsekem " + Cesta.dalkaHtml(FGeoKonvertor.dalka(odkud, kam), Color.BLACK)));
	}

	@Test
	public void predrazenaCestaNavazujeSvymCilem() {
		overDelku(new PredraditVybranouCestu(zaklad), D, A);
		updator.pipojitCestuPred(zaklad, vybrana);
		overNovyUsek(D, A);
	}

	@Test
	public void pripojenaCestaNavazujeSvymStartem() {
		overDelku(new PripojitVybranouCestu(zaklad), B, C);
		updator.pipojitCestuZa(zaklad, vybrana);
		overNovyUsek(B, C);
	}

	/** Úsek uprostřed výsledné cesty je ten, který spojením vznikl. */
	private void overNovyUsek(final Mou odkud, final Mou kam) {
		final Bod druhy = zaklad.getStart().getBvpred();
		Assert.assertEquals(odkud, druhy.getMou());
		Assert.assertEquals(kam, druhy.getBvpred().getMou());
	}
}
