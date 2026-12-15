package cz.geokuk.plugins.kesoid;

import java.text.CollationKey;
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

	/**
	 * Index z vyřešených souvislostí, jen pro sestavení a testy. Opakované souvislosti už mají být sloučené. Všechna řazení končí jménem prvního waypointu, které je po
	 * rozpoznání duplicit jednoznačné, takže výsledek nezávisí na pořadí souvislostí ani bagu.
	 */
	public static Souvislosti z(final List<Souvislost> souvislosti) {
		if (souvislosti.isEmpty()) {
			return ZADNE;
		}
		final NaturalOrder prirozene = NaturalOrder.of(CESTINA);
		// Klíč řazení se spočítá jednou na kešoid.
		final Map<Kesoid, Razeni> razeni = new IdentityHashMap<>();
		for (final Souvislost s : souvislosti) {
			for (final Kesoid k : new Kesoid[] { s.prvni(), s.druhy() }) {
				razeni.computeIfAbsent(k, x -> Razeni.z(x, prirozene));
			}
		}
		final Comparator<Kesoid> podleNazvu = Comparator.comparing(razeni::get, Razeni.PORADI);
		final Comparator<Kesoid> kodem = Comparator.comparing(razeni::get, Razeni.PODLE_KODU);

		final List<Souvislost> serazene = new ArrayList<>(souvislosti);
		serazene.sort(Comparator.comparing((final Souvislost s) -> s.typ().id()).thenComparing(Souvislost::prvni, kodem).thenComparing(Souvislost::druhy, kodem)
				.thenComparingInt(Souvislost::poradi));

		// kešoid → (typ, konec) → souvislosti; seřadí se až nakonec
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
		for (final Map.Entry<Kesoid, Map<Konec, List<Souvislost>>> ek : skupiny.entrySet()) {
			final Kesoid k = ek.getKey();
			final List<Souvisejici> seznam = new ArrayList<>();
			for (final Map.Entry<Konec, List<Souvislost>> e : ek.getValue().entrySet()) {
				final Konec konec = e.getKey();
				final List<Souvislost> sv = e.getValue();
				if (konec.typ().serazena() && !konec.prvni()) {
					sv.sort(Comparator.comparingInt(Souvislost::poradi).thenComparing(Souvislost::prvni, podleNazvu));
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
		// Kandidáti na nástupce podle jména prvního waypointu, aby výběr nezávisel na pořadí.
		for (final List<Kesoid> kandidati : podleKodu.values()) {
			kandidati.sort(kodem);
		}
		return new Souvislosti(Collections.unmodifiableList(serazene), Collections.unmodifiableMap(podleKesoidu), Collections.unmodifiableMap(podleKodu));
	}

	private record Konec(TypSouvislosti typ, boolean prvni) {}

	/** Údaje kešoidu pro řazení: klíč přirozeného řazení názvu, název, identifikátor a jméno prvního waypointu; cokoli z toho smí být null. */
	private record Razeni(CollationKey klicNazvu, String nazev, String id, String jmeno) {
		private static final Comparator<String> TEXT = Comparator.nullsLast(Comparator.naturalOrder());
		/** Identifikátor, pak jméno prvního waypointu. */
		static final Comparator<Razeni> PODLE_KODU = Comparator.comparing(Razeni::id, TEXT).thenComparing(Razeni::jmeno, TEXT);
		/** Přirozeně podle názvu, při shodě podle identifikátoru a jména prvního waypointu. */
		static final Comparator<Razeni> PORADI = Comparator.comparing(Razeni::klicNazvu, Comparator.nullsLast(Comparator.<CollationKey> naturalOrder()))
				.thenComparing(Razeni::nazev, TEXT).thenComparing(PODLE_KODU);

		static Razeni z(final Kesoid k, final NaturalOrder prirozene) {
			final Wpt prvni = k.getFirstWpt();
			final String nazev = prvni == null ? null : prvni.getNazev();
			return new Razeni(nazev == null ? null : prirozene.key(nazev), nazev, k.getIdentifier(), prvni == null ? null : prvni.getName());
		}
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
	 * přenačtení drží starý objekt). Kešoid tohoto indexu vrátí sám sebe, i bez identifikátoru; jiný kešoid bez identifikátoru nástupce nemá. Ze
	 * shodných vyhraje ten s nejmenším jménem prvního waypointu.
	 */
	public Kesoid nastupce(final Kesoid k) {
		if (k != null && podleKesoidu.containsKey(k)) {
			return k;
		}
		if (k == null || k.getIdentifier() == null) {
			return null;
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

	/**
	 * Všechny souvislosti seřazené podle {@code typ.id}, identifikátoru a jména prvního waypointu prvního konce, totéž u druhého konce (null na konci) a pořadí;
	 * deterministické.
	 */
	public List<Souvislost> vsechny() {
		return vsechny;
	}

	public int pocet() {
		return vsechny.size();
	}
}
