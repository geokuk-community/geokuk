package cz.geokuk.plugins.kesoid.importek;

import static cz.geokuk.plugins.kesoid.importek.ImportKesiTest.*;

import org.junit.Assert;
import org.junit.Test;

import cz.geokuk.plugins.kesoid.EKesVztah;
import cz.geokuk.plugins.kesoid.kind.kes.Kes;

/** Datum nálezu z logů v GPX z geocaching.com; nick uživatele v importu je „Ja“ s číslem 42. */
public class DatumNalezuZLoguTest {

	private static final String HINT = "<groundspeak:encoded_hints>nápověda</groundspeak:encoded_hints>";

	private static String log(final String datum, final String typ, final int id, final String kdo) {
		return "<groundspeak:log id=\"1\"><groundspeak:date>" + datum + "</groundspeak:date><groundspeak:type>" + typ + "</groundspeak:type><groundspeak:finder id=\"" + id + "\">" + kdo
				+ "</groundspeak:finder><groundspeak:text encoded=\"False\">Found it &lt;b&gt; 2001-01-01</groundspeak:text></groundspeak:log>";
	}

	private static String wpt(final String sym, final String hint, final String extra, final String... logy) {
		return ImportKesiTest.kes("GC1111", sym, "Traditional Cache", "Cizí", 1, true, false, "2", extra)
				.replace(HINT, hint + "<groundspeak:logs>" + String.join("", logy) + "</groundspeak:logs><groundspeak:travelbugs />");
	}

	private static Kes nacti(final String... wpt) throws Exception {
		return (Kes) importuj(gpx(wpt)).getKesoidy().iterator().next();
	}

	private static String datum(final String... logy) throws Exception {
		return nacti(wpt("Geocache Found", HINT, "", logy)).getFountTime();
	}

	@Test
	public void nalezPodleNickuNeboCisla() throws Exception {
		final String cizi = log("2019-01-01T20:00:00Z", "Found it", 7, "Cizinec");
		Assert.assertEquals("2020-05-06", datum(cizi, log("2020-05-06T19:00:00Z", "Found it", 0, "Ja"), cizi));
		Assert.assertEquals("po změně nicku platí číslo", "2020-05-07", datum(log("2020-05-07T19:00:00Z", "Found it", 42, "Dřívější nick"), cizi));
	}

	/** V GPX je den nálezu v místě keše, převod z UTC by ho posunul. */
	@Test
	public void denSeNeprevadiZUtc() throws Exception {
		Assert.assertEquals("2020-12-31", datum(log("2020-12-31T23:30:00Z", "Found it", 42, "Ja")));
		Assert.assertEquals("2015-12-30", datum(log("2015-12-30T00:00:00.000", "Found it", 42, "Ja")));
	}

	@Test
	public void eventAWebkameraJsouNalezy() throws Exception {
		Assert.assertEquals("2020-05-06", datum(log("2020-05-06T19:00:00Z", "Attended", 42, "Ja")));
		Assert.assertEquals("2020-05-06", datum(log("2020-05-06T19:00:00Z", "Webcam Photo Taken", 42, "Ja")));
	}

	@Test
	public void jineLogyDatumNedaji() throws Exception {
		Assert.assertNull("cizí nález", datum(log("2020-05-06T19:00:00Z", "Found it", 7, "Cizinec")));
		Assert.assertNull("vlastní poznámka", datum(log("2020-05-06T19:00:00Z", "Write note", 42, "Ja"), log("2020-05-05T19:00:00Z", "Didn't find it", 42, "Ja")));
		Assert.assertNull("nečitelné datum", datum(log("včera", "Found it", 42, "Ja")));
		Assert.assertNull("bez logů", datum());
	}

	@Test
	public void zViceNalezuPlatiNejstarsi() throws Exception {
		Assert.assertEquals("2018-03-04", datum(log("2020-05-06T19:00:00Z", "Found it", 42, "Ja"), log("2018-03-04T19:00:00Z", "Found it", 42, "Ja"), log("2019-05-06T19:00:00Z", "Found it", 42, "Ja")));
	}

	@Test
	public void kesBezNapovedy() throws Exception {
		Assert.assertEquals("2020-05-06", nacti(wpt("Geocache Found", "", "", log("2020-05-06T19:00:00Z", "Found it", 42, "Ja"))).getFountTime());
	}

	@Test
	public void rozsireniGeogetuMaPrednost() throws Exception {
		final String nalez = log("2020-05-06T19:00:00Z", "Found it", 42, "Ja");
		final String geoget = "<gpxg:GeogetExtension xmlns:gpxg=\"https://www.geoget.cz/GpxExtensions/v2\"><gpxg:Found>%s</gpxg:Found></gpxg:GeogetExtension>";
		Assert.assertEquals("2020-05-05T16:16:00.000", nacti(wpt("Geocache Found", HINT, String.format(geoget, "2020-05-05T16:16:00.000"), nalez)).getFountTime());
		Assert.assertEquals("prázdné datum GeoGetu", "2020-05-06", nacti(wpt("Geocache Found", HINT, String.format(geoget, ""), nalez)).getFountTime());
	}

	/** O tom, zda je keš nalezená, dál rozhoduje jen symbol. */
	@Test
	public void nenalezenaKesZustaneNenalezena() throws Exception {
		final Kes kes = nacti(wpt("Geocache", HINT, "", log("2020-05-06T19:00:00Z", "Found it", 42, "Ja")));
		Assert.assertEquals(EKesVztah.NORMAL, kes.getVztah());
		Assert.assertNull(kes.getFountTime());
	}

	/** Datum z logu se použije i z kopie keše, která při načtení více zdrojů prohrála. */
	@Test
	public void datumZDuplicity() throws Exception {
		final Kes kes = nacti(ImportKesiTest.kes("GC1111", "Geocache", "Traditional Cache", "Cizí", 1, true, false, "2", ""),
				wpt("Geocache Found", HINT, "", log("2020-05-06T19:00:00Z", "Found it", 42, "Ja")));
		Assert.assertEquals(EKesVztah.FOUND, kes.getVztah());
		Assert.assertEquals("2020-05-06", kes.getFountTime());
	}

	/** Logy nesmí ovlivnit čtení další keše ani přídavných waypointů. */
	@Test
	public void dalsiKesPoLogach() throws Exception {
		final var bag = importuj(gpx(wpt("Geocache Found", HINT, "", log("2020-05-06T19:00:00Z", "Found it", 42, "Ja")),
				ImportKesiTest.kes("GC2222", "Geocache Found", "Traditional Cache", "Cizí", 1, true, false, "2", "")));
		Assert.assertEquals(2, bag.getKesoidy().size());
		for (final var k : bag.getKesoidy()) {
			Assert.assertEquals(k.getIdentifier().equals("GC1111") ? "2020-05-06" : null, ((Kes) k).getFountTime());
		}
	}
}
