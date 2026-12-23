package cz.geokuk.core.coord;

import org.junit.*;

import cz.geokuk.framework.*;
import cz.geokuk.plugins.mapy.ZmenaMapNastalaEvent;
import cz.geokuk.plugins.mapy.kachle.data.EKaType;

/** Přiblížit a oddálit jde podle krajních měřítek podkladu, který je právě vybraný. */
public class MeritkoPoZmenePodkladuTest {

	private final MyPreferences pref = MyPreferences.current().node("test-meritko-podkladu");
	private final PriblizMapuAction pribliz = new PriblizMapuAction();
	private final OddalMapuAction oddal = new OddalMapuAction();

	private final VyrezModel vyrez = new VyrezModel() {
		@Override
		protected MyPreferences currPrefe() {
			return pref;
		}
	};

	@Before
	public void setUp() {
		pribliz.inject(vyrez);
		oddal.inject(vyrez);
		vyrez.inject((EventFirer) event -> {
			if (event instanceof final VyrezChangedEvent e) {
				pribliz.onEvent(e);
				oddal.onEvent(e);
			}
		});
	}

	@After
	public void uklid() throws Exception {
		pref.removeNode();
	}

	private void podklad(final EKaType podklad) {
		vyrez.onEvent(new ZmenaMapNastalaEvent(podklad));
	}

	private void over(final int meritko, final boolean jdePriblizit, final boolean jdeOddalit) {
		Assert.assertEquals(meritko, vyrez.getMoord().getMoumer());
		Assert.assertEquals("přiblížit", jdePriblizit, pribliz.isEnabled());
		Assert.assertEquals("oddálit", jdeOddalit, oddal.isEnabled());
	}

	@Test
	public void podrobnejsiPodkladPovoliPriblizeni() {
		podklad(EKaType.OPEN_STREET);
		vyrez.setMeritkoMapy(19);
		over(19, false, true);
		podklad(EKaType.CUZK_ORTO);
		over(19, true, true);
		pribliz.actionPerformed(null);
		over(20, false, true);
	}

	@Test
	public void podkladSHrubsimMeritkemPovoliOddaleni() {
		podklad(EKaType.CUZK_ORTO);
		vyrez.setMeritkoMapy(6);
		over(6, true, false);
		podklad(EKaType.OPEN_STREET);
		over(6, true, true);
		oddal.actionPerformed(null);
		over(5, true, true);
	}

	@Test
	public void podkladSMenePodrobnymMeritkemMapuOddali() {
		podklad(EKaType.CUZK_ORTO);
		vyrez.setMeritkoMapy(20);
		podklad(EKaType.OPEN_STREET);
		over(19, false, true);
	}
}
