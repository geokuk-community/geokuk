package cz.geokuk.plugins.kesoidpopisky;

import static org.junit.Assert.*;

import java.awt.Color;
import java.awt.Font;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import org.junit.After;
import org.junit.Test;

import cz.geokuk.framework.Event0;
import cz.geokuk.framework.MyPreferences;
import cz.geokuk.plugins.kesoid.kind.cgp.CgpPlugin;
import cz.geokuk.plugins.mapy.kachle.data.EKaType;

/** Nastavení popisků se pamatuje podle podkladu, zapnutí popisků je společné. */
public class PopiskyModelTest {

	private final MyPreferences pref = MyPreferences.current().node("test-popisky-model");
	private final List<Event0<?>> udalosti = new ArrayList<>();

	private PopiskyModel model() {
		final PopiskyModel m = new PopiskyModel() {
			@Override
			protected MyPreferences currPrefe() {
				return pref;
			}
		};
		m.inject(udalosti::add);
		m.initAfterInject();
		return m;
	}

	private static void uprav(final PopiskyModel m, final Consumer<PopiskySettings> zmena) {
		final PopiskySettings s = m.getData();
		zmena.accept(s);
		m.setData(s);
	}

	@After
	public void uklid() throws Exception {
		pref.removeNode();
	}

	@Test
	public void nastaveniPodlePodkladuPrezijeNovyStart() {
		final PopiskyModel m = model();
		m.setPodkladMap(EKaType.OFFLINE_MF);
		final PopiskySettings vychozi = m.getData();
		uprav(m, s -> {
			s.setFont(new Font(Font.SERIF, Font.BOLD, 20));
			s.setForeground(new Color(10, 20, 30, 40));
			s.setBackground(new Color(50, 60, 70, 80));
			s.setPosuX(-7);
			s.setPosuY(9);
			s.getPatterns().put(CgpPlugin.CGP, "{nazev}{br}{wpt}");
		});
		final PopiskySettings upravene = m.getData();
		m.setPodkladMap(EKaType.OPEN_STREET);
		assertEquals("jiný podklad má svoje nastavení", vychozi, m.getData());

		final PopiskyModel po = model();
		po.setPodkladMap(EKaType.OFFLINE_MF);
		assertEquals(upravene, po.getData());
		assertEquals("{nazev}{br}{wpt}", po.getData().getPatterns().asMap().get(CgpPlugin.CGP));
	}

	@Test
	public void kazdaZmenaVlastnostiSeOznami() {
		final PopiskyModel m = model();
		final List<Consumer<PopiskySettings>> zmeny = List.of(
				s -> s.setFont(new Font(Font.SERIF, Font.BOLD, 20)),
				s -> s.setForeground(Color.RED),
				s -> s.setBackground(Color.GREEN),
				s -> s.setPosuX(1),
				s -> s.setPosuY(1),
				s -> s.getPatterns().put(CgpPlugin.CGP, "x"));
		for (int i = 0; i < zmeny.size(); i++) {
			udalosti.clear();
			uprav(m, zmeny.get(i));
			assertEquals("změna " + i, 1, udalosti.size());
			assertEquals(m.getData(), ((PopiskyPreferencesChangeEvent) udalosti.get(0)).pose);
			uprav(m, zmeny.get(i));
			assertEquals("stejná hodnota znovu, změna " + i, 1, udalosti.size());
		}
	}

	/** Kopie se upravuje dřív, než se vrátí do modelu. */
	@Test
	public void upravaKopieModelNezmeni() {
		final PopiskyModel m = model();
		final PopiskySettings s = m.getData();
		s.setPosuX(99);
		s.getPatterns().put(CgpPlugin.CGP, "jiný");
		assertEquals(0, m.getData().getPosuX());
		assertEquals("{wpt}", m.getData().getPatterns().asMap().get(CgpPlugin.CGP));
	}

	@Test
	public void zapnutiAkcemiJeSpolecneAUlozi() {
		final PopiskyModel m = model();
		assertFalse("napoprvé vypnuté", m.visible.isOnoff());
		final PopiskyOnAction zapnout = new PopiskyOnAction();
		final PopiskyOffAction vypnout = new PopiskyOffAction();
		zapnout.inject(m);
		vypnout.inject(m);

		zapnout.actionPerformed(null);
		final PopiskyOnoffEvent zapnuto = (PopiskyOnoffEvent) udalosti.get(udalosti.size() - 1);
		assertTrue(zapnuto.isOnoff());
		zapnout.onEvent(zapnuto);
		vypnout.onEvent(zapnuto);
		assertFalse(zapnout.isEnabled());
		assertTrue(vypnout.isEnabled());
		m.setPodkladMap(EKaType.OPEN_STREET);
		assertTrue(m.visible.isOnoff());
		assertTrue("po novém startu", model().visible.isOnoff());

		vypnout.actionPerformed(null);
		final PopiskyOnoffEvent vypnuto = (PopiskyOnoffEvent) udalosti.get(udalosti.size() - 1);
		assertFalse(vypnuto.isOnoff());
		zapnout.onEvent(vypnuto);
		vypnout.onEvent(vypnuto);
		assertTrue(zapnout.isEnabled());
		assertFalse(vypnout.isEnabled());
		assertFalse("po novém startu", model().visible.isOnoff());
	}

	@Test
	public void prepinacPopiskuVMenu() {
		final PopiskyModel m = model();
		final PopiskyOnoffAction akce = new PopiskyOnoffAction();
		akce.inject(m);
		final javax.swing.JCheckBoxMenuItem polozka = new javax.swing.JCheckBoxMenuItem();
		akce.join(polozka);
		polozka.doClick();
		assertTrue(m.visible.isOnoff());
		polozka.doClick();
		assertFalse(m.visible.isOnoff());
		final PopiskyOnoffEvent zapnuto = new PopiskyOnoffEvent();
		zapnuto.onoff = true;
		akce.onEvent(zapnuto);
		assertTrue("zaškrtnutí sleduje model", polozka.isSelected());
	}
}
