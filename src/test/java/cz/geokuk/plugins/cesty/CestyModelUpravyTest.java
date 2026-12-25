package cz.geokuk.plugins.cesty;

import static org.junit.Assert.*;

import java.io.File;
import java.util.*;

import org.junit.*;
import org.junit.rules.TemporaryFolder;
import org.mockito.Mockito;

import cz.geokuk.core.coord.PoziceModel;
import cz.geokuk.core.coord.PoziceSeMaMenitEvent;
import cz.geokuk.core.coordinates.*;
import cz.geokuk.core.program.FPref;
import cz.geokuk.framework.Event0;
import cz.geokuk.framework.EventFirer;
import cz.geokuk.framework.MyPreferences;
import cz.geokuk.plugins.cesty.data.*;
import cz.geokuk.plugins.kesoid.Wpt;

/** Úpravy cest z nabídek a kliknutí v mapě: co se stane s vybranou cestou, pozicí a zvýrazněnými waypointy. */
public class CestyModelUpravyTest {

	private static final Mou A = new Wgs(50.00, 14.00).toMou();
	private static final Mou B = new Wgs(50.01, 14.001).toMou();
	private static final Mou C = new Wgs(50.011, 14.02).toMou();
	private static final Mou D = new Wgs(50.00, 14.021).toMou();

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private final MyPreferences pref = MyPreferences.current().node("test-cesty-upravy");
	private final List<Event0<?>> udalosti = new ArrayList<>();
	private final CestyModel model = new CestyModel() {
		@Override
		protected MyPreferences currPrefe() {
			return pref;
		}
	};
	private final PoziceModel pozice = new PoziceModel() {
		@Override
		public void fire(final Event0<?> udalost) {
			if (udalost instanceof PoziceSeMaMenitEvent) {
				model.onEvent((PoziceSeMaMenitEvent) udalost);
			}
		}
	};

	@Before
	public void setUp() {
		model.inject((EventFirer) udalosti::add);
		model.inject(pozice);
		model.inject(new CestyZperzistentnovac());
	}

	@After
	public void uklid() throws Exception {
		pref.removeNode();
	}

	private Cesta cesta(final Mouable... body) {
		model.setCurta(null);
		for (final Mouable bod : body) {
			model.pridejBodNaKonec(bod);
		}
		return model.getCurta();
	}

	private static List<Mou> body(final Cesta cesta) {
		final List<Mou> vysledek = new ArrayList<>();
		for (final Bod bod : cesta.getBody()) {
			vysledek.add(bod.getMou());
		}
		return vysledek;
	}

	private static Bod bod(final Cesta cesta, final int index) {
		final Iterator<Bod> it = cesta.getBody().iterator();
		for (int i = 0; i < index; i++) {
			it.next();
		}
		return it.next();
	}

	private static Wpt waypoint(final Mou mou) {
		final Wpt wpt = Mockito.mock(Wpt.class);
		Mockito.when(wpt.getMou()).thenReturn(mou);
		return wpt;
	}

	private int zmen() {
		int n = 0;
		for (final Event0<?> u : udalosti) {
			n += u instanceof CestyChangedEvent ? 1 : 0;
		}
		udalosti.clear();
		return n;
	}

	@Test
	public void prvniBodZaloziJednuCestu() {
		model.addToVylet(A);
		assertEquals(1, model.getDoc().getPocetCest());
		model.addToVylet(B);
		assertEquals("další bod jde do vybrané cesty", 1, model.getDoc().getPocetCest());
		assertEquals(new HashSet<>(Arrays.asList(A, B)), new HashSet<>(body(model.getCurta())));
	}

	@Test
	public void prochazeniBodu() {
		final Cesta cesta = cesta(A, B, C);
		model.bezNaBodVpred();
		assertSame("bez pozice na začátek", cesta.getStart(), pozice.getPoziceq().getPoziceMouable());
		model.bezNaBodVpred();
		assertSame(bod(cesta, 1), pozice.getPoziceq().getPoziceMouable());
		model.bezNaBodVpred();
		model.bezNaBodVpred();
		assertSame("na konci zůstane", cesta.getCil(), pozice.getPoziceq().getPoziceMouable());
		model.bezNaBodVzad();
		assertSame(bod(cesta, 1), pozice.getPoziceq().getPoziceMouable());
		model.bezNaBodVzad();
		model.bezNaBodVzad();
		assertSame("na začátku zůstane", cesta.getStart(), pozice.getPoziceq().getPoziceMouable());
		pozice.setPozice(D);
		model.bezNaBodVzad();
		assertSame("mimo cestu na konec", cesta.getCil(), pozice.getPoziceq().getPoziceMouable());
	}

	/** Na společném místě má přednost konec jedné cesty, od něj se pokračuje. */
	@Test
	public void naSpolecnemMisteMaPrednostKonecCesty() {
		final Cesta prvni = cesta(A, B);
		cesta(B, C);
		pozice.setPozice(B);
		assertSame(prvni.getCil(), pozice.getPoziceq().getPoziceMouable());
	}

	@Test
	public void spojeniCestVPrekryvnemBode() {
		final Cesta prvni = cesta(A, B);
		final Cesta druha = cesta(B, C);
		model.spojCestyVPrekryvnemBode(prvni.getCil());
		assertEquals(Arrays.asList(A, B, C), body(prvni));
		assertEquals(1, model.getDoc().getPocetCest());
		assertNull("vybraná cesta zanikla", model.getCurta());
		assertTrue(druha.isEmpty());

		final Cesta treti = cesta(C, D);
		model.spojCestyVPrekryvnemBode(treti.getStart());
		assertEquals(Arrays.asList(A, B, C, D), body(treti));
		zmen();
		model.spojCestyVPrekryvnemBode(treti.getStart());
		assertEquals("není s čím spojit", 0, zmen());
	}

	@Test
	public void pripojeniCestVybereVyslednou() {
		final Cesta prvni = cesta(C, D);
		final Cesta druha = cesta(A, B);
		model.pripojitCestuPred(prvni, druha);
		assertSame(prvni, model.getCurta());
		assertEquals(Arrays.asList(A, B, C, D), body(prvni));
		final Mou e = new Wgs(49.99, 14.03).toMou();
		final Cesta treti = cesta(e);
		model.pripojitCestuZa(prvni, treti);
		assertSame(prvni, model.getCurta());
		assertEquals(Arrays.asList(A, B, C, D, e), body(prvni));
	}

	/** Smazaný kus cesty odznačí svoje waypointy, zbylé zůstanou zvýrazněné. */
	@Test
	public void odriznutiKusuPrekresliWaypointy() {
		final Wpt zustane = waypoint(A);
		final Wpt zmizi = waypoint(D);
		final Cesta cesta = cesta(zustane, B, C, zmizi);
		assertTrue(model.isOnVylet(zmizi));
		Mockito.clearInvocations(zustane, zmizi);
		model.rozdelCestuVBode(bod(cesta, 1), true);
		assertEquals(Arrays.asList(A, B), body(cesta));
		assertEquals(1, model.getDoc().getPocetCest());
		assertFalse(model.isOnVylet(zmizi));
		assertTrue(model.isOnVylet(zustane));
		assertEquals(1, model.getPocetWaypointuVeVyletu());
		Mockito.verify(zmizi, Mockito.atLeastOnce()).invalidate();
	}

	@Test
	public void rozdeleniVBodeAVUseku() {
		final Cesta cesta = cesta(A, B, C, D);
		model.rozdelCestuVBode(bod(cesta, 1), false);
		assertEquals(2, model.getDoc().getPocetCest());
		assertEquals(Arrays.asList(A, B), body(cesta));
		final Mou stred = new Wgs(50.005, 14.0005).toMou();
		model.rozdelCestuVUseku(cesta.getStart().getUvpred(), stred, false);
		assertEquals(3, model.getDoc().getPocetCest());
		assertEquals(Arrays.asList(A, stred), body(cesta));
		model.rozdelCestuVUseku(cesta.getStart().getUvpred(), B, true);
		assertEquals("odříznutý kus je pryč", 3, model.getDoc().getPocetCest());
		model.getDoc().kontrolaKonzistence();
	}

	@Test
	public void presunBoduOkruhuPosuneZacatekIKonec() {
		final Cesta okruh = cesta(A, B, C, A);
		assertTrue(okruh.isKruh());
		model.presunBod(okruh.getCil(), D);
		assertTrue("okruh zůstane uzavřený", okruh.isKruh());
		assertEquals(Arrays.asList(D, B, C, D), body(okruh));
		final Cesta cesta = cesta(A, B);
		model.presunBod(cesta.getCil(), bod(okruh, 2));
		assertEquals(Arrays.asList(A, C), body(cesta));
		assertSame("ne bod cizí cesty, ale to, na čem leží", C, cesta.getCil().getMouable());
	}

	@Test
	public void vychoziBodOkruhuJdePresunout() {
		final Cesta okruh = cesta(A, B, C, A);
		model.presunoutVyhoziBod(bod(okruh, 1));
		assertTrue(okruh.isKruh());
		assertEquals(Arrays.asList(B, C, A, B), body(okruh));
		assertEquals(1, model.getDoc().getPocetCest());
	}

	@Test
	public void odebraniBoduPodleMista() {
		final Cesta cesta = cesta(A, B, C);
		zmen();
		model.odeberBod(D);
		assertEquals("na místě žádný bod není", 0, zmen());
		model.odeberBod(B);
		assertEquals(Arrays.asList(A, C), body(cesta));
		assertTrue(zmen() > 0);
	}

	@Test
	public void smazaniVybraneCestyZrusiVyber() {
		final Wpt wpt = waypoint(B);
		final Cesta zustane = cesta(A, B);
		final Cesta smazana = cesta(C, wpt);
		Mockito.clearInvocations(wpt);
		model.removeCestu(smazana);
		assertNull(model.getCurta());
		assertSame(zustane, model.getDoc().getPrvniCesta());
		assertEquals(1, model.getDoc().getPocetCest());
		Mockito.verify(wpt).invalidate();
	}

	@Test
	public void zavreniDokumentu() {
		final Wpt wpt = waypoint(B);
		cesta(A, wpt);
		pref.node(FPref.VYLET_node).putBoolean(FPref.JE_OTEVRENY_VYLET_value, true);
		Mockito.clearInvocations(wpt);
		model.zavri();
		assertTrue(model.getDoc().isEmpty());
		assertNull(model.getCurta());
		assertFalse("po startu se zavřený výlet neotevře", pref.node(FPref.VYLET_node).getBoolean(FPref.JE_OTEVRENY_VYLET_value, true));
		Mockito.verify(wpt).invalidate();
	}

	@Test
	public void coJeNaVyletu() {
		final Wpt wpt = waypoint(B);
		final Cesta cesta = cesta(A, wpt);
		assertTrue(model.isOnVylet(wpt));
		assertTrue(model.isOnVylet(cesta.getStart()));
		assertFalse(model.isOnVylet(waypoint(B)));
		assertFalse("pouhé souřadnice", model.isOnVylet(B));
		assertFalse(model.isOnVylet(null));
	}

	@Test
	public void typNovychUsekuSeUlozi() {
		assertEquals(TypUseku.PO_CESTE, model.getTypNovychUseku());
		model.setTypNovychUseku(TypUseku.ROVNE);
		assertEquals(TypUseku.ROVNE, model.getTypNovychUseku());
		assertEquals(TypUseku.ROVNE, cesta(A, B).getStart().getUvpred().getTyp());
		assertThrows(IllegalArgumentException.class, () -> model.setTypNovychUseku(TypUseku.VZDUSNY));
	}

	/** Uložit jako a Uložit kopii nenabídnou jméno souboru, který už existuje. */
	@Test
	public void nabizenySouborJesteNeexistuje() throws Exception {
		final File soubor = tmp.newFile("vylet.gpx");
		cesta(A, B);
		model.uloz(soubor, model.getDoc(), true);
		assertEquals(new File(tmp.getRoot(), "vylet (1).gpx"), model.getImplicitniVyletSaveAsNovyFile());
		assertTrue(new File(tmp.getRoot(), "vylet (1).gpx").createNewFile());
		assertEquals(new File(tmp.getRoot(), "vylet (2).gpx"), model.getImplicitniVyletSaveAsNovyFile());
		assertEquals(new File(tmp.getRoot(), "Kopie vylet.gpx"), model.getImplicitniVyletSaveCopyNovyFile());
		assertTrue(new File(tmp.getRoot(), "Kopie vylet.gpx").createNewFile());
		assertEquals(new File(tmp.getRoot(), "Kopie vylet (1).gpx"), model.getImplicitniVyletSaveCopyNovyFile());
		assertEquals(tmp.getRoot(), model.slozkaDialoguCest());
	}

	/** Cizí GPX se bez dotazu nepřepíše, ukládání ale nabídne jeho. */
	@Test
	public void ciziSouborSeNabidneAleNeniVychozi() throws Exception {
		final File cizi = tmp.newFile("cizi.gpx");
		model.getDoc().setOtevrenyZeSouboru(cizi);
		assertEquals(cizi, model.getImplicitniVyletNovyFile());
		assertEquals(new File(tmp.getRoot(), "cizi (1).gpx"), model.getImplicitniVyletSaveAsNovyFile());
		assertEquals(tmp.getRoot(), model.slozkaDialoguCest());
	}

	@Test
	public void otevreniDokumentuHoNastaviJakoVychozi() throws Exception {
		final Wpt stary = waypoint(A);
		cesta(stary, B);
		final File soubor = tmp.newFile("otevreny.gpx");
		assertFalse(model.otevreVyletPriStartu());
		final Doc doc = new Doc();
		doc.setFile(soubor);
		doc.xadd(Cesta.create());
		Mockito.clearInvocations(stary);
		model.prevezmiNoveOtevrenyDokument(doc);
		assertSame(doc, model.getDoc());
		assertFalse(doc.isChanged());
		assertNull(model.getCurta());
		Mockito.verify(stary).invalidate();
		assertTrue(model.otevreVyletPriStartu());
		assertTrue(soubor.delete());
		assertFalse("smazaný soubor se neotevírá", model.otevreVyletPriStartu());
	}

	/** Bez oznámení by se mapa a panel cesty nepřekreslily. */
	@Test
	public void kazdaUpravaSeOznami() {
		final Mou stred = new Wgs(50.005, 14.0005).toMou();
		final Map<String, Runnable> upravy = new LinkedHashMap<>();
		upravy.put("přidání na konec", () -> model.pridejBodNaKonec(new Wgs(50.02, 14.05).toMou()));
		upravy.put("přidání na místo", () -> model.pridejBodNaMisto(new Wgs(49.98, 14.05).toMou()));
		upravy.put("rozdělení úseku", () -> assertEquals(stred, model.rozdelUsekNaDvaNove(model.getCurta().getStart().getUvpred(), stred).getMou()));
		upravy.put("typ úseku", () -> model.nastavTypUseku(model.getCurta().getStart().getUvpred(), TypUseku.VZDUSNY));
		upravy.put("typ nových úseků", () -> model.setTypNovychUseku(TypUseku.ROVNE));
		upravy.put("spojení vzdušných", () -> model.pospojujVzdusneUseky(model.getCurta()));
		upravy.put("odebrání bodu", () -> assertNotNull(model.removeBod(bod(model.getCurta(), 1))));
		upravy.put("přesun bodu", () -> model.presunBod(model.getCurta().getCil(), new Wgs(50.03, 14.0).toMou()));
		upravy.put("obrácení", () -> model.reverseCestu(model.getCurta()));
		upravy.put("uzavření", () -> model.uzavriCestu(model.getCurta()));
		upravy.put("výchozí bod", () -> model.presunoutVyhoziBod(bod(model.getCurta(), 1)));
		upravy.put("smazání úseku", () -> model.smazatUsekAOtevritNeboRozdelitCestu(model.getCurta().getStart().getUvpred()));
		upravy.put("rozdělení v bodě", () -> model.rozdelCestuVBode(bod(model.getCurta(), 1), false));
		upravy.put("zrušení výběru", () -> model.setCurta(null));
		upravy.put("zavření", model::zavri);
		cesta(A, B, C, D);
		upravy.forEach((nazev, uprava) -> {
			zmen();
			uprava.run();
			assertEquals(nazev, 1, zmen());
			model.getDoc().kontrolaKonzistence();
		});
	}

	@Test
	public void pridavaniBoduSeOznamiJenPriZmene() {
		model.setPridavaniBodu(true);
		model.setPridavaniBodu(true);
		assertEquals(1, udalosti.stream().filter(PridavaniBoduEvent.class::isInstance).count());
		model.setPridavaniBodu(false);
		assertEquals(2, udalosti.stream().filter(PridavaniBoduEvent.class::isInstance).count());
	}
}
