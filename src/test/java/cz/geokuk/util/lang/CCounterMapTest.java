package cz.geokuk.util.lang;

import org.junit.Assert;
import org.junit.Test;

/** Celkový počet odpovídá součtu čítačů i po odečtení pod nulu a nastavení. */
public class CCounterMapTest {

	@Test
	public void celkovyPocet() {
		final CCounterMap<String> cm = new CCounterMap<>();
		cm.add("a", 3);
		cm.add("b", 7);
		Assert.assertEquals(10, cm.count());
		cm.add("b", -10); // pod nulu nejde
		Assert.assertEquals(0, cm.count("b"));
		Assert.assertEquals(3, cm.count());
		cm.set("a", 5);
		cm.set("c", 2);
		Assert.assertEquals(7, cm.count());
		cm.set("a", 0);
		Assert.assertEquals(2, cm.count());
	}

	/** Změny vracejí hodnotu čítače před změnou. */
	@Test
	public void vraciPredchoziHodnotu() {
		final CCounterMap<String> cm = new CCounterMap<>();
		Assert.assertEquals(0, cm.inc("a"));
		Assert.assertEquals(1, cm.add("a", 4));
		Assert.assertEquals(5, cm.dec("a"));
		Assert.assertEquals(4, cm.set("a", 9));
		Assert.assertEquals(9, cm.reset("a"));
		Assert.assertEquals(0, cm.dec("a"));
		Assert.assertEquals(0, cm.set("a", 3));
		Assert.assertEquals(3, cm.set("a", -1));
		Assert.assertEquals(0, cm.count("a"));
		Assert.assertEquals(0, cm.count());
	}

	/** Čítač na nule v mapě není. */
	@Test
	public void nulovyCitacZmizi() {
		final CCounterMap<String> cm = new CCounterMap<>();
		cm.add("a", 2);
		cm.add("b", 1);
		cm.add("c", 0);
		cm.add("d", -1);
		cm.set("e", 0);
		cm.set("f", -1);
		cm.dec("b");
		Assert.assertEquals(java.util.Map.of("a", 2), cm.getMap());
	}

	@Test
	public void prictaniAOdecteniMapy() {
		final CCounterMap<String> cm = new CCounterMap<>();
		cm.add("a", 5);
		cm.add("b", 1);
		final CCounterMap<String> druha = new CCounterMap<>();
		druha.add("b", 3);
		druha.add("c", 2);
		Assert.assertEquals("součet před přičtením", 6, cm.add(druha));
		Assert.assertEquals(java.util.Map.of("a", 5, "b", 4, "c", 2), cm.getMap());
		Assert.assertEquals(11, cm.count());
		druha.set("b", 10);
		Assert.assertEquals("součet před odečtením", 11, cm.sub(druha));
		Assert.assertEquals(java.util.Map.of("a", 5), cm.getMap());
		Assert.assertEquals(5, cm.reset());
		Assert.assertEquals(0, cm.count());
		Assert.assertTrue(cm.getMap().isEmpty());
	}

	/** Výpis má zarovnané hodnoty v pořadí, v jakém čítače vznikly. */
	@Test
	public void vypis() {
		final CCounterMap<String> cm = new CCounterMap<>();
		cm.add("dlouhý", 7);
		cm.add("a", 120);
		final String konec = System.lineSeparator();
		Assert.assertEquals("dlouhý ..... 7" + konec + "a ........ 120" + konec, cm.toString());
	}
}
