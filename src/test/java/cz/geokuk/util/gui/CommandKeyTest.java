package cz.geokuk.util.gui;

import static org.junit.Assert.*;

import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;

import javax.swing.JPanel;
import javax.swing.KeyStroke;

import org.junit.Test;

public class CommandKeyTest {

	private static MouseEvent click(final int modifiers) {
		return new MouseEvent(new JPanel(), MouseEvent.MOUSE_CLICKED, 0, modifiers, 1, 1, 1, false, MouseEvent.BUTTON1);
	}

	private static KeyEvent key(final int code) {
		return new KeyEvent(new JPanel(), KeyEvent.KEY_RELEASED, 0, 0, code, KeyEvent.CHAR_UNDEFINED);
	}

	@Test
	public void macUsesCmdAndOtherSystemsCtrl() {
		assertEquals(CommandKey.CMD, CommandKey.of("Mac OS X"));
		assertEquals(CommandKey.CTRL, CommandKey.of("Windows 11"));
		assertEquals(CommandKey.CTRL, CommandKey.of("Linux"));
		assertEquals(CommandKey.CTRL, CommandKey.of(""));
	}

	@Test
	public void onlyTheRightKeyCounts() {
		assertTrue(CommandKey.CTRL.isDown(click(InputEvent.CTRL_DOWN_MASK | InputEvent.SHIFT_DOWN_MASK)));
		assertFalse(CommandKey.CTRL.isDown(click(InputEvent.META_DOWN_MASK)));
		assertTrue(CommandKey.CMD.isDown(click(InputEvent.META_DOWN_MASK)));
		assertFalse(CommandKey.CMD.isDown(click(InputEvent.CTRL_DOWN_MASK)));
		assertTrue(CommandKey.CTRL.isKey(key(KeyEvent.VK_CONTROL)));
		assertFalse(CommandKey.CTRL.isKey(key(KeyEvent.VK_META)));
		assertTrue(CommandKey.CMD.isKey(key(KeyEvent.VK_META)));
		assertFalse(CommandKey.CMD.isKey(key(KeyEvent.VK_CONTROL)));
	}

	@Test
	public void insertShortcut() {
		assertEquals(KeyStroke.getKeyStroke("INSERT"), CommandKey.CTRL.insertShortcut());
		assertEquals(KeyStroke.getKeyStroke("meta I"), CommandKey.CMD.insertShortcut());
	}
}
