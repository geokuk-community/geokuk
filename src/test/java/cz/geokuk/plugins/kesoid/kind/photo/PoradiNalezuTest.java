package cz.geokuk.plugins.kesoid.kind.photo;

import static com.google.common.truth.Truth.assertThat;
import static cz.geokuk.plugins.kesoid.kind.photo.PravidloNalezuTest.kes;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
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

	/** Nálezy v okně podle času: začátek okna do něj patří, konec ne. */
	@Test
	public void nalezyVOkne() {
		final Kes a = tradicni("2026-06-01T10:00");
		final Kes b = tradicni("2026-06-01T11:00");
		final Kes c = tradicni("2026-06-01T12:00");
		final PoradiNalezu p = new PoradiNalezu(List.of(c, a, b), PODLE_CASU, PRAHA);
		assertThat(p.nalezyV(new CasoveOkno(t(10, 0), t(12, 0)))).containsExactly(a, b).inOrder();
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
		assertThat(p.sousede(b)).containsExactly(a, c).inOrder();
		assertThat(p.sousede(a)).containsExactly(b);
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

	/** Nálezy ve stejném čase mají stejné okno od předchozího do dalšího jiného času; fotka je u nálezů nejvýš tří časů. */
	@Test
	public void stejnyCasDvouNalezu() {
		final Kes a = tradicni("2026-06-01T10:00");
		final Kes b = tradicni("2026-06-01T11:00");
		final Kes c = tradicni("2026-06-01T11:00");
		final Kes d = tradicni("2026-06-01T12:00");
		final List<Kes> kese = List.of(a, b, c, d);
		final PoradiNalezu p = new PoradiNalezu(kese, PODLE_CASU, PRAHA);
		final CasoveOkno spolecne = new CasoveOkno(t(10, 0), t(12, 0).plusSeconds(1));
		assertThat(p.pravidlo(b).okno()).isEqualTo(spolecne);
		assertThat(p.pravidlo(c).okno()).isEqualTo(spolecne);
		assertThat(p.pravidlo(a).okno()).isEqualTo(new CasoveOkno(t(8, 0), t(11, 0).plusSeconds(1)));
		assertThat(p.pravidlo(d).okno()).isEqualTo(new CasoveOkno(t(11, 0), t(14, 0).plusSeconds(1)));
		assertThat(kese.stream().filter(k -> obsahuje(p.pravidlo(k).okno(), t(10, 30))).toList()).containsExactly(a, b, c);
		assertThat(kese.stream().filter(k -> obsahuje(p.pravidlo(k).okno(), t(11, 30))).toList()).containsExactly(b, c, d);
		assertThat(kese.stream().filter(k -> obsahuje(p.pravidlo(k).okno(), t(11, 0))).toList()).containsExactly(a, b, c, d);
		assertThat(p.sousede(b)).containsExactly(c, a, d).inOrder();
		assertThat(p.sousede(a)).containsExactly(b, c);
		assertThat(p.sousede(d)).containsExactly(b, c);
	}

	/** Čtyři nálezy ve stejném čase mají celé okno, oříznuté jen jiným časem. */
	@Test
	public void ctyriNalezyVeStejnemCase() {
		final List<Kes> stejne = List.of(tradicni("2026-06-01T10:00"), tradicni("2026-06-01T10:00"), tradicni("2026-06-01T10:00"), tradicni("2026-06-01T10:00"));
		final PoradiNalezu p = new PoradiNalezu(stejne, PODLE_CASU, PRAHA);
		for (final Kes k : stejne) {
			assertThat(p.pravidlo(k).okno()).isEqualTo(new CasoveOkno(t(8, 0), t(12, 0).plusSeconds(1)));
		}
		final List<Kes> sDalsim = new java.util.ArrayList<>(stejne);
		sDalsim.add(tradicni("2026-06-01T11:00"));
		final PoradiNalezu q = new PoradiNalezu(sDalsim, PODLE_CASU, PRAHA);
		for (final Kes k : stejne) {
			assertThat(q.pravidlo(k).okno()).isEqualTo(new CasoveOkno(t(8, 0), t(11, 0).plusSeconds(1)));
		}
	}

	/** Event v sousedním dni nález jen s datem neořízne; event se neořízne ani nálezem v sousedním dni. */
	@Test
	public void eventNeorezavaNalezJenSDatem() {
		final Kes bezCasu = tradicni("20260601");
		final Kes event = kes("Event Cache", EKesVztah.FOUND, "20260531", "2026-05-31");
		final PoradiNalezu p = new PoradiNalezu(List.of(bezCasu, event), PODLE_CASU, PRAHA);
		assertThat(p.pravidlo(bezCasu).okno()).isEqualTo(CasoveOkno.kolemDne(LocalDate.of(2026, 6, 1), 1));

		final Kes megaEvent = kes("Mega-Event Cache", EKesVztah.FOUND, "20260601", "2026-06-01");
		final Kes vcera = tradicni("20260531");
		final PoradiNalezu q = new PoradiNalezu(List.of(megaEvent, vcera, tradicni("20260602")), PODLE_CASU, PRAHA);
		assertThat(q.pravidlo(megaEvent)).isEqualTo(PravidloNalezu.pro(megaEvent, PRAHA, PODLE_CASU));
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
		assertThat(p.sousede(event)).isEmpty();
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
