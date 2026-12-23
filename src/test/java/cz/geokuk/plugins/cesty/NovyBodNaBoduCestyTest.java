package cz.geokuk.plugins.cesty;

import org.junit.*;
import org.mockito.Mockito;

import cz.geokuk.core.coord.PoziceModel;
import cz.geokuk.core.coordinates.Mou;
import cz.geokuk.core.coordinates.Wgs;
import cz.geokuk.framework.EventFirer;
import cz.geokuk.framework.MyPreferences;
import cz.geokuk.plugins.cesty.data.*;
import cz.geokuk.plugins.kesoid.Wpt;

/** Nový bod nakreslený na bodu cesty převezme jeho místo, ale není na něj navázaný. */
public class NovyBodNaBoduCestyTest {

	private static final Mou A = new Wgs(50.00, 14.00).toMou();
	private static final Mou B = new Wgs(50.01, 14.00).toMou();
	private static final Mou C = new Wgs(50.01, 14.02).toMou();
	private static final Mou JINDE = new Wgs(50.03, 14.05).toMou();

	private final MyPreferences pref = MyPreferences.current().node("test-novy-bod-na-bodu");
	private final CestyModel model = new CestyModel() {
		@Override
		protected MyPreferences currPrefe() {
			return pref;
		}
	};

	@Before
	public void setUp() {
		final PoziceModel pozice = new PoziceModel();
		final EventFirer nikam = event -> {};
		pozice.inject(nikam);
		model.inject(nikam);
		model.inject(pozice);
	}

	@After
	public void uklid() throws Exception {
		pref.removeNode();
	}

	@Test
	public void cestaDokreslenaNaSvujZacatekJeOkruh() {
		model.pridejBodNaKonec(A);
		model.pridejBodNaKonec(B);
		model.pridejBodNaKonec(C);
		final Cesta cesta = model.getCurta();
		model.pridejBodNaKonec(cesta.getStart());
		Assert.assertTrue(cesta.isKruh());

		model.presunBod(cesta.getCil(), JINDE);
		Assert.assertEquals(JINDE, cesta.getStart().getMou());
		Assert.assertEquals(JINDE, cesta.getCil().getMou());
	}

	@Test
	public void cestaZacataNaBoduJineCestySeSNimNeposouva() {
		final Bod cizi = model.pridejBodNaKonec(A);
		model.pridejBodNaKonec(B);
		model.setCurta(null);
		final Bod start = model.pridejBodNaKonec(cizi);
		model.pridejBodNaKonec(C);

		model.presunBod(cizi, JINDE);

		Assert.assertEquals(A, start.getMou());
	}

	@Test
	public void waypointZustaneWaypointem() {
		final Wpt wpt = Mockito.mock(Wpt.class);
		Mockito.when(wpt.getMou()).thenReturn(A);
		final Bod naWaypointu = model.pridejBodNaKonec(wpt);
		model.pridejBodNaKonec(B);
		model.setCurta(null);

		final Bod novy = model.pridejBodNaKonec(naWaypointu);

		Assert.assertSame(wpt, novy.getMouable());
	}
}
