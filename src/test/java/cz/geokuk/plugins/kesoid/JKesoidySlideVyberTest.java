package cz.geokuk.plugins.kesoid;

import static org.junit.Assert.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.awt.Component;
import java.awt.Dimension;
import java.awt.event.InputEvent;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.util.List;

import javax.swing.JMenu;
import javax.swing.JPopupMenu;

import org.junit.Test;

import cz.geokuk.core.coord.Coord;
import cz.geokuk.core.coord.PoziceModel;
import cz.geokuk.core.coordinates.Mou;
import cz.geokuk.core.coordinates.Wgs;
import cz.geokuk.framework.Event0;
import cz.geokuk.framework.Factory;
import cz.geokuk.plugins.kesoid.genetika.Genom;
import cz.geokuk.plugins.kesoid.kind.KesoidPlugin;
import cz.geokuk.plugins.kesoid.kind.simplewaypoint.SimpleWaypoint;
import cz.geokuk.plugins.kesoid.kind.znamka.ZnamkaPlugin;
import cz.geokuk.plugins.kesoid.mvc.KeskyVyfiltrovanyEvent;
import cz.geokuk.plugins.kesoid.mvc.ZvetseniIkonEvent;

/** Myš vybírá ve stejném bodě waypoint, který je nahoře (dřív přidaný), a klik ho udělá pozicí přímo; uchopení viz JKesoidySlideSkryteKesoidyTest. */
public class JKesoidySlideVyberTest {

	private static final Wgs WGS = new Wgs(50.0755, 14.4378);
	private static final Mou MISTO = WGS.toMou();

	private final PoziceModel poziceModel = new PoziceModel() {
		@Override
		public void fire(final Event0<?> udalost) {}
	};

	private static Wpt wpt(final String jmeno) {
		final Wpt wpt = new Wpt();
		wpt.setName(jmeno);
		wpt.setNazev(jmeno);
		wpt.setWgs(WGS);
		new SimpleWaypoint().addWpt(wpt);
		return wpt;
	}

	private static KesBag bag(final List<Wpt> wpts) {
		final KesBag bag = new KesBag(new Genom());
		wpts.forEach(bag::add);
		bag.done();
		return bag;
	}

	private JKesoidySlide slide(final KesBag bag) {
		// Sklivce se tu nepočítají (bez sady ikon a modelů výletu a cest), vlákno Paintovani je jen spolkne.
		final JKesoidySlide slide = new JKesoidySlide(false) {
			private static final long serialVersionUID = 1L;

			@Override
			void computeSklivec(final Wpt wpt) {}
		};
		slide.inject(poziceModel);
		slide.setSoord(new Coord(12, MISTO, new Dimension(800, 600), 0));
		slide.onEvent(new KeskyVyfiltrovanyEvent(bag, bag));
		return slide;
	}

	private static MouseEvent mys(final JKesoidySlide slide, final int id) {
		return new MouseEvent(slide, id, 0, id == MouseEvent.MOUSE_CLICKED ? InputEvent.BUTTON1_DOWN_MASK : 0, 400, 300, 1, false,
				id == MouseEvent.MOUSE_CLICKED ? MouseEvent.BUTTON1 : MouseEvent.NOBUTTON);
	}

	@Test
	public void mysAKlikVyberouHorni() {
		final Wpt horni = wpt("TZ301");
		final JKesoidySlide slide = slide(bag(List.of(horni, wpt("TZP35"))));
		slide.mouseMoved(mys(slide, MouseEvent.MOUSE_MOVED), null);
		assertSame(horni, slide.getWptPodMysi());
		slide.mouseClicked(mys(slide, MouseEvent.MOUSE_CLICKED), null);
		assertSame("pozice je přímo waypoint, ne souřadnice", horni, poziceModel.getPoziceq().getPoziceMouable());
	}

	/** Dvojklik na waypoint s vlastním otevřením pluginu (fotka) ho otevře, Enter otevře vybraný; bez něj dvojklik ani Enter nic neotevřou. */
	@Test
	public void dvojklikAEnterOtevrouVlastnimOtevrenim() {
		final Wpt fotka = wpt("IMG_0001.jpg");
		final int[] otevreno = { 0 };
		final KesoidPlugin plugin = mock(KesoidPlugin.class);
		when(plugin.otevreni(fotka)).thenReturn(() -> otevreno[0]++);
		fotka.setKesoidPlugin(plugin);
		final JKesoidySlide slide = slide(bag(List.of(fotka)));
		final javax.swing.Action enter = slide.getActionMap().get(slide.getInputMap(javax.swing.JComponent.WHEN_IN_FOCUSED_WINDOW).get(javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_ENTER, 0)));
		assertFalse("bez výběru Enter nic neotevře", enter.isEnabled());
		slide.mouseMoved(mys(slide, MouseEvent.MOUSE_MOVED), null);
		slide.mouseClicked(mys(slide, MouseEvent.MOUSE_CLICKED), null);
		assertEquals("jednoklik jen vybere", 0, otevreno[0]);
		slide.mouseClicked(new MouseEvent(slide, MouseEvent.MOUSE_CLICKED, 0, InputEvent.BUTTON1_DOWN_MASK, 400, 300, 2, false, MouseEvent.BUTTON1), null);
		assertEquals(1, otevreno[0]);
		assertTrue(enter.isEnabled());
		enter.actionPerformed(null);
		assertEquals(2, otevreno[0]);
		// Při psaní do textového pole Enter fotku neotevře.
		slide.fokus = javax.swing.JTextField::new;
		assertFalse(enter.isEnabled());
		enter.actionPerformed(null);
		assertEquals(2, otevreno[0]);
		slide.fokus = javax.swing.JButton::new;
		assertTrue(enter.isEnabled());
		// Waypoint bez vlastního otevření.
		final Wpt jiny = wpt("TZ301");
		final JKesoidySlide jinySlide = slide(bag(List.of(jiny)));
		jinySlide.mouseMoved(mys(jinySlide, MouseEvent.MOUSE_MOVED), null);
		jinySlide.mouseClicked(new MouseEvent(jinySlide, MouseEvent.MOUSE_CLICKED, 0, InputEvent.BUTTON1_DOWN_MASK, 400, 300, 2, false, MouseEvent.BUTTON1), null);
		assertEquals(2, otevreno[0]);
		assertFalse(jinySlide.getActionMap().get("otevritVybrany").isEnabled());
	}

	/** Po novém filtrování nesmí klik vybrat waypoint ze starého indexu. */
	@Test
	public void noveFiltrovaniZrusiWaypointPodMysi() {
		final JKesoidySlide slide = slide(bag(List.of(wpt("TZ301"))));
		slide.mouseMoved(mys(slide, MouseEvent.MOUSE_MOVED), null);
		assertNotNull(slide.getWptPodMysi());
		final KesBag prazdny = bag(List.of());
		slide.onEvent(new KeskyVyfiltrovanyEvent(prazdny, prazdny));
		assertNull(slide.getWptPodMysi());
	}

	/** Bag se dvěma kešoidy spojenými souvislostí: TZ301 pod myší, TZP35 o kus dál. */
	private static KesBag bagSeSouvislosti(final Wpt podMysi, final Wpt dalsi) {
		final KesBag bag = bag(List.of(podMysi, dalsi));
		bag.setSouvislosti(Souvislosti.z(List.of(new Souvislost(ZnamkaPlugin.PRODEJ, dalsi.getKesoid(), podMysi.getKesoid(), 0))));
		return bag;
	}

	private static Wpt wpt(final String jmeno, final Wgs wgs) {
		final Wpt w = wpt(jmeno);
		w.setWgs(wgs);
		return w;
	}

	@Test
	public void popupObsahujePrejdiNa() {
		final Wpt horni = wpt("TZ301");
		final JKesoidySlide slide = slide(bagSeSouvislosti(horni, wpt("TZP35", new Wgs(50.08, 14.44))));
		final Factory factory = mock(Factory.class);
		when(factory.init(any())).thenAnswer(inv -> inv.getArgument(0));
		slide.inject(factory);
		slide.mouseMoved(mys(slide, MouseEvent.MOUSE_MOVED), null);
		final JPopupMenu popup = new JPopupMenu();
		slide.addPopouItems(popup, null);
		JMenu prejdiNa = null;
		for (final Component c : popup.getComponents()) {
			if (c instanceof final JMenu menu && MenuSouvisejicich.NAZEV.equals(menu.getText())) {
				prejdiNa = menu;
			}
		}
		assertNotNull("v nabídce je Přejít na", prejdiNa);
		assertEquals(2, prejdiNa.getItemCount());
	}

	@Test
	public void mysNadKesoidemSeSouvislostiZakrouzkujeSouvisejici() {
		final Wpt horni = wpt("TZ301");
		final JKesoidySlide slide = slide(bagSeSouvislosti(horni, wpt("TZP35", new Wgs(50.08, 14.44))));
		slide.mouseMoved(mys(slide, MouseEvent.MOUSE_MOVED), null);
		assertSame(horni.getKesoid(), slide.getSouvisejiciPodMysi());
	}

	@Test
	public void kesoidBezSouvislostiNicNezakrouzkuje() {
		final JKesoidySlide slide = slide(bag(List.of(wpt("TZ301"))));
		slide.mouseMoved(mys(slide, MouseEvent.MOUSE_MOVED), null);
		assertNotNull(slide.getWptPodMysi());
		assertNull(slide.getSouvisejiciPodMysi());
	}

	@Test
	public void filtrTazeniKoleckoAMeritkoKrouzkyZrusi() {
		final Wpt horni = wpt("TZ301");
		final KesBag bag = bagSeSouvislosti(horni, wpt("TZP35", new Wgs(50.08, 14.44)));
		final JKesoidySlide slide = slide(bag);
		final List<Runnable> ruseni = List.of(() -> slide.onEvent(new KeskyVyfiltrovanyEvent(bag, bag)),
				() -> slide.mouseDragged(mys(slide, MouseEvent.MOUSE_DRAGGED), null),
				() -> slide.mouseWheelMoved(new MouseWheelEvent(slide, MouseEvent.MOUSE_WHEEL, 0, 0, 400, 300, 0, false, MouseWheelEvent.WHEEL_UNIT_SCROLL, 1, 1), null),
				() -> slide.onEvent(new ZvetseniIkonEvent(200)));
		for (final Runnable r : ruseni) {
			slide.mouseMoved(mys(slide, MouseEvent.MOUSE_MOVED), null);
			assertNotNull(slide.getSouvisejiciPodMysi());
			r.run();
			assertNull(slide.getSouvisejiciPodMysi());
			assertNull(slide.getWptPodMysi());
		}
	}

	/** Po změně výřezu se výběr vyhodnotí znovu v posledním bodě myši: kešoid pod stojícím kurzorem jde dál kliknout. */
	@Test
	public void zmenaVyrezuVyberVyhodnotiZnovu() {
		final Wpt horni = wpt("TZ301");
		final JKesoidySlide slide = slide(bagSeSouvislosti(horni, wpt("TZP35", new Wgs(50.08, 14.44))));
		slide.mouseMoved(mys(slide, MouseEvent.MOUSE_MOVED), null);
		// Stejný výřez: kešoid zůstává pod kurzorem i s kroužky.
		slide.onVyrezChanged();
		assertSame(horni, slide.getWptPodMysi());
		assertSame(horni.getKesoid(), slide.getSouvisejiciPodMysi());
		slide.mouseClicked(mys(slide, MouseEvent.MOUSE_CLICKED), null);
		assertSame(horni, poziceModel.getPoziceq().getPoziceMouable());
		// Mapa se posunula, pod kurzorem nic není.
		slide.setSoord(new Coord(12, new Mou(MISTO.xx + 100_000, MISTO.yy), new Dimension(800, 600), 0));
		slide.onVyrezChanged();
		assertNull(slide.getWptPodMysi());
		assertNull(slide.getSouvisejiciPodMysi());
		// Mapa zpět: kešoid je zase pod kurzorem.
		slide.setSoord(new Coord(12, MISTO, new Dimension(800, 600), 0));
		slide.onVyrezChanged();
		assertSame(horni, slide.getWptPodMysi());
	}

	/** Po tažení nebo odjetí myši z mapy se po změně výřezu nic nevybere. */
	@Test
	public void poTazeniAOdjetiSeNicNevybere() {
		final JKesoidySlide slide = slide(bag(List.of(wpt("TZ301"))));
		slide.mouseMoved(mys(slide, MouseEvent.MOUSE_MOVED), null);
		slide.mouseDragged(mys(slide, MouseEvent.MOUSE_DRAGGED), null);
		slide.onVyrezChanged();
		assertNull(slide.getWptPodMysi());
		slide.mouseMoved(mys(slide, MouseEvent.MOUSE_MOVED), null);
		slide.mouseExited(mys(slide, MouseEvent.MOUSE_EXITED), null);
		assertNotNull("odjetí samo výběr nemění", slide.getWptPodMysi());
		slide.onVyrezChanged();
		assertNull("po odjetí se při změně výřezu znovu nevybírá", slide.getWptPodMysi());
	}

	/** Kroužky souvisejících mají poloměr podle zvětšení ikon. */
	@Test
	public void polomerKrouzkuPodleZvetseniIkon() {
		final Wpt horni = wpt("TZ301");
		final JKesoidySlide slide = slide(bagSeSouvislosti(horni, wpt("TZP35", new Wgs(50.08, 14.44))));
		slide.mouseMoved(mys(slide, MouseEvent.MOUSE_MOVED), null);
		assertEquals(SouvisejiciPodMysi.POLOMER, slide.polomerKrouzkuSouvisejicich());
		slide.onEvent(new ZvetseniIkonEvent(200));
		slide.mouseMoved(mys(slide, MouseEvent.MOUSE_MOVED), null);
		assertEquals(2 * SouvisejiciPodMysi.POLOMER, slide.polomerKrouzkuSouvisejicich());
	}
}
