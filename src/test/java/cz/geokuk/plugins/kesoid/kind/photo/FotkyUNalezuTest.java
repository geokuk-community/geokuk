package cz.geokuk.plugins.kesoid.kind.photo;

import static com.google.common.truth.Truth.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.io.File;
import java.lang.reflect.InvocationTargetException;
import java.time.*;
import java.util.ArrayList;
import java.util.List;

import javax.swing.SwingUtilities;

import org.junit.*;

import cz.geokuk.core.coord.PoziceModel;
import cz.geokuk.core.coord.VyrezModel;
import cz.geokuk.core.coordinates.Wgs;
import cz.geokuk.plugins.kesoid.EKesVztah;
import cz.geokuk.plugins.kesoid.KesBag;
import cz.geokuk.plugins.kesoid.Kesoid;
import cz.geokuk.plugins.kesoid.OdznakKesoiduModel;
import cz.geokuk.plugins.kesoid.Wpt;
import cz.geokuk.plugins.kesoid.ZvyrazneniNaMape;
import cz.geokuk.plugins.kesoid.genetika.Genom;
import cz.geokuk.plugins.kesoid.importek.KatalogFotek;
import cz.geokuk.plugins.kesoid.importek.KatalogFotek.CasoveOkno;
import cz.geokuk.plugins.kesoid.importek.KatalogFotek.FotkaVKatalogu;
import cz.geokuk.plugins.kesoid.importek.ZdrojFotek;
import cz.geokuk.plugins.kesoid.kind.kes.Kes;
import cz.geokuk.plugins.kesoid.mvc.KeskyNactenyEvent;
import cz.geokuk.plugins.kesoid.mvc.KesoidUmisteniSouboru;
import cz.geokuk.plugins.kesoid.mvc.KesoidUmisteniSouboruChangedEvent;
import cz.geokuk.util.file.Filex;

/** Řádek fotek z nálezu v detailu keše: hledá jen pro nalezenou keš, jednou na keš, podle nastavení, a klik otevře okénko. */
public class FotkyUNalezuTest {

	private static final ZoneId PRAHA = ZoneId.of("Europe/Prague");
	private static final CasoveOkno CERVEN = CasoveOkno.kolemDne(LocalDate.of(2026, 6, 1), 1);

	private KatalogFotek katalog;
	private FotkyUNalezu fotky;
	private final List<String> otevrena = new ArrayList<>();

	@Before
	public void setUp() {
		katalog = mock(KatalogFotek.class);
		fotky = new FotkyUNalezu(new NahledyFotek());
		fotky.katalog = katalog;
		fotky.pasmo = PRAHA;
		fotky.naPozadi = Runnable::run;
		fotky.otevreniOkna = (kes, seznam, index) -> otevrena.add(kes.getIdentifier() + ":" + seznam.size() + ":" + index);
	}

	/** Karta keše z osy: Fotky této keše otevře okénko s jejími fotkami, Ukázat na mapě vystředí mapu na keš, počet fotek z hledání. */
	@Test
	public void akceKartyKese() throws Exception {
		final Kes a = PravidloNalezuTest.kes("Traditional Cache", EKesVztah.FOUND, "2026-06-01T10:00", null);
		final PoziceModel pozice = mock(PoziceModel.class);
		final VyrezModel vyrez = mock(VyrezModel.class);
		fotky.inject(pozice);
		fotky.inject(vyrez);
		when(katalog.kNalezu(any(Wgs.class), any(), anyDouble(), any())).thenReturn(seznam(3));
		final JKartaKese.Akce akce = fotky.akceKarty();
		akce.naMape(a);
		verify(pozice).setPoziceNaObjekt(a.getMainWpt());
		verify(vyrez).vystredovatNaPozici();
		final int[] pocet = { -1 };
		akce.pocetFotek(a, n -> pocet[0] = n);
		naEdt(() -> {});
		assertThat(pocet[0]).isEqualTo(3);
		akce.fotky(a);
		naEdt(() -> {});
		assertThat(otevrena).containsExactly("GC1:3:0");
	}

	/** Detail i okénko hledají ve stejném okně jako odznak: končí u předchozího a dalšího nálezu z posledního načtení. */
	@Test
	public void oknoKonciUSousednichNalezu() throws Exception {
		final Kes a = PravidloNalezuTest.kes("Traditional Cache", EKesVztah.FOUND, "2026-06-01T10:00", null);
		final Kes b = PravidloNalezuTest.kes("Traditional Cache", EKesVztah.FOUND, "2026-06-01T11:00", null);
		final KesBag bag = mock(KesBag.class);
		when(bag.getKesoidy()).thenReturn(List.of(a, b));
		when(bag.getNedocteneZdrojeFotek()).thenReturn(List.of());
		final CasoveOkno oriznute = new CasoveOkno(LocalDateTime.of(2026, 6, 1, 10, 0), LocalDateTime.of(2026, 6, 1, 13, 0, 1));
		when(katalog.kNalezu(any(Wgs.class), eq(oriznute), eq(500.0), eq(oriznute))).thenReturn(seznam(2));

		naEdt(() -> fotky.onEvent(new KeskyNactenyEvent(bag)));
		naEdt(() -> fotky.napln(b.getMainWpt()));
		naEdt(() -> {});
		assertThat(fotky.panel().nadpis()).isEqualTo("Fotky z nálezu (2)…");
	}

	/** Okénko dostane fotky celého intervalu a zúžení; u eventu jen nalezené fotky bez zúžení. */
	@Test
	public void rozsireniProZuzeni() {
		final Kes a = PravidloNalezuTest.kes("Traditional Cache", EKesVztah.FOUND, "2026-06-01T10:00", null);
		final Kes b = PravidloNalezuTest.kes("Traditional Cache", EKesVztah.FOUND, "2026-06-01T11:00", null);
		final PoradiNalezu poradi = new PoradiNalezu(List.of(a, b), NastaveniFotekKNalezu.VYCHOZI, PRAHA);
		final PravidloNalezu cele = PravidloNalezu.pro(b, PRAHA, NastaveniFotekKNalezu.VYCHOZI);
		when(katalog.kNalezu(any(Wgs.class), eq(cele.okno()), anyDouble(), eq(cele.oknoBezPolohy()))).thenReturn(seznam(6));
		final FotkyUNalezu.Rozsireni r = FotkyUNalezu.rozsireni(b, seznam(2), poradi, katalog, NastaveniFotekKNalezu.VYCHOZI, PRAHA);
		assertThat(r.vsechny()).isEqualTo(seznam(6));
		assertThat(r.zuzeni().volby()).hasSize(5);
		// Celý den: všechny fotky dne bez ohledu na vzdálenost od keše.
		when(katalog.vCase(new CasoveOkno(LocalDateTime.of(2026, 6, 1, 0, 0), LocalDateTime.of(2026, 6, 2, 0, 0)))).thenReturn(seznam(9));
		assertThat(FotkyUNalezu.rozsireni(b, seznam(2), poradi, katalog, NastaveniFotekKNalezu.VYCHOZI, PRAHA).fotkyDne()).isEqualTo(seznam(9));

		// Fotka mimo nalezené, kterou má i sousední nález, má v „Celé“ řádek „Také u“.
		when(katalog.kNalezu(any(Wgs.class), eq(poradi.pravidlo(a).okno()), anyDouble(), any())).thenReturn(List.of(seznam(6).get(5)));
		assertThat(FotkyUNalezu.rozsireni(b, seznam(2), poradi, katalog, NastaveniFotekKNalezu.VYCHOZI, PRAHA).takeU()).containsKey(seznam(6).get(5).cesta());

		final Kes event = PravidloNalezuTest.kes("Event Cache", EKesVztah.FOUND, "2026-06-01T10:30", "2026-06-01");
		final FotkyUNalezu.Rozsireni e = FotkyUNalezu.rozsireni(event, seznam(2), poradi, katalog, NastaveniFotekKNalezu.VYCHOZI, PRAHA);
		assertThat(e.vsechny()).isEqualTo(seznam(2));
		assertThat(e.fotkyDne()).isEmpty();
		assertThat(e.zuzeni()).isEqualTo(ZuzeniFotek.ZADNE);
	}

	/** Po novém načtení keší (nové objekty) se pořadí nálezů spočítá znovu, okno skončí u nového sousedního nálezu. */
	@Test
	public void poradiPoNovemNacteni() throws Exception {
		final Kes b1 = PravidloNalezuTest.kes("Traditional Cache", EKesVztah.FOUND, "2026-06-01T11:00", null);
		final KesBag prvni = mock(KesBag.class);
		when(prvni.getKesoidy()).thenReturn(List.of(b1));
		when(prvni.getNedocteneZdrojeFotek()).thenReturn(List.of());
		final Kes a2 = PravidloNalezuTest.kes("Traditional Cache", EKesVztah.FOUND, "2026-06-01T10:00", null);
		final Kes b2 = PravidloNalezuTest.kes("Traditional Cache", EKesVztah.FOUND, "2026-06-01T11:00", null);
		final KesBag druhy = mock(KesBag.class);
		when(druhy.getKesoidy()).thenReturn(List.of(a2, b2));
		when(druhy.getNedocteneZdrojeFotek()).thenReturn(List.of());
		final List<CasoveOkno> okna = new ArrayList<>();
		when(katalog.kNalezu(any(Wgs.class), any(), anyDouble(), any())).thenAnswer(i -> {
			okna.add(i.getArgument(1));
			return seznam(1);
		});

		naEdt(() -> fotky.onEvent(new KeskyNactenyEvent(prvni)));
		naEdt(() -> fotky.hledej(b1, f -> {}));
		naEdt(() -> fotky.onEvent(new KeskyNactenyEvent(druhy)));
		naEdt(() -> fotky.hledej(b2, f -> {}));
		naEdt(() -> {});
		assertThat(okna).containsExactly(new CasoveOkno(LocalDateTime.of(2026, 6, 1, 9, 0), LocalDateTime.of(2026, 6, 1, 13, 0, 1)),
				new CasoveOkno(LocalDateTime.of(2026, 6, 1, 10, 0), LocalDateTime.of(2026, 6, 1, 13, 0, 1))).inOrder();
	}

	/** Řádek „Také u“: fotky keše, které patří i předchozímu nebo dalšímu nálezu. */
	@Test
	public void takeUSousednichNalezu() {
		final Kes a = PravidloNalezuTest.kes("Traditional Cache", EKesVztah.FOUND, "2026-06-01T10:00", null);
		final Kes b = PravidloNalezuTest.kes("Traditional Cache", EKesVztah.FOUND, "2026-06-01T11:00", null);
		final Kes c = PravidloNalezuTest.kes("Traditional Cache", EKesVztah.FOUND, "2026-06-01T12:00", null);
		a.setIdentifier("GC1A");
		a.getMainWpt().setNazev("Ráno");
		c.setIdentifier("GC1C");
		c.getMainWpt().setNazev("Večer");
		final List<FotkaVKatalogu> fotkyB = seznam(3);
		final PoradiNalezu poradi = new PoradiNalezu(List.of(a, b, c), NastaveniFotekKNalezu.VYCHOZI, PRAHA);
		when(katalog.kNalezu(any(Wgs.class), eq(poradi.pravidlo(a).okno()), anyDouble(), any())).thenReturn(List.of(fotkyB.get(0), fotkyB.get(1)));
		when(katalog.kNalezu(any(Wgs.class), eq(poradi.pravidlo(c).okno()), anyDouble(), any())).thenReturn(List.of(fotkyB.get(1)));

		final java.util.Map<String, String> takeU = FotkyUNalezu.takeU(b, fotkyB, poradi, katalog);
		assertThat(takeU).isEqualTo(java.util.Map.of(fotkyB.get(0).cesta(), "GC1A Ráno", fotkyB.get(1).cesta(), "GC1A Ráno, GC1C Večer"));
		assertThat(FotkyUNalezu.takeU(b, List.of(fotkyB.get(2)), poradi, katalog)).isEmpty();
	}

	@Test
	public void nalezenaKesUkazeRadek() throws Exception {
		final Kes kes = PravidloNalezuTest.kes("Traditional Cache", EKesVztah.FOUND, "2026-06-01", null);
		when(katalog.kNalezu(any(Wgs.class), eq(CERVEN), eq(500.0), eq(CasoveOkno.kolemDne(LocalDate.of(2026, 6, 1), 0)))).thenReturn(seznam(8));

		naEdt(() -> fotky.napln(kes.getMainWpt()));
		naEdt(() -> {});

		final JFotkyUNalezu panel = fotky.panel();
		assertThat(panel.isVisible()).isTrue();
		assertThat(panel.nadpis()).isEqualTo("Fotky z nálezu (8)…");
	}

	/** Otevřené okénko ukazuje u fotky čas vůči nálezu keše, ze které se otevřelo. */
	@Test
	public void oknoUkazeCasVuciNalezu() throws Exception {
		Assume.assumeFalse("bez displeje", java.awt.GraphicsEnvironment.isHeadless());
		final Kes kes = PravidloNalezuTest.kes("Traditional Cache", EKesVztah.FOUND, "2026-06-01T10:30", null);
		when(katalog.kNalezu(any(), any(), anyDouble(), any())).thenReturn(seznam(3));
		final FotkyUNalezu skutecne = new FotkyUNalezu(new NahledyFotek());
		skutecne.katalog = katalog;
		skutecne.pasmo = PRAHA;
		skutecne.naPozadi = Runnable::run;
		try {
			naEdt(() -> skutecne.otevriOkno(kes));
			naEdt(() -> {});
			naEdt(() -> assertThat(skutecne.okno().popisFotky()).isEqualTo("1 / 3: f0.jpg, 1. 6. 2026 10:00 · −30 min od nálezu"));
		} finally {
			naEdt(() -> {
				if (skutecne.okno() != null) {
					skutecne.okno().dispose();
				}
			});
		}
	}

	/** Okénko otevřené z keše se sousedním nálezem má lištu zúžení s výchozí volbou a po přepnutí ukáže fotky celého intervalu. */
	@Test
	public void oknoMaZuzeni() throws Exception {
		Assume.assumeFalse("bez displeje", java.awt.GraphicsEnvironment.isHeadless());
		final Kes a = PravidloNalezuTest.kes("Traditional Cache", EKesVztah.FOUND, "2026-06-01T09:00", null);
		final Kes b = PravidloNalezuTest.kes("Traditional Cache", EKesVztah.FOUND, "2026-06-01T10:01", null);
		final KesBag bag = mock(KesBag.class);
		when(bag.getKesoidy()).thenReturn(List.of(a, b));
		when(bag.getNedocteneZdrojeFotek()).thenReturn(List.of());
		final PravidloNalezu cele = PravidloNalezu.pro(b, PRAHA, NastaveniFotekKNalezu.VYCHOZI);
		final List<FotkaVKatalogu> vsechny = new ArrayList<>(seznam(3));
		vsechny.add(0, new FotkaVKatalogu("/nic/rano.jpg", new Wgs(49.5, 16.25), LocalDateTime.of(2026, 6, 1, 8, 30), null, 0, null));
		when(katalog.kNalezu(any(Wgs.class), any(), anyDouble(), any())).thenReturn(seznam(3));
		when(katalog.kNalezu(any(Wgs.class), eq(cele.okno()), anyDouble(), any())).thenReturn(vsechny);
		final FotkyUNalezu skutecne = new FotkyUNalezu(new NahledyFotek());
		skutecne.katalog = katalog;
		skutecne.pasmo = PRAHA;
		skutecne.naPozadi = Runnable::run;
		try {
			naEdt(() -> skutecne.onEvent(new KeskyNactenyEvent(bag)));
			naEdt(() -> skutecne.otevriOkno(b));
			naEdt(() -> {});
			naEdt(() -> {
				final JZuzeniFotek lista = skutecne.okno().zuzeni();
				assertThat(lista.isVisible()).isTrue();
				assertThat(lista.zvolena()).isEqualTo(0);
				assertThat(lista.pocet()).isEqualTo("3 z 4 fotek");
				assertThat(skutecne.okno().popisFotky()).startsWith("1 / 3: f0.jpg");
				lista.zvol(3);
				assertThat(skutecne.okno().popisFotky()).startsWith("2 / 4: f0.jpg");
				assertThat(lista.osa().vybrana()).isEqualTo(vsechny.get(1));
				final JOsaNalezu osa = lista.osa();
				osa.dispatchEvent(new java.awt.event.MouseEvent(osa, java.awt.event.MouseEvent.MOUSE_CLICKED, 0, 0, osa.x(vsechny.get(0).porizeno()), 20, 1, false,
						java.awt.event.MouseEvent.BUTTON1));
				assertThat(skutecne.okno().popisFotky()).startsWith("1 / 4: rano.jpg");
				assertThat(osa.vybrana()).isEqualTo(vsechny.get(0));
				// Okénko otevřené pro jinou keš má lištu skrytou, dokud nepřijde její zúžení.
				skutecne.okno().ukaz("GC2 Jiná", seznam(2), 0);
				assertThat(lista.isVisible()).isFalse();
			});
		} finally {
			naEdt(() -> {
				if (skutecne.okno() != null) {
					skutecne.okno().dispose();
				}
			});
		}
	}

	@Test
	public void klikNaRadekOtevreOkno() throws Exception {
		final Kes kes = PravidloNalezuTest.kes("Traditional Cache", EKesVztah.FOUND, "2026-06-01", null);
		when(katalog.kNalezu(any(), any(), anyDouble(), any())).thenReturn(seznam(3));

		naEdt(() -> fotky.napln(kes.getMainWpt()));
		naEdt(() -> {});
		naEdt(() -> fotky.panel().odkaz().doClick());

		assertThat(otevrena).containsExactly("GC1:3:0");
	}

	/** Okénko zvýrazní na mapě vybranou fotku, u fotky bez polohy keš; zavření zvýraznění zruší. */
	@Test
	public void oknoZvyrazniVybranouFotku() throws Exception {
		Assume.assumeFalse("bez displeje", java.awt.GraphicsEnvironment.isHeadless());
		final Kes kes = PravidloNalezuTest.kes("Traditional Cache", EKesVztah.FOUND, "2026-06-01T10:30", null);
		final List<FotkaVKatalogu> seznam = new ArrayList<>(seznam(1));
		seznam.add(new FotkaVKatalogu("/nic/a.jpg", null, LocalDateTime.of(2026, 6, 1, 10, 5), null, 0, null));
		when(katalog.kNalezu(any(), any(), anyDouble(), any())).thenReturn(seznam);
		final List<ZvyrazneniNaMape> zvyrazneni = new java.util.concurrent.CopyOnWriteArrayList<>();
		final OdznakKesoiduModel model = new OdznakKesoiduModel() {
			@Override
			public void zvyrazni(final ZvyrazneniNaMape nove) {
				// Opakované stejné zvýraznění skutečný model zahodí.
				final ZvyrazneniNaMape z = nove == null ? new ZvyrazneniNaMape(List.of(), List.of()) : nove;
				if (zvyrazneni.isEmpty() || !zvyrazneni.get(zvyrazneni.size() - 1).equals(z)) {
					zvyrazneni.add(z);
				}
			}
		};
		final FotkyUNalezu skutecne = new FotkyUNalezu(new NahledyFotek());
		skutecne.katalog = katalog;
		skutecne.pasmo = PRAHA;
		skutecne.naPozadi = Runnable::run;
		skutecne.inject(model);
		final ZvyrazneniNaMape fotka = new ZvyrazneniNaMape(List.of(seznam.get(0).poloha().toMou()), List.of());
		final ZvyrazneniNaMape kesZv = new ZvyrazneniNaMape(List.of(), List.of(kes.getMainWpt().getMou()));
		final ZvyrazneniNaMape nic = new ZvyrazneniNaMape(List.of(), List.of());
		try {
			naEdt(() -> skutecne.otevriOkno(kes));
			pockej(() -> zvyrazneni.contains(fotka));
			naEdt(() -> skutecne.okno().prohlizec().posun(1));
			assertThat(zvyrazneni.get(zvyrazneni.size() - 1)).isEqualTo(kesZv);
			naEdt(() -> skutecne.okno().setVisible(false));
			pockej(() -> zvyrazneni.get(zvyrazneni.size() - 1).equals(nic));
			assertThat(zvyrazneni).containsExactly(fotka, kesZv, nic).inOrder();
		} finally {
			naEdt(() -> {
				if (skutecne.okno() != null) {
					skutecne.okno().dispose();
				}
			});
		}
	}

	private static void pockej(final java.util.function.BooleanSupplier podminka) throws InterruptedException {
		final long konec = System.currentTimeMillis() + 20_000;
		while (!podminka.getAsBoolean()) {
			if (System.currentTimeMillis() > konec) {
				throw new AssertionError("nedočkal jsem se");
			}
			Thread.sleep(10);
		}
	}

	/** Fotky z nálezu se hledají jen ve složkách zdrojů; po jejich změně se otevřená keš hledá znovu. */
	@Test
	public void hledaVeSlozkachZdroju() throws Exception {
		final Kes kes = PravidloNalezuTest.kes("Traditional Cache", EKesVztah.FOUND, "2026-06-01", null);
		when(katalog.kNalezu(any(), any(), anyDouble(), any())).thenReturn(seznam(2));
		final Filex zdroj = new Filex(new File("/fotky"), false, true);
		final KesoidUmisteniSouboru umisteni = new KesoidUmisteniSouboru();
		umisteni.setKesDir(new Filex(new File("/kese"), false, true));
		umisteni.setZdrojeFotek(List.of(ZdrojFotek.novy("f1", "", zdroj)));

		naEdt(() -> fotky.napln(kes.getMainWpt()));
		naEdt(() -> {
			fotky.onEvent(new KesoidUmisteniSouboruChangedEvent(umisteni));
			fotky.onEvent(new KesoidUmisteniSouboruChangedEvent(umisteni));
		});
		naEdt(() -> {});

		verify(katalog, times(1)).setSlozky(argThat(s -> s.contains(zdroj.getEffectiveFile())), eq(List.of()));
		verify(katalog, times(2)).kNalezu(any(), any(), anyDouble(), any());
	}

	/** Fotky zdroje, který se teprve poprvé čte, se v okénku neukazují; po jeho dočtení se keš hledá znovu se všemi zdroji. */
	@Test
	public void nedoctenyZdrojSeNehleda() throws Exception {
		final Kes kes = PravidloNalezuTest.kes("Traditional Cache", EKesVztah.FOUND, "2026-06-01", null);
		when(katalog.kNalezu(any(), any(), anyDouble(), any())).thenReturn(seznam(2));
		final File slozka = new File("/fotky").getAbsoluteFile();
		final KesoidUmisteniSouboru umisteni = new KesoidUmisteniSouboru();
		umisteni.setKesDir(new Filex(new File("/kese"), false, true));
		umisteni.setZdrojeFotek(List.of(ZdrojFotek.novy("f1", "", new Filex(slozka, false, true))));
		final KesBag cteSe = new KesBag(new Genom());
		cteSe.setNedocteneZdrojeFotek(List.of(slozka));
		cteSe.done();
		final KesBag docteno = new KesBag(new Genom());
		docteno.done();

		naEdt(() -> {
			fotky.onEvent(new KesoidUmisteniSouboruChangedEvent(umisteni));
			fotky.napln(kes.getMainWpt());
			fotky.onEvent(new KeskyNactenyEvent(cteSe));
		});
		naEdt(() -> {});
		verify(katalog).setSlozky(argThat(s -> s.contains(slozka)), eq(List.of(slozka)));
		naEdt(() -> fotky.onEvent(new KeskyNactenyEvent(docteno)));
		naEdt(() -> {});

		verify(katalog, times(2)).setSlozky(argThat(s -> s.contains(slozka)), eq(List.of()));
		verify(katalog, times(3)).kNalezu(any(), any(), anyDouble(), any());
	}

	@Test
	public void stejnaKesSeNehledaZnovu() throws Exception {
		final Kes kes = PravidloNalezuTest.kes("Traditional Cache", EKesVztah.FOUND, "2026-06-01", null);
		when(katalog.kNalezu(any(), any(), anyDouble(), any())).thenReturn(seznam(2));

		naEdt(() -> fotky.napln(kes.getMainWpt()));
		naEdt(() -> {});
		naEdt(() -> fotky.napln(kes.getMainWpt()));

		verify(katalog, times(1)).kNalezu(any(), any(), anyDouble(), any());
		assertThat(fotky.panel().nadpis()).isEqualTo("Fotky z nálezu (2)…");
	}

	@Test
	public void nenalezenaKesAniJinyKesoidNehleda() throws Exception {
		final Kes kes = PravidloNalezuTest.kes("Traditional Cache", EKesVztah.NORMAL, null, null);
		final Wpt jiny = new Wpt();
		new cz.geokuk.plugins.kesoid.kind.simplewaypoint.SimpleWaypoint().addWpt(jiny);

		naEdt(() -> fotky.napln(kes.getMainWpt()));
		naEdt(() -> fotky.napln(jiny));
		naEdt(() -> {});

		verifyNoInteractions(katalog);
		assertThat(fotky.panel().isVisible()).isFalse();
	}

	/** Výsledek staršího hledání, který dorazí až po novějším (jiná keš mezitím), řádek nepřepíše. */
	@Test
	public void starsiVysledekSeZahodi() throws Exception {
		final Kes prvni = PravidloNalezuTest.kes("Traditional Cache", EKesVztah.FOUND, "2026-06-01", null);
		final Kes druha = PravidloNalezuTest.kes("Traditional Cache", EKesVztah.FOUND, "2026-07-01", null);
		final List<Runnable> cekajici = new ArrayList<>();
		fotky.naPozadi = cekajici::add;
		when(katalog.kNalezu(any(), eq(CERVEN), anyDouble(), any())).thenReturn(seznam(5));
		when(katalog.kNalezu(any(), eq(CasoveOkno.kolemDne(LocalDate.of(2026, 7, 1), 1)), anyDouble(), any())).thenReturn(seznam(2));

		naEdt(() -> fotky.napln(prvni.getMainWpt()));
		naEdt(() -> fotky.napln(druha.getMainWpt()));
		cekajici.get(1).run();
		naEdt(() -> {});
		cekajici.get(0).run();
		naEdt(() -> {});

		assertThat(fotky.panel().isVisible()).isTrue();
		assertThat(fotky.panel().nadpis()).isEqualTo("Fotky z nálezu (2)…");
	}

	/** Změna nastavení hledá fotky zobrazené keše znovu, podle nového nastavení. */
	@Test
	public void zmenaNastaveniHledaZnovu() throws Exception {
		final Kes kes = PravidloNalezuTest.kes("Traditional Cache", EKesVztah.FOUND, "2026-06-01T18:45", null);
		final CasoveOkno kolemCasu = CasoveOkno.kolemCasu(LocalDateTime.of(2026, 6, 1, 18, 45), Duration.ofHours(2));
		when(katalog.kNalezu(any(), eq(kolemCasu), anyDouble(), eq(kolemCasu))).thenReturn(seznam(1));
		when(katalog.kNalezu(any(), eq(CERVEN), anyDouble(), any())).thenReturn(seznam(4));

		naEdt(() -> fotky.napln(kes.getMainWpt()));
		naEdt(() -> {});
		assertThat(fotky.panel().nadpis()).isEqualTo("Fotky z nálezu (1)…");

		naEdt(() -> fotky.onEvent(new FotkyKNalezuEvent(new NastaveniFotekKNalezu(false, 2), true)));
		naEdt(() -> {});
		assertThat(fotky.panel().nadpis()).isEqualTo("Fotky z nálezu (4)…");
	}

	@Test
	public void otevreniOknaZMapyJenSFotkami() throws Exception {
		final Kes s = PravidloNalezuTest.kes("Traditional Cache", EKesVztah.FOUND, "2026-06-01", null);
		final Kesoid bez = PravidloNalezuTest.kes("Traditional Cache", EKesVztah.FOUND, "2026-07-01", null);
		when(katalog.kNalezu(any(), eq(CERVEN), anyDouble(), any())).thenReturn(seznam(2));
		when(katalog.kNalezu(any(), eq(CasoveOkno.kolemDne(LocalDate.of(2026, 7, 1), 1)), anyDouble(), any())).thenReturn(List.of());

		naEdt(() -> fotky.otevriOkno(s));
		naEdt(() -> fotky.otevriOkno(bez));
		naEdt(() -> {});

		assertThat(otevrena).containsExactly("GC1:2:0");
	}

	@Test
	public void popisFotkyBezPolohy() {
		assertThat(NahledyVPruhu.popis(new FotkaVKatalogu("/f/a.jpg", null, null, null, 0, null))).isEqualTo("a.jpg, bez polohy · podle času");
		assertThat(NahledyVPruhu.popis(seznam(1).get(0))).isEqualTo("f0.jpg, 1. 6. 2026 10:00");
	}

	@Test
	public void rozpisFotek() {
		final List<FotkaVKatalogu> fotky = new ArrayList<>(seznam(4));
		assertThat(NahledyVPruhu.rozpis(fotky)).isEqualTo("4 fotky");
		fotky.add(new FotkaVKatalogu("/f/a.jpg", null, null, null, 0, null));
		fotky.add(new FotkaVKatalogu("/f/b.jpg", null, null, null, 0, null));
		assertThat(NahledyVPruhu.rozpis(fotky)).isEqualTo("6 fotek, 2 bez polohy");
		assertThat(NahledyVPruhu.rozpis(fotky.subList(4, 5))).isEqualTo("1 fotka, 1 bez polohy");
		assertThat(NahledyVPruhu.fotek(1)).isEqualTo("1 fotka");
		assertThat(NahledyVPruhu.fotek(2)).isEqualTo("2 fotky");
		assertThat(NahledyVPruhu.fotek(5)).isEqualTo("5 fotek");
		assertThat(NahledyVPruhu.fotek(21)).isEqualTo("21 fotek");
	}

	static List<FotkaVKatalogu> seznam(final int n) {
		final List<FotkaVKatalogu> s = new ArrayList<>();
		for (int i = 0; i < n; i++) {
			s.add(new FotkaVKatalogu("/nic/f" + i + ".jpg", new Wgs(49.5, 16.25), LocalDateTime.of(2026, 6, 1, 10, i), null, 0, null));
		}
		return s;
	}

	static void naEdt(final Runnable r) throws Exception {
		try {
			SwingUtilities.invokeAndWait(r);
		} catch (final InvocationTargetException e) {
			if (e.getCause() instanceof Error) {
				throw (Error) e.getCause();
			}
			throw new AssertionError(e.getCause());
		}
	}
}
