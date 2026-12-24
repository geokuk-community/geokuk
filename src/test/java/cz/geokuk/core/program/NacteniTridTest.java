package cz.geokuk.core.program;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

import org.junit.Test;

public class NacteniTridTest {

	private static boolean spusteno;

	static class SeStatickymKodem {
		static {
			spusteno = true;
		}
	}

	/** Pár přejmenovaných tříd nevadí; když jich chybí desetina, seznam už nepomáhá a je potřeba ho vyrobit znovu. */
	@Test
	public void seznamOdpovidaProgramu() {
		final List<String> geokuk = NacteniTrid.seznam().stream().filter(t -> t.startsWith("cz.geokuk.")).collect(Collectors.toList());
		assertTrue("tříd GeoKuku v seznamu: " + geokuk.size(), geokuk.size() > 300);
		final int nacteno = NacteniTrid.nacti(geokuk);
		assertTrue("Seznam tříd zastaral, chybí " + (geokuk.size() - nacteno) + " z " + geokuk.size() + ". Vyrobte ho znovu: vykon/seznam_trid.py", nacteno >= geokuk.size() * 0.9);
	}

	@Test
	public void chybejiciTridaSePreskociAStatickyKodSeNespusti() {
		assertEquals(1, NacteniTrid.nacti(Arrays.asList("cz.geokuk.Neexistuje", NacteniTridTest.class.getName() + "$SeStatickymKodem")));
		assertFalse("načtení nesmí spustit statickou inicializaci", spusteno);
	}
}
