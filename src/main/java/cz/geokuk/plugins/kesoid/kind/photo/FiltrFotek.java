package cz.geokuk.plugins.kesoid.kind.photo;

import java.time.LocalDate;
import java.util.Set;
import java.util.function.Predicate;

import cz.geokuk.plugins.kesoid.Kesoid;

/**
 * Které fotky se zobrazí; ostatní druhy kešoidů projdou vždy.
 *
 * @param odDne
 *            první den pořízení, null = bez omezení
 * @param doDne
 *            poslední den pořízení (včetně), null = bez omezení
 * @param slozky
 *            složky, ze kterých se fotky zobrazí, i s podsložkami; prázdné = všechny
 */
record FiltrFotek(LocalDate odDne, LocalDate doDne, Set<String> slozky) implements Predicate<Kesoid> {

	static final FiltrFotek VSE = new FiltrFotek(null, null, Set.of());

	@Override
	public boolean test(final Kesoid kesoid) {
		return !(kesoid instanceof final Photo fotka) || podleData(fotka) && podleSlozky(fotka);
	}

	boolean omezujeDatum() {
		return odDne != null || doDne != null;
	}

	/** Fotka bez data pořízení omezení nesplní. */
	private boolean podleData(final Photo fotka) {
		if (!omezujeDatum()) {
			return true;
		}
		final LocalDate den = fotka.denPorizeni();
		return den != null && (odDne == null || !den.isBefore(odDne)) && (doDne == null || !den.isAfter(doDne));
	}

	private boolean podleSlozky(final Photo fotka) {
		return slozky.isEmpty() || slozky.stream().anyMatch(s -> SlozkaVeStromu.jeUvnitr(fotka.slozka(), s));
	}
}
