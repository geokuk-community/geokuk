package cz.geokuk.plugins.casovyfiltr;

import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

import java.time.LocalDateTime;

import org.junit.*;

import cz.geokuk.core.program.FPref;
import cz.geokuk.framework.*;
import cz.geokuk.plugins.kesoid.mvc.KesoidModel;

/** Nastavení časového filtru se ukládá a po startu obnoví; každá změna předá filtr mapě. */
public class CasovyFiltrModelTest {

	private static final LocalDateTime STRED = LocalDateTime.of(2025, 7, 15, 12, 0);

	private final KesoidModel kesoidModel = mock(KesoidModel.class);

	@Before
	@After
	public void smazNastaveni() throws Exception {
		uzel().removeNode();
	}

	private static MyPreferences uzel() {
		return MyPreferences.current().node(FPref.CASOVY_FILTR_node);
	}

	/** Model po startu programu, tedy s načteným nastavením. */
	private CasovyFiltrModel model() {
		final CasovyFiltrModel model = new CasovyFiltrModel() {
			@Override
			public void fire(final Event0<?> udalost) {
				// události tu nikdo neodebírá
			}
		};
		model.inject(new Prefe());
		model.inject(kesoidModel);
		model.initAfterInject();
		return model;
	}

	@Test
	public void nastaveniSeObnovi() {
		final CasovyFiltrModel m = model();
		m.setZapnuto(true);
		m.setOkno(OknoCasu.HODINY3);
		m.setStred(STRED);

		final CasovyFiltrModel poStartu = model();
		assertTrue(poStartu.isZapnuto());
		assertEquals(OknoCasu.HODINY3, poStartu.getOkno());
		assertEquals(STRED, poStartu.getStred());
		assertEquals(OknoCasu.HODINY3.name(), uzel().get(FPref.CASOVY_FILTR_OKNO_value, null));
	}

	@Test
	public void bezNastaveniVypnutoTydenANeplatnyStredSeNepouzije() {
		uzel().put(FPref.CASOVY_FILTR_STRED_value, "15. 7. 2025");
		uzel().put(FPref.CASOVY_FILTR_OKNO_value, "NEZNAME");
		final CasovyFiltrModel m = model();
		assertFalse(m.isZapnuto());
		assertEquals(OknoCasu.TYDEN, m.getOkno());
		assertNotEquals(LocalDateTime.of(2025, 7, 15, 0, 0), m.getStred());
	}

	/** Rozsah posuvníku zahrne i nález vlastní keše (adoptované po nálezu); vlastní keš bez nálezu ne. */
	@Test
	public void rozsahSNalezemVlastniKese() {
		final cz.geokuk.plugins.kesoid.kind.kes.Kes adoptovana = new cz.geokuk.plugins.kesoid.kind.kes.Kes();
		adoptovana.setVztahx(cz.geokuk.plugins.kesoid.EKesVztah.OWN);
		adoptovana.setFoundTime("2015-03-01");
		final cz.geokuk.plugins.kesoid.kind.kes.Kes zalozena = new cz.geokuk.plugins.kesoid.kind.kes.Kes();
		zalozena.setVztahx(cz.geokuk.plugins.kesoid.EKesVztah.OWN);
		assertEquals(new CasovyFiltrModel.Rozsah(LocalDateTime.of(2015, 3, 1, 0, 0), LocalDateTime.of(2015, 3, 1, 23, 59)),
				CasovyFiltrModel.rozsah(java.util.List.of(adoptovana, zalozena)));
		assertNull(CasovyFiltrModel.rozsah(java.util.List.of(zalozena)));
	}

	@Test
	public void zmenaPredaFiltrMape() {
		final CasovyFiltrModel m = model();
		verify(kesoidModel, atLeastOnce()).setFiltrCasu(null);
		m.setStred(STRED);
		m.setZapnuto(true);
		verify(kesoidModel).setFiltrCasu(new CasovyFiltr(STRED, OknoCasu.TYDEN));
		m.setOkno(OknoCasu.DEN);
		verify(kesoidModel).setFiltrCasu(new CasovyFiltr(STRED, OknoCasu.DEN));
		m.posun(1, false);
		verify(kesoidModel).setFiltrCasu(new CasovyFiltr(STRED.plusDays(2), OknoCasu.DEN));
		clearInvocations(kesoidModel);
		m.setOkno(OknoCasu.VSE);
		verify(kesoidModel).setFiltrCasu(null);
		m.setOkno(OknoCasu.DEN);
		clearInvocations(kesoidModel);
		m.setZapnuto(false);
		verify(kesoidModel).setFiltrCasu(null);
	}
}
