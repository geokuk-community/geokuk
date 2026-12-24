package cz.geokuk.core.program;

import static org.junit.Assert.*;

import java.awt.*;
import java.awt.event.WindowEvent;
import java.util.*;
import java.util.List;

import javax.swing.*;

import org.junit.*;

import cz.geokuk.util.pocitadla.*;

/** Servisní okno ukazuje počítadla po typech a po zavření přestane počítat. */
public class JServiceFrameTest {

	private static int behu;
	/** Správce počítadel si pamatuje i ta z předchozích testů, jména proto musí být jedinečná. */
	private final int beh = ++behu;

	/** Správce drží počítadla slabě, proto jsou v polích. */
	private final Pocitadlo roste = new PocitadloRoste("B " + beh, "Popis B");
	private final Pocitadlo malo = new PocitadloMalo("A " + beh, "Popis A");
	private final List<Pocitadlo> pridana = new ArrayList<>();
	private Pocitadlo.Callback puvodni;
	private JServiceFrame okno;

	@Before
	public void setUp() throws Exception {
		Assume.assumeFalse("bez displeje", GraphicsEnvironment.isHeadless());
		puvodni = Pocitadlo.callback;
		SystemovaPocitadla.zastavPocitani();
		roste.set(7);
		SwingUtilities.invokeAndWait(() -> okno = new JServiceFrame());
	}

	@After
	public void tearDown() throws Exception {
		if (okno != null) {
			SwingUtilities.invokeAndWait(() -> {
				okno.dispatchEvent(new WindowEvent(okno, WindowEvent.WINDOW_CLOSED));
				okno.dispose();
			});
			Pocitadlo.callback = puvodni;
		}
	}

	private static void posbirej(final Container kde, final List<JLabel> popisky) {
		for (final Component c : kde.getComponents()) {
			if (c instanceof JLabel) {
				popisky.add((JLabel) c);
			} else if (c instanceof Container) {
				posbirej((Container) c, popisky);
			}
		}
	}

	/** Zobrazená hodnota počítadla: popisek hned za jeho názvem, nebo null, když v okně není. */
	private JLabel hodnota(final Pocitadlo p) {
		final List<JLabel> popisky = new ArrayList<>();
		posbirej(okno.getContentPane(), popisky);
		for (int i = 0; i < popisky.size() - 1; i++) {
			if ((p.getName() + ": ").equals(popisky.get(i).getText())) {
				return popisky.get(i + 1);
			}
		}
		return null;
	}

	/** Písmena rostoucích počítadel tohoto testu v pořadí, v jakém jsou v okně. */
	private List<String> jmena() {
		final List<JLabel> popisky = new ArrayList<>();
		posbirej(okno.getContentPane(), popisky);
		return popisky.stream().map(JLabel::getText).filter(t -> t != null && t.matches("[B-Z] " + beh + ": ")).map(t -> t.substring(0, 1)).toList();
	}

	private static Object casovac() throws Exception {
		final var pole = SystemovaPocitadla.class.getDeclaredField("tm");
		pole.setAccessible(true);
		return pole.get(null);
	}

	@Test
	public void hodnotySeUkazouHnedAObnovujiSe() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			assertEquals("7", hodnota(roste).getText());
			assertEquals("Popis B", hodnota(roste).getToolTipText());
			assertEquals("0", hodnota(malo).getText());
			roste.set(8);
			okno.onChange();
			assertEquals("8", hodnota(roste).getText());
		});
	}

	@Test
	public void pocitadloVzniklePoOtevreniPribude() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			for (final String jmeno : List.of("G ", "D ", "F ", "C ", "E ")) {
				pridana.add(new PocitadloRoste(jmeno + beh, "Popis " + jmeno));
			}
			pridana.get(0).set(5);
			assertNull(hodnota(pridana.get(0)));
			okno.onChange();
			assertEquals("5", hodnota(pridana.get(0)).getText());
			assertEquals("7", hodnota(roste).getText());
			assertEquals("každé jednou a podle abecedy", List.of("B", "C", "D", "E", "F", "G"), jmena());
		});
	}

	@Test
	public void kazdyTypJednou() {
		final Pocitadlo druhe = new PocitadloRoste("D " + beh, "Popis D");
		assertEquals(Set.of(roste.getTextovyPopisTypu(), malo.getTextovyPopisTypu()), okno.seznamTypu(List.of(roste, malo, druhe)));
	}

	@Test
	public void zavreneOknoNepocita() throws Exception {
		SwingUtilities.invokeAndWait(() -> assertSame(okno, Pocitadlo.callback));
		assertNotNull(casovac());
		SwingUtilities.invokeAndWait(() -> okno.dispatchEvent(new WindowEvent(okno, WindowEvent.WINDOW_CLOSED)));
		assertNull(Pocitadlo.callback);
		assertNull(casovac());
	}
}
