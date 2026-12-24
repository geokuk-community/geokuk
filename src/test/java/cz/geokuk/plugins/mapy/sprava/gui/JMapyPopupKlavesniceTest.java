package cz.geokuk.plugins.mapy.sprava.gui;

import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.MouseEvent;
import java.util.*;
import java.util.List;

import javax.swing.*;

import org.junit.Assert;
import org.junit.Assume;
import org.junit.Test;

import cz.geokuk.plugins.mapy.sprava.*;

/** Správce offline map jde projít Tabem a ovládat mezerníkem a Enterem. */
public class JMapyPopupKlavesniceTest {

	private static final KatalogMap KATALOG = KatalogMap.vestaveny();

	private static List<RadekMapy> radky(final String stahovana) {
		return RadkyMap.sestav(KATALOG, m -> StavMapyProGui.stav(m, StavMapy.Mistni.NEMAME, StavMapy.Server.NEZNAMY, m.getId().equals(stahovana) ? StavMapy.Faze.STAHUJE : StavMapy.Faze.NIC, 0, -1, null),
				Collections.emptyList(), null, null, null);
	}

	private static JMapyPopup popup() {
		final JMapyPopup p = new JMapyPopup();
		p.obnov(radky(null));
		p.setSize(p.getPreferredSize());
		return p;
	}

	private static void stisk(final JComponent c, final String klavesa) {
		final Object akce = c.getInputMap().get(KeyStroke.getKeyStroke(klavesa));
		Assert.assertNotNull(klavesa, akce);
		c.getActionMap().get(akce).actionPerformed(new ActionEvent(c, ActionEvent.ACTION_PERFORMED, ""));
	}

	private static List<JComponent> vse(final Container c, final List<JComponent> v) {
		for (final Component k : c.getComponents()) {
			if (k instanceof JComponent) {
				v.add((JComponent) k);
				vse((Container) k, v);
			}
		}
		return v;
	}

	@Test
	public void kazdyOdkazJdeZaostritAleKlikFokusNebere() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			final JMapyPopup p = popup();
			final LayoutFocusTraversalPolicy poradi = (LayoutFocusTraversalPolicy) p.getFocusTraversalPolicy();
			Assert.assertNotNull(poradi);
			Assert.assertTrue("Tab nesmí utéct do hlavního okna", p.isFocusCycleRoot());
			int tlacitek = 0;
			for (final JComponent c : vse(p, new ArrayList<>())) {
				if (c instanceof JButton && c.getParent() instanceof JPanel) {
					tlacitek++;
					Assert.assertTrue(((JButton) c).getText(), c.isFocusable());
					Assert.assertFalse("klik nesmí vzít fokus, popup by pak zůstal otevřený", c.isRequestFocusEnabled());
					Assert.assertEquals("pressed", c.getInputMap().get(KeyStroke.getKeyStroke("ENTER")));
				}
			}
			Assert.assertTrue("tlačítek " + tlacitek, tlacitek > 10);
		});
	}

	@Test
	public void zemeSeRozbaliEnteremISbaliMezernikem() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			final JMapyPopup p = popup();
			stisk((JComponent) KlavesnicePopupu.najdi(p, "země:Německo"), "ENTER");
			Assert.assertTrue(videt(p, "Bavorsko"));
			stisk((JComponent) KlavesnicePopupu.najdi(p, "země:Německo"), "SPACE");
			Assert.assertFalse(videt(p, "Bavorsko"));
		});
	}

	private static boolean videt(final Container p, final String text) {
		for (final JComponent c : vse(p, new ArrayList<>())) {
			if (c instanceof JLabel && text.equals(((JLabel) c).getText())) {
				Component k = c;
				while (k != p && k.isVisible()) {
					k = k.getParent();
				}
				return k == p;
			}
		}
		return false;
	}

	/** Bez ukončení fokusu by popup po kliknutí do mapy zůstal otevřený i po odjetí myši. */
	@Test
	public void klikMimoPopupUkonciFokus() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			final JMapyPopup p = popup();
			final Component[] vlastnik = { KlavesnicePopupu.najdi(p, "země:Německo") };
			final KeyboardFocusManager spravce = new DefaultKeyboardFocusManager() {
				@Override
				public Component getFocusOwner() {
					return vlastnik[0];
				}

				@Override
				public void clearFocusOwner() {
					vlastnik[0] = null;
				}
			};
			p.spravceFokusu = () -> spravce;
			klik(p, vlastnik[0]);
			Assert.assertTrue("klik v popupu fokus nechá", p.isHledaniAktivni());
			klik(p, new JPanel());
			Assert.assertNull(vlastnik[0]);
			Assert.assertFalse("popup jde zavřít odjetím myši", p.isHledaniAktivni());
		});
	}

	private static void klik(final JMapyPopup p, final Component kam) {
		p.klikMimo.eventDispatched(new MouseEvent(kam, MouseEvent.MOUSE_PRESSED, 0, 0, 1, 1, 1, false));
	}

	/** Skutečné okno: po spuštění stahování se tlačítka řádku vymění a fokus přejde na nové ve stejném řádku, ne do hlavního okna. */
	@Test(timeout = 30000)
	public void fokusZustaneVeStejnemRadku() throws Exception {
		Assume.assumeFalse("bez displeje", GraphicsEnvironment.isHeadless());
		final JFrame okno = new JFrame();
		final JMapyPopup[] p = new JMapyPopup[1];
		try {
			SwingUtilities.invokeAndWait(() -> {
				p[0] = popup();
				okno.add(p[0]);
				okno.pack();
				okno.setVisible(true);
			});
			SwingUtilities.invokeAndWait(() -> {
				final Component tlacitko = KlavesnicePopupu.najdi(p[0], "europe/slovakia|mapa");
				Assert.assertNotNull(tlacitko);
				final KeyboardFocusManager spravce = new DefaultKeyboardFocusManager() {
					@Override
					public Component getFocusOwner() {
						return tlacitko;
					}
				};
				p[0].spravceFokusu = () -> spravce;
				Assert.assertTrue("s fokusem v popupu ho odjetí myši nezavře", p[0].isHledaniAktivni());
				p[0].obnov(radky("europe/slovakia"));
			});
			SwingUtilities.invokeAndWait(() -> {
				final Component cil = p[0].posledniZadostOFokus;
				Assert.assertNotNull("fokus se vrací", cil);
				Assert.assertTrue(KlavesnicePopupu.oznaceni(cil, p[0]), KlavesnicePopupu.oznaceni(cil, p[0]).startsWith("europe/slovakia|"));
				Assert.assertTrue(cil.isEnabled() && cil.isShowing());
			});
		} finally {
			SwingUtilities.invokeAndWait(okno::dispose);
		}
	}
}
