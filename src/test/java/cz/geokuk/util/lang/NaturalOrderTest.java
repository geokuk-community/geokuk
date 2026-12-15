package cz.geokuk.util.lang;

import java.util.*;

import org.junit.Assert;
import org.junit.Test;

public class NaturalOrderTest {

	private final NaturalOrder cs = NaturalOrder.of(Locale.forLanguageTag("cs"));

	private List<String> serad(final String... texty) {
		final List<String> l = new ArrayList<>(Arrays.asList(texty));
		l.sort(cs);
		return l;
	}

	@Test
	public void cislaPodleHodnoty() {
		Assert.assertEquals(Arrays.asList("No. 1", "No. 2", "No. 10", "No. 100"), serad("No. 10", "No. 100", "No. 2", "No. 1"));
		Assert.assertEquals(Arrays.asList("a2b3", "a2b10", "a10b1"), serad("a10b1", "a2b10", "a2b3"));
	}

	@Test
	public void textPodleCollatoru() {
		Assert.assertEquals(Arrays.asList("Cesta", "Čáp", "Hrad", "Chata"), serad("Chata", "Čáp", "Hrad", "Cesta"));
		Assert.assertEquals(Arrays.asList("ábel", "Bedna"), serad("Bedna", "ábel"));
	}

	@Test
	public void uplneUsporadani() {
		Assert.assertTrue(cs.compare("07", "7") != 0);
		Assert.assertEquals(-cs.compare("07", "7"), cs.compare("7", "07"));
		Assert.assertEquals(0, cs.compare("No. 2", "No. 2"));
	}

	@Test
	public void dlouheCisloBezPaddingu() {
		final String dlouhe = "123456789012345678901234";
		Assert.assertEquals(dlouhe, NaturalOrder.padNumbers(dlouhe));
		Assert.assertEquals("x00000000000000000042y", NaturalOrder.padNumbers("x42y"));
	}
}
