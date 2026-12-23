package cz.geokuk.plugins.kesoid.mapicon;

import static org.junit.Assert.*;

import java.io.File;
import java.net.MalformedURLException;
import java.util.*;

import org.junit.Test;

import cz.geokuk.plugins.kesoid.genetika.*;

/** Která ikona vrstvy se keši nakreslí, když jich podle jmen souborů vyhovuje víc. */
public class VrstvaVyberIkonyTest {

	private final Genom genom = new Genom();

	/** Vrstva s ikonami podle jmen souborů, přidanými v daném pořadí. */
	private Vrstva vrstva(final String... jmena) throws MalformedURLException {
		final Vrstva vrstva = new Vrstva();
		for (final String jmeno : jmena) {
			vrstva.add(ikona(jmeno));
		}
		return vrstva;
	}

	private IconDef ikona(final String jmeno) throws MalformedURLException {
		final IconDef def = new IconDefNacitac(genom, jmeno, new File(jmeno).toURI().toURL(), new IkonNacitacSada(genom)).loadIconDef(null);
		assertNotNull(jmeno, def);
		return def;
	}

	private String vybrana(final Vrstva vrstva, final Alela... alely) {
		final IconDef def = vrstva.locate(genom.UNIVERZALNI_DRUH.genotypVychozi().with(alely));
		return def == null ? null : new File(def.idp.url.getPath()).getName();
	}

	@Test
	public void ikonaPlatiProKazdouZeSvychAlel() throws Exception {
		for (final String jmeno : new String[] { "_large_hugex.png", "_regul_large_hugex.png", "_small_regul_large_hugex.png" }) {
			final Vrstva v = vrstva(jmeno);
			assertEquals(jmeno, vybrana(v, genom.ALELA_hugex));
			assertEquals(jmeno, vybrana(v, genom.ALELA_large));
			assertNull(vybrana(v, genom.ALELA_micro));
		}
	}

	/** Ikona pro všech osm velikostí a tři stavy se musí rozložit hned, ne za minuty. */
	@Test(timeout = 20_000)
	public void ikonaProMnohoAlel() throws Exception {
		final String jmeno = "_nlist_micro_small_regul_large_hugex_virtu_other_actv_dsbl_arch.png";
		final Vrstva v = vrstva(jmeno);
		assertEquals(jmeno, vybrana(v, genom.ALELA_other, genom.ALELA_arch));
		assertEquals("výchozí stav je také alela", jmeno, vybrana(v, genom.ALELA_other));
		assertNull("velikost neuvedena", vybrana(v, genom.ALELA_arch));
	}

	@Test
	public void konkretnejsiIkonaMaPrednostNezavisleNaPoradi() throws Exception {
		final String obecna = "_large_hugex_other.png";
		final String konkretni = "_large_hugex_other_fnd_own_dpl.png";
		for (final Vrstva v : new Vrstva[] { vrstva(obecna, konkretni), vrstva(konkretni, obecna) }) {
			assertEquals(obecna, vybrana(v, genom.ALELA_hugex));
			assertEquals(konkretni, vybrana(v, genom.ALELA_hugex, genom.ALELA_own));
			assertNull(vybrana(v, genom.ALELA_own));
		}
	}

	@Test
	public void vyssiPrioritaPrebijeKonkretnejsi() throws Exception {
		for (final Vrstva v : new Vrstva[] { vrstva("_hugex_p6.png", "_hugex_fnd.png", "_p3.png"), vrstva("_p3.png", "_hugex_fnd.png", "_hugex_p6.png") }) {
			assertEquals("_hugex_p6.png", vybrana(v, genom.ALELA_hugex, genom.ALELA_fnd));
			assertEquals("ikona bez alel platí pro všechno", "_p3.png", vybrana(v, genom.ALELA_fnd));
		}
	}

	/** Když nejde rozhodnout, nakreslí se jedna z nich a nic nespadne. */
	@Test
	public void dveStejneDobreIkony() throws Exception {
		final String jedna = vybrana(vrstva("_hugex.png", "_fnd.png"), genom.ALELA_hugex, genom.ALELA_fnd);
		assertTrue(jedna, Arrays.asList("_hugex.png", "_fnd.png").contains(jedna));
	}

	@Test
	public void ikonaTypuPlatiJenProSvujTyp() throws Exception {
		final Vrstva v = vrstva("Final Location.png", "Final Location_fnd.png", "Parking Area.png");
		final Alela cil = genom.symGen.alela("Final Location");
		assertEquals("Final Location.png", vybrana(v, cil).replace("%20", " "));
		assertEquals("Final Location_fnd.png", vybrana(v, cil, genom.ALELA_fnd).replace("%20", " "));
		assertNull(vybrana(v, genom.ALELA_fnd));
	}

	@Test
	public void zvyrazneniPrebijeObecneIkonyAleNePrioritni() throws Exception {
		final Vrstva v = vrstva("_p3.png", "_fnd_p6.png");
		v.pridejZvyrazneni(ikona("_hugex_other_virtu.png"));
		assertEquals("_hugex_other_virtu.png", vybrana(v, genom.ALELA_other));
		assertEquals("_fnd_p6.png", vybrana(v, genom.ALELA_other, genom.ALELA_fnd));
		assertEquals("_p3.png", vybrana(v, genom.ALELA_micro));
		assertEquals(new HashSet<>(Arrays.asList(genom.ALELA_hugex, genom.ALELA_other, genom.ALELA_virtu, genom.ALELA_fnd)), v.getPouziteAlely());
	}
}
