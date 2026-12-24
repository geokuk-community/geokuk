package cz.geokuk.plugins.kesoid.mvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.awt.Dimension;
import java.awt.event.ActionEvent;
import java.awt.image.BufferedImage;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;

import javax.swing.*;

import org.junit.*;
import org.mockito.ArgumentCaptor;

import cz.geokuk.core.coord.*;
import cz.geokuk.core.coordinates.*;
import cz.geokuk.framework.MyPreferences;
import cz.geokuk.plugins.kesoid.*;
import cz.geokuk.plugins.kesoid.genetika.*;
import cz.geokuk.plugins.kesoid.kind.simplewaypoint.SimpleWaypoint;
import cz.geokuk.plugins.kesoid.mapicon.ASada;
import cz.geokuk.plugins.kesoid.mapicon.IkonBag;

/** Akce nad kešoidem na pozici, nad všemi kešemi a nad alelou. */
public class AkceKesoiduTest {

	private static final ActionEvent KLIK = new ActionEvent(AkceKesoiduTest.class, ActionEvent.ACTION_PERFORMED, "");
	private static final Mou PRAHA = new Wgs(50.08, 14.43).toMou();

	private final KesoidModel model = mock(KesoidModel.class);

	private static Wpt wpt(final String jmeno, final double lat, final double lon) {
		final Wpt wpt = new Wpt();
		wpt.setName(jmeno);
		wpt.setNazev(jmeno);
		wpt.setWgs(new Wgs(lat, lon));
		final SimpleWaypoint kesoid = new SimpleWaypoint();
		kesoid.setIdentifier(jmeno);
		kesoid.addWpt(wpt);
		return wpt;
	}

	private static KesBag bag(final Wpt... wpts) {
		final KesBag bag = new KesBag(new Genom());
		Arrays.asList(wpts).forEach(bag::add);
		bag.done();
		return bag;
	}

	/** Událost, kterou vyšle model pozice; null pozici zruší. */
	private static PoziceChangedEvent pozice(final Mouable misto) {
		final AtomicReference<PoziceChangedEvent> udalost = new AtomicReference<>();
		final PoziceModel pozice = new PoziceModel();
		pozice.inject(u -> {
			if (u instanceof PoziceChangedEvent) {
				udalost.set((PoziceChangedEvent) u);
			}
		});
		pozice.setPozice(new Wgs(49, 13).toMou());
		if (misto == null) {
			pozice.clearPozice();
		} else if (misto instanceof Wpt) {
			pozice.setPoziceNaObjekt((Wpt) misto);
		} else {
			pozice.setPozice(misto);
		}
		return udalost.get();
	}

	@Test
	public void bezKesoiduNaPoziciAkceDoGeogetuNejdou() {
		final UrlToClipboardForGeogetAction url = new UrlToClipboardForGeogetAction(null);
		final UrlToListingForGeogetAction listing = new UrlToListingForGeogetAction(null);
		url.inject(model);
		listing.inject(model);
		url.onEvent(pozice(PRAHA));
		listing.onEvent(pozice(PRAHA));
		Assert.assertFalse(url.isEnabled());
		Assert.assertFalse(listing.isEnabled());
		url.actionPerformed(KLIK);
		listing.actionPerformed(KLIK);
		verifyNoInteractions(model);
	}

	@Test
	public void akceDoGeogetuPouzijiKesoidNaPozici() {
		final Wpt wpt = wpt("GC1", 50, 14);
		final UrlToClipboardForGeogetAction url = new UrlToClipboardForGeogetAction(null);
		final UrlToListingForGeogetAction listing = new UrlToListingForGeogetAction(null);
		url.inject(model);
		listing.inject(model);
		url.onEvent(pozice(wpt));
		listing.onEvent(pozice(wpt));
		Assert.assertTrue(url.isEnabled());
		Assert.assertTrue(listing.isEnabled());
		url.actionPerformed(KLIK);
		verify(model).pridejDoSeznamuVGeogetu(wpt.getKesoid());
		listing.actionPerformed(KLIK);
		verify(model).otevriListingVGeogetu(wpt.getKesoid());
		verifyNoMoreInteractions(model);
	}

	/** Položky v místní nabídce kešoidu platí pro něj, i když je pozice na jiném nebo na žádném. */
	@Test
	public void akceSKesoidemNazaviseNaPozici() {
		final Kesoid kesoid = wpt("GC1", 50, 14).getKesoid();
		final PoziceChangedEvent jinde = pozice(wpt("GC2", 51, 15));
		final PoziceChangedEvent nikde = pozice(null);
		final UrlToClipboardForGeogetAction url = new UrlToClipboardForGeogetAction(kesoid);
		final UrlToListingForGeogetAction listing = new UrlToListingForGeogetAction(kesoid);
		final KesoidCodeToClipboard kod = new KesoidCodeToClipboard(kesoid);
		url.inject(model);
		listing.inject(model);
		kod.inject(model);
		url.onEvent(nikde);
		listing.onEvent(nikde);
		kod.onEvent(nikde);
		Assert.assertTrue(url.isEnabled() && listing.isEnabled() && kod.isEnabled());
		url.onEvent(jinde);
		listing.onEvent(jinde);
		kod.onEvent(jinde);
		url.actionPerformed(KLIK);
		listing.actionPerformed(KLIK);
		kod.actionPerformed(KLIK);
		verify(model).pridejDoSeznamuVGeogetu(kesoid);
		verify(model).otevriListingVGeogetu(kesoid);
		verify(model).pridejKodKesoiduDoClipboardu(kesoid);
		verifyNoMoreInteractions(model);
	}

	private static VyrezModel vyrez(final Mou stred) {
		final VyrezModel vyrez = mock(VyrezModel.class);
		when(vyrez.getMoord()).thenReturn(new Coord(12, stred, new Dimension(800, 600), 0));
		return vyrez;
	}

	@Test
	public void bezZobrazenychKesiNejdeZobrazitVsechny() {
		final VyrezModel vyrez = vyrez(PRAHA);
		final ZobrazVsechnyKeseAction akce = new ZobrazVsechnyKeseAction();
		akce.inject(vyrez);
		akce.onEvent(new KeskyVyfiltrovanyEvent(bag(), bag(wpt("GC1", 40, 10))));
		Assert.assertFalse(akce.isEnabled());
		verify(vyrez, never()).zoomTo(any());
	}

	/** Po prvním načtení se mapa přesune, jen když na ní žádná keš není; filtrování potom s mapou nehýbe. */
	@Test
	public void prvniNacteniPresuneMapuJenKdyzNaNiKeseNejsou() {
		final KesBag daleko = bag(wpt("GC1", 40, 10), wpt("GC2", 41, 12));
		final VyrezModel jinde = vyrez(PRAHA);
		final ZobrazVsechnyKeseAction akce = new ZobrazVsechnyKeseAction();
		akce.inject(jinde);
		akce.onEvent(new KeskyVyfiltrovanyEvent(daleko, daleko));
		akce.onEvent(new KeskyVyfiltrovanyEvent(daleko, daleko));
		Assert.assertTrue(akce.isEnabled());
		verify(jinde, times(1)).zoomTo(any());

		final VyrezModel tady = vyrez(new Wgs(40, 10).toMou());
		final ZobrazVsechnyKeseAction druha = new ZobrazVsechnyKeseAction();
		druha.inject(tady);
		druha.onEvent(new KeskyVyfiltrovanyEvent(daleko, daleko));
		verify(tady, never()).zoomTo(any());
	}

	@Test
	public void zobrazitVsechnyMaVseVeVyrezuSOkrajem() {
		final Wpt jz = wpt("GC1", 40, 10);
		final Wpt sv = wpt("GC2", 41, 12);
		final VyrezModel vyrez = vyrez(jz.getMou());
		final ZobrazVsechnyKeseAction akce = new ZobrazVsechnyKeseAction();
		akce.inject(vyrez);
		akce.onEvent(new KeskyVyfiltrovanyEvent(bag(jz, sv), bag(jz, sv, wpt("GC3", 60, 30))));
		akce.actionPerformed(KLIK);
		final ArgumentCaptor<MouRect> obdelnik = ArgumentCaptor.forClass(MouRect.class);
		verify(vyrez).zoomTo(obdelnik.capture());
		final MouRect r = obdelnik.getValue();
		final double sirka = sv.getMou().xx - jz.getMou().xx;
		Assert.assertEquals("jen zobrazené keše, s okrajem", 1.2, r.getMouWidth() / sirka, 0.001);
		Assert.assertTrue(r.getJz().xx < jz.getMou().xx && r.getJz().yy < jz.getMou().yy);
		Assert.assertTrue(r.getSv().xx > sv.getMou().xx && r.getSv().yy > sv.getMou().yy);
	}

	private static IkonBag ikony() {
		return new IkonBag() {
			@Override
			public Icon seekIkon(final Genotyp genotyp) {
				return new ImageIcon(new BufferedImage(20, 20, BufferedImage.TYPE_INT_ARGB));
			}
		};
	}

	@Test
	public void zhasnutiAlelyJiSkryje() {
		final Alela alela = new Genom().symGen.alela("Vyhlídka");
		final ZhasniKeseUrciteAlelyAction akce = new ZhasniKeseUrciteAlelyAction(alela);
		akce.inject(model);
		akce.onEvent(new IkonyNactenyEvent(ikony(), ASada.STANDARD));
		akce.onEvent(new KeskyNactenyEvent(bag()));
		akce.initAfterEventReceiverRegistration();
		Assert.assertEquals(SwitchKesoidUrciteAlelyAction.jmeno(alela, 0), akce.getValue(Action.NAME));
		akce.actionPerformed(KLIK);
		verify(model).filtrujDleAlely(alela.qualName(), false);
	}

	/** Tlačítko alely na toolbaru ukazuje stav filtru a jeho přepnutí filtr změní; změna filtru sama nic nepřepíná. */
	@Test
	public void prepinacAlelySledujeAMeniFiltr() throws Exception {
		final MyPreferences pref = MyPreferences.current().node("test-prepinac-alely");
		try {
			final KesoidModel skutecny = new KesoidModel() {
				@Override
				protected MyPreferences currPrefe() {
					return pref;
				}
			};
			skutecny.inject(udalost -> {});
			final KesoidFilterModel filtr = new KesoidFilterModel();
			filtr.setJmenaNechtenychAlel(QualAlelaNames.EMPTY);
			skutecny.inject(filtr);
			final Alela alela = new Genom().symGen.alela("Vyhlídka");
			final SwitchKesoidUrciteAlelyAction akce = new SwitchKesoidUrciteAlelyAction(alela);
			akce.inject(model);
			final JCheckBox tlacitko = new JCheckBox();
			akce.join(tlacitko);

			akce.onEvent(vyfiltrovano(skutecny));
			Assert.assertTrue("neskrytá alela je zapnutá", tlacitko.isSelected());
			skutecny.filtrujDleAlely(alela.qualName(), false);
			akce.onEvent(vyfiltrovano(skutecny));
			Assert.assertFalse("skrytá alela je vypnutá", tlacitko.isSelected());
			verifyNoInteractions(model);

			tlacitko.setSelected(true);
			verify(model).filtrujDleAlely(alela.qualName(), true);
			tlacitko.setSelected(false);
			verify(model).filtrujDleAlely(alela.qualName(), false);
		} finally {
			pref.removeNode();
		}
	}

	private static KeskyVyfiltrovanyEvent vyfiltrovano(final KesoidModel model) {
		final KeskyVyfiltrovanyEvent udalost = new KeskyVyfiltrovanyEvent(bag(), bag());
		udalost.setModel(model);
		return udalost;
	}
}
