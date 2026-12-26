package cz.geokuk.plugins.casovyfiltr;

import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

import java.awt.event.ActionEvent;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.time.LocalDateTime;

import javax.swing.SwingUtilities;

import org.junit.Test;

import cz.geokuk.plugins.casovyfiltr.CasovyFiltrModel.Rozsah;

public class JCasovyFiltrTest {

	private static final LocalDateTime OD = LocalDateTime.of(2025, 1, 1, 0, 0);

	private final CasovyFiltrModel model = mock(CasovyFiltrModel.class);
	private JCasovyFiltr radek;

	private void vytvor() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			radek = new JCasovyFiltr();
			radek.inject(model);
		});
	}

	private void zmena() throws Exception {
		final CasovyFiltrZmenenEvent e = new CasovyFiltrZmenenEvent();
		e.setModel(model);
		SwingUtilities.invokeAndWait(() -> radek.onEvent(e));
	}

	private MouseWheelEvent kolecko(final int otoceni, final boolean shift) {
		return new MouseWheelEvent(radek.jStred, MouseEvent.MOUSE_WHEEL, 0, shift ? MouseEvent.SHIFT_DOWN_MASK : 0, 0, 0, 0, false, MouseWheelEvent.WHEEL_UNIT_SCROLL, 1,
				otoceni);
	}

	@Test
	public void koleckoMeniOknoSeShiftemPosouva() throws Exception {
		vytvor();
		when(model.getOkno()).thenReturn(OknoCasu.TYDEN);
		radek.kolecko(kolecko(-1, false));
		verify(model).setOkno(OknoCasu.MESIC);
		radek.kolecko(kolecko(1, false));
		verify(model).setOkno(OknoCasu.DNY2);
		radek.kolecko(kolecko(1, true));
		verify(model).posun(1, false);
		radek.kolecko(kolecko(-1, true));
		verify(model).posun(-1, false);
	}

	@Test
	public void sipkySeShiftemODesetinu() throws Exception {
		vytvor();
		radek.jVpred.getActionListeners()[0].actionPerformed(new ActionEvent(radek.jVpred, ActionEvent.ACTION_PERFORMED, "", ActionEvent.SHIFT_MASK));
		verify(model).posun(1, true);
		radek.jZpet.getActionListeners()[0].actionPerformed(new ActionEvent(radek.jZpet, ActionEvent.ACTION_PERFORMED, "", 0));
		verify(model).posun(-1, false);
	}

	@Test
	public void ukazeStavModeluBezZpetneZmeny() throws Exception {
		vytvor();
		when(model.isZapnuto()).thenReturn(true);
		when(model.getOkno()).thenReturn(OknoCasu.DEN);
		when(model.getRozsah()).thenReturn(new Rozsah(OD, OD.plusDays(10)));
		when(model.getStred()).thenReturn(OD.plusDays(2));
		zmena();
		assertTrue(radek.isVisible());
		assertEquals(10 * 24 * 60, radek.jStred.getMaximum());
		assertEquals(2 * 24 * 60, radek.jStred.getValue());
		assertTrue(radek.cipy.get(OknoCasu.DEN).isSelected());
		verify(model, never()).setStred(any());

		SwingUtilities.invokeAndWait(() -> radek.jStred.setValue(3 * 24 * 60));
		verify(model).setStred(OD.plusDays(3));

		when(model.isZapnuto()).thenReturn(false);
		when(model.getRozsah()).thenReturn(null);
		zmena();
		assertFalse(radek.isVisible());
		assertFalse(radek.jStred.isEnabled());
	}
}
