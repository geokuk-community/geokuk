package cz.geokuk.plugins.kesoid;

import static com.google.common.truth.Truth.assertThat;

import java.util.List;

import org.junit.Test;

import cz.geokuk.core.coordinates.Wgs;
import cz.geokuk.plugins.kesoid.kind.simplewaypoint.SimpleWaypoint;
import cz.geokuk.util.index2d.BoundingRect;
import cz.geokuk.util.index2d.Indexator;

/** Myš vybere waypoint, který je na mapě nahoře (kreslí se v pořadí vrstev a uvnitř vrstvy v pořadí proudu indexu). */
public class VyberPodMysiTest {

	private static Wpt wpt(final String jmeno, final double lat, final double lon, final Wpt.EZOrder zorder) {
		final Wpt wpt = new Wpt();
		wpt.setName(jmeno);
		wpt.setWgs(new Wgs(lat, lon));
		wpt.setZorder(zorder);
		new SimpleWaypoint().addWpt(wpt);
		return wpt;
	}

	private static Wpt nahore(final List<Wpt> wpts, final Wpt kde) {
		final Indexator<Wpt> ind = Indexator.postav(BoundingRect.ALL, wpts, w -> w.getMou().xx, w -> w.getMou().yy);
		return ind.locateNearestTopmost(kde.getMou().xx, kde.getMou().yy, JKesoidySlide.PORADI_KRESLENI).orElse(null);
	}

	@Test
	public void veStejneVrstveVyhraDrivPridany() {
		final Wpt a = wpt("A", 50, 15, Wpt.EZOrder.OTHER);
		final Wpt b = wpt("B", 50, 15, Wpt.EZOrder.OTHER);
		// Dřív přidaný se kreslí později, tedy nahoře.
		assertThat(nahore(List.of(a, b), a)).isSameAs(a);
		assertThat(nahore(List.of(b, a), a)).isSameAs(b);
	}

	@Test
	public void vyssiVrstvaVyhraBezOhleduNaPoradi() {
		final Wpt fin = wpt("finálka", 50, 15, Wpt.EZOrder.FINAL);
		final Wpt jiny = wpt("jiný", 50, 15, Wpt.EZOrder.OTHER);
		assertThat(nahore(List.of(fin, jiny), fin)).isSameAs(fin);
		assertThat(nahore(List.of(jiny, fin), fin)).isSameAs(fin);
	}
}
