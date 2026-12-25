package cz.geokuk.plugins.refbody;

import java.awt.Dimension;
import java.util.ArrayList;
import java.util.List;

import org.junit.Assert;
import org.junit.Test;

import cz.geokuk.core.coord.*;
import cz.geokuk.core.coordinates.Wgs;
import cz.geokuk.framework.Event0;
import cz.geokuk.framework.EventFirer;

/** Referenční bod, od kterého se počítají vzdálenosti: zvolená pozice, bez ní střed mapy. */
public class HlidacReferencnihoBoduTest {

	private static final Wgs PRAHA = new Wgs(50.08, 14.42);
	private static final Wgs BRNO = new Wgs(49.19, 16.61);
	private static final double PRESNOST = 1e-5;

	private final HlidacReferencnihoBodu hlidac = new HlidacReferencnihoBodu();
	private final List<ReferencniBodSeZmenilEvent> zmeny = new ArrayList<>();
	private final EventFirer odesilatel = udalost -> zmeny.add((ReferencniBodSeZmenilEvent) udalost);
	private final PoziceModel pozice = new PoziceModel() {
		@Override
		public void fire(final Event0<?> udalost) {
			if (udalost instanceof PoziceChangedEvent) {
				udalost.setEventFirer(odesilatel);
				hlidac.onEvent((PoziceChangedEvent) udalost);
			}
		}
	};

	private Coord mapa(final Wgs stred, final int meritko) {
		final Coord vyrez = new Coord(meritko, stred.toMou(), new Dimension(800, 600), 0);
		final VyrezChangedEvent udalost = new VyrezChangedEvent(vyrez);
		udalost.setEventFirer(odesilatel);
		hlidac.onEvent(udalost);
		return vyrez;
	}

	private void posledni(final int kolikata, final Wgs bod) {
		Assert.assertEquals(kolikata, zmeny.size());
		Assert.assertEquals(bod.lat, zmeny.get(kolikata - 1).wgs.lat, PRESNOST);
		Assert.assertEquals(bod.lon, zmeny.get(kolikata - 1).wgs.lon, PRESNOST);
	}

	@Test
	public void bezPoziceJeToStredMapy() {
		final Coord vyrez = mapa(PRAHA, 10);
		posledni(1, PRAHA);
		Assert.assertSame(vyrez, zmeny.get(0).getMoord());
		mapa(BRNO, 10);
		posledni(2, BRNO);
	}

	@Test
	public void zmenaMeritkaBodNemeni() {
		mapa(PRAHA, 10);
		mapa(PRAHA, 12);
		posledni(1, PRAHA);
	}

	@Test
	public void poziceMaPrednostPredStredemMapy() {
		mapa(PRAHA, 10);
		pozice.setPozice(BRNO.toMou());
		posledni(2, BRNO);
		mapa(new Wgs(51, 15), 10);
		posledni(2, BRNO);
	}

	@Test
	public void poZruseniPoziceZaseStredMapy() {
		pozice.setPozice(BRNO.toMou());
		mapa(PRAHA, 10);
		posledni(1, BRNO);
		pozice.clearPozice();
		posledni(2, PRAHA);
	}
}
