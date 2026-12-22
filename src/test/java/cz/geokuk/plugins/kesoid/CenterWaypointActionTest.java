package cz.geokuk.plugins.kesoid;

import static com.google.common.truth.Truth.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import org.junit.Test;

import cz.geokuk.core.coord.PoziceModel;
import cz.geokuk.core.coord.VyrezModel;
import cz.geokuk.core.coordinates.Wgs;
import cz.geokuk.framework.Event0;
import cz.geokuk.plugins.kesoid.kind.simplewaypoint.SimpleWaypoint;
import cz.geokuk.plugins.kesoid.mvc.CenterWaypointAction;

/** Centruj waypoint udělá pozicí přímo ten waypoint, i když je ve stejném bodě jiný kešoid. */
public class CenterWaypointActionTest {

	@Test
	public void poziciJeTenWaypointNeSouradnice() {
		final Wpt wpt = new Wpt();
		wpt.setName("TZP35");
		wpt.setWgs(new Wgs(50.0, 15.0));
		new SimpleWaypoint().addWpt(wpt);

		// Události se jen zahodí: žádná vrstva tak waypoint neuchopí, jako když je ve stejném bodě nahoře jiný.
		final PoziceModel poziceModel = new PoziceModel() {
			@Override
			public void fire(final Event0<?> udalost) {}
		};
		final VyrezModel vyrezModel = mock(VyrezModel.class);
		final CenterWaypointAction akce = new CenterWaypointAction(wpt);
		akce.inject(poziceModel);
		akce.inject(vyrezModel);

		akce.actionPerformed(null);

		assertThat(poziceModel.getPoziceq().getPoziceMouable()).isSameAs(wpt);
		verify(vyrezModel).vystredovatNaPozici();
	}
}
