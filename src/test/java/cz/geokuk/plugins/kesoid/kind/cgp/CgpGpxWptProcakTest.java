package cz.geokuk.plugins.kesoid.kind.cgp;

import static cz.geokuk.plugins.kesoid.importek.ZkouskaProcaku.*;
import static org.junit.Assert.*;

import java.util.Arrays;
import java.util.List;

import org.junit.Test;

import cz.geokuk.plugins.kesoid.*;
import cz.geokuk.plugins.kesoid.importek.*;
import cz.geokuk.util.procak.EProcakResult;

/** Geodetické body z pseudokeší a jejich doplnění údaji waymarku. */
public class CgpGpxWptProcakTest {

	private static final String KATEGORIE = "Czech  Geodetic Points";

	private final ZkouskaProcaku z = new ZkouskaProcaku(new CgpPlugin());

	private static GpxWpt pseudokes(final String cislo, final String typ) {
		return gpx("GCABC123", "Geocache", cislo, typ);
	}

	private static GeogetKes waymarkGeoget(final String nazev, final String autor) {
		return GeogetKes.builder().bod(bod("WM1")).nazev(nazev).autor(autor).typ(KATEGORIE).zalozeno(20200131).build();
	}

	private void overDoplneny(final Kesoid k, final EKesVztah vztah, final String autor, final String zalozeno, final String url) {
		assertEquals("1234-56.1", k.getIdentifier());
		assertEquals("Bod 1234-56 Kukova hora", k.getNazev());
		assertEquals(vztah, k.getVztah());
		assertEquals(autor, k.getAuthor());
		assertEquals(zalozeno, k.getHidden());
		assertEquals(url, k.getUrl());
	}

	@Test
	public void typPseudokeseUrciDruhBodu() {
		final String[][] dvojice = { { "Traditional Cache", "TrB" }, { "Multi-cache", "ZhB" }, { "Earthcache", "BTP" }, { "Wherigo Cache", "ZGS" }, { "Event Cache", "ZVBP" },
				{ "Cache In Trash Out Event", "PVBP" }, { "Mega-Event Cache", "ZNB" } };
		for (final String[] d : dvojice) {
			final ZkouskaProcaku zkouska = new ZkouskaProcaku(new CgpPlugin());
			assertEquals(d[0], EProcakResult.DONE, zkouska.zpracuj(pseudokes("1234-56.1", d[0])));
			assertEquals(d[0], d[1], zkouska.jediny().getMainWpt().getSym());
		}
		assertEquals(EProcakResult.NEVER, z.zpracuj(pseudokes("1234-56.1", "Virtual Cache")));
	}

	@Test
	public void souradniceJtskAVyskaZNapovedy() {
		final GpxWpt g = pseudokes("1234-56.1 (ETRS)", "Traditional Cache");
		g.groundspeak.encodedHints = "Kukova hora 715'123.45 1043'456.78 512.30 http://example.org/x";
		g.groundspeak.shortDescription = "http://example.org/bod";
		assertEquals(EProcakResult.DONE, z.zpracuj(g));
		final CzechGeodeticPoint bod = (CzechGeodeticPoint) z.jediny();
		assertEquals("1234-56.1", bod.getIdentifier());
		assertEquals("Kukova hora", bod.getNazev());
		assertEquals(1043456.78, bod.getXjtsk(), 1e-6);
		assertEquals(715123.45, bod.getYjtsk(), 1e-6);
		assertEquals(512, bod.getMainWpt().getElevation());
		assertEquals("TrB (ETRS)", bod.getMainWpt().getSym());
		assertEquals("http://example.org/bod", bod.getUrl());
		assertEquals(EKesVztah.NOT, bod.getVztah());
	}

	@Test
	public void nazevZPopisuNeboNahradni() {
		final GpxWpt btp = pseudokes("1234-56.1", "Earthcache");
		btp.groundspeak.shortDescription = "Popis bodu";
		btp.groundspeak.encodedHints = "nápověda";
		z.zpracuj(btp);
		final Kesoid bod = z.jediny();
		assertEquals("Popis bodu", bod.getNazev());
		assertNull("popis není adresa", bod.getUrl());

		final ZkouskaProcaku bezNazvu = new ZkouskaProcaku(new CgpPlugin());
		final GpxWpt trb = pseudokes("1234-56.1", "Traditional Cache");
		trb.groundspeak.encodedHints = "http://example.org/x";
		bezNazvu.zpracuj(trb);
		assertEquals("Geodetický bod", bezNazvu.jediny().getNazev());
	}

	@Test
	public void pridruzenyBodJeWaypointemHlavniho() {
		final GpxWpt pridruzeny = pseudokes("1234-56.2", "Letterbox Hybrid");
		pridruzeny.groundspeak.encodedHints = "715'123.45 1043'456.78 480.90 věž";
		assertEquals("hlavní bod může přijít až později", EProcakResult.PROBABLY_MY_BUT_NEXT_ROUND, z.zpracuj(pridruzeny));
		assertEquals(EProcakResult.DONE, z.zpracuj(pseudokes("1234-56.1", "Traditional Cache")));
		z.dalsiKolo();
		assertEquals(EProcakResult.DONE, z.zpracuj(pridruzeny));
		final Kesoid bod = z.jediny();
		assertEquals(2, bod.getWptsCount());
		for (final Wpt wpt : bod.getWpts()) {
			if (wpt != bod.getMainWpt()) {
				assertEquals("1234-56.2", wpt.getName());
				assertEquals("věž", wpt.getNazev());
				assertEquals("TrB-p", wpt.getSym());
				assertEquals(480, wpt.getElevation());
			}
		}
	}

	@Test
	public void pridruzenyBodBezHlavnihoJeSamostatny() {
		z.dalsiKolo();
		assertEquals(EProcakResult.DONE, z.zpracuj(pseudokes("7777-77.2", "Unknown Cache")));
		assertEquals("ZhB-p", z.jediny().getMainWpt().getSym());
	}

	/** Bod, jeho přidružený bod a waymark mohou být v různých souborech; bez vazby by se změna jednoho neprojevila v ostatních. */
	@Test
	public void souvisejiciZaznamyMajiSpolecnouVazbu() {
		z.zpracuj(pseudokes("1234-56.1", "Traditional Cache"));
		z.zpracuj(pseudokes("1234-56.2", "Letterbox Hybrid"));
		z.zpracuj(waymarkGeoget("Bod 1234-56 Kukova hora", NICK));
		assertEquals(Arrays.asList("cgp:1234-56", "cgp:1234-56", "cgp:1234-56"), z.vazby());
		for (final String typ : new String[] { "Event Cache", "Cache In Trash Out Event", "Mega-Event Cache" }) {
			z.zpracuj(pseudokes("5555-55.1", typ));
		}
		assertEquals("bod bez přidružených vazbu nemá", 3, z.vazby().size());
	}

	@Test
	public void kodPseudokese() {
		for (final String kod : new String[] { "GCAZaz09", "GCABC123" }) {
			assertTrue(kod, CgpGpxWptProcak.jeKodPseudokese(kod));
		}
		for (final String kod : new String[] { "GC12345", "GC1234567", "WMABC123", "GCH6E5-0", "GCABC12@", "GCABC12[", "GCABC12`", "GCABC12{", "GCABC12/", "GCABC12:" }) {
			assertFalse(kod, CgpGpxWptProcak.jeKodPseudokese(kod));
		}
	}

	@Test
	public void waymarkZGeogetuDoplniBod() {
		z.zpracuj(pseudokes("1234-56.1", "Traditional Cache"));
		assertEquals(EProcakResult.DONE, z.zpracuj(waymarkGeoget("Bod 1234-56 Kukova hora", NICK)));
		overDoplneny(z.jediny(), EKesVztah.OWN, NICK, "2020-01-31T00:00:00.000", "http://coord.info/WM1");
	}

	@Test
	public void waymarkZOpensakuDoplniBod() {
		z.zpracuj(pseudokes("1234-56.1", "Traditional Cache"));
		assertEquals(EProcakResult.DONE,
				z.zpracuj(OpensakKes.builder().bod(bod("WM1")).nazev("Bod 1234-56 Kukova hora").zalozil("Karel").typ(KATEGORIE).zalozeno("2020-01-31").build()));
		overDoplneny(z.jediny(), EKesVztah.NORMAL, "Karel", "2020-01-31", "http://coord.info/WM1");
	}

	@Test
	public void waymarkZGpxGeogetuDoplniBod() {
		z.zpracuj(pseudokes("1234-56.1", "Traditional Cache"));
		final GpxWpt wm = gpx("WM1", "Geocache Found", "Bod 1234-56 Kukova hora", KATEGORIE);
		wm.groundspeak.placedBy = NICK;
		wm.time = "2020-01-31";
		wm.link.href = "http://example.org/WM1";
		assertEquals(EProcakResult.DONE, z.zpracuj(wm));
		overDoplneny(z.jediny(), EKesVztah.OWN, NICK, "2020-01-31", "http://example.org/WM1");
	}

	@Test
	public void waymarkZWaymarkinguDoplniBod() {
		z.zpracuj(pseudokes("1234-56.1", "Traditional Cache"));
		final GpxWpt wm = gpx("WM1", "Waymark", "jiný název", "jiný typ");
		wm.groundspeak.placedBy = NICK;
		wm.type = KATEGORIE;
		wm.link.href = "http://example.org/WM1";
		wm.link.text = "Bod 1234-56 Kukova hora";
		assertEquals(EProcakResult.DONE, z.zpracuj(wm));
		overDoplneny(z.jediny(), EKesVztah.OWN, NICK, null, "http://example.org/WM1");
	}

	@Test
	public void waymarkKteryBoduNepatri() {
		z.zpracuj(pseudokes("1234-56.1", "Traditional Cache"));
		assertEquals("název bez čísla bodu", EProcakResult.NEVER, z.zpracuj(waymarkGeoget("Kukova hora", NICK)));
		assertEquals("jiný symbol", EProcakResult.NEVER, z.zpracuj(gpx("WM1", "Flag", "Bod 1234-56", KATEGORIE)));
		assertEquals("bez názvu", EProcakResult.NEVER, z.zpracuj(waymarkGeoget(null, NICK)));
		assertEquals("jiná kategorie", EProcakResult.NEVER,
				z.zpracuj(GeogetKes.builder().bod(bod("WM1")).nazev("Bod 1234-56").autor(NICK).typ("Lookout Towers").build()));
		assertEquals("bod může přijít později", EProcakResult.PROBABLY_MY_BUT_NEXT_ROUND, z.zpracuj(waymarkGeoget("Bod 5555-55", NICK)));
		z.dalsiKolo();
		assertEquals("bod nepřišel", EProcakResult.NEVER, z.zpracuj(waymarkGeoget("Bod 5555-55", NICK)));
		final List<Kesoid> kesoidy = z.kesoidy();
		assertEquals(1, kesoidy.size());
		assertEquals("waymark bod nezměnil", EKesVztah.NOT, kesoidy.get(0).getVztah());
	}

	@Test
	public void pseudokeseZDatabazi() {
		assertEquals(EProcakResult.DONE, z.zpracuj(GeogetKes.builder().bod(bod("GCABC123")).nazev("1111-11.1").typ("Traditional Cache").build()));
		assertEquals(EProcakResult.DONE, z.zpracuj(GsakKes.builder().bod(bod("GCABC124")).nazev("2222-22.1").typ("Multi-cache").build()));
		assertEquals("vlastník DATAZ", EProcakResult.DONE, z.zpracuj(OpensakKes.builder().bod(bod("GC1")).nazev("3333-33.1").vlastnik("DATAZ").typ("Earthcache").build()));
		assertEquals("běžná keš", EProcakResult.NEVER, z.zpracuj(GeogetKes.builder().bod(bod("GC12345")).nazev("Keš").autor("Karel").typ("Traditional Cache").build()));
		assertEquals(3, z.kesoidy().size());
	}
}
