package cz.geokuk.framework;

import java.awt.Canvas;
import java.awt.event.ActionEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;

import org.junit.Assert;
import org.junit.Test;

public class Action0ModifikatoryTest {

	private static final Canvas ZDROJ = new Canvas();

	@Test
	public void klavesyPrevedeNaMaskyAkce() {
		final KeyEvent e = new KeyEvent(ZDROJ, KeyEvent.KEY_PRESSED, 0, InputEvent.SHIFT_DOWN_MASK | InputEvent.CTRL_DOWN_MASK, KeyEvent.VK_A, 'a');
		Assert.assertEquals(ActionEvent.SHIFT_MASK | ActionEvent.CTRL_MASK, Action0.modifikatoryAkce(e));
	}

	@Test
	public void altAMeta() {
		final KeyEvent e = new KeyEvent(ZDROJ, KeyEvent.KEY_PRESSED, 0, InputEvent.ALT_DOWN_MASK | InputEvent.META_DOWN_MASK, KeyEvent.VK_A, 'a');
		Assert.assertEquals(ActionEvent.ALT_MASK | ActionEvent.META_MASK, Action0.modifikatoryAkce(e));
	}

	@Test
	public void tlacitkoMysiNeniModifikator() {
		final MouseEvent e = new MouseEvent(ZDROJ, MouseEvent.MOUSE_CLICKED, 0, InputEvent.BUTTON1_DOWN_MASK, 1, 1, 1, false, MouseEvent.BUTTON1);
		Assert.assertEquals(0, Action0.modifikatoryAkce(e));
	}
}
