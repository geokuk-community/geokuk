package cz.geokuk.plugins.kesoid;

import java.text.Collator;
import java.util.*;

import cz.geokuk.util.lang.NaturalOrder;

/**
 * Souvislosti kešoidů jednoho bagu: neměnný index pro oba směry. Vzniká na vlákně načítání a do vlákna Swingu se dostane s bagem; pole jsou {@code final} a kolekce
 * neměnné. Kešoidy se hledají identitou, objekt z jiného bagu najde {@link #nastupce(Kesoid)}.
 */
public final class Souvislosti {

	public static final Souvislosti ZADNE = new Souvislosti(Collections.emptyList(), Collections.emptyMap(), Collections.emptyMap());

	private static final Locale CESTINA = Locale.forLanguageTag("cs");

	/**
	 * Související s jedním kešoidem jedním typem z pohledu jednoho konce.
	 *
	 * @param prvniKonec
	 *            kešoid je u těchto souvislostí prvním koncem, protějšky jsou druhé konce
	 * @param souvislosti
	 *            seřazené a neměnné
	 */
	public record Souvisejici(TypSouvislosti typ, boolean prvniKonec, List<Souvislost> souvislosti) {

		public String nadpis() {
			return prvniKonec ? typ.nadpisUPrvniho() : typ.nadpisUDruheho();
		}

		/** Protějšky v pořadí souvislostí. */
		public List<Kesoid> kesoidy() {
			final List<Kesoid> vysledek = new ArrayList<>(souvislosti.size());
			for (final Souvislost s : souvislosti) {
				vysledek.add(prvniKonec ? s.druhy() : s.prvni());
			}
			return Collections.unmodifiableList(vysledek);
		}
	}

	private final List<Souvislost> vsechny;
	private final Map<Kesoid, List<Souvisejici>> podleKesoidu;
	/** Jen kešoidy s nějakou souvislostí a s identifikátorem; pro dohledání nástupce. */
	private final Map<String, List<Kesoid>> podleKodu;

	private Souvislosti(final List<Souvislost> vsechny, final Map<Kesoid, List<Souvisejici>> podleKesoidu, final Map<String, List<Kesoid>> podleKodu) {
		this.vsechny = vsechny;
		this.podleKesoidu = podleKesoidu;
		this.podleKodu = podleKodu;
	}

	/** Index z vyřešených souvislostí, jen pro sestavení a testy. Opakované souvislosti už mají být sloučené. */
	public static Souvislosti z(final List<Souvislost> souvislosti) {
		if (souvislosti.isEmpty()) {
			return ZADNE;
		}
		final Comparator<String> prirozene = Comparator.nullsLast(NaturalOrder.of(CESTINA));
		final Comparator<String> kody = Comparator.nullsLast(Comparator.naturalOrder());
		final Comparator<Kesoid> podleNazvu = Comparator.comparing(Souvislosti::nazev, prirozene).thenComparing(Kesoid::getIdentifier, kody);

		final List<Souvislost> serazene = new ArrayList<>(souvislosti);
		serazene.sort(Comparator.comparing((final Souvislost s) -> s.typ().id()).thenComparing(s -> s.prvni().getIdentifier(), kody)
				.thenComparing(s -> s.druhy().getIdentifier(), kody).thenComparingInt(Souvislost::poradi));

		// kešoid → (typ, konec) → souvislosti, v pořadí výskytu; seřadí se až nakonec
		final Map<Kesoid, Map<Konec, List<Souvislost>>> skupiny = new IdentityHashMap<>();
		for (final Souvislost s : serazene) {
			skupiny.computeIfAbsent(s.prvni(), k -> new HashMap<>()).computeIfAbsent(new Konec(s.typ(), true), k -> new ArrayList<>()).add(s);
			skupiny.computeIfAbsent(s.druhy(), k -> new HashMap<>()).computeIfAbsent(new Konec(s.typ(), false), k -> new ArrayList<>()).add(s);
		}
		final Collator collator = Collator.getInstance(CESTINA);
		final Comparator<Souvisejici> poradiSkupin = Comparator.comparing(Souvisejici::nadpis, collator::compare).thenComparing(g -> g.typ().id())
				.thenComparing(g -> !g.prvniKonec());
		final Map<Kesoid, List<Souvisejici>> podleKesoidu = new IdentityHashMap<>();
		final Map<String, List<Kesoid>> podleKodu = new HashMap<>();
		// Pořadí kešoidů podle seřazených souvislostí, aby nástupce byl deterministický.
		final Set<Kesoid> zapsane = Collections.newSetFromMap(new IdentityHashMap<>());
		for (final Souvislost s : serazene) {
			for (final Kesoid k : new Kesoid[] { s.prvni(), s.druhy() }) {
				if (!zapsane.add(k)) {
					continue;
				}
				final List<Souvisejici> seznam = new ArrayList<>();
				for (final Map.Entry<Konec, List<Souvislost>> e : skupiny.get(k).entrySet()) {
					final Konec konec = e.getKey();
					final List<Souvislost> sv = e.getValue();
					if (konec.typ().serazena() && !konec.prvni()) {
						sv.sort(Comparator.comparingInt(Souvislost::poradi).thenComparing(x -> x.prvni(), podleNazvu));
					} else {
						sv.sort(Comparator.comparing(x -> x.protejsek(k), podleNazvu));
					}
					seznam.add(new Souvisejici(konec.typ(), konec.prvni(), Collections.unmodifiableList(sv)));
				}
				seznam.sort(poradiSkupin);
				podleKesoidu.put(k, Collections.unmodifiableList(seznam));
				if (k.getIdentifier() != null) {
					podleKodu.computeIfAbsent(k.getIdentifier(), x -> new ArrayList<>(1)).add(k);
				}
			}
		}
		return new Souvislosti(Collections.unmodifiableList(serazene), Collections.unmodifiableMap(podleKesoidu), Collections.unmodifiableMap(podleKodu));
	}

	private record Konec(TypSouvislosti typ, boolean prvni) {}

	private static String nazev(final Kesoid k) {
		return k.getFirstWpt() == null ? null : k.getNazev();
	}

	/** Skupiny souvisejících s kešoidem tohoto indexu, seřazené podle nadpisu; nikdy null. */
	public List<Souvisejici> souvisejici(final Kesoid k) {
		final List<Souvisejici> s = podleKesoidu.get(k);
		return s == null ? Collections.emptyList() : s;
	}

	/** Kešoid tohoto indexu má nějakou souvislost. */
	public boolean ma(final Kesoid k) {
		return podleKesoidu.containsKey(k);
	}

	/**
	 * Kešoid tohoto indexu se stejným identifikátorem a třídou jako {@code k}, nebo null. {@code k} smí být objekt z jiného bagu, dřívějšího i novějšího (detail po
	 * přenačtení drží starý objekt). Kešoid tohoto indexu vrátí sám sebe. Kešoid bez identifikátoru nástupce nemá.
	 */
	public Kesoid nastupce(final Kesoid k) {
		if (k == null || k.getIdentifier() == null) {
			return null;
		}
		if (podleKesoidu.containsKey(k)) {
			return k;
		}
		final List<Kesoid> kandidati = podleKodu.get(k.getIdentifier());
		if (kandidati != null) {
			for (final Kesoid kandidat : kandidati) {
				if (kandidat.getClass() == k.getClass()) {
					return kandidat;
				}
			}
		}
		return null;
	}

	/** Všechny souvislosti seřazené podle {@code typ.id}, identifikátoru prvního a identifikátoru druhého konce (null na konci) a pořadí; deterministické. */
	public List<Souvislost> vsechny() {
		return vsechny;
	}

	public int pocet() {
		return vsechny.size();
	}
}
