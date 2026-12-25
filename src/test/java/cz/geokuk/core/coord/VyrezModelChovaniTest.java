package cz.geokuk.core.coord;

import java.awt.Dimension;
import java.util.ArrayList;
import java.util.List;

import org.junit.*;

import cz.geokuk.core.coordinates.*;
import cz.geokuk.core.program.FPref;
import cz.geokuk.framework.*;
import cz.geokuk.plugins.mapy.ZmenaMapNastalaEvent;
import cz.geokuk.plugins.mapy.kachle.data.EKaType;

/** Výřez mapy: měřítko v mezích podkladu, posun, zoom na místo a na obdélník, uložení do nastavení a akce, které ho řídí. */
public class VyrezModelChovaniTest {

	private static final Mou PRAHA = new Wgs(50.08, 14.42).toMou();
	private static final Mou BRNO = new Wgs(49.19, 16.61).toMou();

	private final MyPreferences pref = MyPreferences.current().node("test-vyrez");
	private final List<Coord> udalosti = new ArrayList<>();
	private final PoziceModel pozice = new PoziceModel();
	private final VyrezModel vyrez = novyVyrez();

	private VyrezModel novyVyrez() {
		final VyrezModel model = new VyrezModel() {
			@Override
			protected MyPreferences currPrefe() {
				return pref;
			}
		};
		model.inject((EventFirer) event -> {
			if (event instanceof final VyrezChangedEvent e) {
				udalosti.add(e.getMoord());
			}
		});
		model.inject(pozice);
		return model;
	}

	@Before
	public void setUp() {
		pozice.inject((EventFirer) event -> {});
		podklad(EKaType.CUZK_ORTO); // měřítka 6 až 20
		vyrez.setVelikost(800, 600);
		vyrez.setMeritkoMapy(12);
		vyrez.presunMapuNaMoustred(PRAHA);
		udalosti.clear();
	}

	@After
	public void uklid() throws Exception {
		pref.removeNode();
	}

	private void podklad(final EKaType podklad) {
		vyrez.onEvent(new ZmenaMapNastalaEvent(podklad));
	}

	private int meritko() {
		return vyrez.getMoord().getMoumer();
	}

	private Mou stred() {
		return vyrez.getMoord().getMoustred();
	}

	@Test
	public void meritkoZustaneVMezichPodkladu() {
		vyrez.setMeritkoMapy(25);
		Assert.assertEquals(20, meritko());
		Assert.assertTrue(vyrez.jeNejblizsiMeritko());
		Assert.assertFalse(vyrez.jeNejvzdaLenejsiMeritko());
		vyrez.setMeritkoMapy(1);
		Assert.assertEquals(6, meritko());
		Assert.assertFalse(vyrez.jeNejblizsiMeritko());
		Assert.assertTrue(vyrez.jeNejvzdaLenejsiMeritko());
		Assert.assertEquals(20, vyrez.nejblizsiMeritko());
		Assert.assertEquals(6, vyrez.nejvzdalenejsiMeritko());
		Assert.assertEquals(12, vyrez.omezMeritko(12));
	}

	/** Pod měřítkem 3 by při zoomu ke kurzoru přetekly souřadnice. */
	@Test
	public void podTriSeNeoddali() {
		podklad(EKaType.OPEN_STREET); // od měřítka 0
		vyrez.setMeritkoMapy(0);
		Assert.assertEquals(3, meritko());
		Assert.assertTrue(vyrez.jeNejvzdaLenejsiMeritko());
	}

	@Test
	public void zmenaPodkladuUpraviMeritkoAleNeStred() {
		vyrez.setMeritkoMapy(20);
		podklad(EKaType.OPEN_STREET);
		Assert.assertEquals(19, meritko());
		Assert.assertEquals(PRAHA, stred());
	}

	@Test
	public void udalostJenPriZmene() {
		vyrez.presunMapuNaMoustred(PRAHA);
		vyrez.setMeritkoMapy(12);
		vyrez.setVelikost(800, 600);
		Assert.assertEquals(List.of(), udalosti);
		vyrez.presunMapuNaMoustred(BRNO);
		Assert.assertEquals(List.of(vyrez.getMoord()), udalosti);
	}

	@Test
	public void stredAMeritkoSeObnoviPriDalsimSpusteni() {
		vyrez.presunMapuNaMoustred(BRNO);
		vyrez.setMeritkoMapy(14);
		final VyrezModel dalsi = novyVyrez();
		dalsi.initAndFire();
		Assert.assertEquals(14, dalsi.getMoord().getMoumer());
		Assert.assertEquals(BRNO, dalsi.getMoord().getMoustred());
	}

	@Test
	public void prvniSpusteniUkazeCesko() throws Exception {
		pref.node(FPref.UVODNI_SOURADNICE_node).removeNode();
		final VyrezModel prvni = novyVyrez();
		prvni.initAndFire();
		Assert.assertEquals(6, prvni.getMoord().getMoumer());
		Assert.assertEquals(VyrezModel.DEFAULTNI_DOMACI_SOURADNICE.toMou(), prvni.getMoord().getMoustred());
	}

	@Test
	public void vystredeniNaPozici() {
		vyrez.vystredovatNaPozici();
		Assert.assertEquals("bez pozice se mapa nehne", PRAHA, stred());
		pozice.setPozice(BRNO);
		Assert.assertFalse(vyrez.isPoziceUprostred());
		vyrez.vystredovatNaPozici();
		Assert.assertEquals(BRNO, stred());
		Assert.assertTrue(vyrez.isPoziceUprostred());
	}

	@Test
	public void zoomKeKurzoruNechaMistoNaObrazovce() {
		final Coord pred = vyrez.getMoord();
		final Mou misto = pred.transform(new java.awt.Point(150, 480));
		vyrez.zoomByGivenPoint(13, misto);
		Assert.assertEquals(13, meritko());
		Assert.assertEquals(150, vyrez.getMoord().transform(misto).x, 1);
		Assert.assertEquals(480, vyrez.getMoord().transform(misto).y, 1);
		final Coord nejbliz = vyrez.getMoord().derive(20);
		vyrez.setMoord(nejbliz);
		vyrez.zoomByGivenPoint(21, misto);
		Assert.assertEquals("dál než podklad umí se mapa nehne", nejbliz, vyrez.getMoord());
	}

	@Test
	public void zoomNaObdelnikHoCelyUkazeAPoloziKrizDoStredu() {
		final MouRect obdelnik = new MouRect(PRAHA, BRNO);
		vyrez.zoomTo(obdelnik);
		final Coord c = vyrez.getMoord();
		for (final Mou roh : new Mou[] { obdelnik.getSz(), obdelnik.getJv() }) {
			final java.awt.Point p = c.transform(roh);
			Assert.assertTrue(p.toString(), p.x >= 0 && p.x <= 800 && p.y >= 0 && p.y <= 600);
		}
		final Dimension vetsi = c.derive(c.getMoumer() + 1).transform(obdelnik).getSize();
		Assert.assertTrue("o stupeň blíž by se nevešel: " + vetsi, vetsi.width > 800 || vetsi.height > 600);
		Assert.assertTrue(vyrez.isPoziceUprostred());
		// Souřadnice středu jdou přes stupně, smí se lišit o jednotky mou.
		Assert.assertEquals(obdelnik.getStred().xx, stred().xx, 2);
		Assert.assertEquals(obdelnik.getStred().yy, stred().yy, 2);
	}

	@Test
	public void sipkyPosouvajiMapuNaSvouStranu() {
		overPosun(ESmer.SEVER, 0, 10, 300);
		overPosun(ESmer.JIH, 0, -10, -300);
		overPosun(ESmer.VYCHOD, 10, 0, 400);
		overPosun(ESmer.ZAPAD, -10, 0, -400);
	}

	/** Bez Ctrl o 10 pixelů, s Ctrl o půl okna. */
	private void overPosun(final ESmer smer, final int pixelyX, final int pixelyY, final int pulOkna) {
		final int mouNaPixel = 1 << Coord.MAX_MOUMER - 12;
		for (final boolean daleko : new boolean[] { false, true }) {
			vyrez.presunMapuNaMoustred(PRAHA);
			final PosouvejSipkamiAction akce = new PosouvejSipkamiAction(smer, daleko);
			akce.inject(vyrez);
			akce.actionPerformed(null);
			final int x = daleko && pixelyX != 0 ? pulOkna : pixelyX;
			final int y = daleko && pixelyY != 0 ? pulOkna : pixelyY;
			Assert.assertEquals(smer + " daleko " + daleko, PRAHA.add(x * mouNaPixel, y * mouNaPixel), stred());
		}
	}

	@Test
	public void priblizitAOddalitOStupen() {
		final PriblizMapuAction pribliz = new PriblizMapuAction();
		pribliz.inject(vyrez);
		pribliz.actionPerformed(null);
		Assert.assertEquals(13, meritko());
		final OddalMapuAction oddal = new OddalMapuAction();
		oddal.inject(vyrez);
		oddal.actionPerformed(null);
		oddal.actionPerformed(null);
		Assert.assertEquals(11, meritko());
	}

	@Test
	public void naPoziciNaStredANaMapuCeska() {
		final BezNaPoziciAction naPozici = new BezNaPoziciAction();
		naPozici.inject(vyrez);
		naPozici.onEvent(new PoziceChangedEvent(new Poziceq()));
		Assert.assertFalse("bez pozice", naPozici.isEnabled());
		pozice.setPozice(BRNO);
		naPozici.onEvent(new PoziceChangedEvent(pozice.getPoziceq()));
		Assert.assertTrue(naPozici.isEnabled());
		naPozici.actionPerformed(null);
		Assert.assertEquals(BRNO, stred());

		vyrez.presunMapuNaMoustred(PRAHA);
		final BezNaStredAction naStred = new BezNaStredAction();
		naStred.inject(pozice);
		naStred.onEvent(new VyrezChangedEvent(vyrez.getMoord()));
		naStred.actionPerformed(null);
		Assert.assertEquals("kříž jde na střed mapy", PRAHA, pozice.getPoziceq().getPoziceMou());

		final NastavMapuCeskaAction cesko = new NastavMapuCeskaAction();
		cesko.inject(vyrez);
		cesko.actionPerformed(null);
		Assert.assertEquals(6, meritko());
		Assert.assertEquals(VyrezModel.DEFAULTNI_DOMACI_SOURADNICE.toMou(), stred());

		final OdstranKrizAction odstran = new OdstranKrizAction();
		odstran.inject(pozice);
		odstran.actionPerformed(null);
		Assert.assertTrue(pozice.getPoziceq().isNoPosition());
	}
}
