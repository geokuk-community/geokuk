package cz.geokuk.plugins.kesoid.kind.photo;

import static com.google.common.truth.Truth.assertThat;
import static cz.geokuk.plugins.kesoid.kind.photo.PravidloNalezuTest.kes;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.List;

import org.junit.Test;

import cz.geokuk.plugins.kesoid.EKesVztah;
import cz.geokuk.plugins.kesoid.importek.KatalogFotek.CasoveOkno;
import cz.geokuk.plugins.kesoid.kind.kes.Kes;

/** Okno nálezu končí u předchozího a dalšího nálezu; nálezy jen s datem a eventy podle svých pravidel. */
public class PoradiNalezuTest {

	private static final ZoneId PRAHA = ZoneId.of("Europe/Prague");
	private static final NastaveniFotekKNalezu PODLE_CASU = NastaveniFotekKNalezu.VYCHOZI;

	private static Kes tradicni(final String nalez) {
		return kes("Traditional Cache", EKesVztah.FOUND, nalez, "2010-01-01");
	}

	private static LocalDateTime t(final int hodin, final int minut) {
		return LocalDateTime.of(2026, 6, 1, hodin, minut);
	}

	private static boolean obsahuje(final CasoveOkno okno, final LocalDateTime cas) {
		return !cas.isBefore(okno.od()) && cas.isBefore(okno.doCasu());
	}

	@Test
	public void oknoKonciUSousednichNalezu() {
		final Kes a = tradicni("2026-06-01T10:00");
		final Kes b = tradicni("2026-06-01T11:00");
		final Kes c = tradicni("2026-06-01T12:30");
		final PoradiNalezu p = new PoradiNalezu(List.of(c, a, b), PODLE_CASU, PRAHA);
		assertThat(p.pravidlo(a).okno()).isEqualTo(new CasoveOkno(t(8, 0), t(11, 0).plusSeconds(1)));
		assertThat(p.pravidlo(b).okno()).isEqualTo(new CasoveOkno(t(10, 0), t(12, 30).plusSeconds(1)));
		assertThat(p.pravidlo(c).okno()).isEqualTo(new CasoveOkno(t(11, 0), t(14, 30).plusSeconds(1)));
		assertThat(p.pravidlo(b).oknoBezPolohy()).isEqualTo(p.pravidlo(b).okno());
		assertThat(p.sousede(b)).isEqualTo(Arrays.asList(a, c));
		assertThat(p.sousede(a)).isEqualTo(Arrays.asList(null, b));
	}

	/** Fotka přesně v čase nálezu je nejvýš u tří keší, mezi dvěma nálezy jen u dvou. */
	@Test
	public void fotkaNejvysUTriKesi() {
		final List<Kes> kese = List.of(tradicni("2026-06-01T09:30"), tradicni("2026-06-01T10:00"), tradicni("2026-06-01T11:00"), tradicni("2026-06-01T11:20"),
				tradicni("2026-06-01T12:30"));
		final PoradiNalezu p = new PoradiNalezu(kese, PODLE_CASU, PRAHA);
		final java.util.Map<LocalDateTime, Long> ocekavane = java.util.Map.of(t(11, 0), 3L, t(11, 10), 2L, t(9, 45), 2L, t(12, 0), 2L, t(14, 0), 1L);
		ocekavane.forEach((foto, kolik) -> assertThat(kese.stream().filter(k -> obsahuje(p.pravidlo(k).okno(), foto)).count()).isEqualTo(kolik));
	}

	/** Nález jen s datem nekončí u nálezů s časem a sám je neořezává; jeho přesah končí ve dni jiného nálezu. */
	@Test
	public void nalezJenSDatem() {
		final Kes bezCasu = tradicni("20260601");
		final Kes vcera = tradicni("2026-05-31T15:00");
		final Kes dnes = tradicni("2026-06-01T15:00");
		final PoradiNalezu p = new PoradiNalezu(List.of(bezCasu, vcera, dnes), PODLE_CASU, PRAHA);
		final LocalDate den = LocalDate.of(2026, 6, 1);
		assertThat(p.pravidlo(bezCasu).okno()).isEqualTo(new CasoveOkno(den.atStartOfDay(), den.plusDays(2).atStartOfDay().plusHours(3)));
		assertThat(p.pravidlo(bezCasu).oknoBezPolohy()).isEqualTo(CasoveOkno.kolemDne(den, 0));
		assertThat(p.pravidlo(dnes).okno()).isEqualTo(CasoveOkno.kolemCasu(t(15, 0), java.time.Duration.ofHours(2)));

		final Kes zitra = tradicni("20260602");
		final PoradiNalezu sZitrkem = new PoradiNalezu(List.of(bezCasu, zitra), PODLE_CASU, PRAHA);
		assertThat(sZitrkem.pravidlo(bezCasu).okno()).isEqualTo(new CasoveOkno(den.minusDays(1).atStartOfDay(), den.plusDays(1).atStartOfDay().plusHours(3)));
		assertThat(new PoradiNalezu(List.of(bezCasu), PODLE_CASU, PRAHA).pravidlo(bezCasu).okno()).isEqualTo(CasoveOkno.kolemDne(den, 1));
	}

	/** Event se neořezává a nálezy během něj nekončí u něj, jen navzájem. */
	@Test
	public void eventSeNeorezava() {
		final Kes event = kes("Event Cache", EKesVztah.FOUND, "2026-06-01T10:30", "2026-06-01");
		final Kes a = tradicni("2026-06-01T10:00");
		final Kes b = tradicni("2026-06-01T11:00");
		final PoradiNalezu p = new PoradiNalezu(List.of(event, a, b), PODLE_CASU, PRAHA);
		assertThat(p.pravidlo(event)).isEqualTo(PravidloNalezu.pro(event, PRAHA, PODLE_CASU));
		assertThat(p.pravidlo(a).okno()).isEqualTo(new CasoveOkno(t(8, 0), t(11, 0).plusSeconds(1)));
		assertThat(p.sousede(event)).isEqualTo(Arrays.asList(null, null));
	}

	/** S nastavením „jen den nálezu“ se čas nálezu nepoužívá ani pro pořadí. */
	@Test
	public void jenDenNalezu() {
		final Kes a = tradicni("2026-06-01T10:00");
		final Kes b = tradicni("2026-06-01T11:00");
		final NastaveniFotekKNalezu jenDen = new NastaveniFotekKNalezu(false, 2);
		final PoradiNalezu p = new PoradiNalezu(List.of(a, b), jenDen, PRAHA);
		assertThat(p.pravidlo(a)).isEqualTo(PravidloNalezu.pro(a, PRAHA, jenDen));
	}

	@Test
	public void nenalezenaNema() {
		final Kes n = kes("Traditional Cache", EKesVztah.NORMAL, "2026-06-01T10:00", null);
		assertThat(new PoradiNalezu(List.of(n, tradicni("2026-06-01T11:00")), PODLE_CASU, PRAHA).pravidlo(n)).isNull();
	}
}
