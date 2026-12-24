package cz.geokuk.plugins.kesoid;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import org.junit.Assert;
import org.junit.Test;

import cz.geokuk.plugins.kesoid.genetika.Genom;

/** Kešoidy v bagu jsou v pořadí, v jakém přišly jejich waypointy ze zdrojů, takže opakované načtení dá stejné pořadí. */
public class PoradiKesoiduTest {

	private static final int POCET = 200;

	private final Genom genom = new Genom();

	private static List<Kesoid> kesoidy(final String predpona) {
		return IntStream.range(0, POCET).mapToObj(i -> SouvislostiProTesty.znamka(predpona + i, predpona + i, 1, 50 + i / 1000.0, 14)).collect(Collectors.toList());
	}

	private static List<String> kody(final List<? extends Kesoid> kesoidy) {
		return kesoidy.stream().map(Kesoid::getIdentifier).collect(Collectors.toList());
	}

	private static void pridej(final KesBag bag, final List<Kesoid> kesoidy) {
		for (final Kesoid k : kesoidy) {
			bag.add(k.getFirstWpt());
		}
	}

	@Test
	public void kesoidyJsouVPoradiPridani() {
		final List<Kesoid> kesoidy = kesoidy("A");
		final KesBag bag = new KesBag(genom);
		pridej(bag, kesoidy);
		pridej(bag, kesoidy.subList(0, 1)); // další waypoint už přidaného kešoidu pořadí nezmění
		bag.done();
		Assert.assertEquals(kody(kesoidy), kody(bag.getKesoidy()));
	}

	@Test
	public void skupinyDrziPoradiIKdyzSePrevezmou() {
		final List<Kesoid> a = kesoidy("A");
		final List<Kesoid> b = kesoidy("B");
		final List<Kesoid> ostatni = kesoidy("C");
		final List<String> poradi = kody(ostatni);
		poradi.addAll(kody(a));
		poradi.addAll(kody(b));

		final KesBag prvni = new KesBag(genom);
		prvni.zacniSkupinu("a", null);
		pridej(prvni, a);
		prvni.zacniSkupinu("b", null);
		pridej(prvni, b);
		prvni.zacniSkupinu(null, null);
		pridej(prvni, ostatni);
		prvni.done();
		Assert.assertEquals(poradi, kody(prvni.getKesoidy()));

		final KesBag dalsi = new KesBag(genom);
		dalsi.zacniSkupinu("a", prvni.getCast("a"));
		dalsi.pridejHotove(a.stream().map(Kesoid::getFirstWpt).collect(Collectors.toCollection(ArrayList::new)));
		dalsi.zacniSkupinu("b", null);
		pridej(dalsi, kesoidy("B"));
		dalsi.zacniSkupinu(null, null);
		pridej(dalsi, kesoidy("C"));
		dalsi.done();
		Assert.assertEquals("znovu načtené i převzaté", poradi, kody(dalsi.getKesoidy()));
	}
}
