package cz.geokuk.core.program;

import static org.junit.Assert.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.awt.Dimension;
import java.awt.Point;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;

import javax.swing.JPanel;

import org.junit.Before;
import org.junit.Test;
import org.mockito.ArgumentCaptor;

import cz.geokuk.core.coord.Coord;
import cz.geokuk.core.coord.PoziceModel;
import cz.geokuk.core.coordinates.*;

/** Myš nad náhledem v rohu mapy: klik přesune pozici, kolečko mění velikost náhledu. */
public class JDetailMysovaniTest {

	private static final Mou STRED = new Wgs(50.0755, 14.4378).toMou();
	private static final int MOU_NA_PIXEL = 1 << Coord.MAX_MOUMER - 16;

	private final JDetailMysovani mysovani = new JDetailMysovani();
	private final JPanel nahled = new JPanel();
	private final PoziceModel poziceModel = mock(PoziceModel.class);

	@Before
	public void setUp() {
		nahled.add(mysovani);
		nahled.setMinimumSize(new Dimension(100, 100));
		nahled.setPreferredSize(new Dimension(200, 220));
		nahled.setMaximumSize(new Dimension(300, 300));
		mysovani.setSoord(new Coord(16, STRED, new Dimension(200, 200), 0));
		mysovani.inject(poziceModel);
	}

	private MouseEvent mys(final int typ, final int x, final int y) {
		return new MouseEvent(mysovani, typ, 0, 0, x, y, 1, false, MouseEvent.BUTTON1);
	}

	private Dimension poOtoceni(final int otoceni) {
		mysovani.dispatchEvent(new MouseWheelEvent(mysovani, MouseEvent.MOUSE_WHEEL, 0, 0, 5, 5, 0, false, MouseWheelEvent.WHEEL_UNIT_SCROLL, 10, otoceni));
		return nahled.getPreferredSize();
	}

	@Test
	public void klikPresunePoziciNaMistoPodMysi() {
		mysovani.dispatchEvent(mys(MouseEvent.MOUSE_CLICKED, 103, 95));
		final ArgumentCaptor<Mouable> pozice = ArgumentCaptor.forClass(Mouable.class);
		verify(poziceModel).setPozice(pozice.capture());
		final Mou mou = pozice.getValue().getMou();
		assertEquals(STRED.xx + 3 * MOU_NA_PIXEL, mou.xx, 1);
		assertEquals(STRED.yy + 5 * MOU_NA_PIXEL, mou.yy, 1);
	}

	@Test
	public void pohybHlasiPolohuMysi() {
		mysovani.dispatchEvent(mys(MouseEvent.MOUSE_MOVED, 99, 101));
		verify(poziceModel).setMys(new Point(99, 101), STRED.add(-MOU_NA_PIXEL, -MOU_NA_PIXEL), null);
		verify(poziceModel, never()).setPozice(any());
	}

	@Test
	public void koleckoMeniVelikostVMezich() {
		assertEquals(new Dimension(210, 230), poOtoceni(1));
		assertEquals(new Dimension(190, 210), poOtoceni(-2));
		assertEquals("každý rozměr se zastaví na své mezi", new Dimension(280, 300), poOtoceni(9));
		assertEquals(new Dimension(300, 300), poOtoceni(5));
		assertEquals(new Dimension(100, 100), poOtoceni(-50));
	}
}
