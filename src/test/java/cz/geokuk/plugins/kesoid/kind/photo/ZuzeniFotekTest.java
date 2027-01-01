package cz.geokuk.plugins.kesoid.kind.photo;

import static com.google.common.truth.Truth.assertThat;
import static cz.geokuk.plugins.kesoid.kind.photo.PravidloNalezuTest.kes;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

import org.junit.Test;

import cz.geokuk.core.coordinates.Wgs;
import cz.geokuk.plugins.kesoid.EKesVztah;
import cz.geokuk.plugins.kesoid.importek.KatalogFotek.CasoveOkno;
import cz.geokuk.plugins.kesoid.importek.KatalogFotek.FotkaVKatalogu;
import cz.geokuk.plugins.kesoid.kind.kes.Kes;

/** Volby jednorázového zúžení: s časem nálezu po minutách a hodinách, jen s datem po dnech, event bez zúžení. */
public class ZuzeniFotekTest {

	private static final ZoneId PRAHA = ZoneId.of("Europe/Prague");

	private static LocalDateTime t(final int hodin, final int minut) {
		return LocalDateTime.of(2026, 6, 1, hodin, minut);
	}

	static Kes tradicni(final String id, final String nalez) {
		final Kes k = kes("Traditional Cache", EKesVztah.FOUND, nalez, "2010-01-01");
		k.setIdentifier(id);
		return k;
	}

	private static FotkaVKatalogu fotka(final LocalDateTime cas, final boolean sPolohou) {
		return new FotkaVKatalogu("/f/" + cas + ".jpg", sPolohou ? new Wgs(49.5, 16.25) : null, cas, null, 0, null);
	}

	@Test
	public void sCasemNalezu() {
		final Kes a = tradicni("GC1A", "2026-06-01T11:40");
		final Kes b = tradicni("GC1B", "2026-06-01T13:10");
		final Kes c = tradicni("GC1C", "2026-06-01T14:05");
		final PoradiNalezu poradi = new PoradiNalezu(List.of(a, b, c), NastaveniFotekKNalezu.VYCHOZI, PRAHA);
		final ZuzeniFotek z = ZuzeniFotek.pro(b, poradi, PRAHA, NastaveniFotekKNalezu.VYCHOZI);

		assertThat(z.volby().stream().map(ZuzeniFotek.Volba::nazev).toList()).containsExactly("Do sousedních", "±30 min", "±1 h", "Celé ±2 h", "Celý den").inOrder();
		assertThat(z.volby().get(0).okno()).isEqualTo(poradi.pravidlo(b).okno());
		assertThat(z.volby().get(1).okno()).isEqualTo(CasoveOkno.kolemCasu(t(13, 10), Duration.ofMinutes(30)));
		assertThat(z.volby().get(3).okno()).isEqualTo(PravidloNalezu.pro(b, PRAHA, NastaveniFotekKNalezu.VYCHOZI).okno());
		assertThat(z.osa().rozsah()).isEqualTo(z.volby().get(3).okno());
		assertThat(z.osa().nalez().cas()).isEqualTo(t(13, 10));
		assertThat(z.osa().sousede()).containsExactly(new ZuzeniFotek.Znacka(t(11, 40), "GC1A", "GC1A", List.of(a)), new ZuzeniFotek.Znacka(t(14, 5), "GC1C", "GC1C", List.of(c))).inOrder();

		final ZuzeniFotek.Volba pulHodina = z.volby().get(1);
		assertThat(pulHodina.obsahuje(fotka(t(12, 40), true))).isTrue();
		assertThat(pulHodina.obsahuje(fotka(t(12, 39), false))).isFalse();
		assertThat(pulHodina.obsahuje(fotka(t(13, 40), true))).isTrue();
		assertThat(pulHodina.obsahuje(fotka(t(13, 41), true))).isFalse();
		assertThat(z.volby().get(0).obsahuje(fotka(t(11, 30), true))).isFalse();
		assertThat(z.volby().get(3).obsahuje(fotka(t(11, 30), true))).isTrue();
	}

	/** Celý den: kalendářní den nálezu, osa dne se všemi nálezy dne, zúžená na celé hodiny od prvního do posledního nálezu nebo fotky. */
	@Test
	public void celyDen() {
		final Kes rano = tradicni("GC1A", "2026-06-01T08:40");
		final Kes b = tradicni("GC1B", "2026-06-01T13:10");
		final Kes vecer = tradicni("GC1C", "2026-06-01T17:05");
		final Kes zitra = tradicni("GC1D", "2026-06-02T09:00");
		final PoradiNalezu poradi = new PoradiNalezu(List.of(rano, b, vecer, zitra), NastaveniFotekKNalezu.VYCHOZI, PRAHA);
		final ZuzeniFotek z = ZuzeniFotek.pro(b, poradi, PRAHA, NastaveniFotekKNalezu.VYCHOZI);
		final ZuzeniFotek.Volba den = z.volby().get(4);
		assertThat(den.celyDen()).isTrue();
		assertThat(z.volby().get(3).celyDen()).isFalse();
		assertThat(den.okno()).isEqualTo(new CasoveOkno(t(0, 0), LocalDateTime.of(2026, 6, 2, 0, 0)));
		assertThat(den.obsahuje(fotka(t(23, 59), false))).isTrue();
		assertThat(den.obsahuje(fotka(LocalDateTime.of(2026, 6, 2, 0, 0), true))).isFalse();
		// Osa ±2 h nálezy z rána a večera nemá, osa dne ano; zítřek ne.
		assertThat(z.osa().sousede()).isEmpty();
		assertThat(z.osaDne().sousede().stream().map(ZuzeniFotek.Znacka::kod).toList()).containsExactly("GC1A", "GC1C").inOrder();

		assertThat(z.osaDne().zuzenaNa(List.of()).rozsah()).isEqualTo(new CasoveOkno(t(8, 0), t(18, 0).plusSeconds(1)));
		final List<FotkaVKatalogu> fotky = List.of(fotka(t(7, 15), true), fotka(t(19, 30), false), fotka(LocalDateTime.of(2026, 6, 2, 1, 0), true));
		assertThat(z.osaDne().zuzenaNa(fotky).rozsah()).isEqualTo(new CasoveOkno(t(7, 0), t(20, 0).plusSeconds(1)));
		assertThat(z.osaDne().zuzenaNa(List.of(fotka(t(23, 30), true))).rozsah().doCasu()).isEqualTo(LocalDateTime.of(2026, 6, 2, 0, 0));
	}

	/** Nálezy ve stejném čase nemají na ose vlastní značku, nálezy jednoho sousedního času mají jednu společnou. */
	@Test
	public void osaSeStejnymiCasy() {
		final Kes a1 = tradicni("GC1A", "2026-06-01T11:40");
		final Kes a2 = tradicni("GC2A", "2026-06-01T11:40");
		final Kes b = tradicni("GC1B", "2026-06-01T13:10");
		final Kes b2 = tradicni("GC2B", "2026-06-01T13:10");
		final PoradiNalezu poradi = new PoradiNalezu(List.of(a1, a2, b, b2), NastaveniFotekKNalezu.VYCHOZI, PRAHA);
		final ZuzeniFotek z = ZuzeniFotek.pro(b, poradi, PRAHA, NastaveniFotekKNalezu.VYCHOZI);
		assertThat(z.osa().sousede()).containsExactly(new ZuzeniFotek.Znacka(t(11, 40), "GC1A, GC2A", "GC1A, GC2A", List.of(a1, a2)));
	}

	@Test
	public void kratsiIntervalNemaDelsiVolby() {
		final Kes b = tradicni("GC1B", "2026-06-01T13:10");
		final NastaveniFotekKNalezu hodina = new NastaveniFotekKNalezu(true, 1);
		final ZuzeniFotek z = ZuzeniFotek.pro(b, new PoradiNalezu(List.of(b), hodina, PRAHA), PRAHA, hodina);
		assertThat(z.volby().stream().map(ZuzeniFotek.Volba::nazev).toList()).containsExactly("Do sousedních", "±30 min", "Celé ±1 h", "Celý den").inOrder();
		assertThat(z.osa().sousede()).isEmpty();
	}

	/** Nález jen s datem i nastavení „jen den nálezu“: volby po dnech, bez osy. */
	@Test
	public void jenSDatem() {
		final Kes b = tradicni("GC1B", "20260601");
		final ZuzeniFotek z = ZuzeniFotek.pro(b, new PoradiNalezu(List.of(b), NastaveniFotekKNalezu.VYCHOZI, PRAHA), PRAHA, NastaveniFotekKNalezu.VYCHOZI);
		assertThat(z.volby().stream().map(ZuzeniFotek.Volba::nazev).toList()).containsExactly("Do sousedních", "Den nálezu", "Celé ±1 den").inOrder();
		assertThat(z.volby().get(1).okno()).isEqualTo(CasoveOkno.kolemDne(LocalDate.of(2026, 6, 1), 0));
		assertThat(z.volby().get(2).okno()).isEqualTo(CasoveOkno.kolemDne(LocalDate.of(2026, 6, 1), 1));
		assertThat(z.osa()).isNull();
		final LocalDateTime zitra = LocalDateTime.of(2026, 6, 2, 9, 0);
		assertThat(z.volby().get(2).obsahuje(fotka(zitra, true))).isTrue();
		assertThat(z.volby().get(2).obsahuje(fotka(zitra, false))).isFalse();
		assertThat(z.volby().get(1).obsahuje(fotka(zitra, true))).isFalse();

		final Kes sCasem = tradicni("GC1C", "2026-06-01T13:10");
		final NastaveniFotekKNalezu jenDen = new NastaveniFotekKNalezu(false, 2);
		final ZuzeniFotek dny = ZuzeniFotek.pro(sCasem, new PoradiNalezu(List.of(sCasem), jenDen, PRAHA), PRAHA, jenDen);
		assertThat(dny.volby().get(1).nazev()).isEqualTo("Den nálezu");
		assertThat(dny.osa()).isNull();
	}

	@Test
	public void eventANenalezenaBezZuzeni() {
		final Kes event = kes("Event Cache", EKesVztah.FOUND, "2026-06-01T10:30", "2026-06-01");
		final Kes nenalezena = kes("Traditional Cache", EKesVztah.NORMAL, "2026-06-01T10:30", null);
		final PoradiNalezu poradi = new PoradiNalezu(List.of(event, nenalezena), NastaveniFotekKNalezu.VYCHOZI, PRAHA);
		assertThat(ZuzeniFotek.pro(event, poradi, PRAHA, NastaveniFotekKNalezu.VYCHOZI)).isEqualTo(ZuzeniFotek.ZADNE);
		assertThat(ZuzeniFotek.pro(nenalezena, poradi, PRAHA, NastaveniFotekKNalezu.VYCHOZI)).isEqualTo(ZuzeniFotek.ZADNE);
	}
}
