package cz.geokuk.plugins.casovyfiltr;

import static org.junit.Assert.*;

import java.time.LocalDateTime;
import java.util.List;

import org.junit.Test;

import cz.geokuk.plugins.casovyfiltr.CasovyFiltrModel.Rozsah;
import cz.geokuk.plugins.kesoid.EKesVztah;
import cz.geokuk.plugins.kesoid.Kesoid;
import cz.geokuk.plugins.kesoid.kind.kes.Kes;
import cz.geokuk.plugins.kesoid.kind.photo.FotkaProTesty;

public class CasovyFiltrTest {

	private static final LocalDateTime STRED = LocalDateTime.of(2025, 7, 15, 12, 0);

	private static Kesoid fotka(final String exif) {
		return FotkaProTesty.fotka(exif);
	}

	private static Kes kes(final EKesVztah vztah, final String nalez) {
		final Kes kes = new Kes();
		kes.setVztahx(vztah);
		kes.setFoundTime(nalez);
		return kes;
	}

	@Test
	public void fotkaPodleCasuPorizeniVcetneKraju() {
		final CasovyFiltr f = new CasovyFiltr(STRED, OknoCasu.HODINA);
		assertTrue(f.test(fotka("2025:07:15 12:00:00")));
		assertTrue("kraj okna", f.test(fotka("2025:07:15 11:00:00")));
		assertTrue("kraj okna", f.test(fotka("2025:07:15 13:00:00")));
		assertFalse(f.test(fotka("2025:07:15 13:00:01")));
		assertFalse(f.test(fotka("2025:07:15 10:59:59")));
		assertFalse("bez času okno nesplní", f.test(fotka(null)));
	}

	@Test
	public void nalezPodleDneIVKratkemOkne() {
		final CasovyFiltr f = new CasovyFiltr(STRED, OknoCasu.MIN15);
		assertTrue("okno kratší než den vezme celý den nálezu", f.test(kes(EKesVztah.FOUND, "2025-07-15")));
		assertTrue("GeoGet RRRRMMDD", f.test(kes(EKesVztah.FOUND, "20250715")));
		assertFalse(f.test(kes(EKesVztah.FOUND, "2025-07-14")));
		assertFalse(f.test(kes(EKesVztah.FOUND, "2025-07-16")));
		assertFalse("vlastní keš nalezená mimo okno", f.test(kes(EKesVztah.OWN, "2025-07-16")));
		assertTrue("vlastní keš bez nálezu zůstane", f.test(kes(EKesVztah.OWN, null)));
		final CasovyFiltr vecer = new CasovyFiltr(LocalDateTime.of(2025, 7, 15, 23, 50), OknoCasu.MIN15);
		assertTrue(vecer.test(kes(EKesVztah.FOUND, "2025-07-15")));
		assertTrue("okno přes půlnoc vezme oba dny", vecer.test(kes(EKesVztah.FOUND, "2025-07-16")));
		assertFalse(vecer.test(kes(EKesVztah.FOUND, "2025-07-17")));
	}

	@Test
	public void kratkeOknoMimoPolednePouzeDenStredu() {
		for (final int hodina : new int[] { 6, 14, 18 }) {
			final CasovyFiltr f = new CasovyFiltr(LocalDateTime.of(2025, 7, 15, hodina, 0), OknoCasu.MIN15);
			assertTrue("v " + hodina + " h", f.test(kes(EKesVztah.FOUND, "2025-07-15")));
			assertFalse("v " + hodina + " h předchozí den ne", f.test(kes(EKesVztah.FOUND, "2025-07-14")));
			assertFalse("v " + hodina + " h další den ne", f.test(kes(EKesVztah.FOUND, "2025-07-16")));
		}
		final CasovyFiltr pulnoc = new CasovyFiltr(LocalDateTime.of(2025, 7, 16, 0, 0), OknoCasu.MIN15);
		assertTrue("okno, které začíná přesně o půlnoci, sahá do předchozího dne", pulnoc.test(kes(EKesVztah.FOUND, "2025-07-15")));
		assertTrue(pulnoc.test(kes(EKesVztah.FOUND, "2025-07-16")));
		final CasovyFiltr predPulnoci = new CasovyFiltr(LocalDateTime.of(2025, 7, 15, 23, 45), OknoCasu.MIN15);
		assertTrue("konec okna přesně o půlnoci zahrne nový den", predPulnoci.test(kes(EKesVztah.FOUND, "2025-07-16")));
	}

	@Test
	public void nalezVTydnu() {
		final CasovyFiltr f = new CasovyFiltr(STRED, OknoCasu.TYDEN);
		assertTrue(f.test(kes(EKesVztah.FOUND, "2025-07-08")));
		assertTrue(f.test(kes(EKesVztah.FOUND, "2025-07-22")));
		assertFalse(f.test(kes(EKesVztah.FOUND, "2025-07-23")));
		assertFalse(f.test(kes(EKesVztah.FOUND, "2025-07-07")));
	}

	@Test
	public void nalezBezDataNeboSeZastupnymDatemOknoNesplni() {
		final CasovyFiltr f = new CasovyFiltr(LocalDateTime.of(1900, 1, 1, 12, 0), OknoCasu.ROK);
		assertFalse(f.test(kes(EKesVztah.FOUND, "19000101")));
		assertFalse(f.test(kes(EKesVztah.FOUND, null)));
		assertFalse(f.test(kes(EKesVztah.FOUND, "není datum")));
	}

	@Test
	public void ostatniKesoidyProjdou() {
		final CasovyFiltr f = new CasovyFiltr(STRED, OknoCasu.MIN15);
		assertTrue(f.test(kes(EKesVztah.NORMAL, null)));
		assertTrue("nenalezená s datem nálezu jiné keše", f.test(kes(EKesVztah.NORMAL, "2001-01-01")));
		assertTrue(f.test(kes(EKesVztah.OWN, null)));
	}

	@Test
	public void vseNefiltruje() {
		final CasovyFiltr f = new CasovyFiltr(STRED, OknoCasu.VSE);
		assertTrue(f.test(fotka(null)));
		assertTrue(f.test(kes(EKesVztah.FOUND, null)));
	}

	@Test
	public void rozsahFotekANalezuBezZastupnychCasu() {
		final Rozsah r = CasovyFiltrModel.rozsah(List.of(fotka("2016:03:01 08:30:00"), fotka("1970:01:01 00:00:00"), fotka(null), kes(EKesVztah.FOUND, "2024-12-31"),
				kes(EKesVztah.FOUND, "19000101"), kes(EKesVztah.NORMAL, "2030-01-01")));
		assertEquals(LocalDateTime.of(2016, 3, 1, 8, 30), r.od());
		assertEquals(LocalDateTime.of(2024, 12, 31, 23, 59), r.doCasu());
		assertNull(CasovyFiltrModel.rozsah(List.of(kes(EKesVztah.NORMAL, null))));
	}

	@Test
	public void posunOSirkuOknaADesetinuVRozsahu() {
		final Rozsah r = new Rozsah(LocalDateTime.of(2020, 1, 1, 0, 0), LocalDateTime.of(2026, 1, 1, 0, 0));
		assertEquals(STRED.plusDays(14), CasovyFiltrModel.posunuty(STRED, OknoCasu.TYDEN, 1, false, r));
		assertEquals(STRED.minusHours(2), CasovyFiltrModel.posunuty(STRED, OknoCasu.HODINA, -1, false, r));
		assertEquals(STRED.minusMinutes(12), CasovyFiltrModel.posunuty(STRED, OknoCasu.HODINA, -1, true, r));
		assertEquals(STRED.plusDays(365), CasovyFiltrModel.posunuty(STRED, OknoCasu.VSE, 1, false, null));
		assertEquals("na konci rozsahu zůstane", r.doCasu(), CasovyFiltrModel.posunuty(STRED, OknoCasu.ROK, 1, false, r));
		assertEquals("na začátku rozsahu zůstane", r.od(), CasovyFiltrModel.posunuty(STRED, OknoCasu.LET5, -1, false, r));
	}

	@Test
	public void radaOken() {
		assertEquals(OknoCasu.HODINA, OknoCasu.MIN15.sirsi());
		assertEquals(OknoCasu.MIN15, OknoCasu.MIN15.uzsi());
		assertEquals(OknoCasu.VSE, OknoCasu.VSE.sirsi());
		assertEquals(OknoCasu.LET5, OknoCasu.VSE.uzsi());
	}

	@Test
	public void ulozenyStredNecitelnyJeBezStredu() {
		assertEquals(STRED, CasovyFiltrModel.cas("2025-07-15T12:00"));
		assertNull(CasovyFiltrModel.cas("15. 7. 2025"));
		assertNull(CasovyFiltrModel.cas(null));
	}

	@Test
	public void popisRozsahu() {
		assertEquals("15. 7. 2025 11:00 – 13:00", JCasovyFiltr.popisRozsahu(STRED, OknoCasu.HODINA));
		assertEquals("15. 7. 0:00 – 16. 7. 2025 0:00", JCasovyFiltr.popisRozsahu(STRED, OknoCasu.HODIN12));
		assertEquals("31. 12. 2024 23:45 – 1. 1. 2025 0:15", JCasovyFiltr.popisRozsahu(LocalDateTime.of(2025, 1, 1, 0, 0), OknoCasu.MIN15));
		assertEquals("14. 7. – 16. 7. 2025", JCasovyFiltr.popisRozsahu(STRED, OknoCasu.DEN));
		assertEquals("15. 7. 2024 – 15. 7. 2026", JCasovyFiltr.popisRozsahu(STRED, OknoCasu.ROK));
		assertEquals("vše", JCasovyFiltr.popisRozsahu(STRED, OknoCasu.VSE));
	}
}
