package cz.geokuk.plugins.mapy.sprava.gui;

import java.awt.Component;
import java.awt.Container;
import java.awt.Font;
import java.util.*;

import javax.swing.*;
import javax.swing.plaf.FontUIResource;

import org.junit.*;

/** Popup Mapy s větším písmem vzhledu (vysoké rozlišení bez zvětšení podle systému): malé písmo i pevné šířky rostou s ním. */
public class JMapyPopupPismoTest {

	private static final String[] PISMA = { "Label.font", "Button.font", "CheckBox.font", "TextField.font" };
	private final Map<String, Object> puvodni = new HashMap<>();

	@Before
	public void setUp() {
		for (final String klic : PISMA) {
			puvodni.put(klic, UIManager.get(klic));
			UIManager.put(klic, new FontUIResource(UIManager.getFont(klic).deriveFont(18f)));
		}
	}

	@After
	public void tearDown() {
		for (final String klic : PISMA) {
			UIManager.put(klic, puvodni.get(klic));
		}
	}

	@Test
	public void maleTextyRostouSPismemVzhledu() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			final JMapyPopup p = new JMapyPopup();
			final List<RadekMapy> radky = new ArrayList<>();
			for (int i = 0; i < JMapyPopup.HLEDANI_OD; i++) {
				radky.add(RadekMapy.katalogova("m" + i, "Mapa " + i, RadekMapy.Stav.NEMAME).velikost(600_000_000L).zdroj("download.mapsforge.org").licence("ODbL 1.0").build());
			}
			p.obnov(radky);
			final List<JComponent> texty = new ArrayList<>();
			sesbirej(p, texty);
			Assert.assertTrue("pole Hledat", texty.stream().anyMatch(JTextField.class::isInstance));
			for (final JComponent t : texty) {
				Assert.assertTrue(t + " má písmo " + t.getFont().getSize2D(), t.getFont().getSize2D() >= 16.5f);
			}
		});
	}

	@Test
	public void odkazSeVejdeDoBunkyVrstvy() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			final JButton odkaz = new JButton(JMapyPopup.STAHNOUT);
			odkaz.setBorder(BorderFactory.createEmptyBorder(1, 2, 1, 2));
			odkaz.setFont(odkaz.getFont().deriveFont(Font.PLAIN, JMapyPopup.malePismo()));
			Assert.assertTrue(odkaz.getPreferredSize().width + " > " + JMapyPopup.sirkaBunky(), odkaz.getPreferredSize().width <= JMapyPopup.sirkaBunky());
			Assert.assertEquals(Math.round(JMapyPopup.SIRKA_POPISU * 1.5f), JMapyPopup.sirkaPopisu());
		});
	}

	private static void sesbirej(final Container c, final List<JComponent> texty) {
		for (final Component k : c.getComponents()) {
			if ((k instanceof JLabel l && l.getText() != null && !l.getText().isBlank()) || (k instanceof AbstractButton b && b.getText() != null && !b.getText().isBlank()) || k instanceof JTextField) {
				texty.add((JComponent) k);
			}
			if (k instanceof Container cc) {
				sesbirej(cc, texty);
			}
		}
	}
}
