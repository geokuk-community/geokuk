package cz.geokuk.core.render;

import static org.junit.Assert.*;

import java.awt.Dimension;
import java.util.ArrayList;
import java.util.List;

import org.junit.*;

import cz.geokuk.core.coord.Coord;
import cz.geokuk.core.coord.VyrezChangedEvent;
import cz.geokuk.core.coordinates.Wgs;
import cz.geokuk.framework.MyPreferences;
import cz.geokuk.plugins.mapy.ZmenaMapNastalaEvent;
import cz.geokuk.plugins.mapy.kachle.ReliefCuzkEvent;
import cz.geokuk.plugins.mapy.kachle.data.EKaType;

/** Výstup z mapy, kterou nejde stahovat hromadně, má omezený počet dlaždic. */
public class RenderLimitDlazdicTest {

	private static final int MERITKO = 14;

	private final MyPreferences pref = MyPreferences.current().node("test-render-limit");
	private final List<String> spusteno = new ArrayList<>();
	private final List<String> odmitnuto = new ArrayList<>();
	private RenderModel model;

	@Before
	public void setUp() {
		model = new RenderModel() {
			@Override
			protected MyPreferences currPrefe() {
				return pref;
			}

			@Override
			public void spustRendrovani() {
				spusteno.add("rendr");
			}

			@Override
			void ohlasOdmitnuti(final String proc) {
				odmitnuto.add(proc);
			}
		};
		model.inject(event -> {});
		model.initAndFire();
		// Srovnání na sever výstup ořezává.
		final RenderSettings nastaveni = model.getRenderSettings();
		nastaveni.setSrovnatDoSeveru(false);
		model.setRenderSettings(nastaveni);
	}

	@After
	public void uklid() throws Exception {
		pref.removeNode();
	}

	/** Výřez se středem na rohu dlaždic, jehož výstup (95 % výřezu) má přesně {@code x} × {@code y} dlaždic; obě čísla jsou sudá. */
	private void spust(final EKaType podklad, final int x, final int y) {
		model.onEvent(new ZmenaMapNastalaEvent(podklad));
		model.onEvent(new VyrezChangedEvent(new Coord(MERITKO, new Wgs(0, 0).toMou(), new Dimension((int) (x * 256 / 0.95), (int) (y * 256 / 0.95)), 0)));
		model.uschovejAktualniMeritko();
		model.spustRendrovani(text -> RenderModel.Potvrzeni.RENDROVAT);
	}

	@Test
	public void limitVcetneProjde() {
		spust(EKaType.OPEN_STREET, 50, 30);
		assertEquals(odmitnuto.toString(), 1, spusteno.size());
		assertTrue(odmitnuto.toString(), odmitnuto.isEmpty());
	}

	@Test
	public void nadLimitSeNespustiAUkazeProc() {
		spust(EKaType.OPEN_STREET, 38, 40);
		assertTrue(spusteno.isEmpty());
		assertEquals(1, odmitnuto.size());
		final String proc = odmitnuto.get(0);
		assertTrue(proc, proc.contains(EKaType.OPEN_STREET.getNazev()) && proc.contains("nejvýš 1500 dlaždic") && proc.contains("má 1520."));
	}

	@Test
	public void mapaSHromadnymStahovanimLimitNema() {
		assertTrue(EKaType.TUR_FREEMAP_SK_T.isHromadneStahovaniPovoleno());
		spust(EKaType.TUR_FREEMAP_SK_T, 50, 32);
		assertEquals(1, spusteno.size());
	}

	@Test
	public void offlineMapaLimitNema() {
		spust(EKaType.OFFLINE_MF, 50, 32);
		assertEquals(1, spusteno.size());
	}

	@Test
	public void zapnutyReliefMaLimitINadJinouMapou() {
		model.onEvent(new ReliefCuzkEvent(true));
		spust(EKaType.OFFLINE_MF, 50, 32);
		assertTrue(spusteno.isEmpty());
		assertTrue(odmitnuto.toString(), odmitnuto.get(0).contains(EKaType.RELIEF_CUZK.getNazev()));
		model.onEvent(new ReliefCuzkEvent(false));
		spust(EKaType.OFFLINE_MF, 50, 32);
		assertEquals(1, spusteno.size());
	}
}
