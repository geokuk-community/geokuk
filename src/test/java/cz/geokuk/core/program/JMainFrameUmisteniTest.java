package cz.geokuk.core.program;

import static org.junit.Assert.*;

import java.awt.*;

import javax.swing.SwingUtilities;

import org.junit.*;

import cz.geokuk.framework.Dlg;
import cz.geokuk.framework.JMyDialog0;

/** Hlavní okno se podle uloženého umístění otevře celé na obrazovce. */
public class JMainFrameUmisteniTest {

	private JMainFrame okno;
	private Rectangle plocha;

	@Before
	public void setUp() throws Exception {
		Assume.assumeFalse("bez displeje", GraphicsEnvironment.isHeadless());
		plocha = JMyDialog0.pracovniPlocha(GraphicsEnvironment.getLocalGraphicsEnvironment().getDefaultScreenDevice().getDefaultConfiguration());
		SwingUtilities.invokeAndWait(() -> okno = new JMainFrame());
	}

	@After
	public void tearDown() throws Exception {
		if (okno != null) {
			SwingUtilities.invokeAndWait(okno::dispose);
			Dlg.natavMainFrameProMaleDialogy(null);
		}
	}

	private Rectangle po(final int x, final int y, final int sirka, final int vyska) throws Exception {
		final OknoUmisteniDto dto = new OknoUmisteniDto();
		dto.setPozice(new Point(x, y));
		dto.setVelikost(new Dimension(sirka, vyska));
		SwingUtilities.invokeAndWait(() -> okno.onEvent(new OknoStatusChangedEvent(Frame.NORMAL, dto)));
		return okno.getBounds();
	}

	private Rectangle vychozi() {
		final Dimension obrazovka = Toolkit.getDefaultToolkit().getScreenSize();
		final Dimension d = new Dimension(obrazovka.width * 3 / 4, obrazovka.height * 3 / 4);
		return new Rectangle(obrazovka.width / 2 - d.width / 2, obrazovka.height / 2 - d.height / 2, d.width, d.height);
	}

	@Test
	public void oknoNaObrazovceZustaneKdeBylo() throws Exception {
		assertEquals(new Rectangle(plocha.x + 30, plocha.y + 40, 400, 300), po(plocha.x + 30, plocha.y + 40, 400, 300));
	}

	@Test
	public void presahujiciOknoSePosune() throws Exception {
		assertEquals(new Rectangle(plocha.x + plocha.width - 400, plocha.y + plocha.height - 300, 400, 300),
				po(plocha.x + plocha.width - 100, plocha.y + plocha.height - 100, 400, 300));
	}

	@Test
	public void vetsiOknoNezObrazovkaSeZmensi() throws Exception {
		assertEquals(plocha, po(plocha.x + 10, plocha.y + 10, plocha.width + 500, plocha.height + 500));
	}

	@Test
	public void neviditelneOknoDostaneVychoziUmisteni() throws Exception {
		assertEquals(vychozi(), po(-50_000, -50_000, 400, 300));
	}

	@Test
	public void nesmyslneMaleOknoDostaneVychoziUmisteni() throws Exception {
		assertEquals(vychozi(), po(plocha.x + 30, plocha.y + 40, 199, 300));
		assertEquals(vychozi(), po(plocha.x + 30, plocha.y + 40, 400, 199));
		assertEquals(new Dimension(200, 200), po(plocha.x + 30, plocha.y + 40, 200, 200).getSize());
	}

	@Test
	public void bezUlozenehoUmisteniJeVychozi() throws Exception {
		SwingUtilities.invokeAndWait(() -> okno.onEvent(new OknoStatusChangedEvent(Frame.NORMAL, new OknoUmisteniDto())));
		assertEquals(vychozi(), okno.getBounds());
	}

	@Test
	public void maximalizovaneOknoSeOtevreMaximalizovane() throws Exception {
		Assume.assumeTrue("displej maximalizaci neumí", Toolkit.getDefaultToolkit().isFrameStateSupported(Frame.MAXIMIZED_BOTH));
		SwingUtilities.invokeAndWait(() -> okno.onEvent(new OknoStatusChangedEvent(Frame.MAXIMIZED_BOTH, new OknoUmisteniDto())));
		assertEquals(Frame.MAXIMIZED_BOTH, okno.getExtendedState());
	}
}
