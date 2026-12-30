package cz.geokuk.plugins.kesoid.kind.photo;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.*;

import cz.geokuk.plugins.kesoid.EKesVztah;
import cz.geokuk.plugins.kesoid.Kesoid;
import cz.geokuk.plugins.kesoid.importek.KatalogFotek.CasoveOkno;
import cz.geokuk.plugins.kesoid.kind.kes.DatumyKese;
import cz.geokuk.plugins.kesoid.kind.kes.Kes;

/**
 * Nálezy keší seřazené podle času; okno fotek nálezu končí u předchozího a dalšího nálezu, takže fotka patří nejvýš ke třem nálezům. Nález jen s datem se
 * neořezává časem, jen jeho přesah do sousedního dne končí, když je v tom dni jiný nález. Eventy se neořezávají a jiné nálezy neořezávají časem.
 */
final class PoradiNalezu {

	/** Nález s místním časem. */
	private record Nalez(LocalDateTime cas, Kes kes) {}

	private final ZoneId pasmo;
	private final NastaveniFotekKNalezu nastaveni;
	private final List<Nalez> sCasem = new ArrayList<>();
	private final Map<Kes, Integer> poradi = new HashMap<>();
	/** Počet nálezů v jednotlivých dnech. */
	private final Map<LocalDate, Integer> nalezuVeDni = new HashMap<>();

	PoradiNalezu(final Collection<? extends Kesoid> kesoidy, final NastaveniFotekKNalezu nastaveni, final ZoneId pasmo) {
		this.pasmo = pasmo;
		this.nastaveni = nastaveni;
		for (final Kesoid k : kesoidy) {
			if (!(k instanceof final Kes kes) || kes.getVztah() != EKesVztah.FOUND) {
				continue;
			}
			final LocalDateTime cas = nastaveni.podleCasu() ? DatumyKese.casNalezu(kes.getFountTime()) : null;
			final LocalDate den = cas != null ? cas.toLocalDate() : DatumyKese.datum(kes.getFountTime(), pasmo);
			if (den != null) {
				nalezuVeDni.merge(den, 1, Integer::sum);
			}
			if (cas != null && !PravidloNalezu.jeEvent(kes)) {
				sCasem.add(new Nalez(cas, kes));
			}
		}
		sCasem.sort(Comparator.comparing(Nalez::cas).thenComparing(n -> n.kes().getIdentifier(), Comparator.nullsFirst(Comparator.naturalOrder())));
		for (int i = 0; i < sCasem.size(); i++) {
			poradi.put(sCasem.get(i).kes(), i);
		}
	}

	/** Pravidlo nálezu oříznuté sousedními nálezy; null jako u {@link PravidloNalezu#pro}. */
	PravidloNalezu pravidlo(final Kes kes) {
		final PravidloNalezu p = PravidloNalezu.pro(kes, pasmo, nastaveni);
		if (p == null || PravidloNalezu.jeEvent(kes)) {
			return p;
		}
		final Integer i = poradi.get(kes);
		if (i != null) {
			final LocalDateTime od = i > 0 ? sCasem.get(i - 1).cas() : null;
			final LocalDateTime doCasu = i + 1 < sCasem.size() ? sCasem.get(i + 1).cas().plusSeconds(1) : null;
			return new PravidloNalezu(orizni(p.okno(), od, doCasu), p.metru(), orizni(p.oknoBezPolohy(), od, doCasu));
		}
		final LocalDate den = DatumyKese.datum(kes.getFountTime(), pasmo);
		if (den == null) {
			return p;
		}
		final LocalDateTime od = nalezuVeDni.containsKey(den.minusDays(1)) ? den.atStartOfDay() : null;
		final LocalDateTime doCasu = nalezuVeDni.containsKey(den.plusDays(1)) ? den.plusDays(1).atStartOfDay().plus(CasoveOkno.PRESAH_PRES_PULNOC) : null;
		return new PravidloNalezu(orizni(p.okno(), od, doCasu), p.metru(), p.oknoBezPolohy());
	}

	/** Předchozí a další nález s časem (null, když není), u nálezu bez času ani jeden. */
	List<Kes> sousede(final Kes kes) {
		final Integer i = poradi.get(kes);
		if (i == null) {
			return Arrays.asList(null, null);
		}
		return Arrays.asList(i > 0 ? sCasem.get(i - 1).kes() : null, i + 1 < sCasem.size() ? sCasem.get(i + 1).kes() : null);
	}

	private static CasoveOkno orizni(final CasoveOkno okno, final LocalDateTime od, final LocalDateTime doCasu) {
		final LocalDateTime zacatek = od != null && od.isAfter(okno.od()) ? od : okno.od();
		LocalDateTime konec = doCasu != null && doCasu.isBefore(okno.doCasu()) ? doCasu : okno.doCasu();
		if (konec.isBefore(zacatek)) {
			konec = zacatek;
		}
		return new CasoveOkno(zacatek, konec);
	}
}
