package cz.geokuk.plugins.kesoid.kind.znamka;

import static org.junit.Assert.*;

import java.util.Arrays;
import java.util.List;

import org.junit.Test;

import cz.geokuk.plugins.kesoid.importek.ZnamkaZFeedu;
import cz.geokuk.plugins.kesoid.importek.ZnamkaZeSbirky;
import cz.geokuk.plugins.kesoid.sestaveni.*;

/** Řádky sbírky se přiřadí jen známce, ke které opravdu patří. */
public class ParovaniSbirkyTest {

	private static final String TYP = "Turistická známka";
	private static final String CESKO = ZemeZnamek.nazev("CZ");
	private static final String SLOVENSKO = ZemeZnamek.nazev("SK");

	private final ParovaniSbirky parovani = new ParovaniSbirky(Arrays.asList(feed(1, "CZ", 7, "Sněžka"), feed(2, "SK", 7, "Kriváň"), feed(3, null, 9, "Rysy"), feed(4, "CZ", 8, null)));

	private static ZnamkaZFeedu feed(final long id, final String kodZeme, final int cislo, final String nazev) {
		final BodZdroje bod = new BodZdroje("TZ" + id, false, null, nazev, Vyska.NEUVEDENA, null, null);
		return new ZnamkaZFeedu(bod, id, kodZeme, null, cislo, null, null, null, null, null, null, List.of());
	}

	private void radek(final String zeme, final String typ, final int cislo, final String nazev, final int podob, final boolean byl) {
		parovani.pridej(new ZnamkaZeSbirky(null, zeme, typ, cislo, nazev, podob, byl));
	}

	@Test
	public void podleZemeACisla() {
		radek(SLOVENSKO, TYP, 7, "jiný název", 1, false);
		assertEquals(new ParovaniSbirky.Stav(1, false), parovani.stav(2));
		assertNull("stejné číslo v jiné zemi", parovani.stav(1));
		assertEquals(0, parovani.nesparovanych());
	}

	@Test
	public void viceRadkuJedneZnamkySeSpoji() {
		radek(CESKO, TYP, 7, "Sněžka", 3, false);
		radek(CESKO, TYP, 7, "Sněžka", 1, true);
		assertEquals(new ParovaniSbirky.Stav(3, true), parovani.stav(1));
		radek(CESKO, TYP, 7, "Sněžka", 2, false);
		assertEquals(new ParovaniSbirky.Stav(3, true), parovani.stav(1));
	}

	@Test
	public void bezTypuMusiSouhlasitNazev() {
		radek(CESKO, null, 7, "Výročí", 1, false);
		radek(CESKO, null, 7, null, 1, false);
		radek(CESKO, null, 8, "Něco", 1, false);
		assertNull(parovani.stav(1));
		assertNull(parovani.stav(4));
		assertEquals(3, parovani.nesparovanych());
		radek(CESKO, null, 7, "SNĚŽKA", 1, false);
		assertNotNull(parovani.stav(1));
	}

	@Test
	public void bezZnameZemePodleCislaANazvu() {
		radek("Atlantida", TYP, 9, "Rysy", 1, true);
		assertEquals(new ParovaniSbirky.Stav(1, true), parovani.stav(3));
		radek("Atlantida", TYP, 9, "Gerlach", 1, true);
		radek("Atlantida", TYP, 9, null, 1, true);
		assertEquals(2, parovani.nesparovanych());
	}

	@Test
	public void jinyTypAChybejiciCisloSeNesparuji() {
		radek(CESKO, "Výroční známka", 7, "Sněžka", 1, true);
		radek(CESKO, TYP, 9, "Rysy", 1, true);
		assertNull(parovani.stav(1));
		assertNull("ve známé zemi číslo není, název nestačí", parovani.stav(3));
		assertEquals(2, parovani.nesparovanych());
	}
}
