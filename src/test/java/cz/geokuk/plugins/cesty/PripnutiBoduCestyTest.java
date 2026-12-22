package cz.geokuk.plugins.cesty;

import static com.google.common.truth.Truth.assertThat;

import org.junit.Test;

import cz.geokuk.core.coordinates.Mou;
import cz.geokuk.core.coordinates.Wgs;
import cz.geokuk.plugins.kesoid.KesBag;
import cz.geokuk.plugins.kesoid.Wpt;
import cz.geokuk.plugins.kesoid.genetika.Genom;
import cz.geokuk.plugins.kesoid.kind.simplewaypoint.SimpleWaypoint;

/** Bod cesty se po načtení připne ke kešoidu, který je na mapě vidět nahoře, ne k tomu pod ním. */
public class PripnutiBoduCestyTest {

	private static Wpt wpt(final String jmeno, final double lat, final double lon) {
		final Wpt wpt = new Wpt();
		wpt.setName(jmeno);
		wpt.setNazev(jmeno);
		wpt.setWgs(new Wgs(lat, lon));
		new SimpleWaypoint().addWpt(wpt);
		return wpt;
	}

	private static KesBag bag(final Wpt... wpts) {
		final KesBag bag = new KesBag(new Genom());
		for (final Wpt w : wpts) {
			bag.add(w);
		}
		bag.done();
		return bag;
	}

	@Test
	public void bodCestyNaZnamceSMistemVeStejnemBoduZustaneNaZnamce() {
		// Známka vznikne dřív, místo ve stejném bodě po ní; známka se kreslí nahoře.
		final Wpt znamka = wpt("TZ301", 50.0, 15.0);
		final Wpt misto = wpt("TZP35", 50.0, 15.0);
		final KesBag bag = bag(znamka, misto);
		assertThat(CestyZperzistentnovac.najdiExtremneBlizouckyWpt(znamka.getMou(), bag)).isSameAs(znamka);
		final Mou vedle = new Mou(znamka.getMou().xx + 50, znamka.getMou().yy);
		assertThat(CestyZperzistentnovac.najdiExtremneBlizouckyWpt(vedle, bag)).isSameAs(znamka);
	}

	@Test
	public void bezWaypointuVBlizkostiNic() {
		final Wpt znamka = wpt("TZ301", 50.0, 15.0);
		final Mou daleko = new Mou(znamka.getMou().xx + 1000, znamka.getMou().yy);
		assertThat(CestyZperzistentnovac.najdiExtremneBlizouckyWpt(daleko, bag(znamka))).isNull();
	}
}
