package cz.geokuk.plugins.kesoid;

import static org.junit.Assert.*;

import java.awt.Dimension;
import java.awt.event.InputEvent;
import java.awt.event.MouseEvent;
import java.util.List;

import org.junit.Test;

import cz.geokuk.core.coord.Coord;
import cz.geokuk.core.coord.PoziceModel;
import cz.geokuk.core.coordinates.Mou;
import cz.geokuk.core.coordinates.Wgs;
import cz.geokuk.framework.Event0;
import cz.geokuk.plugins.kesoid.genetika.Genom;
import cz.geokuk.plugins.kesoid.kind.simplewaypoint.SimpleWaypoint;
import cz.geokuk.plugins.kesoid.mvc.KeskyVyfiltrovanyEvent;

/** Myš vybírá ve stejném bodě waypoint, který je nahoře (dřív přidaný), a klik ho udělá pozicí přímo; uchopení viz JKesoidySlideSkryteKesoidyTest. */
public class JKesoidySlideVyberTest {

	private static final Wgs WGS = new Wgs(50.0755, 14.4378);
	private static final Mou MISTO = WGS.toMou();

	private final PoziceModel poziceModel = new PoziceModel() {
		@Override
		public void fire(final Event0<?> udalost) {}
	};

	private static Wpt wpt(final String jmeno) {
		final Wpt wpt = new Wpt();
		wpt.setName(jmeno);
		wpt.setNazev(jmeno);
		wpt.setWgs(WGS);
		new SimpleWaypoint().addWpt(wpt);
		return wpt;
	}

	private static KesBag bag(final List<Wpt> wpts) {
		final KesBag bag = new KesBag(new Genom());
		wpts.forEach(bag::add);
		bag.done();
		return bag;
	}

	private JKesoidySlide slide(final KesBag bag) {
		// Sklivce se tu nepočítají (bez sady ikon a modelů výletu a cest), vlákno Paintovani je jen spolkne.
		final JKesoidySlide slide = new JKesoidySlide(false) {
			private static final long serialVersionUID = 1L;

			@Override
			void computeSklivec(final Wpt wpt) {}
		};
		slide.inject(poziceModel);
		slide.setSoord(new Coord(12, MISTO, new Dimension(800, 600), 0));
		slide.onEvent(new KeskyVyfiltrovanyEvent(bag, bag));
		return slide;
	}

	private static MouseEvent mys(final JKesoidySlide slide, final int id) {
		return new MouseEvent(slide, id, 0, id == MouseEvent.MOUSE_CLICKED ? InputEvent.BUTTON1_DOWN_MASK : 0, 400, 300, 1, false,
				id == MouseEvent.MOUSE_CLICKED ? MouseEvent.BUTTON1 : MouseEvent.NOBUTTON);
	}

	@Test
	public void mysAKlikVyberouHorni() {
		final Wpt horni = wpt("TZ301");
		final JKesoidySlide slide = slide(bag(List.of(horni, wpt("TZP35"))));
		slide.mouseMoved(mys(slide, MouseEvent.MOUSE_MOVED), null);
		assertSame(horni, slide.getWptPodMysi());
		slide.mouseClicked(mys(slide, MouseEvent.MOUSE_CLICKED), null);
		assertSame("pozice je přímo waypoint, ne souřadnice", horni, poziceModel.getPoziceq().getPoziceMouable());
	}

	/** Po novém filtrování nesmí klik vybrat waypoint ze starého indexu. */
	@Test
	public void noveFiltrovaniZrusiWaypointPodMysi() {
		final JKesoidySlide slide = slide(bag(List.of(wpt("TZ301"))));
		slide.mouseMoved(mys(slide, MouseEvent.MOUSE_MOVED), null);
		assertNotNull(slide.getWptPodMysi());
		final KesBag prazdny = bag(List.of());
		slide.onEvent(new KeskyVyfiltrovanyEvent(prazdny, prazdny));
		assertNull(slide.getWptPodMysi());
	}
}
