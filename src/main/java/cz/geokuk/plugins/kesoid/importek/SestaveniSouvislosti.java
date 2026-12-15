package cz.geokuk.plugins.kesoid.importek;

import java.util.*;

import cz.geokuk.plugins.kesoid.*;

/** Vyřeší ohlášené souvislosti proti hotovému bagu: najde druhé konce podle identifikátoru a postaví index. Bez stavu, na vlákně načítání. */
final class SestaveniSouvislosti {

	/**
	 * @param nevyresenych
	 *            ohlášení, jejichž druhý kešoid v bagu není
	 * @param samaNaSebe
	 *            ohlášení, jejichž druhý kešoid je týž jako první
	 */
	record Vysledek(Souvislosti souvislosti, int nevyresenych, int samaNaSebe) {}

	private record Klic(TypSouvislosti typ, Kesoid prvni, Kesoid druhy) {}

	/** Pořadí kešoidů se stejným identifikátorem nezávislé na pořadí bagu. */
	private static final Comparator<Kesoid> PORADI_STEJNYCH = Comparator
			.comparing((final Kesoid k) -> k.getFirstWpt() == null ? null : k.getFirstWpt().getName(), Comparator.nullsLast(Comparator.<String> naturalOrder()))
			.thenComparing(k -> k.getClass().getName());

	private SestaveniSouvislosti() {}

	/**
	 * Ohlášení, jehož první kešoid v bagu není (nedokončený builder, waypointy bez souřadnic, přeskočený kešoid zamčeného zdroje), se zahodí bez započtení. Při více
	 * kešoidech se stejným identifikátorem vyhraje ten s nejmenším jménem prvního waypointu (po rozpoznání duplicit jednoznačné), při shodě s menším jménem třídy;
	 * výběr tak nezávisí na pořadí bagu, které se mezi plným a částečným načtením liší. Opakovaná souvislost se sloučí s nejmenším pořadím.
	 */
	static Vysledek vyres(final List<OhlasenaSouvislost> ohlaseni, final KesBag bag) {
		final Set<String> kody = new HashSet<>();
		final Map<Kesoid, Boolean> vBagu = new IdentityHashMap<>();
		for (final OhlasenaSouvislost o : ohlaseni) {
			kody.add(o.kodDruheho());
			vBagu.put(o.prvni(), Boolean.FALSE);
		}
		final Map<String, Kesoid> podleKodu = new HashMap<>();
		for (final Wpt wpt : bag.getWpts()) {
			final Kesoid k = wpt.getKesoid();
			vBagu.replace(k, Boolean.TRUE);
			final String id = k.getIdentifier();
			if (id != null && kody.contains(id)) {
				podleKodu.merge(id, k, (stary, novy) -> PORADI_STEJNYCH.compare(novy, stary) < 0 ? novy : stary);
			}
		}
		int nevyresenych = 0;
		int samaNaSebe = 0;
		final Map<Klic, Integer> poradi = new LinkedHashMap<>();
		for (final OhlasenaSouvislost o : ohlaseni) {
			if (!vBagu.get(o.prvni())) {
				continue;
			}
			final Kesoid druhy = podleKodu.get(o.kodDruheho());
			if (druhy == null) {
				nevyresenych++;
			} else if (druhy == o.prvni()) {
				samaNaSebe++;
			} else {
				poradi.merge(new Klic(o.typ(), o.prvni(), druhy), o.poradi(), Math::min);
			}
		}
		final List<Souvislost> souvislosti = new ArrayList<>(poradi.size());
		for (final Map.Entry<Klic, Integer> e : poradi.entrySet()) {
			souvislosti.add(new Souvislost(e.getKey().typ(), e.getKey().prvni(), e.getKey().druhy(), e.getValue()));
		}
		return new Vysledek(Souvislosti.z(souvislosti), nevyresenych, samaNaSebe);
	}
}
