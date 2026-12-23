package cz.geokuk.core.program;

import static org.junit.Assert.assertEquals;

import java.awt.Cursor;
import java.awt.event.KeyEvent;
import java.lang.reflect.Method;

import javax.swing.JPanel;

import org.junit.Test;

import cz.geokuk.framework.*;
import cz.geokuk.util.gui.CommandKey;

/** Stisk a puštění klávesy pro kreslení dostanou vrstvy mapy, na macOS je to ⌘. */
public class JPresCeleMysovaniKlavesaTest {

	private final StringBuilder zaznam = new StringBuilder();

	private String stiskni(final CommandKey klavesa, final int kod) throws Exception {
		zaznam.setLength(0);
		final JPresCeleMysovani mysovani = new JPresCeleMysovani();
		mysovani.klavesaKresleni = klavesa;
		final Method addChained = JSlide0.class.getDeclaredMethod("addChained", JSlide0.class);
		addChained.setAccessible(true);
		addChained.invoke(mysovani, new JSlidePozadi() {
			private static final long serialVersionUID = 1L;

			@Override
			public Cursor getMouseCursor(final boolean pressed) {
				return Cursor.getDefaultCursor(); // vlastní kurzory programu potřebují displej
			}

			@Override
			public void ctrlKeyPressed(final MouseGestureContext ctx) {
				zaznam.append("stisk ");
			}

			@Override
			public void ctrlKeyReleased(final MouseGestureContext ctx) {
				zaznam.append("puštění");
			}
		});
		new JPanel().add(mysovani);
		mysovani.keyPressed(new KeyEvent(mysovani, KeyEvent.KEY_PRESSED, 0, 0, kod, KeyEvent.CHAR_UNDEFINED));
		mysovani.keyReleased(new KeyEvent(mysovani, KeyEvent.KEY_RELEASED, 0, 0, kod, KeyEvent.CHAR_UNDEFINED));
		return zaznam.toString();
	}

	@Test
	public void vrstvyDostanouSvouKlavesu() throws Exception {
		assertEquals("stisk puštění", stiskni(CommandKey.CTRL, KeyEvent.VK_CONTROL));
		assertEquals("stisk puštění", stiskni(CommandKey.CMD, KeyEvent.VK_META));
		assertEquals("", stiskni(CommandKey.CTRL, KeyEvent.VK_META));
		assertEquals("", stiskni(CommandKey.CMD, KeyEvent.VK_CONTROL));
	}
}
