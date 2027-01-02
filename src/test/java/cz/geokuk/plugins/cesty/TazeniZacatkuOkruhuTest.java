package cz.geokuk.plugins.cesty;

import java.awt.*;
import java.awt.event.InputEvent;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;

import org.junit.*;
import org.mockito.Mockito;

import cz.geokuk.core.coord.*;
import cz.geokuk.core.coordinates.*;
import cz.geokuk.framework.*;
import cz.geokuk.plugins.cesty.data.*;

/** Společný začátek a konec okruhu se táhne plynule s myší. */
public class TazeniZacatkuOkruhuTest {

	private static final int TAZENI = InputEvent.BUTTON1_DOWN_MASK;

	private final Coord soord = new Coord(14, new Wgs(50.0, 14.0).toMou(), new Dimension(600, 400), 0);
	private final MyPreferences pref = MyPreferences.current().node("test-tazeni-okruhu");
	private final PoziceModel pozice = new PoziceModel();
	private final MySlideListener podnim = Mockito.mock(MySlideListener.class);
	private final Doc doc = new Doc();
	private Mou mys;

	private final CestyModel model = new CestyModel() {
		@Override
		protected MyPreferences currPrefe() {
			return pref;
		}
	};
	private final JCestySlide slide = new JCestySlide() {
		private static final long serialVersionUID = 1L;

		@Override
		protected MySlideListener chain() {
			return podnim;
		}
	};

	@Before
	public void setUp() {
		pozice.inject((EventFirer) event -> {
			if (event instanceof final PoziceChangedEvent e) {
				slide.onEvent(e);
			}
		});
		model.inject((EventFirer) event -> {
			if (event instanceof final CestyChangedEvent e) {
				slide.onEvent(e);
			}
		});
		model.inject(pozice);
		slide.inject(model);
		slide.inject(pozice);
		slide.setSize(600, 400);
		slide.setSoord(soord);
		Mockito.when(podnim.getUpravenaMys()).thenAnswer(i -> mys);
	}

	@After
	public void uklid() throws Exception {
		pref.removeNode();
	}

	private Mou misto(final int x, final int y) {
		return soord.transform(new Point(x, y));
	}

	private Cesta cesta(final int... xy) {
		final Updator updator = new Updator();
		final Cesta cesta = Cesta.create();
		updator.xadd(doc, cesta);
		Assert.assertEquals("souřadnice x, y po dvojicích", 0, xy.length % 2);
		for (int i = 0; i + 1 < xy.length; i += 2) {
			updator.pridejNaKonec(cesta, misto(xy[i], xy[i + 1]));
		}
		return cesta;
	}

	private void otevri() {
		model.prevezmiNoveOtevrenyDokument(doc);
	}

	private MouseEvent udalost(final int id, final int x, final int y, final int modifikatory, final int tlacitko) {
		return new MouseEvent(slide, id, 0, modifikatory, x, y, 1, false, tlacitko);
	}

	/** Myš se pohne: nejdřív se oznámí nové souřadnice, pak přijde událost myši. */
	private void presun(final int x, final int y) {
		mys = misto(x, y);
		slide.onEvent(new ZmenaSouradnicMysiEvent(new Point(x, y), mys, mys));
	}

	private void najed(final int x, final int y, final int modifikatory) {
		presun(x, y);
		slide.mouseMoved(udalost(MouseEvent.MOUSE_MOVED, x, y, modifikatory, MouseEvent.NOBUTTON), null);
	}

	private void stiskni(final int x, final int y) {
		najed(x, y, 0);
		slide.mousePressed(udalost(MouseEvent.MOUSE_PRESSED, x, y, TAZENI, MouseEvent.BUTTON1), null);
	}

	private void tahni(final int x, final int y) {
		presun(x, y);
		slide.mouseDragged(udalost(MouseEvent.MOUSE_DRAGGED, x, y, TAZENI, MouseEvent.NOBUTTON), null);
	}

	private void pust(final int x, final int y) {
		slide.mouseReleased(udalost(MouseEvent.MOUSE_RELEASED, x, y, 0, MouseEvent.BUTTON1), null);
	}

	/** Body cesty v pixelech, zaokrouhlené převodem tam a zpátky. */
	private void overBody(final Cesta cesta, final int... xy) {
		final List<Mou> cekane = new ArrayList<>();
		Assert.assertEquals("souřadnice x, y po dvojicích", 0, xy.length % 2);
		for (int i = 0; i + 1 < xy.length; i += 2) {
			cekane.add(misto(xy[i], xy[i + 1]));
		}
		final List<Mou> skutecne = new ArrayList<>();
		cesta.getBody().forEach(b -> skutecne.add(b.getMou()));
		Assert.assertEquals(cekane, skutecne);
	}

	@Test
	public void zacatekOkruhuSeTahnePlynule() {
		final Cesta okruh = cesta(100, 100, 200, 100, 200, 200, 100, 100);
		otevri();
		stiskni(100, 100);
		for (int i = 1; i <= 12; i++) {
			tahni(100 - i, 100 + i);
			overBody(okruh, 100 - i, 100 + i, 200, 100, 200, 200, 100 - i, 100 + i);
		}
	}

	/** Konec dotažený na začátek tam zůstane, i když se ruka ještě pohne. */
	@Test
	public void konecDotazenyNaZacatekZacatekNeposune() {
		final Cesta cesta = cesta(100, 100, 200, 100, 200, 200);
		otevri();
		stiskni(200, 200);
		tahni(150, 150);
		tahni(102, 101);
		tahni(103, 102);
		pust(103, 102);
		overBody(cesta, 100, 100, 200, 100, 100, 100);
		Assert.assertTrue(cesta.isKruh());
	}
}
