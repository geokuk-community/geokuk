package cz.geokuk.plugins.mrizky;

import static org.junit.Assert.*;

import java.util.*;

import javax.swing.JCheckBoxMenuItem;
import javax.swing.SwingUtilities;

import org.junit.*;

import cz.geokuk.core.coord.PoziceModel;
import cz.geokuk.core.coord.VyrezModel;
import cz.geokuk.core.program.FPref;
import cz.geokuk.core.program.MainFrameHolder;
import cz.geokuk.framework.*;

/** Zapínání mřížek a měřítka: akce, model, uložené nastavení a vrstva mapy spolu. */
public class MrizkaZapnutiTest {

	private static final List<String> MRIZKY = List.of("Dd", "DdMmMmm", "DdMmSs", "Utm");
	private static final String MERITKO = "Meritkovnik";

	private final Map<String, String> puvodni = new HashMap<>();
	private final Map<String, MrizkaModel> modely = new HashMap<>();
	private final Map<String, ToggleAction0> akce = new HashMap<>();
	private final Map<String, JMrizka0> vrstvy = new HashMap<>();
	private final Map<String, JCheckBoxMenuItem> polozky = new HashMap<>();
	private JMeritkoSlide meritko;
	private ZhasniVsechnyMrizkyAction zhasni;

	private static MyPreferences nastaveni() {
		return MyPreferences.current().node(FPref.MRIZKA_node);
	}

	private static String klic(final String mrizka) {
		return "zobrazitMrizku" + mrizka;
	}

	private static List<String> vse() {
		final List<String> vse = new ArrayList<>(MRIZKY);
		vse.add(MERITKO);
		return vse;
	}

	@Before
	public void setUp() {
		for (final String m : vse()) {
			puvodni.put(m, nastaveni().get(klic(m), null));
			nastaveni().remove(klic(m));
		}
	}

	@After
	public void tearDown() {
		puvodni.forEach((m, hodnota) -> {
			if (hodnota == null) {
				nastaveni().remove(klic(m));
			} else {
				nastaveni().put(klic(m), hodnota);
			}
		});
	}

	/** Sestaví mřížky stejně jako program. */
	private void spust() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			final BeanBag bag = new BeanBag();
			bag.registerSigleton(new EventManager());
			bag.registerSigleton(new Prefe());
			bag.registerSigleton(new MainFrameHolder());
			bag.registerSigleton(new PoziceModel());
			bag.registerSigleton(new VyrezModel());
			bag.registerSigleton(bag);
			for (final String m : MRIZKY) {
				modely.put(m, bag.registerSigleton(new MrizkaModel(m, false)));
			}
			modely.put(MERITKO, bag.registerSigleton(new MrizkaModel(MERITKO, true)));
			akce.put("Dd", bag.registerSigleton(new MrizkaDdAction()));
			akce.put("DdMmMmm", bag.registerSigleton(new MrizkaDdMmMmmAction()));
			akce.put("DdMmSs", bag.registerSigleton(new MrizkaDdMmSsAction()));
			akce.put("Utm", bag.registerSigleton(new MrizkaUtmAction()));
			akce.put(MERITKO, bag.registerSigleton(new MeritkovnikAction()));
			vrstvy.put("Dd", bag.registerSigleton(new JMrizkaDd()));
			vrstvy.put("DdMmMmm", bag.registerSigleton(new JMrizkaDdMmMmm()));
			vrstvy.put("DdMmSs", bag.registerSigleton(new JMrizkaDdMmSs()));
			vrstvy.put("Utm", bag.registerSigleton(new JMrizkaUtm()));
			meritko = bag.registerSigleton(new JMeritkoSlide());
			zhasni = bag.registerSigleton(new ZhasniVsechnyMrizkyAction());
			akce.forEach((m, a) -> {
				final JCheckBoxMenuItem polozka = new JCheckBoxMenuItem();
				a.join(polozka);
				polozky.put(m, polozka);
			});
			bag.init();
		});
	}

	private boolean vrstvaVidet(final String m) {
		return m.equals(MERITKO) ? meritko.isVisible() : vrstvy.get(m).isVisible();
	}

	/** Zapnuté je právě to, co má být, a model, položka menu i vrstva se shodují. */
	private void overZapnute(final String... zapnute) {
		final Set<String> ocekavane = Set.of(zapnute);
		for (final String m : vse()) {
			final boolean ma = ocekavane.contains(m);
			assertEquals("model " + m, ma, modely.get(m).isOnoff());
			assertEquals("položka " + m, ma, polozky.get(m).isSelected());
			assertEquals("vrstva " + m, ma, vrstvaVidet(m));
		}
	}

	private void klikni(final String m) throws Exception {
		SwingUtilities.invokeAndWait(() -> polozky.get(m).doClick(0));
	}

	@Test
	public void vychoziJeJenMeritko() throws Exception {
		spust();
		overZapnute(MERITKO);
	}

	@Test
	public void kazdaPolozkaPrepinaJenSvouMrizku() throws Exception {
		spust();
		for (final String m : MRIZKY) {
			klikni(m);
			overZapnute(MERITKO, m);
			assertTrue(m, nastaveni().getBoolean(klic(m), false));
			klikni(m);
			overZapnute(MERITKO);
			assertFalse(m, nastaveni().getBoolean(klic(m), true));
		}
		klikni(MERITKO);
		overZapnute();
		assertFalse(nastaveni().getBoolean(klic(MERITKO), true));
	}

	@Test
	public void poSpusteniPlatiUlozeneNastaveni() throws Exception {
		nastaveni().putBoolean(klic("DdMmSs"), true);
		nastaveni().putBoolean(klic(MERITKO), false);
		spust();
		overZapnute("DdMmSs");
	}

	@Test
	public void zhasnutiNechaMeritko() throws Exception {
		spust();
		for (final String m : MRIZKY) {
			klikni(m);
		}
		overZapnute("Dd", "DdMmMmm", "DdMmSs", "Utm", MERITKO);
		SwingUtilities.invokeAndWait(() -> zhasni.actionPerformed(null));
		overZapnute(MERITKO);
		for (final String m : MRIZKY) {
			assertFalse(m, nastaveni().getBoolean(klic(m), true));
		}
	}

	/** Událost se vysílá jen při změně. */
	@Test
	public void stejnaHodnotaUdalostNevysila() {
		final List<MrizkaEvent> udalosti = new ArrayList<>();
		final MrizkaModel model = new MrizkaModel("Dd", false);
		model.inject(new Prefe());
		model.inject((EventFirer) udalost -> udalosti.add((MrizkaEvent) udalost));
		model.setOnoff(true);
		model.setOnoff(true);
		assertEquals(1, udalosti.size());
		assertTrue(udalosti.get(0).onoff);
		model.setOnoff(false);
		assertEquals(2, udalosti.size());
		assertFalse(udalosti.get(1).onoff);
	}
}
