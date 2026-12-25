package cz.geokuk.plugins.kesoid.kind.waymark;

import static cz.geokuk.plugins.kesoid.importek.ZkouskaProcaku.*;
import static org.junit.Assert.*;

import org.junit.Test;

import cz.geokuk.plugins.kesoid.EKesVztah;
import cz.geokuk.plugins.kesoid.Kesoid;
import cz.geokuk.plugins.kesoid.importek.*;
import cz.geokuk.util.procak.EProcakResult;

/** Waymarky ze všech zdrojů: autor, vlastnictví, datum založení a kategorie. */
public class WaymarkGpxWptProcakTest {

	private static Kesoid nacti(final Zaznam zaznam) {
		final ZkouskaProcaku z = new ZkouskaProcaku(new WaymarkPlugin());
		assertEquals(EProcakResult.DONE, z.zpracuj(zaznam));
		return z.jediny();
	}

	private static void over(final Kesoid k, final EKesVztah vztah, final String autor, final String zalozeno, final String url) {
		assertEquals("WM1", k.getIdentifier());
		assertEquals("Rozhledna", k.getNazev());
		assertEquals("Lookout Towers", k.getMainWpt().getSym());
		assertEquals(vztah, k.getVztah());
		assertEquals(autor, k.getAuthor());
		assertEquals(zalozeno, k.getHidden());
		assertEquals(url, k.getUrl());
	}

	private static GpxWpt zGpxGeogetu(final String sym, final String autor) {
		final GpxWpt g = gpx("WM1", sym, "Rozhledna", "Lookout   Towers");
		g.groundspeak.placedBy = autor;
		g.time = "2020-01-31T00:00:00";
		g.link.href = "http://example.org/WM1";
		return g;
	}

	private static GpxWpt zWaymarkingu(final String autor) {
		final GpxWpt g = gpx("WM1", "Waymark", "jiný název", autor == null ? null : "jiný typ");
		if (autor != null) {
			g.groundspeak.placedBy = autor;
		}
		g.type = "Lookout  Towers";
		g.link.href = "http://example.org/WM1";
		g.link.text = "Rozhledna";
		return g;
	}

	@Test
	public void gpxZGeogetu() {
		over(nacti(zGpxGeogetu("Geocache", "Karel")), EKesVztah.NORMAL, "Karel", "2020-01-31T00:00:00", "http://example.org/WM1");
		over(nacti(zGpxGeogetu("Geocache Found", NICK)), EKesVztah.OWN, NICK, "2020-01-31T00:00:00", "http://example.org/WM1");
	}

	@Test
	public void gpxZWaymarkingu() {
		assertEquals(EKesVztah.NORMAL, nacti(zWaymarkingu(null)).getVztah());
		over(nacti(zWaymarkingu("Karel")), EKesVztah.NORMAL, "Karel", null, "http://example.org/WM1");
		over(nacti(zWaymarkingu(NICK)), EKesVztah.OWN, NICK, null, "http://example.org/WM1");
	}

	@Test
	public void databazeGeogetu() {
		for (final String autor : new String[] { "Karel", NICK }) {
			over(nacti(GeogetKes.builder().bod(bod("WM1")).nazev("Rozhledna").autor(autor).typ("Lookout  Towers").zalozeno(20200131).build()),
					NICK.equals(autor) ? EKesVztah.OWN : EKesVztah.NORMAL, autor, "2020-01-31T00:00:00.000", "http://coord.info/WM1");
		}
	}

	@Test
	public void databazeGsakuAOpensaku() {
		for (final String autor : new String[] { "Karel", NICK }) {
			final EKesVztah vztah = NICK.equals(autor) ? EKesVztah.OWN : EKesVztah.NORMAL;
			over(nacti(GsakKes.builder().bod(bod("WM1")).nazev("Rozhledna").zalozil(autor).typ("Lookout  Towers").zalozeno("2020-01-31").build()), vztah, autor, "2020-01-31",
					"http://coord.info/WM1");
			over(nacti(OpensakKes.builder().bod(bod("WM1")).nazev("Rozhledna").zalozil(autor).typ("Lookout  Towers").zalozeno("2020-01-31").build()), vztah, autor, "2020-01-31",
					"http://coord.info/WM1");
		}
	}

	@Test
	public void jineZaznamyNebere() {
		final ZkouskaProcaku z = new ZkouskaProcaku(new WaymarkPlugin());
		assertEquals(EProcakResult.NEVER, z.zpracuj(gpx("GC1", "Waymark", null, null)));
		assertEquals(EProcakResult.NEVER, z.zpracuj(gpx("WM1", "Flag", null, null)));
		assertEquals(EProcakResult.NEVER, z.zpracuj(gpx("GC1", "Geocache", "Keš", "Traditional Cache")));
		assertEquals(EProcakResult.NEVER, z.zpracuj(GeogetKes.builder().bod(bod("GC1")).build()));
		assertEquals(EProcakResult.NEVER, z.zpracuj(GsakKes.builder().bod(bod("GC1")).build()));
		assertEquals(EProcakResult.NEVER, z.zpracuj(OpensakKes.builder().bod(bod("GC1")).build()));
		assertTrue(z.kesoidy().isEmpty());
	}
}
