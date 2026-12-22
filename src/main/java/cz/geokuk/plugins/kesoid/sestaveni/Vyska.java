package cz.geokuk.plugins.kesoid.sestaveni;

/** Nadmořská výška bodu. */
public sealed interface Vyska {

	Vyska NENACTENA = new Nenactena();
	Vyska NEUVEDENA = new Neuvedena();

	/** Výška v metrech, jak ji uvádí zdroj. */
	record Znama(int metru) implements Vyska {}

	/** Zdroj výšku má, ale přečte se až při zobrazení ({@code Wpt.VYSKA_NENACTENA}). */
	record Nenactena() implements Vyska {}

	/** Zdroj výšku neuvádí (ve waypointu 0). */
	record Neuvedena() implements Vyska {}
}
