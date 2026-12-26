package cz.geokuk.plugins.kesoid.kind.photo;

import static com.google.common.truth.Truth.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.lang.reflect.InvocationTargetException;
import java.time.*;
import java.util.List;

import javax.swing.SwingUtilities;

import org.junit.*;

import cz.geokuk.core.coordinates.Wgs;
import cz.geokuk.plugins.kesoid.EKesVztah;
import cz.geokuk.plugins.kesoid.Wpt;
import cz.geokuk.plugins.kesoid.importek.KatalogFotek;
import cz.geokuk.plugins.kesoid.importek.KatalogFotek.FotkaVKatalogu;
import cz.geokuk.plugins.kesoid.kind.kes.Kes;

/** Pruh fotek z nálezu v detailu keše: hledá jen pro nalezenou keš, jednou na keš, a ukáže tolik náhledů, kolik se vejde. */
public class FotkyUNalezuTest {

	private static final ZoneId PRAHA = ZoneId.of("Europe/Prague");

	private KatalogFotek katalog;
	private FotkyUNalezu fotky;

	@Before
	public void setUp() {
		katalog = mock(KatalogFotek.class);
		fotky = new FotkyUNalezu(new NahledyFotek());
		fotky.katalog = katalog;
		fotky.pasmo = PRAHA;
		fotky.naPozadi = Runnable::run;
	}

	@Test
	public void nalezenaKesUkazeFotky() throws Exception {
		final Kes kes = PravidloNalezuTest.kes("Traditional Cache", EKesVztah.FOUND, "2026-06-01", null);
		when(katalog.kNalezu(any(Wgs.class), eq(LocalDate.of(2026, 6, 1)), eq(1), eq(500.0), eq(0))).thenReturn(seznam(8));

		naEdt(() -> fotky.napln(kes.getMainWpt(), 3 * (JFotkyUNalezu.STRANA + 4)));
		naEdt(() -> {});

		final JFotkyUNalezu panel = fotky.panel();
		assertThat(panel.isVisible()).isTrue();
		assertThat(panel.nadpis()).isEqualTo("Fotky z nálezu (8)");
		assertThat(panel.tlacitka()).hasSize(3);
		assertThat(panel.tlacitka().get(0).getToolTipText()).isEqualTo("f0.jpg, 1. 6. 2026 10:00");
	}

	@Test
	public void stejnaKesSeNehledaZnovu() throws Exception {
		final Kes kes = PravidloNalezuTest.kes("Traditional Cache", EKesVztah.FOUND, "2026-06-01", null);
		when(katalog.kNalezu(any(), any(), anyInt(), anyDouble(), anyInt())).thenReturn(seznam(2));

		naEdt(() -> fotky.napln(kes.getMainWpt(), Integer.MAX_VALUE));
		naEdt(() -> {});
		naEdt(() -> fotky.napln(kes.getMainWpt(), 100));

		verify(katalog, times(1)).kNalezu(any(), any(), anyInt(), anyDouble(), anyInt());
		assertThat(fotky.panel().tlacitka()).hasSize(1);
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

	/** Výsledek staršího hledání, který dorazí až po novějším (jiná keš mezitím), pruh nepřepíše. */
	@Test
	public void starsiVysledekSeZahodi() throws Exception {
		final Kes prvni = PravidloNalezuTest.kes("Traditional Cache", EKesVztah.FOUND, "2026-06-01", null);
		final Kes druha = PravidloNalezuTest.kes("Traditional Cache", EKesVztah.FOUND, "2026-07-01", null);
		final List<Runnable> cekajici = new java.util.ArrayList<>();
		fotky.naPozadi = cekajici::add;
		when(katalog.kNalezu(any(), eq(LocalDate.of(2026, 6, 1)), anyInt(), anyDouble(), anyInt())).thenReturn(seznam(5));
		when(katalog.kNalezu(any(), eq(LocalDate.of(2026, 7, 1)), anyInt(), anyDouble(), anyInt())).thenReturn(seznam(2));

		naEdt(() -> fotky.napln(prvni.getMainWpt(), Integer.MAX_VALUE));
		naEdt(() -> fotky.napln(druha.getMainWpt(), Integer.MAX_VALUE));
		cekajici.get(1).run();
		naEdt(() -> {});
		cekajici.get(0).run();
		naEdt(() -> {});

		assertThat(fotky.panel().isVisible()).isTrue();
		assertThat(fotky.panel().nadpis()).isEqualTo("Fotky z nálezu (2)");
	}

	@Test
	public void popisFotkyBezPolohy() {
		assertThat(JFotkyUNalezu.popis(new FotkaVKatalogu("/f/a.jpg", null, null, null, 0, null))).isEqualTo("a.jpg, bez polohy");
		assertThat(JFotkyUNalezu.kolikSeVejde(Integer.MAX_VALUE)).isEqualTo(JFotkyUNalezu.NEJVIC);
		assertThat(JFotkyUNalezu.kolikSeVejde(10)).isEqualTo(1);
	}

	private static List<FotkaVKatalogu> seznam(final int n) {
		final List<FotkaVKatalogu> s = new java.util.ArrayList<>();
		for (int i = 0; i < n; i++) {
			s.add(new FotkaVKatalogu("/nic/f" + i + ".jpg", new Wgs(49.5, 16.25), LocalDateTime.of(2026, 6, 1, 10, i), null, 0, null));
		}
		return s;
	}

	private static void naEdt(final Runnable r) throws Exception {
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
