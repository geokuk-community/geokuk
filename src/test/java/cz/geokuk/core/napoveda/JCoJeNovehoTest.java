package cz.geokuk.core.napoveda;

import java.awt.*;
import java.lang.reflect.Field;
import java.net.URI;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import javax.swing.*;
import javax.swing.event.HyperlinkEvent;

import org.junit.*;

import cz.geokuk.util.process.BrowserOpener;

/** Panel a dialog Co je nového. */
public class JCoJeNovehoTest {

	private final List<URL> otevrene = new ArrayList<>();
	private Field prohlizec;
	private Object puvodni;

	@Before
	public void nahradProhlizec() throws Exception {
		prohlizec = BrowserOpener.class.getDeclaredField("prohlizec");
		prohlizec.setAccessible(true);
		puvodni = prohlizec.get(null);
		prohlizec.set(null, (Consumer<URL>) otevrene::add);
	}

	@After
	public void vratProhlizec() throws Exception {
		prohlizec.set(null, puvodni);
	}

	private static <T extends Component> T najdi(final Container kde, final Class<T> typ) {
		for (final Component c : kde.getComponents()) {
			if (typ.isInstance(c)) {
				return typ.cast(c);
			}
			final T vnoreny = c instanceof Container ? najdi((Container) c, typ) : null;
			if (vnoreny != null) {
				return vnoreny;
			}
		}
		return null;
	}

	@Test
	public void zProgramuUkazeChangelogOdZacatku() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			final JCoJeNoveho p = new JCoJeNoveho();
			p.zProgramu();
			final JEditorPane text = najdi(p, JEditorPane.class);
			final String verze = CoJeNoveho.zProgramu().get(0).getVerze();
			Assert.assertTrue(p.getHtml(), p.getHtml().contains(verze));
			Assert.assertTrue("text je v okně", text.getText().contains(verze));
			Assert.assertEquals("začíná se od nejnovější verze", 0, text.getCaretPosition());
			Assert.assertFalse(text.isEditable());
		});
	}

	@Test
	public void odkazSeOtevreJenPoKliknuti() throws Exception {
		final URL url = URI.create("https://example.org/a").toURL();
		SwingUtilities.invokeAndWait(() -> {
			final JEditorPane text = najdi(new JCoJeNoveho(), JEditorPane.class);
			text.fireHyperlinkUpdate(new HyperlinkEvent(text, HyperlinkEvent.EventType.ENTERED, url));
			text.fireHyperlinkUpdate(new HyperlinkEvent(text, HyperlinkEvent.EventType.EXITED, url));
			Assert.assertEquals("najetí myší nic neotevře", List.of(), otevrene);
			text.fireHyperlinkUpdate(new HyperlinkEvent(text, HyperlinkEvent.EventType.ACTIVATED, null, "vadny:odkaz"));
			Assert.assertEquals("odkaz bez platné adresy", List.of(), otevrene);
			text.fireHyperlinkUpdate(new HyperlinkEvent(text, HyperlinkEvent.EventType.ACTIVATED, url));
			Assert.assertEquals(List.of(url), otevrene);
		});
	}

	@Test
	public void hlaskyOdkazujiNaVydaniAVerziEscapuji() {
		for (final String html : new String[] { JCoJeNoveho.chyba("6.5.0<x>"), JCoJeNoveho.bezPopisu("6.5.0<x>") }) {
			Assert.assertTrue(html, html.contains("releases/tag/v6.5.0&lt;x&gt;\""));
			Assert.assertFalse(html, html.contains("<x>"));
		}
	}

	@Test
	public void dialogZavreTlacitkoIEscape() throws Exception {
		Assume.assumeFalse("bez displeje", GraphicsEnvironment.isHeadless());
		SwingUtilities.invokeAndWait(() -> {
			final JCoJeNoveho obsah = new JCoJeNoveho();
			final JDialog tlacitkem = JCoJeNoveho.dialog(null, "Co je nového", obsah);
			Assert.assertEquals("Co je nového", tlacitkem.getTitle());
			Assert.assertTrue(tlacitkem.isModal());
			Assert.assertTrue(SwingUtilities.isDescendingFrom(obsah, tlacitkem));
			final JButton zavrit = tlacitkem.getRootPane().getDefaultButton();
			Assert.assertEquals("Zavřít", zavrit.getText());
			Assert.assertTrue(tlacitkem.isDisplayable());
			zavrit.doClick(0);
			Assert.assertFalse("tlačítko zavře okno", tlacitkem.isDisplayable());

			final JDialog klavesou = JCoJeNoveho.dialog(null, "Co je nového", new JCoJeNoveho());
			klavesou.getRootPane().getActionForKeyStroke(KeyStroke.getKeyStroke("ESCAPE")).actionPerformed(null);
			Assert.assertFalse("Esc zavře okno", klavesou.isDisplayable());
		});
	}
}
