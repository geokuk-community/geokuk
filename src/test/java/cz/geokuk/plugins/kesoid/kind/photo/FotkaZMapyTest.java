package cz.geokuk.plugins.kesoid.kind.photo;

import static com.google.common.truth.Truth.assertThat;
import static cz.geokuk.plugins.kesoid.kind.photo.FotkyUNalezuTest.naEdt;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.awt.GraphicsEnvironment;
import java.awt.image.BufferedImage;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

import org.junit.Assume;
import org.junit.Test;

import cz.geokuk.core.coordinates.Wgs;
import cz.geokuk.plugins.kesoid.KesBag;
import cz.geokuk.plugins.kesoid.Wpt;
import cz.geokuk.plugins.kesoid.importek.KatalogFotek;
import cz.geokuk.plugins.kesoid.importek.KatalogFotek.CasoveOkno;
import cz.geokuk.plugins.kesoid.importek.KatalogFotek.FotkaVKatalogu;
import cz.geokuk.plugins.kesoid.kind.kes.Kes;
import cz.geokuk.plugins.kesoid.mvc.KeskyNactenyEvent;

/** Fotka z mapy: zúžení a osa kolem jejího času, fotky kolem ní z indexu, okénko v mřížce a otevření z mapy a z detailu. */
public class FotkaZMapyTest {

	private static final ZoneId PRAHA = ZoneId.of("Europe/Prague");
	private static final LocalDateTime FOTKA = LocalDateTime.of(2026, 6, 1, 12, 30);

	private static Photo photo(final String exif) {
		final Photo fotka = new Photo();
		fotka.setIdentifier("/f/IMG_0001.jpg");
		fotka.setPorizeno(exif);
		final Wpt wpt = new Wpt();
		wpt.setName("IMG_0001.jpg");
		wpt.setNazev("IMG_0001.jpg");
		wpt.setWgs(new Wgs(49.5, 16.25));
		fotka.addWpt(wpt);
		return fotka;
	}

	private static FotkaVKatalogu vIndexu(final String jmeno, final LocalDateTime cas) {
		return new FotkaVKatalogu("/f/" + jmeno, new Wgs(49.6, 16.3), cas, null, 0, null);
	}

	private static List<Kes> kese() {
		return List.of(ZuzeniFotekTest.tradicni("GC1A", "2026-06-01T11:40"), ZuzeniFotekTest.tradicni("GC1B", "2026-06-01T13:10"));
	}

	private static PoradiNalezu poradi() {
		return new PoradiNalezu(List.copyOf(kese()), NastaveniFotekKNalezu.VYCHOZI, PRAHA);
	}

	/** Volby kolem fotky, výchozí do sousedních nálezů, na ose fotka a všechny nálezy rozsahu bez nálezu okénka. */
	@Test
	public void zuzeniKolemFotky() {
		final ZuzeniFotek z = ZuzeniFotek.kolemFotky(FOTKA, poradi(), NastaveniFotekKNalezu.VYCHOZI);
		assertThat(z.volby().stream().map(ZuzeniFotek.Volba::nazev).toList()).containsExactly("Do sousedních nálezů", "±30 min", "±1 h", "±2 h", "Celý den").inOrder();
		assertThat(z.volby().get(0).okno()).isEqualTo(new CasoveOkno(LocalDateTime.of(2026, 6, 1, 11, 40), LocalDateTime.of(2026, 6, 1, 13, 10)));
		assertThat(z.volby().get(3).okno()).isEqualTo(z.osa().rozsah());
		assertThat(z.volby().get(4).celyDen()).isTrue();
		assertThat(z.osa().nalez()).isNull();
		assertThat(z.osa().fotka()).isEqualTo(FOTKA);
		assertThat(z.osa().stred()).isEqualTo(FOTKA);
		assertThat(z.osa().rozsah()).isEqualTo(CasoveOkno.kolemCasu(FOTKA, java.time.Duration.ofHours(2)));
		assertThat(z.osa().sousede().stream().map(ZuzeniFotek.Znacka::kod).toList()).containsExactly("GC1A", "GC1B").inOrder();
		assertThat(z.osaDne().rozsah()).isEqualTo(new CasoveOkno(LocalDateTime.of(2026, 6, 1, 0, 0), LocalDateTime.of(2026, 6, 2, 0, 0)));
		assertThat(z.osaDne().fotka()).isEqualTo(FOTKA);
		// Bez nálezu za fotkou končí výchozí volba s intervalem z nastavení.
		final ZuzeniFotek odpoledne = ZuzeniFotek.kolemFotky(LocalDateTime.of(2026, 6, 1, 15, 0), poradi(), NastaveniFotekKNalezu.VYCHOZI);
		assertThat(odpoledne.volby().get(0).okno()).isEqualTo(new CasoveOkno(LocalDateTime.of(2026, 6, 1, 13, 10), odpoledne.osa().rozsah().doCasu()));
		assertThat(ZuzeniFotek.kolemFotky(null, poradi(), NastaveniFotekKNalezu.VYCHOZI)).isEqualTo(ZuzeniFotek.ZADNE);
	}

	/** Do sousedních nálezů začíná nálezem v čase fotky nebo před ní a končí prvním nálezem po ní; osa Celého dne má nálezy celého dne. */
	@Test
	public void sousedniNalezyACelyDen() {
		final List<Kes> kese = List.of(ZuzeniFotekTest.tradicni("GC1A", "2026-06-01T11:40"), ZuzeniFotekTest.tradicni("GC1B", "2026-06-01T12:30"),
				ZuzeniFotekTest.tradicni("GC1C", "2026-06-01T13:10"), ZuzeniFotekTest.tradicni("GC1D", "2026-06-01T14:00"), ZuzeniFotekTest.tradicni("GC1E", "2026-06-01T17:00"),
				ZuzeniFotekTest.tradicni("GC1F", "2026-06-01T07:00"));
		final ZuzeniFotek z = ZuzeniFotek.kolemFotky(FOTKA, new PoradiNalezu(List.copyOf(kese), NastaveniFotekKNalezu.VYCHOZI, PRAHA), NastaveniFotekKNalezu.VYCHOZI);
		assertThat(z.volby().get(0).okno()).isEqualTo(new CasoveOkno(FOTKA, LocalDateTime.of(2026, 6, 1, 13, 10)));
		assertThat(z.osa().sousede().stream().map(ZuzeniFotek.Znacka::kod).toList()).containsExactly("GC1A", "GC1B", "GC1C", "GC1D").inOrder();
		assertThat(z.osaDne().sousede().stream().map(ZuzeniFotek.Znacka::kod).toList()).containsExactly("GC1F", "GC1A", "GC1B", "GC1C", "GC1D", "GC1E").inOrder();
	}

	/** Fotky kolem fotky z indexu podle času; fotka z mapy v nich je i tehdy, když v indexu ještě není. */
	@Test
	public void fotkyKolemFotky() {
		final KatalogFotek katalog = mock(KatalogFotek.class);
		final FotkaVKatalogu rano = vIndexu("rano.jpg", LocalDateTime.of(2026, 6, 1, 11, 0));
		final FotkaVKatalogu sama = vIndexu("IMG_0001.jpg", FOTKA);
		final FotkaVKatalogu pozdeji = vIndexu("pozdeji.jpg", LocalDateTime.of(2026, 6, 1, 13, 0));
		when(katalog.vCase(any())).thenReturn(List.of(rano, sama, pozdeji));
		final FotkyUNalezu.KolemFotky k = FotkyUNalezu.kolemFotky(FotkyUNalezu.fotkaZMapy(photo("2026:06:01 12:30:00")), poradi(), katalog, NastaveniFotekKNalezu.VYCHOZI);
		assertThat(k.fotka()).isSameAs(sama);
		assertThat(k.vsechny()).containsExactly(rano, sama, pozdeji).inOrder();
		assertThat(k.vychozi()).containsExactly(sama, pozdeji).inOrder();
		assertThat(k.fotkyDne()).containsExactly(rano, sama, pozdeji).inOrder();
		// Fotka, která v indexu není.
		when(katalog.vCase(any())).thenReturn(List.of(rano, pozdeji));
		final FotkyUNalezu.KolemFotky bez = FotkyUNalezu.kolemFotky(FotkyUNalezu.fotkaZMapy(photo("2026:06:01 12:30:00")), poradi(), katalog, NastaveniFotekKNalezu.VYCHOZI);
		assertThat(bez.vsechny().stream().map(FotkaVKatalogu::cesta).toList()).containsExactly("/f/rano.jpg", "/f/IMG_0001.jpg", "/f/pozdeji.jpg").inOrder();
		assertThat(bez.fotka().poloha()).isEqualTo(new Wgs(49.5, 16.25));
		// Fotka bez času jen sama, bez zúžení.
		final FotkyUNalezu.KolemFotky bezCasu = FotkyUNalezu.kolemFotky(FotkyUNalezu.fotkaZMapy(photo(null)), poradi(), katalog, NastaveniFotekKNalezu.VYCHOZI);
		assertThat(bezCasu.vychozi()).containsExactly(bezCasu.fotka());
		assertThat(bezCasu.zuzeni()).isEqualTo(ZuzeniFotek.ZADNE);
	}

	/** Otevření fotky hledá na pozadí a okénko otevře na vlákně Swingu. */
	@Test
	public void otevriFotku() throws Exception {
		final KatalogFotek katalog = mock(KatalogFotek.class);
		when(katalog.vCase(any())).thenReturn(List.of(vIndexu("IMG_0001.jpg", FOTKA)));
		final FotkyUNalezu fotky = new FotkyUNalezu(new NahledyFotek());
		fotky.katalog = katalog;
		fotky.pasmo = PRAHA;
		final List<Runnable> naPozadi = new ArrayList<>();
		fotky.naPozadi = naPozadi::add;
		final List<String> otevrene = new ArrayList<>();
		fotky.otevreniKolemFotky = (f, k) -> otevrene.add(f.getIdentifier() + ":" + k.vychozi().size() + ":" + javax.swing.SwingUtilities.isEventDispatchThread());
		final Photo photo = photo("2026:06:01 12:30:00");
		naEdt(() -> fotky.otevriFotku(photo));
		assertThat(otevrene).isEmpty();
		naPozadi.forEach(Runnable::run);
		naEdt(() -> {});
		assertThat(otevrene).containsExactly("/f/IMG_0001.jpg:1:true");
	}

	/** Dvojklik na bod fotky a Enter otevřou fotku; jiný kešoid vlastní otevření nemá. */
	@Test
	public void otevreniZPluginu() throws Exception {
		final PhotoPlugin plugin = new PhotoPlugin();
		final Photo photo = photo("2026:06:01 12:30:00");
		assertThat(plugin.otevreni(photo.getMainWpt())).isNotNull();
		assertThat(plugin.otevreni(kese().get(0).getMainWpt())).isNull();
	}

	/** Tlačítko Otevřít v detailu fotky otevře vybranou fotku. */
	@Test
	public void otevritVDetailu() throws Exception {
		final List<Photo> otevrene = new ArrayList<>();
		final Photo photo = photo("2026:06:01 12:30:00");
		naEdt(() -> {
			final JPhotoDetail detail = new JPhotoDetail(new NahledyFotek(), otevrene::add);
			detail.otevrit().doClick();
			assertThat(otevrene).isEmpty();
			detail.napln(photo.getMainWpt());
			detail.otevrit().doClick();
			assertThat(otevrene).containsExactly(photo);
		});
	}

	/** Čas vůči fotce z mapy. */
	@Test
	public void casVuciFotce() {
		final CasVuciNalezu vuci = new CasVuciNalezu(FOTKA, null, OknoFotekNalezu.FOTKY_Z_MAPY);
		assertThat(vuci.popis(FOTKA)).isEqualTo("v čase fotky z mapy");
		assertThat(vuci.popis(FOTKA.minusMinutes(25))).isEqualTo("−25 min od fotky z mapy");
		assertThat(new CasVuciNalezu(FOTKA, null).popis(FOTKA.plusHours(1))).isEqualTo("+1 h od nálezu");
	}

	/** Osa kolem fotky: bez nálezu okénka, nálezy dne jako sousední, nakreslí se. */
	@Test
	public void osaKolemFotky() throws Exception {
		naEdt(() -> {
			final JOsaNalezu osa = new JOsaNalezu(f -> {});
			osa.nastav(ZuzeniFotek.kolemFotky(FOTKA, poradi(), NastaveniFotekKNalezu.VYCHOZI).osa(), List.of(vIndexu("a.jpg", FOTKA)));
			osa.setFont(new java.awt.Font(java.awt.Font.SANS_SERIF, java.awt.Font.PLAIN, 12));
			osa.setSize(480, 10);
			osa.setSize(480, osa.getPreferredSize().height);
			assertThat(osa.rozvrzeni(osa.getFontMetrics(osa.getFont().deriveFont(10f)), 480).nadOsou().stream().map(p -> p.znacka().kod()).toList()).containsExactly("GC1A", "GC1B");
			final BufferedImage obr = new BufferedImage(480, osa.getHeight(), BufferedImage.TYPE_INT_ARGB);
			final java.awt.Graphics2D g = obr.createGraphics();
			osa.paint(g);
			g.dispose();
			// Oranžová čárka fotky z mapy.
			assertThat(obr.getRGB(osa.x(FOTKA), JOsaNalezuTest.osaY(osa) - 10)).isEqualTo(new java.awt.Color(230, 126, 34).getRGB());
		});
	}

	/** Fotka z mapy otevřená po nálezu: odznak už nezvýrazňuje fotky keše a pozdě došlé rozšíření nálezu okénko nepřepíše. */
	@Test
	public void fotkaPoNalezu() throws Exception {
		Assume.assumeFalse("bez displeje", GraphicsEnvironment.isHeadless());
		final KatalogFotek katalog = mock(KatalogFotek.class);
		when(katalog.kNalezu(any(), any(), org.mockito.ArgumentMatchers.anyDouble(), any())).thenReturn(FotkyUNalezuTest.seznam(3));
		when(katalog.vCase(any())).thenReturn(List.of(vIndexu("IMG_0001.jpg", FOTKA), vIndexu("pozdeji.jpg", LocalDateTime.of(2026, 6, 1, 13, 0))));
		final FotkyUNalezu fotky = new FotkyUNalezu(new NahledyFotek());
		fotky.katalog = katalog;
		fotky.pasmo = PRAHA;
		final List<Runnable> naPozadi = new ArrayList<>();
		fotky.naPozadi = naPozadi::add;
		final cz.geokuk.plugins.kesoid.OdznakKesoiduModel odznak = mock(cz.geokuk.plugins.kesoid.OdznakKesoiduModel.class);
		fotky.inject(odznak);
		final KesBag bag = mock(KesBag.class);
		final List<Kes> kese = kese();
		when(bag.getKesoidy()).thenReturn(List.copyOf(kese));
		when(bag.getNedocteneZdrojeFotek()).thenReturn(List.of());
		try {
			naEdt(() -> fotky.onEvent(new KeskyNactenyEvent(bag)));
			naEdt(() -> fotky.otevriOkno(kese.get(1)));
			naPozadi.remove(0).run();
			naEdt(() -> {});
			// Okénko nálezu je otevřené, jeho rozšíření ještě nedošlo.
			assertThat(naPozadi).hasSize(1);
			final Runnable rozsireniNalezu = naPozadi.remove(0);
			naEdt(() -> fotky.otevriFotku(photo("2026:06:01 12:30:00")));
			assertThat(naPozadi).hasSize(1);
			naPozadi.remove(0).run();
			naEdt(() -> {});
			// Výběr jiné fotky v okénku fotky z mapy odznak nezvýrazní.
			org.mockito.Mockito.clearInvocations(odznak);
			naEdt(() -> fotky.okno().prohlizec().vyberFotku(fotky.okno().zuzeni().osa().fotkaU(fotky.okno().zuzeni().osa().x(LocalDateTime.of(2026, 6, 1, 13, 0)))));
			org.mockito.Mockito.verify(odznak).zvyrazni(null);
			org.mockito.Mockito.verify(odznak, org.mockito.Mockito.never()).zvyrazni(org.mockito.ArgumentMatchers.notNull());
			rozsireniNalezu.run();
			naEdt(() -> {});
			naEdt(() -> {
				assertThat(fotky.okno().zuzeni().fotkaZMapy()).isEqualTo(FOTKA);
				assertThat(fotky.okno().getTitle()).startsWith("Fotky kolem ");
			});
		} finally {
			naEdt(() -> {
				if (fotky.okno() != null) {
					fotky.okno().dispose();
				}
			});
		}
	}

	/** Okénko kolem fotky z mapy: mřížka vždy, titulek s časem a jménem, zúžení kolem fotky, karta nálezu s časem vůči fotce a Fotkami této keše. */
	@Test
	public void oknoKolemFotky() throws Exception {
		Assume.assumeFalse("bez displeje", GraphicsEnvironment.isHeadless());
		final KatalogFotek katalog = mock(KatalogFotek.class);
		final FotkaVKatalogu sama = vIndexu("IMG_0001.jpg", FOTKA);
		final FotkaVKatalogu pozdeji = vIndexu("pozdeji.jpg", LocalDateTime.of(2026, 6, 1, 13, 0));
		when(katalog.vCase(any())).thenReturn(List.of(vIndexu("rano.jpg", LocalDateTime.of(2026, 6, 1, 11, 0)), vIndexu("pred.jpg", LocalDateTime.of(2026, 6, 1, 12, 0)), sama, pozdeji));
		final FotkyUNalezu fotky = new FotkyUNalezu(new NahledyFotek());
		fotky.katalog = katalog;
		fotky.pasmo = PRAHA;
		fotky.naPozadi = Runnable::run;
		final KesBag bag = mock(KesBag.class);
		when(bag.getKesoidy()).thenReturn(List.copyOf(kese()));
		when(bag.getNedocteneZdrojeFotek()).thenReturn(List.of());
		try {
			naEdt(() -> fotky.onEvent(new KeskyNactenyEvent(bag)));
			naEdt(() -> fotky.otevriFotku(photo("2026:06:01 12:30:00")));
			naEdt(() -> {});
			naEdt(() -> {
				final OknoFotekNalezu okno = fotky.okno();
				assertThat(okno.isVisible()).isTrue();
				assertThat(okno.getTitle()).isEqualTo("Fotky kolem 1. 6. 2026 12:30: IMG_0001.jpg (3 fotky)");
				assertThat(okno.prohlizec().vMrizce()).isTrue();
				assertThat(okno.popisFotky()).startsWith("2 / 3: IMG_0001.jpg, 1. 6. 2026 12:30 · v čase fotky z mapy");
				final JZuzeniFotek lista = okno.zuzeni();
				assertThat(lista.isVisible()).isTrue();
				assertThat(lista.nazvyVoleb().get(0)).isEqualTo("Do sousedních nálezů");
				assertThat(lista.fotkaZMapy()).isEqualTo(FOTKA);
				assertThat(lista.nalez()).isNull();
				final ZuzeniFotek.Znacka gc1b = lista.osa().rozvrzeni(lista.osa().getFontMetrics(lista.osa().getFont()), 480).nadOsou().stream()
						.map(JOsaNalezu.Popisek::znacka).filter(z -> z.kod().equals("GC1B")).findFirst().orElseThrow();
				final List<JKartaKese> karty = okno.karty(gc1b, () -> {});
				assertThat(karty).hasSize(1);
				assertThat(karty.get(0).text()).contains("(+40 min od fotky z mapy)");
				assertThat(karty.get(0).maFotky()).isTrue();
			});
		} finally {
			naEdt(() -> {
				if (fotky.okno() != null) {
					fotky.okno().dispose();
				}
			});
		}
	}
}
