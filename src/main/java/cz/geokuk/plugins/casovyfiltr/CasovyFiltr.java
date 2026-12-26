package cz.geokuk.plugins.casovyfiltr;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Objects;
import java.util.function.Predicate;

import cz.geokuk.plugins.kesoid.EKesVztah;
import cz.geokuk.plugins.kesoid.Kesoid;
import cz.geokuk.plugins.kesoid.kind.kes.DatumyKese;
import cz.geokuk.plugins.kesoid.kind.kes.Kes;
import cz.geokuk.plugins.kesoid.kind.photo.Photo;

/**
 * Fotky pořízené v okně kolem středu a keše nalezené v něm; ostatní kešoidy projdou. Časy jsou místní, jak je uvádí fotka a zdroj nálezu. Nález má jen den, okno
 * kratší než den proto u nálezu vezme celý den. Fotka bez času a nález bez data okno nesplní.
 */
public record CasovyFiltr(LocalDateTime stred, OknoCasu okno) implements Predicate<Kesoid> {

	/** Starší den nálezu je zástupná hodnota („datum neznámé“), ne skutečný nález. */
	static final LocalDate NEJDRIVE_NALEZ = LocalDate.of(2000, 5, 1);
	private static final Duration PUL_DNE = Duration.ofHours(12);

	public CasovyFiltr {
		Objects.requireNonNull(stred);
		Objects.requireNonNull(okno);
	}

	@Override
	public boolean test(final Kesoid kesoid) {
		if (okno == OknoCasu.VSE) {
			return true;
		}
		if (kesoid instanceof final Photo fotka) {
			final LocalDateTime t = fotka.getPorizeno();
			return t != null && !t.isBefore(stred.minus(okno.okoli())) && !t.isAfter(stred.plus(okno.okoli()));
		}
		if (kesoid instanceof final Kes kes && kes.getVztah() == EKesVztah.FOUND) {
			final LocalDate den = denNalezu(kes);
			if (den == null) {
				return false;
			}
			final Duration okoli = okno.okoli().compareTo(PUL_DNE) < 0 ? PUL_DNE : okno.okoli();
			return den.plusDays(1).atStartOfDay().isAfter(stred.minus(okoli)) && den.atStartOfDay().isBefore(stred.plus(okoli));
		}
		return true;
	}

	/** Den nálezu, jak je zapsaný ve zdroji; null, když chybí nebo je zástupný. */
	static LocalDate denNalezu(final Kes kes) {
		final LocalDate den = DatumyKese.datum(kes.getFountTime(), null);
		return den == null || den.isBefore(NEJDRIVE_NALEZ) ? null : den;
	}
}
