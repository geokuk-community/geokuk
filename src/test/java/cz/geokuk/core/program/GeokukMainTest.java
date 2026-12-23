package cz.geokuk.core.program;

import java.io.IOException;
import java.nio.file.Files;
import java.util.logging.Logger;

import org.junit.Assert;
import org.junit.Test;
import org.slf4j.LoggerFactory;

import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;

public class GeokukMainTest {

	@Test
	public void zpravyZJavaUtilLoggingJsouVLogu() {
		final ch.qos.logback.classic.Logger cil = (ch.qos.logback.classic.Logger) LoggerFactory.getLogger("test.jul");
		final ListAppender<ILoggingEvent> zachycene = new ListAppender<>();
		zachycene.start();
		cil.addAppender(zachycene);
		try {
			GeokukMain.presmerujJulDoSlf4j();
			Logger.getLogger("test.jul").warning("zpráva z JUL");
			Assert.assertEquals(1, zachycene.list.size());
			Assert.assertEquals("zpráva z JUL", zachycene.list.get(0).getFormattedMessage());
		} finally {
			cil.detachAppender(zachycene);
		}
	}

	@Test
	public void hlaskaZalohyRikaProcARadi() {
		final String text = GeokukMain.textZalohy(cz.geokuk.start.Start.ZALOHA_POSKOZENY);
		Assert.assertTrue(text, text.contains("předchozí verze"));
		Assert.assertTrue(text, text.contains("Zkontrolovat aktualizace"));
		Assert.assertTrue(text, text.contains(FConst.WEB_PAGE_URL + "/releases/latest"));
		Assert.assertFalse(text, text.contains("geokuk.jar"));
	}

	@Test
	public void hlaskaPoPaduNoveVerzeJiNeradiHnedInstalovat() {
		final String text = GeokukMain.textZalohy(cz.geokuk.start.Start.ZALOHA_PADLA);
		Assert.assertTrue(text, text.contains("vrátila předchozí verze"));
		Assert.assertFalse(text, text.contains("Zkontrolovat aktualizace"));
	}

	@Test
	public void zamekPustenyBehemPokusuSeZiskaZnovu() throws Exception {
		final java.io.File slozka = java.nio.file.Files.createTempDirectory("geokuk-zamek").toFile();
		final java.io.File soubor = new java.io.File(slozka, cz.geokuk.start.Start.ZAMEK);
		final int[] pokusy = { 0 };
		// První pokus selže, jako by zámek ještě držela končící instance.
		final java.nio.channels.FileLock zamek = GeokukMain.zamkni(soubor, f -> ++pokusy[0] == 1 ? null : cz.geokuk.start.Start.zamkni(f));
		try {
			Assert.assertNotNull(zamek);
			Assert.assertFalse(GeokukMain.uzBezi(zamek, soubor));
		} finally {
			if (zamek != null) {
				zamek.channel().close();
			}
		}
	}

	@Test
	public void druhaInstancePoznaZeUzBezi() throws Exception {
		final java.io.File slozka = java.nio.file.Files.createTempDirectory("geokuk-zamek").toFile();
		final java.io.File soubor = new java.io.File(slozka, cz.geokuk.start.Start.ZAMEK);
		final java.nio.channels.FileLock prvni = cz.geokuk.start.Start.zamkni(soubor);
		try {
			Assert.assertNotNull(prvni);
			Assert.assertTrue(GeokukMain.uzBezi(null, soubor));
			Assert.assertFalse(GeokukMain.uzBezi(prvni, soubor));
		} finally {
			prvni.channel().close();
			try {
				Files.deleteIfExists(soubor.toPath());
			} catch (final IOException e) {
				System.err.println("Nejde smazat " + soubor + ": " + e);
			}
			try {
				Files.deleteIfExists(slozka.toPath());
			} catch (final IOException e) {
				System.err.println("Nejde smazat " + slozka + ": " + e);
			}
		}
	}

	@Test
	public void nezapisovatelnaSlozkaNebraniSpusteni() throws Exception {
		final java.io.File soubor = java.io.File.createTempFile("geokuk-data", ".soubor");
		try {
			Assert.assertFalse(GeokukMain.uzBezi(null, new java.io.File(soubor, cz.geokuk.start.Start.ZAMEK)));
		} finally {
			try {
				Files.deleteIfExists(soubor.toPath());
			} catch (final IOException e) {
				System.err.println("Nejde smazat " + soubor + ": " + e);
			}
		}
	}

	@Test
	public void hlaskaDruheInstanceJeVzdyNahore() throws Exception {
		org.junit.Assume.assumeFalse("bez displeje", java.awt.GraphicsEnvironment.isHeadless());
		javax.swing.SwingUtilities.invokeAndWait(() -> {
			final javax.swing.JDialog dialog = GeokukMain.dialogUzBezi();
			try {
				Assert.assertTrue(dialog.isAlwaysOnTop());
				Assert.assertTrue(dialog.isModal());
			} finally {
				dialog.dispose();
			}
		});
	}
}
