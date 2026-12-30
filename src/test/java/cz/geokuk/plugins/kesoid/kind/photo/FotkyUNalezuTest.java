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
		final KesBag docteno = new KesBag(new Genom());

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
