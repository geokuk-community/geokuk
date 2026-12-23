package cz.geokuk.plugins.kesoidpopisky;

import static org.junit.Assert.assertArrayEquals;

import java.util.Map;

import org.junit.Before;
import org.junit.Test;

import cz.geokuk.plugins.kesoid.Wpt;
import cz.geokuk.plugins.kesoid.kind.kes.*;

/** Text popisku keše v mapě podle vzoru, který si uživatel napíše v nastavení. */
public class SestavovacPopiskuTest {

	private final Map<String, PopiskyNahrazovac> nahrazovace = new KesPlugin().getPopiskyDef(KesPlugin.KES).getNahrazovace();
	private final Wpt wpt = new Wpt();
	private final Kes kes = new Kes();

	@Before
	public void naplnKes() {
		kes.setIdentifier("GC1234");
		kes.setAuthor("Autor");
		kes.setHidden("2019-05-04");
		kes.setSize(EKesSize.SMALL);
		kes.setDifficulty(EKesDiffTerRating.parse("3.5"));
		kes.setTerrain(EKesDiffTerRating.parse("2"));
		wpt.setName("GC1234");
		wpt.setNazev("U dubu");
		wpt.setSym("Traditional Cache");
		kes.addWpt(wpt);
	}

	private void over(final String vzor, final String... radky) {
		assertArrayEquals(vzor, radky, new SestavovacPopisku(vzor, nahrazovace).sestavPopisek(wpt));
	}

	@Test
	public void znackySeNahradiVPoradiVzoru() {
		over("{nazev} ({wpt})", "U dubu (GC1234)");
		over("{wpt}: {nazev}, {autor} {zalozeno}", "GC1234: U dubu, Autor 2019-05-04");
		over("{wpt}{wpt}-{wpt}", "GC1234GC1234-GC1234");
	}

	@Test
	public void brLameRadky() {
		over("{nazev}{br}{wpt}", "U dubu", "GC1234");
		over("{br}{wpt}{br}{br}konec{br}", "", "GC1234", "", "konec", "");
	}

	@Test
	public void textBezZnacekZustane() {
		over("", "");
		over("jen text", "jen text");
		over("{neznama} { } {wpt", "{neznama} { } {wpt");
		over("a{nbsp}b", "a b");
	}

	@Test
	public void vychoziVzorKese() {
		over(new PopiskyPatterns().asMap().get(KesPlugin.KES), "TSC2 - U dubu (GC1234)");
		over("{typ1}{velikost1}{obtiznost1}{teren1}", "TSC2");
	}
}
