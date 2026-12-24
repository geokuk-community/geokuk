package cz.geokuk.plugins.kesoid.mvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.awt.*;
import java.util.concurrent.atomic.AtomicReference;

import javax.swing.JDialog;
import javax.swing.SwingUtilities;

import org.junit.*;
import org.mockito.ArgumentCaptor;

/** Dialog nicku: ukáže uložený nick, platný uloží a zavře se, s neplatným id zůstane otevřený. */
public class JNickEditDialogTest {

	private final KesoidModel model = mock(KesoidModel.class);
	private JNickEditDialog dialog;

	@Before
	public void pred() throws Exception {
		Assume.assumeFalse("bez displeje", GraphicsEnvironment.isHeadless());
		SwingUtilities.invokeAndWait(() -> {
			dialog = new JNickEditDialog();
			dialog.inject(model);
			dialog.onEvent(new GccomNickChangedEvent(new GccomNick("Kačer", 123)));
		});
	}

	@After
	public void po() throws Exception {
		if (dialog != null) {
			SwingUtilities.invokeAndWait(dialog::dispose);
		}
	}

	@Test
	public void ukazeUlozenyNick() {
		Assert.assertEquals("Kačer", dialog.jNickName.getText());
		Assert.assertEquals("123", dialog.jNickId.getText());
	}

	@Test
	public void ulozeniPredaNickAZavreDialog() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			dialog.jNickName.setText("Žabka");
			dialog.jNickId.setText("4567");
			dialog.jUlozit.doClick();
		});
		final ArgumentCaptor<GccomNick> nick = ArgumentCaptor.forClass(GccomNick.class);
		verify(model).setGccomNick(nick.capture());
		Assert.assertEquals("Žabka", nick.getValue().name);
		Assert.assertEquals(4567, nick.getValue().id);
		Assert.assertFalse("dialog je zavřený", dialog.isDisplayable());
	}

	@Test
	public void neplatneIdSeNeulozi() throws Exception {
		SwingUtilities.invokeLater(() -> {
			dialog.jNickId.setText("abc");
			dialog.jUlozit.doClick();
		});
		final String hlaska = zavriHlasku();
		Assert.assertTrue(hlaska, hlaska.contains("\"abc\""));
		verify(model, never()).setGccomNick(any());
		Assert.assertTrue("dialog zůstal otevřený", dialog.isDisplayable());
	}

	/** Počká na modální hlášku o chybě, zavře ji a vrátí její text. */
	private static String zavriHlasku() throws Exception {
		final AtomicReference<String> text = new AtomicReference<>();
		final long konec = System.currentTimeMillis() + 10_000;
		while (text.get() == null && System.currentTimeMillis() < konec) {
			SwingUtilities.invokeAndWait(() -> {
				for (final Window w : Window.getWindows()) {
					if (w instanceof JDialog && w.isShowing() && "GeoKuk: Chyba".equals(((JDialog) w).getTitle())) {
						final javax.swing.JOptionPane p = (javax.swing.JOptionPane) ((JDialog) w).getContentPane().getComponent(0);
						text.set(String.valueOf(p.getMessage()));
						w.dispose();
					}
				}
			});
			Thread.sleep(20);
		}
		Assert.assertNotNull("hláška o chybě", text.get());
		SwingUtilities.invokeAndWait(() -> {});
		return text.get();
	}
}
