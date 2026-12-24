package cz.geokuk.plugins.challenge;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import org.junit.Assert;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import cz.geokuk.core.coordinates.Wgs;
import cz.geokuk.plugins.challenge.Challenge.OblastDef;
import cz.geokuk.plugins.challenge.Challenge.Stred;
import cz.geokuk.plugins.challenge.Challenge.Typ;
import cz.geokuk.plugins.challenge.Challenge.ZdrojPravidel;
import cz.geokuk.plugins.challenge.OblastPolygony.Cast;
import cz.geokuk.plugins.challenge.OblastPolygony.Okraj;
import cz.geokuk.plugins.kesoid.EKesVztah;
import cz.geokuk.plugins.kesoid.Wpt;
import cz.geokuk.plugins.kesoid.kind.kes.Kes;

public class ExportCsvGeogetuTest {

	private static final double LAT = 49.743750;
	private static final double LON = 15.338633;

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	static VypocetSektoruTest.Kes kes(final String id, final double lat, final double lon) {
		return new VypocetSektoruTest.Kes(id, lat, lon, false);
	}

	private static Oblast ctverec(final double lat0, final double lon0, final double lat1, final double lon1) {
		return new OblastPolygony("o", "v1", Collections.singletonList(new Cast(OblastPolygonyTest.ctverec(lat0, lon0, lat1, lon1), Collections.<Okraj> emptyList())));
	}

	private static Challenge definice(final Stred stred, final OblastDef oblast, final ZdrojPravidel zdroj) {
		return new Challenge("T", Typ.SEKTORY_360, stred, oblast, zdroj);
	}

	private static String csv(final Oblast oblast, final VypocetSektoruTest.Kes... kese) {
		return ExportCsvGeogetu.naCsv(ExportCsvGeogetu.sektory(LAT, LON, oblast, Arrays.asList(kese)));
	}

	@Test
	public void radkyMajiTriCisliceAJsouSerazenePodleKodu() {
		// Referenční azimuty z azimuty.txt: Praha 300,107°, Olomouc 96,179°.
		Assert.assertEquals("GC1AAAA;\"096\"\r\nGC2BBBB;\"300\"\r\nGC3CCCC;\"000\"\r\n",
				csv(null, kes("GC3CCCC", LAT + 1, LON + 0.001), kes("GC2BBBB", 50.0755, 14.4378), kes("GC1AAAA", 49.5938, 17.2509)));
	}

	@Test
	public void nalezeneANeaktivniSeVypisouLabALocationlessNe() {
		final VypocetSektoruTest.Kes nalezena = new VypocetSektoruTest.Kes("GC1", 50.0755, 14.4378, true);
		final VypocetSektoruTest.Kes neaktivni = kes("GC2", 50.0755, 14.4378);
		neaktivni.neaktivni = true;
		final VypocetSektoruTest.Kes lab = kes("GC3", 50.0755, 14.4378);
		lab.lab = true;
		final VypocetSektoruTest.Kes locationless = kes("GC4", 50.0755, 14.4378);
		locationless.locationless = true;
		Assert.assertEquals("GC1;\"300\"\r\nGC2;\"300\"\r\n", csv(null, nalezena, neaktivni, lab, locationless));
	}

	@Test
	public void kesMimoOblastAVeStreduSeNevypise() {
		final Oblast oblast = ctverec(49, 14, 51, 16);
		Assert.assertEquals("GC1;\"300\"\r\n", csv(oblast, kes("GC1", 50.0755, 14.4378), kes("GC2", 49.5938, 17.2509), kes("GC3", LAT, LON)));
	}

	@Test
	public void nazevSouboruPodleOblastiJinakPodleKoduStredu() {
		Assert.assertEquals("360CZ.csv", ExportCsvGeogetu.nazevSouboru(Sablony.cesko360()));
		Assert.assertEquals("360Praha.csv", ExportCsvGeogetu.nazevSouboru(Sablony.praha360()));
		Assert.assertEquals("360.csv", ExportCsvGeogetu.nazevSouboru(Sablony.od360Domova()));
		Assert.assertEquals("360GC4455Y.csv", ExportCsvGeogetu.nazevSouboru(definice(Stred.listing("GC4455Y"), OblastDef.zadna(), ZdrojPravidel.PGC)));
	}

	@Test
	public void priponaCsvSeDoplniJenKdyzChybi() {
		Assert.assertEquals(new File("a.csv"), JChallengeDialog.sPriponouCsv(new File("a")));
		Assert.assertEquals(new File("a.CSV"), JChallengeDialog.sPriponouCsv(new File("a.CSV")));
	}

	/** Export přes plánovač: vypnutá challenge, střed z keše v datech, jen keše z oblasti; i u pravidel Stator je azimut sférický. */
	@Test
	public void planovacExportujeIVypnutouChallengeSferickymAzimutem() throws Exception {
		final PlanovacChallenge planovac = planovac();
		try {
			final double[] bod = bodSRozdilnymSektorem();
			final List<VypocetSektoruTest.Kes> kese = Arrays.asList(kes("GC4PCQB", LAT, LON), kes("GC2", bod[0], bod[1]), kes("GC3", LAT, LON + 20));
			planovac.keseNacteny(kese);
			final Path soubor = tmp.getRoot().toPath().resolve("360CZ.csv");
			Assert.assertEquals(1, planovac.exportujCsv(definice(Stred.listing("GC4PCQB"), OblastDef.stat("cz"), ZdrojPravidel.STATOR), soubor));
			final int sektor = Geodezie.sektor(Geodezie.azimutKoule(LAT, LON, bod[0], bod[1]));
			Assert.assertEquals(String.format("GC2;\"%03d\"\r\n", sektor), new String(Files.readAllBytes(soubor), StandardCharsets.UTF_8));
		} finally {
			planovac.zavri();
		}
	}

	/** Střed z listingu je na původních souřadnicích keše, ne na opravených (hlavní waypoint je pak Final Location); RC16 L-030. */
	@Test
	public void stredZListinguJeNaPuvodnichSouradnicich() throws Exception {
		final Kes stred = new Kes();
		stred.setIdentifier("GC4PCQB");
		stred.setVztahx(EKesVztah.NORMAL);
		final Wpt listing = new Wpt();
		listing.setWgs(new Wgs(LAT, LON));
		listing.setSym("Unknown Cache");
		stred.addWpt(listing);
		final Wpt finalka = new Wpt();
		finalka.setWgs(new Wgs(LAT, LON + 1));
		finalka.setSym("Final Location");
		stred.addWpt(finalka);
		stred.setMainWpt(finalka);

		final PlanovacChallenge planovac = planovac();
		try {
			// Keš na sever od listingu, ale na severozápad od finálky.
			planovac.keseNacteny(Arrays.<VstupKes> asList(KesVstup.z(stred), kes("GC2", LAT + 0.5, LON)));
			final Path soubor = tmp.getRoot().toPath().resolve("360CZ.csv");
			planovac.exportujCsv(definice(Stred.listing("GC4PCQB"), OblastDef.zadna(), ZdrojPravidel.PGC), soubor);
			final String csv = new String(Files.readAllBytes(soubor), StandardCharsets.UTF_8);
			Assert.assertTrue(csv, csv.contains("GC2;\"000\"\r\n"));
		} finally {
			planovac.zavri();
		}
	}

	private static double[] bodSRozdilnymSektorem() {
		for (double lon = LON + 0.2; lon < LON + 2; lon += 0.0005) {
			final double lat = LAT + 0.5;
			if (Geodezie.sektor(Geodezie.azimutKoule(LAT, LON, lat, lon)) != Geodezie.sektor(Geodezie.azimutElipsoid(LAT, LON, lat, lon))) {
				return new double[] { lat, lon };
			}
		}
		throw new AssertionError("bod s rozdílným sektorem");
	}

	@Test
	public void bezDatStreduNeboKesiJeDuvodASouborNevznikne() throws Exception {
		final PlanovacChallenge planovac = planovac();
		try {
			final Path soubor = tmp.getRoot().toPath().resolve("x.csv");
			final Challenge c = definice(Stred.listing("GC9ZZZZ"), OblastDef.zadna(), ZdrojPravidel.PGC);
			Assert.assertTrue(duvod(planovac, c, soubor).contains("nejsou načtené"));
			planovac.keseNacteny(Collections.singletonList(kes("GC1", 50, 14)));
			Assert.assertTrue(duvod(planovac, c, soubor).contains("GC9ZZZZ"));
			planovac.keseNacteny(Collections.singletonList(kes("GC9ZZZZ", LAT, LON)));
			Assert.assertTrue(duvod(planovac, c, soubor).contains("žádná načtená keš"));
			Assert.assertFalse(Files.exists(soubor));
		} finally {
			planovac.zavri();
		}
	}

	private static String duvod(final PlanovacChallenge planovac, final Challenge c, final Path soubor) throws Exception {
		try {
			planovac.exportujCsv(c, soubor);
		} catch (final ChallengeChyba e) {
			return e.getMessage();
		}
		throw new AssertionError("export měl selhat");
	}

	private PlanovacChallenge planovac() {
		final ChallengeModel model = new ChallengeModel();
		return new PlanovacChallenge(model, id -> Optional.of(ctverec(48, 14, 52, 18)), () -> new Wgs(50, 14), () -> tmp.getRoot().toPath(), () -> null, k -> {}, 60_000);
	}
}
