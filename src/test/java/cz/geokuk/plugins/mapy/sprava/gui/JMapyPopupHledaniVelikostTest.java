package cz.geokuk.plugins.mapy.sprava.gui;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Container;
import java.awt.Frame;
import java.util.*;

import javax.swing.*;

import org.junit.Assert;
import org.junit.Assume;
import org.junit.Test;

import cz.geokuk.plugins.mapy.sprava.KatalogMap;
import cz.geokuk.plugins.mapy.sprava.StavMapy;
import cz.geokuk.plugins.mapy.sprava.StavMapyProGui;
import cz.geokuk.util.gui.PopupNadBlokem;

/**
 * Hledání v otevřeném popupu, stažení nalezené mapy a vymazání hledání: popup má dál velikost podle obsahu, seznamy nespadnou na nejmenší výšku a pole
 * hledání zůstane vidět, i když se popup mezitím ukázal v samostatném okně.
 */
public class JMapyPopupHledaniVelikostTest {

	private static final String KANARY = "africa/canary-islands";

	private static List<RadekMapy> radky(final Set<String> mame) {
		return RadkyMap.sestav(KatalogMap.vestaveny(), m -> StavMapyProGui.stav(m, mame.contains(m.getId()) ? StavMapy.Mistni.MAME : StavMapy.Mistni.NEMAME,
				StavMapy.Server.NEZNAMY, StavMapy.Faze.NIC, 0, -1, null), Collections.emptyList(), null);
	}

	/** Stažené mapy sbalené, jak je po prvním spuštění. */
	@Test(timeout = 60000)
	public void vymazaniHledaniPoStazeni() throws Exception {
		over(Optional.empty(), Collections.emptySet());
	}

	/** Stažené mapy rozbalené i se Španělskem: vymazání hledání ukáže všechny jeho regiony. */
	@Test(timeout = 60000)
	public void vymazaniHledaniPoStazeniSRozbalenymSpanelskem() throws Exception {
		over(Optional.of(true), Collections.singleton("Španělsko"));
	}

	private static void over(final Optional<Boolean> slozkaOtevrena, final Set<String> rozbalene) throws Exception {
		Assume.assumeFalse("bez displeje", java.awt.GraphicsEnvironment.isHeadless());
		final Set<String> mame = new HashSet<>(Arrays.asList("europe/czech-republic", "europe/germany", "europe/austria", "europe/poland", "europe/slovakia", "europe/hungary"));
		final JFrame okno = new JFrame();
		final JPanel kotva = new JPanel();
		final JMapyPopup p = new JMapyPopup();
		final PopupNadBlokem popup = new PopupNadBlokem(kotva, () -> {});
		// Popup se jinak zavře, když skutečná myš není nad ním ani nad blokem.
		popup.setDrzOtevreny(() -> true);
		try {
			SwingUtilities.invokeAndWait(() -> {
				okno.add(new JLabel("lišta"), BorderLayout.NORTH);
				okno.add(kotva, BorderLayout.SOUTH);
				okno.setBounds(0, 0, 1300, 900);
				okno.setVisible(true);
				p.nactiStavSlozky = () -> slozkaOtevrena;
				p.pamatujRozbaleni(k -> new HashSet<>(rozbalene), (k, z) -> {});
				p.setDostupnaVyska(() -> kotva.isShowing() ? kotva.getLocationOnScreen().y - popup.horniHranice() : -1);
				p.setZobrazeny(() -> popup.viditelny() == p);
				p.setPoZmeneObsahu(() -> {
					if (popup.viditelny() == p) {
						popup.ukaz(p, kotva, true);
					}
				});
				p.setOvladani(new OvladaniMap() {
					@Override
					public void otevriSlozku() {}
				});
				p.obnov(radky(mame));
			});
			SwingUtilities.invokeAndWait(() -> {
				p.pripravKZobrazeni();
				popup.ukaz(p, kotva, false);
			});
			over(p, "otevřený");
			SwingUtilities.invokeAndWait(() -> p.getHledat().setText("kanár"));
			over(p, "hledání");
			mame.add(KANARY);
			SwingUtilities.invokeAndWait(() -> p.obnov(radky(mame)));
			over(p, "po stažení");
			SwingUtilities.invokeAndWait(() -> p.getHledat().setText(""));
			over(p, "po vymazání hledání");
			SwingUtilities.invokeAndWait(() -> {
				popup.zavri();
				p.pripravKZobrazeni();
				popup.ukaz(p, kotva, false);
			});
			over(p, "znovu otevřený");
		} finally {
			SwingUtilities.invokeAndWait(() -> {
				popup.zastav();
				okno.dispose();
			});
		}
	}

	private static void over(final JMapyPopup p, final String kdy) throws Exception {
		SwingUtilities.invokeAndWait(() -> {});
		naEdt(() -> {
			Assert.assertTrue(kdy, p.isShowing());
			p.validate();
			Assert.assertEquals(kdy + ": popup má velikost obsahu", p.getPreferredSize().height, p.getHeight());
			for (final JScrollPane s : posuvniky(p, new ArrayList<>())) {
				Assert.assertEquals(kdy + ": seznam má svou výšku", s.getPreferredSize().height, s.getHeight());
			}
			final JTextField hledat = p.getHledat();
			Assert.assertTrue(kdy + ": pole hledání je vidět", hledat.isShowing() && hledat.getHeight() > 0);
			Assert.assertEquals(kdy + ": psát jde jen v popupu v okně aplikace", SwingUtilities.getWindowAncestor(p) instanceof Frame, hledat.isEnabled());
		});
	}

	/** Spustí na EDT a chybu v ověření předá testu. */
	private static void naEdt(final Runnable r) throws Exception {
		try {
			SwingUtilities.invokeAndWait(r);
		} catch (final java.lang.reflect.InvocationTargetException e) {
			if (e.getCause() instanceof Error) {
				throw (Error) e.getCause();
			}
			throw e;
		}
	}

	private static List<JScrollPane> posuvniky(final Container c, final List<JScrollPane> v) {
		for (final Component k : c.getComponents()) {
			if (k instanceof JScrollPane && k.isVisible()) {
				v.add((JScrollPane) k);
			} else if (k instanceof Container && k.isVisible()) {
				posuvniky((Container) k, v);
			}
		}
		return v;
	}
}
