package cz.geokuk.plugins.cesty;

import static org.junit.Assert.*;

import java.awt.Component;
import java.util.*;

import javax.swing.JLabel;

import org.junit.Test;

import cz.geokuk.core.coordinates.Mou;

/** Tooltip přidávání do cesty bez cesty (nová cesta) ukáže nulové délky a nic dalšího. */
public class JCestaTooltipBezCestyTest {

	@Test
	public void bezCesty() {
		final JCestaTooltip tooltip = new JCestaTooltip();
		tooltip.setPridavaciDalkoviny(null, new Mou(0, 0));
		final List<String> videt = new ArrayList<>();
		for (final Component c : tooltip.getComponents()) {
			if (c.isVisible()) {
				videt.add(((JLabel) c).getText().replaceAll("<[^>]*>", ""));
			}
		}
		final String nula = String.format("%.1f km", 0.0);
		assertEquals(Collections.singletonList(nula + " +" + nula), videt);
	}
}
