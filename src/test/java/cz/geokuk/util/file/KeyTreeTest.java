package cz.geokuk.util.file;

import static org.junit.Assert.*;

import java.util.Arrays;
import java.util.Collections;

import org.junit.Test;

/** Strom, ve kterém se skládají složky ikon přes sebe. */
public class KeyTreeTest {

	private static KeyTree<String, Integer> strom() {
		final KeyTree<String, Integer> t = new KeyTree<>();
		t.add(1, new String[] { "a", "b" });
		t.add(2, new String[] { "a", "c" });
		t.add(3, new String[] { "d" });
		return t;
	}

	@Test
	public void hledani() {
		final KeyTree<String, Integer> t = strom();
		assertEquals(Integer.valueOf(2), t.locate(Arrays.asList("a", "c")).getData());
		assertEquals(Integer.valueOf(2), t.getRoot().locate("a").locate("c").getData());
		assertNull("mezilehlý uzel data nemá", t.locate(Arrays.asList("a")).getData());
		assertNull(t.locate(Arrays.asList("a", "x", "y")));
		assertSame(t.getRoot(), t.locate(Collections.emptyList()));
		assertEquals(2, t.locate(Arrays.asList("a")).getSubNodes().size());
	}

	@Test
	public void pozdejsiPrepiseDrivejsi() {
		final KeyTree<String, Integer> t = strom();
		t.add(9, new String[] { "a", "b" });
		assertEquals(Integer.valueOf(9), t.locate(Arrays.asList("a", "b")).getData());
		assertEquals(Integer.valueOf(2), t.locate(Arrays.asList("a", "c")).getData());
	}

	@Test
	public void odebraniSmazeIPrazdneNadrazene() {
		final KeyTree<String, Integer> t = strom();
		t.remove(new String[] { "a", "b" });
		assertNull(t.locate(Arrays.asList("a", "b")));
		assertNotNull("sourozenec zůstává", t.locate(Arrays.asList("a", "c")));
		t.remove(new String[] { "a", "neni" });
		t.remove(new String[] { "a", "c" });
		assertEquals(Collections.singleton("d"), t.getRoot().getKeys());
	}

	@Test
	public void odebraniSlozkySmazeVseVNi() {
		final KeyTree<String, Integer> t = strom();
		t.remove(new String[] { "a" });
		assertEquals(Collections.singleton("d"), t.getRoot().getKeys());
	}

	@Test
	public void odebraniPodDatyNechaData() {
		final KeyTree<String, Integer> t = strom();
		t.add(4, new String[] { "d", "e" });
		t.remove(new String[] { "d", "e" });
		assertEquals(Integer.valueOf(3), t.locate(Arrays.asList("d")).getData());
	}

	/** Podle rovnosti se pozná, že se ikony na disku nezměnily a nemusí se načítat znovu. */
	@Test
	public void rovnostPodleObsahu() {
		final KeyTree<String, Integer> t = strom();
		assertEquals(strom(), t);
		assertEquals(strom().hashCode(), t.hashCode());
		t.add(9, new String[] { "a", "b" });
		assertNotEquals("jiná data", strom(), t);
		final KeyTree<String, Integer> navic = strom();
		navic.add(null, new String[] { "a", "x" });
		assertNotEquals("uzel navíc", strom(), navic);
		final KeyTree<String, Integer> bezDat = strom();
		bezDat.add(null, new String[] { "d" });
		assertNotEquals(strom(), bezDat);
		assertNotEquals(bezDat, strom());
		assertNotEquals(strom(), null);
		assertNotEquals(strom(), "text");
	}
}
