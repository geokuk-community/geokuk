package cz.geokuk.plugins.cesty;

import java.awt.*;
import java.awt.event.InputEvent;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;

import org.junit.*;
import org.mockito.Mockito;

import cz.geokuk.core.coord.*;
import cz.geokuk.core.coordinates.*;
import cz.geokuk.framework.*;
import cz.geokuk.plugins.cesty.data.*;
import cz.geokuk.plugins.kesoid.Wpt;

/** Ovládání cest myší: kreslení, tažení bodů a úseků, spojování cest, výběr cesty a kurzor. */
public class JCestySlideMysTest {

	/** Kreslí se s Ctrl, na macOS s ⌘; s oběma klávesami se kreslí na každém systému. */
	private static final int KRESLENI = InputEvent.CTRL_DOWN_MASK | InputEvent.META_DOWN_MASK;
	private static final int TAZENI = InputEvent.BUTTON1_DOWN_MASK;

	private final Coord soord = new Coord(14, new Wgs(50.0, 14.0).toMou(), new Dimension(600, 400), 0);
	private final MyPreferences pref = MyPreferences.current().node("test-cesty-mys");
	private final PoziceModel pozice = new PoziceModel();
	private final List<Boolean> pridavani = new ArrayList<>();
	private final MySlideListener podnim = Mockito.mock(MySlideListener.class);
	private final Doc doc = new Doc();
	private Mou mys;
	/** Waypoint, na který vrstva kešoidů pod cestami přichytí myš. */
	private Wpt waypoint;

	private final CestyModel model = new CestyModel() {
		@Override
		protected MyPreferences currPrefe() {
			return pref;
		}
	};
	private final JCestySlide slide = new JCestySlide() {
		private static final long serialVersionUID = 1L;

		@Override
		protected MySlideListener chain() {
			return podnim;
		}
	};

	@Before
	public void setUp() {
		Assume.assumeFalse("vlastní kurzory potřebují displej", GraphicsEnvironment.isHeadless());
		pozice.inject((EventFirer) event -> {
			if (event instanceof final PoziceChangedEvent e) {
				slide.onEvent(e);
			}
		});
		model.inject((EventFirer) event -> {
			if (event instanceof final CestyChangedEvent e) {
				slide.onEvent(e);
			} else if (event instanceof final PridavaniBoduEvent e) {
				pridavani.add(e.probihaPridavani);
			}
		});
		model.inject(pozice);
		slide.inject(model);
		slide.inject(pozice);
		slide.setSize(600, 400);
		slide.setSoord(soord);
		Mockito.when(podnim.getUpravenaMys()).thenAnswer(i -> waypoint == null ? mys : waypoint);
		Mockito.when(podnim.getWptPodMysi()).thenAnswer(i -> waypoint);
		Mockito.when(podnim.getMouseCursor(Mockito.anyBoolean())).thenReturn(FKurzory.STANDARDNI_MAPOVY_KRIZ);
	}

	@After
	public void uklid() throws Exception {
		pref.removeNode();
	}

	private Mou misto(final int x, final int y) {
		return soord.transform(new Point(x, y));
	}

	private Cesta cesta(final int... xy) {
		final Updator updator = new Updator();
		final Cesta cesta = Cesta.create();
		updator.xadd(doc, cesta);
		Assert.assertEquals("souřadnice x, y po dvojicích", 0, xy.length % 2);
		for (int i = 0; i + 1 < xy.length; i += 2) {
			updator.pridejNaKonec(cesta, misto(xy[i], xy[i + 1]));
		}
		return cesta;
	}

	private void otevri() {
		model.prevezmiNoveOtevrenyDokument(doc);
	}

	private MouseEvent udalost(final int id, final int x, final int y, final int modifikatory, final int tlacitko) {
		return new MouseEvent(slide, id, 0, modifikatory, x, y, 1, false, tlacitko);
	}

	/** Myš se pohne: nejdřív se oznámí nové souřadnice, pak přijde událost myši. */
	private void presun(final int x, final int y) {
		mys = misto(x, y);
		slide.onEvent(new ZmenaSouradnicMysiEvent(new Point(x, y), mys, mys));
	}

	private void najed(final int x, final int y, final int modifikatory) {
		presun(x, y);
		slide.mouseMoved(udalost(MouseEvent.MOUSE_MOVED, x, y, modifikatory, MouseEvent.NOBUTTON), null);
	}

	private void stiskni(final int x, final int y) {
		najed(x, y, 0);
		slide.mousePressed(udalost(MouseEvent.MOUSE_PRESSED, x, y, TAZENI, MouseEvent.BUTTON1), null);
	}

	private void tahni(final int x, final int y) {
		presun(x, y);
		slide.mouseDragged(udalost(MouseEvent.MOUSE_DRAGGED, x, y, TAZENI, MouseEvent.NOBUTTON), null);
	}

	private void pust(final int x, final int y) {
		slide.mouseReleased(udalost(MouseEvent.MOUSE_RELEASED, x, y, 0, MouseEvent.BUTTON1), null);
	}

	private void klikni(final int x, final int y, final int modifikatory, final int tlacitko) {
		slide.mouseClicked(udalost(MouseEvent.MOUSE_CLICKED, x, y, modifikatory, tlacitko), null);
	}

	private void nakresli(final int x, final int y) {
		najed(x, y, KRESLENI);
		klikni(x, y, KRESLENI, MouseEvent.BUTTON1);
	}

	private List<Cesta> cesty() {
		final List<Cesta> cesty = new ArrayList<>();
		model.getDoc().getCesty().forEach(cesty::add);
		return cesty;
	}

	/** Body cesty v pixelech, zaokrouhlené převodem tam a zpátky. */
	private void overBody(final Cesta cesta, final int... xy) {
		final List<Mou> cekane = new ArrayList<>();
		Assert.assertEquals("souřadnice x, y po dvojicích", 0, xy.length % 2);
		for (int i = 0; i + 1 < xy.length; i += 2) {
			cekane.add(misto(xy[i], xy[i + 1]));
		}
		final List<Mou> skutecne = new ArrayList<>();
		cesta.getBody().forEach(b -> skutecne.add(b.getMou()));
		Assert.assertEquals(cekane, skutecne);
	}

	@Test
	public void klikySKlavesouKresliJednuCestu() {
		najed(100, 100, KRESLENI);
		nakresli(200, 100);
		nakresli(200, 200);
		Assert.assertEquals(1, cesty().size());
		overBody(cesty().get(0), 100, 100, 200, 100, 200, 200);
		najed(300, 200, 0);
		Assert.assertEquals("kreslení se oznámí jen na začátku a na konci", List.of(true, false), bezOpakovani(pridavani));
		Assert.assertFalse(pridavani.get(pridavani.size() - 1));
	}

	private static List<Boolean> bezOpakovani(final List<Boolean> stavy) {
		final List<Boolean> vysledek = new ArrayList<>();
		vysledek.add(stavy.get(0));
		vysledek.add(stavy.get(stavy.size() - 1));
		return vysledek;
	}

	@Test
	public void novaCestaZacinaVPozici() {
		pozice.setPozice(misto(50, 60));
		najed(100, 100, KRESLENI);
		nakresli(200, 100);
		overBody(cesty().get(0), 50, 60, 200, 100);
	}

	@Test
	public void kresleniDoZacatkuJineCestyJiPripoji() {
		cesta(300, 100, 400, 100);
		final Cesta vybrana = cesta(100, 100, 200, 100);
		otevri();
		stiskni(150, 100);
		pust(150, 100);
		Assert.assertSame(vybrana, model.getCurta());
		najed(250, 150, KRESLENI);
		nakresli(302, 101);
		Assert.assertEquals(List.of(vybrana), cesty());
		overBody(vybrana, 100, 100, 200, 100, 300, 100, 400, 100);
	}

	@Test
	public void tazenimSeBodPresune() {
		final Cesta cesta = cesta(100, 100, 200, 100, 300, 100);
		otevri();
		stiskni(201, 101);
		tahni(210, 150);
		tahni(220, 170);
		pust(220, 170);
		overBody(cesta, 100, 100, 220, 170, 300, 100);
		Assert.assertSame(cesta, model.getCurta());
		tahni(230, 180);
		overBody(cesta, 100, 100, 220, 170, 300, 100);
	}

	@Test
	public void bodVracenyNaSpojniciZmizi() {
		final Cesta cesta = cesta(100, 100, 200, 160, 300, 100);
		otevri();
		stiskni(200, 160);
		tahni(200, 120);
		overBody(cesta, 100, 100, 200, 120, 300, 100);
		tahni(200, 102);
		overBody(cesta, 100, 100, 300, 100);
	}

	@Test
	public void bodNaWaypointuNaSpojniciZustane() {
		final Cesta cesta = cesta(100, 100, 200, 160, 300, 100);
		otevri();
		stiskni(200, 160);
		waypoint = Mockito.mock(Wpt.class);
		final Mou mistoWaypointu = misto(200, 101);
		Mockito.when(waypoint.getMou()).thenReturn(mistoWaypointu);
		tahni(203, 103);
		overBody(cesta, 100, 100, 200, 101, 300, 100);
	}

	@Test
	public void tazenimUsekuVznikneBod() {
		final Cesta cesta = cesta(100, 100, 300, 100);
		otevri();
		stiskni(200, 101);
		tahni(200, 104);
		overBody(cesta, 100, 100, 300, 100);
		tahni(200, 150);
		tahni(210, 160);
		pust(210, 160);
		overBody(cesta, 100, 100, 210, 160, 300, 100);
	}

	@Test
	public void koncePritazeneKSobeCestySpoji() {
		final Cesta prvni = cesta(100, 100, 200, 100);
		cesta(300, 100, 400, 100);
		otevri();
		stiskni(200, 100);
		tahni(250, 120);
		tahni(298, 101);
		Assert.assertEquals("spojí se až puštěním", 2, cesty().size());
		pust(298, 101);
		Assert.assertEquals(List.of(prvni), cesty());
		overBody(prvni, 100, 100, 300, 100, 400, 100);
	}

	/** Cesty, které na sebe už navazují, pouhý klik nespojí. */
	@Test
	public void klikNaSpolecnyBodCestyNespoji() {
		cesta(100, 100, 200, 100);
		cesta(200, 100, 300, 100);
		otevri();
		stiskni(200, 100);
		pust(200, 100);
		Assert.assertEquals(2, cesty().size());
	}

	/** Konec dotažený na začátek tam zůstane, i když se ruka ještě pohne. */
	@Test
	public void konecDotazenyNaZacatekZacatekNeposune() {
		final Cesta cesta = cesta(100, 100, 200, 100, 200, 200);
		otevri();
		stiskni(200, 200);
		tahni(150, 150);
		tahni(102, 101);
		tahni(103, 102);
		pust(103, 102);
		overBody(cesta, 100, 100, 200, 100, 100, 100);
		Assert.assertTrue(cesta.isKruh());
	}

	@Test
	public void klikNaBodNastaviPozici() {
		cesta(100, 100, 200, 100);
		otevri();
		najed(201, 101, 0);
		klikni(201, 101, 0, MouseEvent.BUTTON1);
		Assert.assertEquals(misto(200, 100), pozice.getPoziceq().getPoziceMou());
		Mockito.verify(podnim, Mockito.never()).mouseClicked(Mockito.any(), Mockito.any());
		najed(300, 300, 0);
		klikni(300, 300, 0, MouseEvent.BUTTON1);
		Mockito.verify(podnim).mouseClicked(Mockito.any(), Mockito.any());
	}

	@Test
	public void pravyKlikZrusiVyberCesty() {
		final Cesta cesta = cesta(100, 100, 200, 100);
		otevri();
		stiskni(150, 100);
		pust(150, 100);
		Assert.assertSame(cesta, model.getCurta());
		klikni(150, 100, 0, MouseEvent.BUTTON3);
		Assert.assertNull(model.getCurta());
		Assert.assertEquals(1, cesty().size());
	}

	@Test
	public void kurzorRikaCoMysUdela() {
		cesta(100, 100, 200, 100);
		otevri();
		najed(400, 300, 0);
		Assert.assertSame(FKurzory.STANDARDNI_MAPOVY_KRIZ, slide.getMouseCursor(false));
		najed(150, 101, 0);
		Assert.assertSame(FKurzory.BLIZKO_BOUSKU_NORMAL, slide.getMouseCursor(false));
		Assert.assertSame(FKurzory.BLIZKO_BOUSKU_DRAGOVANI, slide.getMouseCursor(true));
		stiskni(200, 100);
		tahni(103, 101);
		Assert.assertSame("nad druhým koncem", FKurzory.NAD_WAYPOINTEM_DRAGOVANI_BODU, slide.getMouseCursor(true));
		pust(103, 101);
		najed(400, 300, KRESLENI);
		najed(410, 300, KRESLENI);
		Assert.assertSame(FKurzory.PRIDAVANI_BODU, slide.getMouseCursor(false));
	}

	@Test
	public void mimoCestuTahneMapu() {
		cesta(100, 100, 200, 100);
		otevri();
		stiskni(400, 300);
		tahni(410, 310);
		Mockito.verify(podnim).mouseDragged(Mockito.any(), Mockito.any());
	}
}
