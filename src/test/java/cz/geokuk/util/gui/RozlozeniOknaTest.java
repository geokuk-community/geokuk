package cz.geokuk.util.gui;

import static org.junit.Assert.*;

import java.awt.*;

import javax.swing.*;

import org.junit.Test;

/** Rozložení hlavního okna: mapa přes celou plochu, panely v rozích a vrstvy přes sebe. */
public class RozlozeniOknaTest {

	private static final Dimension PANEL = new Dimension(120, 80);

	private final JPanel okno = new JPanel(new CornerLayoutManager());
	private final JPanel mapa = pridej(null);

	private JPanel pridej(final ERoh roh) {
		final JPanel panel = new JPanel();
		panel.setMinimumSize(new Dimension(10, 10));
		panel.setPreferredSize(PANEL);
		panel.setMaximumSize(new Dimension(500, 500));
		okno.add(panel, roh);
		return panel;
	}

	private void rozloz(final int sirka, final int vyska) {
		okno.setBorder(BorderFactory.createEmptyBorder(1, 2, 3, 4));
		okno.setSize(sirka, vyska);
		okno.doLayout();
	}

	@Test
	public void panelyJsouVRozichUvnitrOkraje() {
		final JPanel sz = pridej(ERoh.SZ);
		final JPanel sv = pridej(ERoh.SV);
		final JPanel jz = pridej(ERoh.JZ);
		final JPanel jv = pridej(ERoh.JV);
		final JPanel nad = pridej(ERoh.NAD);
		rozloz(1006, 604);
		assertEquals(new Rectangle(2, 1, 1000, 600), mapa.getBounds());
		assertEquals(mapa.getBounds(), nad.getBounds());
		assertEquals(new Rectangle(2, 1, 120, 80), sz.getBounds());
		assertEquals(new Rectangle(882, 1, 120, 80), sv.getBounds());
		assertEquals(new Rectangle(2, 521, 120, 80), jz.getBounds());
		assertEquals(new Rectangle(882, 521, 120, 80), jv.getBounds());
	}

	@Test
	public void vMalemOkneSePanelZmensi() {
		final JPanel jv = pridej(ERoh.JV);
		rozloz(206, 104);
		assertEquals("čtvrtina šířky a třetina výšky", new Dimension(50, 33), jv.getSize());
		assertEquals(202, jv.getX() + jv.getWidth());
		assertEquals(101, jv.getY() + jv.getHeight());
	}

	@Test
	public void odebranyPanelSeUzNerozmistuje() {
		for (final ERoh roh : ERoh.values()) {
			final JPanel panel = pridej(roh);
			okno.remove(panel);
			rozloz(1006, 604);
			assertEquals(roh.name(), new Rectangle(), panel.getBounds());
		}
		assertEquals("mapa zůstane", new Dimension(1000, 600), mapa.getSize());
	}

	@Test
	public void velikostUrcujeMapa() {
		pridej(ERoh.JV).setPreferredSize(new Dimension(900, 900));
		assertEquals(PANEL, okno.getPreferredSize());
	}

	@Test
	public void vrstvyPresSebeVyplniVnitrek() {
		final JPanel vrstvy = new JPanel(new MyOverlayManager());
		vrstvy.setBorder(BorderFactory.createEmptyBorder(1, 2, 3, 4));
		final JPanel dolni = new JPanel();
		final JPanel horni = new JPanel();
		vrstvy.add(horni);
		vrstvy.add(dolni);
		vrstvy.setSize(306, 204);
		vrstvy.doLayout();
		assertEquals(new Rectangle(2, 1, 300, 200), horni.getBounds());
		assertEquals(horni.getBounds(), dolni.getBounds());
	}
}
