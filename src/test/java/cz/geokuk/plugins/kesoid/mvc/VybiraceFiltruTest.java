package cz.geokuk.plugins.kesoid.mvc;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.junit.*;

import cz.geokuk.framework.MyPreferences;
import cz.geokuk.plugins.kesoid.FilterDefinition;
import cz.geokuk.plugins.kesoid.KesBag;
import cz.geokuk.plugins.kesoid.KesoidFilterModel;
import cz.geokuk.plugins.kesoid.filtr.FilterDefinitionChangedEvent;
import cz.geokuk.plugins.kesoid.kind.kes.JVybiracFavorit;
import cz.geokuk.plugins.vylety.EVylet;

/** Ovladače filtru na toolbaru: práh favoritů a zařazení do výletu. Mění jen svou část filtru a jejich hodnota se uloží. */
public class VybiraceFiltruTest {

	private final MyPreferences pref = MyPreferences.current().node("test-vybirace-filtru");
	private final KesoidModel model = new KesoidModel() {
		@Override
		protected MyPreferences currPrefe() {
			return pref;
		}
	};
	private final JVybiracFavorit favorit = new JVybiracFavorit();
	private final JVybiracVyletu vylet = new JVybiracVyletu();

	@Before
	public void pred() {
		model.inject(udalost -> {
			if (udalost instanceof FilterDefinitionChangedEvent) {
				favorit.onEvent((FilterDefinitionChangedEvent) udalost);
				vylet.onEvent((FilterDefinitionChangedEvent) udalost);
			}
		});
		final KesoidFilterModel filtr = new KesoidFilterModel();
		filtr.setFilterDefinition(new FilterDefinition());
		model.inject(filtr);
		favorit.inject(model);
		favorit.initAfterEventReceiverRegistration();
		vylet.inject(model);
		vylet.initAfterEventReceiverRegistration();
	}

	@After
	public void po() throws Exception {
		pref.removeNode();
	}

	private static KeskyNactenyEvent kese(final int nejvicFavoritu) {
		final KesBag bag = mock(KesBag.class);
		when(bag.getMaximalniFavorit()).thenReturn(nejvicFavoritu);
		return new KeskyNactenyEvent(bag);
	}

	@Test
	public void prahFavorituJdeNejvysDoNejoblibenejsiKese() {
		favorit.onEvent(kese(250));
		Assert.assertTrue(favorit.isVisible());
		Assert.assertEquals(250, favorit.iModel.getMaximum());
		favorit.iModel.setValue(200);
		Assert.assertEquals(200, model.getDefinition().getPrahFavorit());
	}

	/** Bez favoritů v datech ovladač není vidět, práh by jinak skryl všechny keše a nebylo by poznat proč. */
	@Test
	public void bezFavorituSeOvladacSkryjeAPrahZrusi() {
		favorit.onEvent(kese(250));
		favorit.iModel.setValue(200);
		favorit.onEvent(kese(0));
		Assert.assertFalse(favorit.isVisible());
		Assert.assertEquals(0, model.getDefinition().getPrahFavorit());
	}

	@Test
	public void prahNadNovymMaximemSeSnizi() {
		favorit.onEvent(kese(250));
		favorit.iModel.setValue(200);
		favorit.onEvent(kese(120));
		Assert.assertEquals(120, favorit.iModel.getValue());
		Assert.assertEquals(120, model.getDefinition().getPrahFavorit());
		favorit.onEvent(kese(300));
		Assert.assertEquals("nižší práh se s novými daty nemění", 120, model.getDefinition().getPrahFavorit());
	}

	@Test
	public void vyletSeZapiseDoFiltruAUlozi() {
		vylet.setSelectedItem(EVylet.ANO);
		Assert.assertEquals(EVylet.ANO, model.getDefinition().getPrahVyletu());
		Assert.assertEquals(EVylet.ANO.ordinal(), pref.node(cz.geokuk.core.program.FPref.KESFILTER_structure_node).getInt("prahVyletu", -1));
	}

	/** Šipky a PageUp/PageDown po výběru patří mapě. */
	@Test
	public void vyberVyletuNebereFokus() {
		Assert.assertFalse(vylet.isFocusable());
	}

	@Test
	public void ovladaceSiNavzajemFiltrNeprepisi() {
		favorit.onEvent(kese(250));
		favorit.iModel.setValue(70);
		vylet.setSelectedItem(EVylet.NE);
		favorit.iModel.setValue(80);
		Assert.assertEquals(80, model.getDefinition().getPrahFavorit());
		Assert.assertEquals(EVylet.NE, model.getDefinition().getPrahVyletu());
	}

	/** Filtr změněný jinde (dialog, Výchozí filtr) ukážou i ovladače. */
	@Test
	public void zmenaFiltruOdjinudSeUkaze() {
		favorit.onEvent(kese(250));
		final FilterDefinition d = model.getDefinition();
		d.setPrahFavorit(33);
		d.setPrahVyletu(EVylet.ANO);
		model.setDefinition(d);
		Assert.assertEquals(33, favorit.iModel.getValue());
		Assert.assertEquals(EVylet.ANO, vylet.getSelectedItem());
		Assert.assertEquals(33, model.getDefinition().getPrahFavorit());
		Assert.assertEquals(EVylet.ANO, model.getDefinition().getPrahVyletu());
	}
}
