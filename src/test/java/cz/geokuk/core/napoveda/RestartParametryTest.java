package cz.geokuk.core.napoveda;

import static org.junit.Assert.assertEquals;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

import org.junit.After;
import org.junit.Test;

/** Po restartu běží GeoKuk se stejnými parametry. */
public class RestartParametryTest {

	private static final File JAVA = new File("java");
	private static final File ADRESAR = new File("program");

	@After
	public void uklid() {
		Restart.setParametry(new String[0]);
	}

	@Test
	public void parametryProgramuDostaneSpoustec() {
		Restart.setParametry(new String[] { "--ovladani=5000", "--ovladani-devel" });
		assertEquals(ocekavany("--ovladani=5000", "--ovladani-devel"), Restart.prikaz(JAVA, ADRESAR));
	}

	/** Restart by jinak nastavení uživatele smazal podruhé. */
	@Test
	public void mazaniNastaveniSeNeopakuje() {
		Restart.setParametry(new String[] { "--reset", " --RESET ", "--ovladani" });
		assertEquals(ocekavany("--ovladani"), Restart.prikaz(JAVA, ADRESAR));
	}

	private static List<String> ocekavany(final String... parametry) {
		final List<String> prikaz = new ArrayList<>(List.of("java", "-XX:-UsePerfData", "-jar", new File(ADRESAR, "start.jar").getPath(), "--po-ukonceni"));
		prikaz.addAll(List.of(parametry));
		return prikaz;
	}
}
