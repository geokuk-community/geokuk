package cz.geokuk.plugins.challenge;

import java.io.IOException;
import java.util.Optional;

import org.junit.Assert;
import org.junit.Test;

import cz.geokuk.plugins.challenge.Challenge.DruhOblasti;
import cz.geokuk.plugins.challenge.Challenge.OblastDef;
import cz.geokuk.plugins.challenge.Challenge.Stred;
import cz.geokuk.plugins.challenge.Challenge.Typ;
import cz.geokuk.plugins.challenge.Challenge.ZdrojPravidel;

public class Katalog360Test {

	private static final String POLOZKA = "{\"kod\":\"GC1\",\"nazev\":\"N\",\"lat\":50,\"lon\":14,\"oblast\":{\"druh\":\"SADA\",\"id\":[\"a\",\"b\"]}}";

	private static String katalog(final String polozky) {
		return "{\"challenge\":[" + polozky + "]}";
	}

	/** Názvy šablon jsou v uloženém nastavení uživatele, nesmí se změnit. */
	@Test
	public void vestavenyKatalogDavaSablonySeStalymiNazvyStredemAOblasti() {
		Assert.assertEquals(new Challenge("GC4PCQB – Challenge - 360 degrees of the Czech Republic", Typ.SEKTORY_360, Stred.listing("GC4PCQB"), OblastDef.stat("stat-cz"), ZdrojPravidel.PGC),
				Sablony.cesko360());
		Assert.assertEquals(new Challenge("GC56R49 – Challenge - 360 Degrees of Prague", Typ.SEKTORY_360, Stred.listing("GC56R49"), OblastDef.sada("praha"), ZdrojPravidel.PGC),
				Sablony.praha360());
		Assert.assertEquals(49.743750, Katalog360.najdi("gc4pcqb").lat, 0);
		Assert.assertEquals(15.338633, Katalog360.najdi("gc4pcqb").lon, 0);
		Assert.assertNull(Katalog360.najdi("GC1"));
	}

	@Test
	public void kazdaPolozkaJeSablonaMaDataOblastiAStredVNi() {
		final ZdrojovyPoskytovatelOblasti oblasti = new ZdrojovyPoskytovatelOblasti();
		for (final Katalog360.Polozka p : Katalog360.polozky()) {
			Assert.assertTrue(p.kod, Sablony.vse().contains(p.sablona()));
			boolean uvnitr = p.sablona().oblast().druh() == DruhOblasti.ZADNA;
			for (final String id : p.sablona().oblast().idOblasti()) {
				final Optional<Oblast> o = oblasti.najdi(id);
				Assert.assertTrue(p.kod + " " + id, o.isPresent());
				uvnitr |= o.get().obsahuje(p.lat, p.lon);
			}
			Assert.assertTrue(p.kod + ": střed leží v oblasti", uvnitr);
		}
	}

	@Test
	public void polozkaSeSadouOblastiABezOmezeni() throws IOException {
		Assert.assertEquals(OblastDef.sada("a", "b"), Katalog360.nacti(katalog(POLOZKA)).get(0).sablona().oblast());
		Assert.assertEquals(OblastDef.zadna(), Katalog360.nacti(katalog(POLOZKA.replace("SADA", "ZADNA"))).get(0).sablona().oblast());
	}

	@Test
	public void chybnyKatalogJeChyba() {
		for (final String json : new String[] { "[]", "{}", katalog("1"), katalog(POLOZKA + "," + POLOZKA), katalog(POLOZKA.replace("\"kod\"", "\"x\"")), katalog(POLOZKA.replace("50", "95")),
				katalog(POLOZKA.replace("50", "\"50\"")), katalog(POLOZKA.replace("SADA", "STAT")), katalog(POLOZKA.replace("SADA", "JINA")), katalog(POLOZKA.replace("\"a\",\"b\"", "")),
				katalog(POLOZKA.replace("\"a\"", "1")) }) {
			try {
				Katalog360.nacti(json);
			} catch (final IOException e) {
				continue;
			}
			Assert.fail(json);
		}
	}
}
