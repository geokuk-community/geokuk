package cz.geokuk.plugins.kesoid.hledani;

import java.awt.GraphicsEnvironment;
import java.util.ArrayList;
import java.util.List;

import javax.swing.SwingUtilities;

import org.junit.Assert;
import org.junit.Assume;
import org.junit.Test;

import cz.geokuk.core.coord.PoziceModel;
import cz.geokuk.core.coord.VyrezModel;
import cz.geokuk.core.coordinates.Mouable;

/** Jít > Zadat souřadnice: při neplatném vstupu je Centruj zakázané a nic nepřesune, ani na naposledy platné souřadnice. */
public class JSouradnicovyFrameTest {

	@Test
	public void neplatnyVstupCentrovaniZakaze() throws Exception {
		Assume.assumeFalse("bez displeje", GraphicsEnvironment.isHeadless());
		final List<Mouable> pozice = new ArrayList<>();
		SwingUtilities.invokeAndWait(() -> {
			final JSouradnicovyFrame d = new JSouradnicovyFrame();
			try {
				d.inject(new PoziceModel() {
					@Override
					public void setPozice(final Mouable mouable) {
						pozice.add(mouable);
					}
				});
				d.inject(new VyrezModel() {
					@Override
					public void vystredovatNaPozici() {}
				});
				Assert.assertSame("Enter stiskne Centruj", d.jButtonCentruj, d.getRootPane().getDefaultButton());
				for (final String spatne : new String[] { "abc", "99.5N 14E", "50.1 200", "" }) {
					d.jSouEdit.setText("50.1 14.2");
					Assert.assertTrue("platné souřadnice jde centrovat", d.jButtonCentruj.isEnabled());
					d.jSouEdit.setText(spatne);
					Assert.assertFalse("„" + spatne + "“: Centruj zakázané", d.jButtonCentruj.isEnabled());
					d.jButtonCentruj.doClick();
					Assert.assertTrue("„" + spatne + "“: nic se nepřesune", pozice.isEmpty());
				}
				d.jSouEdit.setText("N50 E14");
				d.jButtonCentruj.doClick();
				Assert.assertEquals(1, pozice.size());
				Assert.assertEquals(50.0, pozice.get(0).getMou().toWgs().lat, 1e-6);
				Assert.assertEquals(14.0, pozice.get(0).getMou().toWgs().lon, 1e-6);
			} finally {
				d.dispose();
			}
		});
	}
}
