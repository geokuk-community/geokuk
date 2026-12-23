package cz.geokuk.util.gui;

import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;

import javax.swing.KeyStroke;

/** The modifier key for actions with the mouse: Ctrl, or Cmd on macOS, where Ctrl with a click opens the context menu. */
public enum CommandKey {
	CTRL(KeyEvent.VK_CONTROL, InputEvent.CTRL_DOWN_MASK), CMD(KeyEvent.VK_META, InputEvent.META_DOWN_MASK);

	/** The key of the system the program runs on. */
	public static final CommandKey CURRENT = of(System.getProperty("os.name", ""));

	private final int keyCode;
	private final int mask;

	CommandKey(final int keyCode, final int mask) {
		this.keyCode = keyCode;
		this.mask = mask;
	}

	static CommandKey of(final String osName) {
		return osName.startsWith("Mac") ? CMD : CTRL;
	}

	/** Whether the key was held during the event. */
	public boolean isDown(final InputEvent e) {
		return (e.getModifiersEx() & mask) != 0;
	}

	/** Whether the event is a press or release of the key itself. */
	public boolean isKey(final KeyEvent e) {
		return e.getKeyCode() == keyCode;
	}

	/** The shortcut for inserting: Insert, or Cmd+I on macOS, since keyboards of Mac have no Insert. */
	public KeyStroke insertShortcut() {
		return this == CMD ? KeyStroke.getKeyStroke(KeyEvent.VK_I, mask) : KeyStroke.getKeyStroke(KeyEvent.VK_INSERT, 0);
	}
}
