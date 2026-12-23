package cz.geokuk.plugins.mapy.kachle.data;

import static org.junit.Assert.*;

import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

/** Diagnostika stahování dlaždic: skládání položek, výpis a předání posluchači. */
public class DiagnosticsDataTest {

	@Test
	public void polozkySeVypisouOdPrvni() {
		final DiagnosticsData koren = DiagnosticsData.create("mapa", "OSM", null);
		final DiagnosticsData dalsi = koren.with("z", 14).with(null, "jen hodnota").with("chyba", null);
		assertEquals("{mapa=OSM; z=14; jen hodnota; chyba=null}", dalsi.toString());
		assertEquals("přidání původní data nezmění", "{mapa=OSM}", koren.toString());
		assertEquals("{}", DiagnosticsData.create(null, null, null).toString());
		assertSame(koren, koren.with("a", 1).getParent());
		assertEquals("a", koren.with("a", 1).getNazev());
		assertEquals(1, koren.with("a", 1).getDato());
	}

	@Test
	public void posluchacDostaneIPridanePolozky() {
		final List<String> zpravy = new ArrayList<>();
		final DiagnosticsData data = DiagnosticsData.create("mapa", "OSM", (d, faze) -> zpravy.add(faze + " " + d));
		data.with("z", 14).send("staženo");
		assertEquals(List.of("staženo {mapa=OSM; z=14}"), zpravy);
		DiagnosticsData.create("mapa", "OSM", null).send("bez posluchače");
	}

	@Test
	public void shodaPodleNazvuAHodnoty() {
		final DiagnosticsData a = DiagnosticsData.create("z", 14, null);
		assertEquals(a, DiagnosticsData.create("z", 14, null));
		assertEquals(a.hashCode(), DiagnosticsData.create("z", 14, null).hashCode());
		for (final DiagnosticsData jine : new DiagnosticsData[] { DiagnosticsData.create("x", 14, null), DiagnosticsData.create("z", 15, null), DiagnosticsData.create(null, 14, null),
				DiagnosticsData.create("z", null, null) }) {
			assertNotEquals(a, jine);
			assertNotEquals(jine, a);
		}
		assertEquals(DiagnosticsData.create(null, null, null), DiagnosticsData.create(null, null, null));
		assertNotEquals(a, null);
		assertNotEquals(a, "z");
	}
}
