package cz.geokuk.util.gui;

import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;

import javax.swing.KeyStroke;

/** Klávesa držená při práci s myší: Ctrl, na macOS ⌘, protože Ctrl s klikem tam otevírá kontextové menu. */
public enum CommandKey {
	CTRL(KeyEvent.VK_CONTROL, InputEvent.CTRL_DOWN_MASK), CMD(KeyEvent.VK_META, InputEvent.META_DOWN_MASK);

	/** Klávesa systému, na kterém program běží. */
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

	/** Jestli byla klávesa při události stisknutá. */
	public boolean isDown(final InputEvent e) {
		return (e.getModifiersEx() & mask) != 0;
	}

	/** Jestli jde o stisk nebo puštění této klávesy. */
	public boolean isKey(final KeyEvent e) {
		return e.getKeyCode() == keyCode;
	}

	/** Zkratka pro vložení: Insert, na macOS ⌘+I, protože klávesnice Macu Insert nemá. */
	public KeyStroke insertShortcut() {
		return this == CMD ? KeyStroke.getKeyStroke(KeyEvent.VK_I, mask) : KeyStroke.getKeyStroke(KeyEvent.VK_INSERT, 0);
	}
}
