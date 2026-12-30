package cz.geokuk.core.program;

import java.awt.*;
import java.util.concurrent.atomic.AtomicReference;

import javax.swing.*;

import org.junit.*;
import org.mockito.Mockito;

import cz.geokuk.framework.*;

/** Dialog Umístění souborů dostane velikost podle obsahu záložek, omezenou pracovní plochou, a nad ni roztáhnout nejde. */
public class JUmisteniSouboruDialogTest {

	private JFrame frame;
	private JFrame puvodni;
	private JMyDialog0 dialog;

	@Before
	public void setUp() throws Exception {
		Assume.assumeFalse("dialog potřebuje displej", GraphicsEnvironment.isHeadless());
		SwingUtilities.invokeAndWait(() -> {
			puvodni = Dlg.parentFrame();
			frame = new JFrame();
			frame.setBounds(100, 100, 800, 600);
			Dlg.natavMainFrameProMaleDialogy(frame);
		});
	}

	@After
	public void tearDown() throws Exception {
		if (frame == null) {
			return;
		}
		SwingUtilities.invokeAndWait(() -> {
			if (dialog != null) {
				dialog.dispose();
			}
			frame.dispose();
			Dlg.natavMainFrameProMaleDialogy(puvodni);
		});
	}

	@Test
	public void velikostPodleObsahuOmezenaPlochou() throws Exception {
		final AtomicReference<String> chyba = new AtomicReference<>();
		SwingUtilities.invokeAndWait(() -> {
			dialog = novyDialog();
			final Rectangle plocha = JMyDialog0.pracovniPlocha(frame.getGraphicsConfiguration());
			final Dimension cekana = JMyDialog0.velikostPodleObsahu(dialog.getPreferredSize(), JUmisteniSouboruDialog.NEJMENSI_VELIKOST, plocha);
			if (!cekana.equals(dialog.getSize()) || !cekana.equals(dialog.getMaximumSize())) {
				chyba.set("čekaná " + cekana + ", velikost " + dialog.getSize() + ", nejvyšší " + dialog.getMaximumSize());
			}
		});
		Assert.assertNull(chyba.get(), chyba.get());
	}

	@Test
	public void roztazeneNadMaximumSeVrati() throws Exception {
		final AtomicReference<Dimension> max = new AtomicReference<>();
		SwingUtilities.invokeAndWait(() -> {
			dialog = novyDialog();
			max.set(dialog.getMaximumSize());
			dialog.setVisible(true);
			dialog.setSize(max.get().width + 200, max.get().height + 150);
		});
		final long konec = System.currentTimeMillis() + 5000;
		final AtomicReference<Dimension> velikost = new AtomicReference<>();
		do {
			Thread.sleep(50);
			SwingUtilities.invokeAndWait(() -> velikost.set(dialog.getSize()));
		} while (!velikost.get().equals(max.get()) && System.currentTimeMillis() < konec);
		Assert.assertEquals(max.get(), velikost.get());
	}

	private static JUmisteniSouboruDialog novyDialog() {
		final Factory factory = Mockito.mock(Factory.class);
		Mockito.when(factory.init(Mockito.any())).thenAnswer(i -> i.getArgument(0));
		final JUmisteniSouboruDialog d = new JUmisteniSouboruDialog();
		d.inject(factory);
		d.initAfterInject();
		return d;
	}
}
