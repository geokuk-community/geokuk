package cz.geokuk.util.exception;

import java.awt.GraphicsEnvironment;
import java.awt.Window;
import java.io.IOException;
import java.util.Arrays;

import javax.swing.SwingUtilities;

import org.junit.Assert;
import org.junit.Assume;
import org.junit.Test;

/** Hlášení problému v testech neotevře okno Přehled problémů (běží se surefire, který zaregistruje {@link TichyPrehledProblemu}). */
public class TichyPrehledProblemuTest {

	@Test
	public void hlaseniVTestuNeotevreOkno() throws Exception {
		Assume.assumeFalse("bez displeje", GraphicsEnvironment.isHeadless());
		try {
			FExceptionDumper.dump(new IOException("vadné nastavení"), EExceptionSeverity.WORKARROUND, "Nastavení nelze načíst");
			SwingUtilities.invokeAndWait(() -> {
			});
			SwingUtilities.invokeAndWait(() -> {
			});
			Assert.assertFalse("Přehled problémů se otevřel", Arrays.stream(Window.getWindows()).anyMatch(w -> w instanceof JErrorDialog && w.isShowing()));
		} finally {
			SwingUtilities.invokeAndWait(() -> Arrays.stream(Window.getWindows()).filter(w -> w instanceof JErrorDialog).forEach(Window::dispose));
		}
	}
}
