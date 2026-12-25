package cz.geokuk.plugins.cesty;

import static org.junit.Assert.assertEquals;

import java.awt.Dimension;
import java.awt.Point;
import java.awt.event.InputEvent;
import java.awt.event.MouseEvent;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

import cz.geokuk.core.coord.*;
import cz.geokuk.core.coordinates.*;
import cz.geokuk.framework.JSlide0;
import cz.geokuk.framework.JSlidePozadi;
import cz.geokuk.plugins.cesty.data.*;
import cz.geokuk.util.gui.CommandKey;

/** Cesta se kreslí klikem s Ctrl, na macOS s ⌘, a jiná z těch dvou kláves nekreslí. */
public class KresleniCestKlavesaTest {

	private static final Coord SOORD = new Coord(14, new Wgs(50, 14).toMou(), new Dimension(400, 300), 0);

	private final List<Mou> body = new ArrayList<>();
	private final CestyModel model = new CestyModel() {
		@Override
		public Bod pridejBodNaKonec(final Mouable mouable) {
			body.add(mouable.getMou());
			return null;
		}

		@Override
		public void setPridavaniBodu(final boolean probihaPridavani) {}

		@Override
		public void spojCestyVPrekryvnemBode(final Bod bod) {}
	};

	/** Počet bodů přidaných dvěma pohyby myši a klikem s danými modifikátory. */
	private int nakresli(final CommandKey klavesa, final int modifikatory) throws Exception {
		body.clear();
		final JCestySlide slide = new JCestySlide();
		slide.klavesaKresleni = klavesa;
		slide.inject(model);
		slide.setSoord(SOORD);
		final JSlidePozadi pozadi = new JSlidePozadi();
		final Method addChained = JSlide0.class.getDeclaredMethod("addChained", JSlide0.class);
		addChained.setAccessible(true);
		addChained.invoke(slide, pozadi);
		for (final Point p : new Point[] { new Point(100, 100), new Point(150, 120) }) {
			final ZmenaSouradnicMysiEvent mys = new ZmenaSouradnicMysiEvent(p, SOORD.transform(p), SOORD.transform(p));
			pozadi.onEvent(mys);
			slide.onEvent(mys);
			slide.mouseMoved(new MouseEvent(slide, MouseEvent.MOUSE_MOVED, 0, modifikatory, p.x, p.y, 0, false), null);
		}
		slide.mouseClicked(new MouseEvent(slide, MouseEvent.MOUSE_CLICKED, 0, modifikatory, 150, 120, 1, false, MouseEvent.BUTTON1), null);
		return body.size();
	}

	@Test
	public void klikSKlavesouKresliCestu() throws Exception {
		assertEquals(2, nakresli(CommandKey.CTRL, InputEvent.CTRL_DOWN_MASK));
		assertEquals(2, nakresli(CommandKey.CMD, InputEvent.META_DOWN_MASK));
	}

	@Test
	public void klikBezKlavesyNeboSJinouNekresli() throws Exception {
		assertEquals(0, nakresli(CommandKey.CTRL, 0));
		assertEquals(0, nakresli(CommandKey.CTRL, InputEvent.META_DOWN_MASK));
		assertEquals(0, nakresli(CommandKey.CMD, InputEvent.CTRL_DOWN_MASK));
	}
}
