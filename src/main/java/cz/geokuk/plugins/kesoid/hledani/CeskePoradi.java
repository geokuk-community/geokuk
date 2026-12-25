package cz.geokuk.plugins.kesoid.hledani;

import java.text.CollationKey;
import java.text.Collator;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.stream.IntStream;

/** Pořadí textů podle české abecedy. Collator rozebírá oba texty při každém porovnání, proto se klíč každého textu počítá jen jednou. */
final class CeskePoradi {

	private CeskePoradi() {}

	/** Ke každému textu jeho pořadí, stejné texty mají stejné; chybějící text se bere jako prázdný. */
	static int[] poradi(final List<String> texty) {
		// Collator je synchronizovaný, každé vlákno proto má svůj.
		final ThreadLocal<Collator> cesky = ThreadLocal.withInitial(() -> Collator.getInstance(Locale.of("cs")));
		final CollationKey[] klice = IntStream.range(0, texty.size()).parallel().mapToObj(i -> {
			final String text = texty.get(i);
			return cesky.get().getCollationKey(text == null ? "" : text);
		}).toArray(CollationKey[]::new);
		final Integer[] serazene = IntStream.range(0, klice.length).boxed().toArray(Integer[]::new);
		Arrays.parallelSort(serazene, Comparator.comparing(i -> klice[i]));
		final int[] poradi = new int[klice.length];
		for (int i = 1; i < serazene.length; i++) {
			poradi[serazene[i]] = poradi[serazene[i - 1]] + (klice[serazene[i]].compareTo(klice[serazene[i - 1]]) == 0 ? 0 : 1);
		}
		return poradi;
	}
}
