package cz.geokuk.plugins.kesoid.kind.photo;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.*;

import cz.geokuk.plugins.kesoid.Kesoid;
import cz.geokuk.plugins.kesoid.importek.KatalogFotek.CasoveOkno;
import cz.geokuk.plugins.kesoid.kind.kes.DatumyKese;
import cz.geokuk.plugins.kesoid.kind.kes.Kes;

/**
 * Nálezy keší seřazené podle času; okno fotek nálezu končí u předchozího a dalšího jiného času nálezu, takže fotka patří nejvýš k nálezům ze tří časů
 * (nálezy ve stejném čase mají stejné okno). Nález jen s datem se neořezává časem, jen jeho přesah do sousedního dne končí, když je v tom dni jiný nález.
 * Eventy se neořezávají a jiné nálezy neořezávají.
 */
final class PoradiNalezu {

	/** Nález s místním časem. */
	private record Nalez(LocalDateTime cas, Kes kes) {}

	private final ZoneId pasmo;
	private final NastaveniFotekKNalezu nastaveni;
	/** Různé časy nálezů vzestupně. */
	private final List<LocalDateTime> casy = new ArrayList<>();
	private final Map<LocalDateTime, List<Kes>> nalezyVCase = new HashMap<>();
	private final Map<Kes, Integer> poradi = new HashMap<>();
	/** Počet nálezů v jednotlivých dnech. */
	private final Map<LocalDate, Integer> nalezuVeDni = new HashMap<>();

	PoradiNalezu(final Collection<? extends Kesoid> kesoidy, final NastaveniFotekKNalezu nastaveni, final ZoneId pasmo) {
		this.pasmo = pasmo;
		this.nastaveni = nastaveni;
		final List<Nalez> sCasem = new ArrayList<>();
		for (final Kesoid k : kesoidy) {
			if (!(k instanceof final Kes kes) || !kes.isNalezeny()) {
				continue;
			}
			final LocalDateTime cas = nastaveni.podleCasu() ? DatumyKese.casNalezu(kes.getFountTime()) : null;
			final LocalDate den = cas != null ? cas.toLocalDate() : DatumyKese.datum(kes.getFountTime(), pasmo);
			if (PravidloNalezu.jeEvent(kes)) {
				continue;
			}
			if (den != null) {
				nalezuVeDni.merge(den, 1, Integer::sum);
			}
			if (cas != null) {
				sCasem.add(new Nalez(cas, kes));
			}
		}
		sCasem.sort(Comparator.comparing(Nalez::cas).thenComparing(n -> n.kes().getIdentifier(), Comparator.nullsFirst(Comparator.naturalOrder())));
		for (final Nalez n : sCasem) {
			if (casy.isEmpty() || !casy.get(casy.size() - 1).equals(n.cas())) {
				casy.add(n.cas());
			}
			nalezyVCase.computeIfAbsent(n.cas(), c -> new ArrayList<>()).add(n.kes());
			poradi.put(n.kes(), casy.size() - 1);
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
			final LocalDateTime od = i > 0 ? casy.get(i - 1) : null;
			final LocalDateTime doCasu = i + 1 < casy.size() ? casy.get(i + 1).plusSeconds(1) : null;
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

	/** Ostatní nálezy ve stejném čase, nálezy předchozího a dalšího času, v tomto pořadí; u nálezu bez času a eventu žádné. */
	List<Kes> sousede(final Kes kes) {
		final Integer i = poradi.get(kes);
		if (i == null) {
			return List.of();
		}
		final List<Kes> vysledek = new ArrayList<>();
		nalezyVCase.get(casy.get(i)).stream().filter(k -> k != kes).forEach(vysledek::add);
		if (i > 0) {
			vysledek.addAll(nalezyVCase.get(casy.get(i - 1)));
		}
		if (i + 1 < casy.size()) {
			vysledek.addAll(nalezyVCase.get(casy.get(i + 1)));
		}
		return vysledek;
	}

	/** Nálezy s časem v okně, podle času. */
	List<Kes> nalezyV(final CasoveOkno okno) {
		final List<Kes> vysledek = new ArrayList<>();
		for (final LocalDateTime cas : casy) {
			if (!cas.isBefore(okno.od()) && cas.isBefore(okno.doCasu())) {
				vysledek.addAll(nalezyVCase.get(cas));
			}
		}
		return vysledek;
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
