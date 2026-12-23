package cz.geokuk.plugins.kesoid.mapicon;

import java.net.URI;
import java.util.*;

import org.junit.Assert;
import org.junit.Test;

import cz.geokuk.plugins.kesoid.genetika.*;

/** Krátké jméno alely v názvu souboru ikony znamená tutéž alelu, jakou má keš. */
public class LegacyAlelaNamesTest {

	private final Genom genom = new Genom();

	private Set<Alela> alelyIkony(final String jmeno) throws Exception {
		return new IconDefNacitac(genom, jmeno, URI.create("file:///neni.png").toURL(), new IkonNacitacSada(genom)).loadIconDef(null).getAlelyx();
	}

	@Test
	public void ikonaPodleTerenuAObtiznosti() throws Exception {
		Assert.assertEquals(Collections.singleton(genom.ALELA_ter45), alelyIkony("_ter45.png"));
		Assert.assertEquals(new HashSet<>(Arrays.asList(genom.ALELA_ter10, genom.ALELA_dif25)), alelyIkony("_ter10_dif25.png"));
		Assert.assertEquals("kvalifikované jméno", Collections.singleton(genom.ALELA_ter45), alelyIkony("_ter-ter45.png"));
	}

	@Test
	public void kazdyStupenTerenuAObtiznostiJeAlelouSvehoGenu() {
		for (final String jmenoGenu : new String[] { "ter", "dif" }) {
			final Set<String> alely = new TreeSet<>();
			for (final Alela alela : genom.gen(jmenoGenu).getAlely()) {
				alely.add(jmenoGenu + "-" + alela.simpleName());
			}
			final Set<String> prelozene = new TreeSet<>();
			for (final int stupen : new int[] { 0, 10, 15, 20, 25, 30, 35, 40, 45, 50 }) {
				prelozene.add(LegacyAlelaNames.preloz(jmenoGenu + stupen));
			}
			Assert.assertEquals(alely, prelozene);
		}
	}
}
