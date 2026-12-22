package cz.geokuk.plugins.kesoid.hledani;

import static org.junit.Assert.*;

import java.text.Collator;
import java.util.*;

import org.junit.Test;

public class CeskePoradiTest {

	@Test
	public void radiCeskyAStejneTextyMajiStejnePoradi() {
		assertArrayEquals(new int[] { 4, 2, 1, 3, 1, 0, 0 }, CeskePoradi.poradi(Arrays.asList("Zámek", "Čáp", "Cesta", "Dub", "Cesta", null, "")));
		assertEquals(0, CeskePoradi.poradi(Collections.emptyList()).length);
	}

	/** Pořadí musí být stejné jako při přímém porovnávání. */
	@Test
	public void odpovidaCollatoru() {
		final Collator cesky = Collator.getInstance(Locale.of("cs"));
		final String[] slabiky = { "ch", "c", "č", "h", "Ž", "z", "á", "a", " ", "1", "-" };
		final Random nahoda = new Random(5);
		final List<String> texty = new ArrayList<>();
		for (int i = 0; i < 300; i++) {
			texty.add(slabiky[nahoda.nextInt(slabiky.length)] + slabiky[nahoda.nextInt(slabiky.length)] + slabiky[nahoda.nextInt(slabiky.length)]);
		}
		final int[] poradi = CeskePoradi.poradi(texty);
		for (int i = 0; i < texty.size(); i++) {
			for (int j = 0; j < texty.size(); j++) {
				assertEquals(texty.get(i) + " × " + texty.get(j), Integer.signum(cesky.compare(texty.get(i), texty.get(j))), Integer.signum(Integer.compare(poradi[i], poradi[j])));
			}
		}
	}
}
