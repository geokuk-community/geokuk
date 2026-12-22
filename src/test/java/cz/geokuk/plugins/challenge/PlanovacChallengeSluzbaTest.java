package cz.geokuk.plugins.challenge;

import static org.junit.Assert.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.awt.Dimension;
import java.util.*;
import java.util.function.BooleanSupplier;

import javax.swing.SwingUtilities;

import org.junit.*;
import org.junit.rules.TemporaryFolder;

import cz.geokuk.core.coord.*;
import cz.geokuk.core.coordinates.Wgs;
import cz.geokuk.framework.EventFirer;
import cz.geokuk.plugins.challenge.Challenge.*;
import cz.geokuk.plugins.challenge.NastaveniChallengeTest.MapoveUloziste;
import cz.geokuk.plugins.kesoid.*;
import cz.geokuk.plugins.kesoid.mvc.KesoidModel;
import cz.geokuk.plugins.mapy.kachle.KachleModel;
import cz.geokuk.plugins.mapy.kachle.podklady.KachleCacheFolderHolder;
import cz.geokuk.plugins.refbody.RefbodyModel;
import cz.geokuk.util.file.Filex;

/** Napojení plánovače na mapu, načtené keše a filtr. */
public class PlanovacChallengeSluzbaTest {

	private static final Wgs STRED = new Wgs(50.0, 14.0);

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private final VyrezModel vyrez = mock(VyrezModel.class);
	private final PoziceModel pozice = mock(PoziceModel.class);
	private final KesoidModel kesoidy = mock(KesoidModel.class);
	private final RefbodyModel refbody = mock(RefbodyModel.class);
	private final KachleModel kachle = mock(KachleModel.class);
	private final ChallengeModel model = new ChallengeModel();
	private final PlanovacChallengeSluzba sluzba = new PlanovacChallengeSluzba();

	@Before
	public void setUp() {
		final KachleCacheFolderHolder cache = new KachleCacheFolderHolder();
		cache.setKachleCacheDir(new Filex(tmp.getRoot().getAbsoluteFile(), false, true));
		when(kachle.getKachleCacheFolderHolder()).thenReturn(cache);
		when(refbody.getHc()).thenReturn(STRED);
		when(vyrez.getMoord()).thenReturn(new Coord(14, STRED.toMou(), new Dimension(400, 300), 0));
		final MapoveUloziste uloziste = new MapoveUloziste();
		model.setUloziste(() -> uloziste);
		model.inject((EventFirer) event -> sluzba.onEvent((ChallengeZmenenyEvent) event));
		sluzba.inject(model);
		sluzba.inject(refbody);
		sluzba.inject(vyrez);
		sluzba.inject(pozice);
		sluzba.inject(kesoidy);
		sluzba.inject(kachle);
		model.initAfterInject();
		sluzba.initAfterInject();
	}

	@After
	public void zavri() throws Exception {
		sluzba.planovac().zavri();
		SwingUtilities.invokeAndWait(() -> {});
	}

	private static void pockej(final BooleanSupplier podminka) throws Exception {
		final long konec = System.currentTimeMillis() + 30_000;
		while (!podminka.getAsBoolean() && System.currentTimeMillis() < konec) {
			Thread.sleep(10);
		}
		assertTrue("výsledek se nespočítal", podminka.getAsBoolean());
	}

	/** Matice D/T s jedním kandidátem kousek na sever od středu mapy. */
	private Challenge spocitanaMatice() throws Exception {
		final Challenge c = model.ulozVlastni(new Challenge("Matice", Typ.DT_MATICE, Stred.domov(), OblastDef.zadna(), ZdrojPravidel.PGC));
		sluzba.planovac().keseNacteny(Arrays.asList(PolicekKes.dt("GC1", STRED.lat + 0.01, STRED.lon, false, 3, 5), PolicekKes.dt("GC2", 50.5, 15.0, true, 0, 0)));
		SwingUtilities.invokeAndWait(() -> {
			model.aktivuj(c);
			model.setZapnuto(true);
		});
		pockej(() -> model.vysledekPolicek(c) != null && !model.vysledekPolicek(c).kandidati().isEmpty());
		return c;
	}

	private VybranyKandidat skocNaSever(final Challenge c) throws Exception {
		final VybranyKandidat[] v = new VybranyKandidat[1];
		SwingUtilities.invokeAndWait(() -> v[0] = sluzba.planovac().kandidatVeSmeru(c, SmerSkoku.SEVER));
		return v[0];
	}

	private static Kesoid kesoid(final String kod, final Wpt wpt) {
		final Kesoid k = mock(Kesoid.class);
		when(k.getIdentifier()).thenReturn(kod);
		when(k.getMainWpt()).thenReturn(wpt);
		return k;
	}

	@Test
	public void skokNaNactenouKesJiVybereVMape() throws Exception {
		final Wpt wpt = mock(Wpt.class);
		final KesBag kesBag = mock(KesBag.class);
		final Kesoid jina = kesoid("GC9", mock(Wpt.class));
		final Kesoid hledana = kesoid("gc1", wpt);
		when(kesBag.getKesoidy()).thenReturn(Arrays.asList(jina, hledana));
		when(kesoidy.getVsechnyKesoidy()).thenReturn(kesBag);
		assertEquals("GC1", skocNaSever(spocitanaMatice()).id());
		verify(pozice).setPoziceNaObjekt(wpt);
		verify(vyrez).vystredovatNaPozici();
		verify(vyrez, never()).presunMapuNaMoustred(any());
	}

	/** Keš mezitím zmizela z dat; mapa se posune aspoň na její souřadnice. */
	@Test
	public void skokNaNenactenouKesPosuneMapu() throws Exception {
		assertEquals("GC1", skocNaSever(spocitanaMatice()).id());
		verify(vyrez).presunMapuNaMoustred(new Wgs(STRED.lat + 0.01, STRED.lon).toMou());
		verify(pozice, never()).setPoziceNaObjekt(any());
	}

	@Test
	public void coJeVeVyrezu() {
		final PlanovacChallenge planovac = sluzba.planovac();
		assertTrue(planovac.veVyrezu.test(STRED));
		for (final double[] posun : new double[][] { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } }) {
			assertFalse(Arrays.toString(posun), planovac.veVyrezu.test(new Wgs(STRED.lat + posun[0], STRED.lon + posun[1])));
		}
		when(vyrez.getMoord()).thenReturn(null);
		assertTrue("bez mapy se neomezuje", planovac.veVyrezu.test(new Wgs(10, 10)));
	}

	@Test
	public void oknoMapyJeJihSeverZapadVychod() {
		final double[] okno = sluzba.planovac().oknoMapy.get();
		assertEquals(4, okno.length);
		assertTrue(okno[0] < STRED.lat && STRED.lat < okno[1]);
		assertTrue(okno[2] < STRED.lon && STRED.lon < okno[3]);
		when(vyrez.getMoord()).thenReturn(null);
		assertNull(sluzba.planovac().oknoMapy.get());
	}

	@Test
	public void bezStreduMapySeNeskace() throws Exception {
		final Challenge c = spocitanaMatice();
		when(vyrez.getMoord()).thenReturn(null);
		assertNull(skocNaSever(c));
		verify(vyrez, never()).presunMapuNaMoustred(any());
	}

	@Test
	public void filtrKandidatuSePredaKesim() throws Exception {
		final Challenge c = spocitanaMatice();
		clearInvocations(kesoidy);
		SwingUtilities.invokeAndWait(() -> model.setJenKandidatiPro(c));
		verify(kesoidy, atLeastOnce()).setDoplnkovyFiltr(isA(FiltrKandidatu.class));
		clearInvocations(kesoidy);
		SwingUtilities.invokeAndWait(() -> model.setJenKandidatiPro(null));
		verify(kesoidy, atLeastOnce()).setDoplnkovyFiltr(null);
	}

	/** Než se výsledek spočítá, keše z mapy nezmizí. */
	@Test
	public void bezVysledkuSeNefiltruje() {
		final Challenge c = Sablony.cesko360();
		model.aktivuj(c);
		model.setZapnuto(true);
		model.setJenKandidatiPro(c);
		verify(kesoidy, never()).setDoplnkovyFiltr(notNull());
	}
}
