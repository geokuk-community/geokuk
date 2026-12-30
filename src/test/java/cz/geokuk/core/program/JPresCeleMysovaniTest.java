package cz.geokuk.core.program;

import static org.junit.Assert.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.*;

import java.awt.*;
import java.awt.event.*;
import java.util.ArrayList;
import java.util.List;

import javax.swing.JPopupMenu;

import org.junit.*;

import cz.geokuk.core.coord.*;
import cz.geokuk.core.coordinates.*;
import cz.geokuk.framework.*;
import cz.geokuk.util.gui.CommandKey;

/** Myš nad mapou: tažení mapy, poloha myši, kolečko, kurzor a předávání událostí vrstvám pod ní. */
public class JPresCeleMysovaniTest {

	private static final Mou STRED = new Wgs(50.0755, 14.4378).toMou();
	private static final int MOUMER = 12;
	private static final int MOU_NA_PIXEL = 1 << Coord.MAX_MOUMER - MOUMER;
	private static final Mou KESOID = STRED.add(77, 88);

	/** Vrstva pod myší: zapisuje, co k ní došlo. */
	private static class Vrstva extends JSlide0 {
		private static final long serialVersionUID = 1L;
		private final transient List<String> doslo = new ArrayList<>();
		private boolean spotrebujeStisk;
		private boolean spotrebujeKolecko;
		private Cursor kurzor;
		private transient Mouable upravena = KESOID;

		@Override
		public void addPopouItems(final JPopupMenu popupMenu, final MouseGestureContext ctx) {
			doslo.add("nabídka");
		}

		@Override
		public void ctrlKeyPressed(final MouseGestureContext ctx) {
			doslo.add("ctrl dolů");
		}

		@Override
		public void ctrlKeyReleased(final MouseGestureContext ctx) {
			doslo.add("ctrl nahoru");
		}

		@Override
		public Cursor getMouseCursor(final boolean pressed) {
			return kurzor;
		}

		@Override
		public Mouable getUpravenaMys() {
			return upravena;
		}

		@Override
		public void mouseClicked(final MouseEvent e, final MouseGestureContext ctx) {
			doslo.add("klik");
		}

		@Override
		public void mouseDragged(final MouseEvent e, final MouseGestureContext ctx) {
			doslo.add("tažení");
		}

		@Override
		public void mouseEntered(final MouseEvent e, final MouseGestureContext ctx) {
			doslo.add("vstup");
		}

		@Override
		public void mouseExited(final MouseEvent e, final MouseGestureContext ctx) {
			doslo.add("odchod");
		}

		@Override
		public void mouseMoved(final MouseEvent e, final MouseGestureContext ctx) {
			doslo.add("pohyb");
		}

		@Override
		public void mousePressed(final MouseEvent e, final MouseGestureContext ctx) {
			doslo.add("stisk");
			if (spotrebujeStisk) {
				e.consume();
			}
		}

		@Override
		public void mouseReleased(final MouseEvent e, final MouseGestureContext ctx) {
			doslo.add("puštění");
		}

		@Override
		public void mouseWheelMoved(final MouseWheelEvent e, final MouseGestureContext ctx) {
			doslo.add("kolečko");
			if (spotrebujeKolecko) {
				e.consume();
			}
		}
	}

	private static class Prekryvnik extends JPrekryvnik {
		private static final long serialVersionUID = 1L;
	}

	private final JPresCeleMysovani mysovani = new JPresCeleMysovani();
	private final Vrstva vrstva = new Vrstva();
	private final Prekryvnik prekryvnik = new Prekryvnik();
	private final VyrezModel vyrezModel = mock(VyrezModel.class);
	private final PoziceModel poziceModel = mock(PoziceModel.class);

	@Before
	public void setUp() {
		Assume.assumeFalse("bez displeje", GraphicsEnvironment.isHeadless());
		prekryvnik.add(mysovani);
		prekryvnik.add(vrstva);
		mysovani.setSoord(new Coord(MOUMER, STRED, new Dimension(800, 600), 0));
		mysovani.inject(vyrezModel);
		mysovani.inject(poziceModel);
	}

	private MouseEvent mys(final int typ, final int x, final int y, final int modifikatory) {
		return new MouseEvent(mysovani, typ, 0, modifikatory, x, y, 1, false, MouseEvent.BUTTON1);
	}

	private void stiskni(final int x, final int y, final int modifikatory) {
		mysovani.dispatchEvent(mys(MouseEvent.MOUSE_PRESSED, x, y, modifikatory));
	}

	private void tahni(final int x, final int y) {
		mysovani.dispatchEvent(mys(MouseEvent.MOUSE_DRAGGED, x, y, InputEvent.BUTTON1_DOWN_MASK));
	}

	/** Mapa jede s myší: tažení doprava dolů posune střed doleva nahoru, tedy na západ a na sever. */
	@Test
	public void tazeniPosouvaMapu() {
		stiskni(100, 100, 0);
		tahni(110, 130);
		verify(vyrezModel).presunMapuNaMoustred(STRED.add(-10 * MOU_NA_PIXEL, 30 * MOU_NA_PIXEL));
		// druhé posunutí se počítá od minulého bodu, ne od místa stisku
		tahni(112, 125);
		verify(vyrezModel).presunMapuNaMoustred(STRED.add(-2 * MOU_NA_PIXEL, -5 * MOU_NA_PIXEL));
		verifyNoMoreInteractions(vyrezModel, poziceModel);
		assertEquals(List.of("stisk", "tažení", "tažení"), vrstva.doslo);
	}

	@Test
	public void poPusteniUzTazeniMapouNehybe() {
		stiskni(100, 100, 0);
		mysovani.dispatchEvent(mys(MouseEvent.MOUSE_RELEASED, 100, 100, 0));
		tahni(110, 130);
		verifyNoInteractions(vyrezModel);
		verify(poziceModel).setMys(new Point(110, 130), STRED.add(-290 * MOU_NA_PIXEL, 170 * MOU_NA_PIXEL), KESOID);
		assertEquals(List.of("stisk", "puštění", "tažení"), vrstva.doslo);
	}

	@Test
	public void seShiftemSeMapaNetahne() {
		stiskni(100, 100, InputEvent.SHIFT_DOWN_MASK);
		tahni(110, 130);
		verifyNoInteractions(vyrezModel);
		verify(poziceModel).setMys(any(), any(), any());
	}

	/** Vrstva, která stisk spotřebuje (třeba tažení bodu cesty), mapu nerozjede. */
	@Test
	public void stiskSpotrebovanyVrstvouMapuNetahne() {
		vrstva.spotrebujeStisk = true;
		stiskni(100, 100, 0);
		tahni(110, 130);
		verifyNoInteractions(vyrezModel);
	}

	@Test
	public void pohybHlasiPolohuAUpravenouMys() {
		mysovani.dispatchEvent(mys(MouseEvent.MOUSE_MOVED, 401, 298, 0));
		verify(poziceModel).setMys(new Point(401, 298), STRED.add(MOU_NA_PIXEL, 2 * MOU_NA_PIXEL), KESOID);
		assertEquals(List.of("pohyb"), vrstva.doslo);
	}

	@Test
	public void odchodMysiPolohuSmaze() {
		mysovani.dispatchEvent(mys(MouseEvent.MOUSE_ENTERED, 1, 1, 0));
		mysovani.dispatchEvent(mys(MouseEvent.MOUSE_CLICKED, 1, 1, 0));
		verifyNoInteractions(poziceModel);
		mysovani.dispatchEvent(mys(MouseEvent.MOUSE_EXITED, 1, 1, 0));
		verify(poziceModel).setMys(null, null, null);
		assertEquals(List.of("vstup", "klik", "odchod"), vrstva.doslo);
	}

	/** Točení od sebe (záporné) přibližuje, a to k místu, které je pod myší uchopené. */
	@Test
	public void koleckoMeniMeritkoKolemUchopenehoMista() {
		koleckem(-1);
		verify(vyrezModel).zoomByGivenPoint(MOUMER + 1, KESOID);
		koleckem(2);
		verify(vyrezModel).zoomByGivenPoint(MOUMER - 2, KESOID);
	}

	@Test
	public void koleckoBezPolohyMysiNicNedela() {
		vrstva.upravena = null;
		koleckem(-1);
		verify(vyrezModel, never()).zoomByGivenPoint(anyInt(), any());
	}

	/** Kolečko dostanou nejdřív vrstvy; když si ho některá vezme (Ctrl+kolečko nad odznakem), mapa se nezoomuje. */
	@Test
	public void koleckoSpotrebovaneVrstvouNezoomuje() {
		koleckem(-1);
		verify(vyrezModel).zoomByGivenPoint(anyInt(), any());
		vrstva.spotrebujeKolecko = true;
		koleckem(-1);
		verify(vyrezModel, times(1)).zoomByGivenPoint(anyInt(), any());
		assertEquals(List.of("kolečko", "kolečko"), vrstva.doslo);
	}

	private void koleckem(final int otoceni) {
		mysovani.dispatchEvent(new MouseWheelEvent(mysovani, MouseEvent.MOUSE_WHEEL, 0, 0, 5, 5, 0, false, MouseWheelEvent.WHEEL_UNIT_SCROLL, 3, otoceni));
	}

	@Test
	public void kurzorPodleTazeniAVrstvy() {
		mysovani.dispatchEvent(mys(MouseEvent.MOUSE_MOVED, 5, 5, 0));
		assertSame("vrstva žádný nechce", FKurzory.STANDARDNI_MAPOVY_KRIZ, prekryvnik.getCursor());
		vrstva.kurzor = new Cursor(Cursor.HAND_CURSOR);
		mysovani.dispatchEvent(mys(MouseEvent.MOUSE_MOVED, 5, 5, 0));
		assertSame(vrstva.kurzor, prekryvnik.getCursor());
		vrstva.kurzor = new Cursor(Cursor.CROSSHAIR_CURSOR);
		tahni(6, 6);
		assertSame("tažení, které nehýbe mapou", vrstva.kurzor, prekryvnik.getCursor());
		stiskni(5, 5, 0);
		assertSame("tažení má přednost", FKurzory.POSOUVANI_MAPY, prekryvnik.getCursor());
		mysovani.dispatchEvent(mys(MouseEvent.MOUSE_RELEASED, 5, 5, 0));
		assertSame(vrstva.kurzor, prekryvnik.getCursor());
	}

	@Test
	public void ctrlSePredavaVrstvamJineKlavesyNe() {
		mysovani.klavesaKresleni = CommandKey.CTRL;
		mysovani.keyPressed(klavesa(KeyEvent.KEY_PRESSED, KeyEvent.VK_SHIFT));
		mysovani.keyReleased(klavesa(KeyEvent.KEY_RELEASED, KeyEvent.VK_SHIFT));
		assertEquals(List.of(), vrstva.doslo);
		vrstva.kurzor = new Cursor(Cursor.HAND_CURSOR);
		mysovani.keyPressed(klavesa(KeyEvent.KEY_PRESSED, KeyEvent.VK_CONTROL));
		assertSame("kurzor se změní i bez pohybu myši", vrstva.kurzor, prekryvnik.getCursor());
		vrstva.kurzor = null;
		mysovani.keyReleased(klavesa(KeyEvent.KEY_RELEASED, KeyEvent.VK_CONTROL));
		assertSame(FKurzory.STANDARDNI_MAPOVY_KRIZ, prekryvnik.getCursor());
		assertEquals(List.of("ctrl dolů", "ctrl nahoru"), vrstva.doslo);
	}

	private KeyEvent klavesa(final int typ, final int kod) {
		return new KeyEvent(mysovani, typ, 0, 0, kod, KeyEvent.CHAR_UNDEFINED);
	}

	/** Nabídku otevírá podle systému stisk (Linux, macOS), nebo puštění tlačítka (Windows). */
	@Test
	public void mistniNabidkaPriStiskuIPusteni() {
		mysovani.dispatchEvent(nabidka(MouseEvent.MOUSE_PRESSED));
		assertEquals(List.of("nabídka", "stisk"), vrstva.doslo);
		vrstva.doslo.clear();
		mysovani.dispatchEvent(nabidka(MouseEvent.MOUSE_RELEASED));
		assertEquals(List.of("nabídka", "puštění"), vrstva.doslo);
	}

	private MouseEvent nabidka(final int typ) {
		return new MouseEvent(mysovani, typ, 0, 0, 5, 5, 1, true, MouseEvent.BUTTON3);
	}
}
