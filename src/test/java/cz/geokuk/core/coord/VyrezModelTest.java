package cz.geokuk.core.coord;

import java.awt.Dimension;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.junit.*;

import cz.geokuk.core.coordinates.Mou;
import cz.geokuk.core.coordinates.MouRect;
import cz.geokuk.core.coordinates.Wgs;
import cz.geokuk.core.program.FPref;
import cz.geokuk.framework.Event0;
import cz.geokuk.framework.MyPreferences;
import cz.geokuk.plugins.mapy.ZmenaMapNastalaEvent;
import cz.geokuk.plugins.mapy.kachle.data.EKaType;

/** Zoom na obdélník vybere největší měřítko, ve kterém se obdélník vejde do okna. */
public class VyrezModelTest {

	@Test
	public void obdelnikNaPolovinuOknaSePriblizi() {
		// 400×250 px v měřítku 15 se do okna 1050×595 vejde až v měřítku 16
		final int mouNaPixel = 1 << Coord.MAX_MOUMER - 15;
		final MouRect r = new MouRect(new Mou(1000, 1000), new Mou(1000 + 400 * mouNaPixel, 1000 + 250 * mouNaPixel));
		Assert.assertEquals(16, VyrezModel.meritkoProObdelnik(r, new Dimension(1050, 595)));
	}

	@Test
	public void obdelnikNaCeleOknoZustaneVMeritku() {
		final int mouNaPixel = 1 << Coord.MAX_MOUMER - 15;
		final MouRect r = new MouRect(new Mou(1000, 1000), new Mou(1000 + 900 * mouNaPixel, 1000 + 500 * mouNaPixel));
		Assert.assertEquals(15, VyrezModel.meritkoProObdelnik(r, new Dimension(1050, 595)));
	}

	private static final Mou PRAHA = new Wgs(50.0755, 14.4378).toMou();

	private final List<Coord> zmeny = new ArrayList<>();
	private final PoziceModel pozice = new PoziceModel() {
		@Override
		public void fire(final Event0<?> udalost) {}
	};
	private final MyPreferences nastaveni = MyPreferences.current().node("testVyrezu");
	private final VyrezModel model = novy();

	private VyrezModel novy() {
		final VyrezModel m = new VyrezModel() {
			@Override
			public void fire(final Event0<?> udalost) {
				zmeny.add(((VyrezChangedEvent) udalost).getMoord());
			}

			@Override
			protected MyPreferences currPrefe() {
				return nastaveni;
			}
		};
		m.inject(pozice);
		m.onEvent(new ZmenaMapNastalaEvent(EKaType.BASE_M));
		m.setVelikost(800, 600);
		m.presunMapuNaMoustred(PRAHA);
		m.setMeritkoMapy(12);
		zmeny.clear();
		return m;
	}

	@After
	public void smazNastaveni() {
		final MyPreferences uzel = nastaveni.node(FPref.UVODNI_SOURADNICE_node);
		uzel.remove(FPref.MOUMER_value);
		uzel.remove(FPref.MOUSTRED_value);
	}

	@Test
	public void meritkoZustaneVRozsahuMapy() {
		model.setMeritkoMapy(99);
		Assert.assertEquals(19, model.getMoord().getMoumer());
		Assert.assertTrue(model.jeNejblizsiMeritko());
		Assert.assertFalse(model.jeNejvzdaLenejsiMeritko());
		model.setMeritkoMapy(-5);
		Assert.assertEquals("pod měřítko 3 nejde žádná mapa", 3, model.getMoord().getMoumer());
		Assert.assertTrue(model.jeNejvzdaLenejsiMeritko());
		Assert.assertFalse(model.jeNejblizsiMeritko());
		model.setMeritkoMapy(10);
		Assert.assertFalse(model.jeNejblizsiMeritko());
		Assert.assertFalse(model.jeNejvzdaLenejsiMeritko());
		Assert.assertEquals(19, model.omezMeritko(20));
		Assert.assertEquals(7, model.omezMeritko(7));
	}

	/** Přepnutí na mapu s jiným rozsahem měřítek posune měřítko jen tam, kam mapa sahá. */
	@Test
	public void prepnutiMapyUpraviMeritko() {
		model.setMeritkoMapy(18);
		model.onEvent(new ZmenaMapNastalaEvent(EKaType.ARMY2_M));
		Assert.assertEquals(15, model.getMoord().getMoumer());
		Assert.assertEquals(15, model.nejblizsiMeritko());
		model.setMeritkoMapy(4);
		model.onEvent(new ZmenaMapNastalaEvent(EKaType.CUZK_ORTO));
		Assert.assertEquals(6, model.getMoord().getMoumer());
		Assert.assertEquals(6, model.nejvzdalenejsiMeritko());
		Assert.assertEquals(PRAHA, model.getMoord().getMoustred());
	}

	@Test
	public void stejnyVyrezSeNeoznamuje() {
		model.presunMapuNaMoustred(new Mou(PRAHA));
		model.setVelikost(800, 600);
		model.setMeritkoMapy(12);
		Assert.assertEquals(Collections.emptyList(), zmeny);
		model.setVelikost(801, 600);
		Assert.assertEquals(Collections.singletonList(model.getMoord()), zmeny);
	}

	@Test
	public void vyrezSeObnoviPoStartu() {
		model.presunMapuNaMoustred(new Mou(123456, -654321));
		model.setMeritkoMapy(9);
		final VyrezModel dalsi = novy();
		model.setMoord(model.getMoord().derive(8));
		dalsi.initAndFire();
		Assert.assertEquals(8, dalsi.getMoord().getMoumer());
		Assert.assertEquals(new Mou(123456, -654321), dalsi.getMoord().getMoustred());
	}

	@Test
	public void bezUlozenehoVyrezuSeUkazeCelaRepublika() {
		smazNastaveni();
		model.initAndFire();
		Assert.assertEquals(6, model.getMoord().getMoumer());
		Assert.assertEquals(VyrezModel.DEFAULTNI_DOMACI_SOURADNICE.toMou(), model.getMoord().getMoustred());
	}

	@Test
	public void vystredeniNaPozici() {
		final Mou cil = new Wgs(49.2, 16.6).toMou();
		pozice.setPozice(cil);
		Assert.assertFalse(model.isPoziceUprostred());
		model.vystredovatNaPozici();
		Assert.assertTrue(model.isPoziceUprostred());
		Assert.assertEquals(cil, model.getMoord().getMoustred());
	}

	/** Kolečko na konci rozsahu nemá mapu posouvat, i když se měřítko už nemění. */
	@Test
	public void priblizeniKeKurzoruNaKonciRozsahuMapuNeposune() {
		model.setMeritkoMapy(19);
		zmeny.clear();
		model.zoomByGivenPoint(20, new Mou(PRAHA.xx + 1000, PRAHA.yy + 1000));
		Assert.assertEquals(Collections.emptyList(), zmeny);
		model.zoomByGivenPoint(18, new Mou(PRAHA.xx + 1000, PRAHA.yy + 1000));
		Assert.assertEquals(18, model.getMoord().getMoumer());
		Assert.assertNotEquals(PRAHA, model.getMoord().getMoustred());
	}

	@Test
	public void zoomNaObdelnik() {
		final int mouNaPixel = 1 << Coord.MAX_MOUMER - 15;
		final Mou roh = new Wgs(49.2, 16.6).toMou();
		final MouRect r = new MouRect(roh, new Mou(roh.xx + 700 * mouNaPixel, roh.yy + 500 * mouNaPixel));
		model.zoomTo(r);
		Assert.assertEquals(15, model.getMoord().getMoumer());
		Assert.assertEquals(r.getStred().xx, model.getMoord().getMoustred().xx, 2);
		Assert.assertEquals(r.getStred().yy, model.getMoord().getMoustred().yy, 2);
		Assert.assertTrue(model.isPoziceUprostred());
	}
}
