package cz.geokuk.core.coord;

import static org.junit.Assert.assertEquals;

import java.awt.Dimension;
import java.awt.event.InputEvent;
import java.awt.event.MouseEvent;

import org.junit.Test;

import cz.geokuk.core.coordinates.Mouable;
import cz.geokuk.core.coordinates.Wgs;
import cz.geokuk.util.gui.CommandKey;

/** Klik, který kreslí cestu, nepřesune pozici. */
public class JPozicovnikKresleniTest {

	private int pozic;

	private int klikni(final CommandKey klavesa, final int modifikatory) {
		pozic = 0;
		final JPozicovnikSlide slide = new JPozicovnikSlide();
		slide.klavesaKresleni = klavesa;
		slide.setSoord(new Coord(14, new Wgs(50, 14).toMou(), new Dimension(400, 300), 0));
		slide.inject(new PoziceModel() {
			@Override
			public void setPozice(final Mouable mouable) {
				pozic++;
			}
		});
		slide.mouseClicked(new MouseEvent(slide, MouseEvent.MOUSE_CLICKED, 0, modifikatory, 100, 100, 1, false, MouseEvent.BUTTON1), null);
		return pozic;
	}

	@Test
	public void kresleniNeposunePozici() {
		assertEquals(0, klikni(CommandKey.CTRL, InputEvent.CTRL_DOWN_MASK));
		assertEquals(0, klikni(CommandKey.CMD, InputEvent.META_DOWN_MASK));
		assertEquals("Ctrl s klikem je na macOS kontextové menu", 0, klikni(CommandKey.CMD, InputEvent.CTRL_DOWN_MASK));
	}

	@Test
	public void obycejnyKlikPosunePozici() {
		assertEquals(1, klikni(CommandKey.CTRL, 0));
		assertEquals(1, klikni(CommandKey.CMD, 0));
	}
}
