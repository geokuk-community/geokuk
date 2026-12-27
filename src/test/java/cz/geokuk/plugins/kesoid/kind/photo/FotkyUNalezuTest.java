package cz.geokuk.plugins.kesoid.kind.photo;

import static com.google.common.truth.Truth.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.lang.reflect.InvocationTargetException;
import java.time.*;
import java.util.ArrayList;
import java.util.List;

import javax.swing.SwingUtilities;

import org.junit.*;

import cz.geokuk.core.coordinates.Wgs;
import cz.geokuk.plugins.kesoid.EKesVztah;
import cz.geokuk.plugins.kesoid.Kesoid;
import cz.geokuk.plugins.kesoid.Wpt;
import cz.geokuk.plugins.kesoid.importek.KatalogFotek;
import cz.geokuk.plugins.kesoid.importek.KatalogFotek.CasoveOkno;
import cz.geokuk.plugins.kesoid.importek.KatalogFotek.FotkaVKatalogu;
import cz.geokuk.plugins.kesoid.kind.kes.Kes;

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

		naEdt(() -> fotky.napln(kes.getMainWpt(), 200));
		naEdt(() -> {});

		final JFotkyUNalezu panel = fotky.panel();
		assertThat(panel.isVisible()).isTrue();
		assertThat(panel.nadpis()).isEqualTo("Fotky z nálezu (8)…");
	}

	@Test
	public void klikNaRadekOtevreOkno() throws Exception {
		final Kes kes = PravidloNalezuTest.kes("Traditional Cache", EKesVztah.FOUND, "2026-06-01", null);
		when(katalog.kNalezu(any(), any(), anyDouble(), any())).thenReturn(seznam(3));

		naEdt(() -> fotky.napln(kes.getMainWpt(), 200));
		naEdt(() -> {});
		naEdt(() -> fotky.panel().odkaz().doClick());

		assertThat(otevrena).containsExactly("GC1:3:0");
	}

	@Test
	public void stejnaKesSeNehledaZnovu() throws Exception {
		final Kes kes = PravidloNalezuTest.kes("Traditional Cache", EKesVztah.FOUND, "2026-06-01", null);
		when(katalog.kNalezu(any(), any(), anyDouble(), any())).thenReturn(seznam(2));

		naEdt(() -> fotky.napln(kes.getMainWpt(), Integer.MAX_VALUE));
		naEdt(() -> {});
		naEdt(() -> fotky.napln(kes.getMainWpt(), 100));

		verify(katalog, times(1)).kNalezu(any(), any(), anyDouble(), any());
		assertThat(fotky.panel().nadpis()).isEqualTo("Fotky z nálezu (2)…");
	}

	@Test
	public void nenalezenaKesAniJinyKesoidNehleda() throws Exception {
		final Kes kes = PravidloNalezuTest.kes("Traditional Cache", EKesVztah.NORMAL, null, null);
		final Wpt jiny = new Wpt();
		new cz.geokuk.plugins.kesoid.kind.simplewaypoint.SimpleWaypoint().addWpt(jiny);

		naEdt(() -> fotky.napln(kes.getMainWpt(), Integer.MAX_VALUE));
		naEdt(() -> fotky.napln(jiny, Integer.MAX_VALUE));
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

		naEdt(() -> fotky.napln(prvni.getMainWpt(), Integer.MAX_VALUE));
		naEdt(() -> fotky.napln(druha.getMainWpt(), Integer.MAX_VALUE));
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

		naEdt(() -> fotky.napln(kes.getMainWpt(), Integer.MAX_VALUE));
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
		assertThat(NahledyVPruhu.popis(new FotkaVKatalogu("/f/a.jpg", null, null, null, 0, null))).isEqualTo("a.jpg, bez polohy");
		assertThat(NahledyVPruhu.popis(seznam(1).get(0))).isEqualTo("f0.jpg, 1. 6. 2026 10:00");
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
