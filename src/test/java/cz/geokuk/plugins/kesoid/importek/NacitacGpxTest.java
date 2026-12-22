package cz.geokuk.plugins.kesoid.importek;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.*;

import org.junit.Assert;
import org.junit.Test;

import cz.geokuk.core.coordinates.Wgs;

/** Čtení GPX ve tvaru, jaký vytváří GeoGet a geocaching.com. */
public class NacitacGpxTest {

	private static final String GPX_GEOGET = "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n"
			+ "<gpx version=\"1.0\" xmlns=\"http://www.topografix.com/GPX/1/0\">\n"
			+ " <wpt lat=\"50.08520\" lon=\"14.42430\">\n"
			+ "  <time>2015-06-01T00:00:00Z</time>\n"
			+ "  <name>GC12345</name>\n"
			+ "  <desc>Keš u řeky by Kačer (2/3.5)</desc>\n"
			+ "  <url>https://coord.info/GC12345</url>\n"
			+ "  <urlname>Keš u řeky</urlname>\n"
			+ "  <sym>Geocache Found</sym>\n"
			+ "  <type>Geocache|Traditional Cache</type>\n"
			+ "  <groundspeak:cache id=\"1\" available=\"True\" archived=\"False\" xmlns:groundspeak=\"http://www.groundspeak.com/cache/1/0/1\">\n"
			+ "   <groundspeak:name>Keš u řeky</groundspeak:name>\n"
			+ "   <groundspeak:placed_by>Kačer</groundspeak:placed_by>\n"
			+ "   <groundspeak:owner id=\"1487776\">Kačer</groundspeak:owner>\n"
			+ "   <groundspeak:type>Traditional Cache</groundspeak:type>\n"
			+ "   <groundspeak:container>Regular</groundspeak:container>\n"
			+ "   <groundspeak:difficulty>2</groundspeak:difficulty>\n"
			+ "   <groundspeak:terrain>3.5</groundspeak:terrain>\n"
			+ "   <groundspeak:country>Czech Republic</groundspeak:country>\n"
			+ "   <groundspeak:state>Praha</groundspeak:state>\n"
			+ "   <groundspeak:short_description html=\"True\"><![CDATA[Krátký <b>popis</b>]]></groundspeak:short_description>\n"
			+ "   <groundspeak:long_description html=\"True\"><![CDATA[Dlouhý popis]]></groundspeak:long_description>\n"
			+ "   <groundspeak:encoded_hints>Pod kamenem</groundspeak:encoded_hints>\n"
			+ "   <groundspeak:logs><groundspeak:log id=\"1\"><groundspeak:text>TFTC</groundspeak:text></groundspeak:log></groundspeak:logs>\n"
			+ "  </groundspeak:cache>\n"
			+ "  <gpxg:GeogetExtension xmlns:gpxg=\"https://www.geoget.cz/GpxExtensions/v2\">\n"
			+ "   <gpxg:Found>2020-05-01T10:00:00</gpxg:Found>\n"
			+ "   <gpxg:Flag>2</gpxg:Flag>\n"
			+ "   <gpxg:Tags>\n"
			+ "    <gpxg:Tag Category=\"Hodnoceni\"><![CDATA[80%]]></gpxg:Tag>\n"
			+ "    <gpxg:Tag Category=\"Hodnoceni-Pocet\"><![CDATA[12x]]></gpxg:Tag>\n"
			+ "    <gpxg:Tag Category=\"Znamka\"><![CDATA[75]]></gpxg:Tag>\n"
			+ "    <gpxg:Tag Category=\"BestOf\"><![CDATA[3]]></gpxg:Tag>\n"
			+ "    <gpxg:Tag Category=\"favorites\"><![CDATA[15]]></gpxg:Tag>\n"
			+ "    <gpxg:Tag Category=\"Elevation\"><![CDATA[467]]></gpxg:Tag>\n"
			+ "    <gpxg:Tag Category=\"CZ kraj\"><![CDATA[Praha]]></gpxg:Tag>\n"
			+ "    <gpxg:Tag Category=\"CZ okres\"><![CDATA[Praha]]></gpxg:Tag>\n"
			+ "    <gpxg:Tag Category=\"geokuk_barva\"><![CDATA[modra]]></gpxg:Tag>\n"
			+ "   </gpxg:Tags>\n"
			+ "  </gpxg:GeogetExtension>\n"
			+ " </wpt>\n"
			+ " <wpt lat=\"50.086\" lon=\"14.425\">\n"
			+ "  <name>PK12345</name>\n"
			+ "  <cmt>Parkoviště</cmt>\n"
			+ "  <desc>Parking Area</desc>\n"
			+ "  <sym>Parking Area</sym>\n"
			+ "  <type>Waypoint|Parking Area</type>\n"
			+ " </wpt>\n"
			+ "</gpx>\n";

	private static final String GPX_11_S_TRASOU = "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n"
			+ "<gpx version=\"1.1\" xmlns=\"http://www.topografix.com/GPX/1/1\">\n"
			+ " <wpt lat=\"-33.85\" lon=\"-70.65\"><ele>520.5</ele><name>Bod</name><link href=\"https://example.org/bod\"><text>Odkaz</text><type>text/html</type></link></wpt>\n"
			+ " <trk><name>Výlet</name>\n"
			+ "  <trkseg><trkpt lat=\"50.0\" lon=\"14.0\"/><trkpt lat=\"50.1\" lon=\"14.1\"/></trkseg>\n"
			+ "  <trkseg><trkpt lat=\"50.2\" lon=\"14.2\"/></trkseg>\n"
			+ " </trk>\n"
			+ "</gpx>\n";

	private static final String GPX_S_PLANEM_A_RIDICIMI_BODY = "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n"
			+ "<gpx version=\"1.1\" xmlns=\"http://www.topografix.com/GPX/1/1\" xmlns:gk=\"http://geokuk.cz/gpx/1\">\n"
			+ " <rte><name>Plán</name>\n"
			+ "  <rtept lat=\"49.0\" lon=\"16.0\"><extensions><gk:bod/></extensions></rtept>\n"
			+ "  <rtept lat=\"49.1\" lon=\"16.1\"><name>mezi</name></rtept>\n"
			+ "  <rtept lat=\"abc\" lon=\"16.2\"/>\n"
			+ "  <rtept lon=\"16.2\"/>\n"
			+ "  <rtept lat=\"49.3\" lon=\"16.3\"><extensions><gk:bod/></extensions></rtept>\n"
			+ " </rte>\n"
			+ " <wpt lat=\"50.5\" lon=\"15.5\"><name>GC1</name></wpt>\n"
			+ "</gpx>\n";

	/** Zaznamenává waypointy, které parser předá načítání kešoidů. */
	private static class Waypointy implements IImportBuilder {
		final List<GpxWpt> waypointy = new ArrayList<>();

		@Override
		public cz.geokuk.plugins.kesoid.sestaveni.Zdroj zdroj() {
			return null;
		}

		@Override
		public String vygenerujJmeno() {
			return "Geokuk";
		}

		@Override
		public void pridej(final Zaznam zaznam) {
			final GpxWpt w = (GpxWpt) zaznam;
			waypointy.add(w);
		}

		@Override
		public void init() {}

		@Override
		public void done() {}
	}

	/** Zaznamenává, co parser předá příjemci tras. */
	private static class Trasy implements PrijemceTras {
		final List<String> udalosti = new ArrayList<>();

		@Override
		public void zacniTrasu() {
			udalosti.add("trasa");
		}

		@Override
		public void nazevTrasy(final String nazev) {
			udalosti.add("název " + nazev);
		}

		@Override
		public void zacniSegment() {
			udalosti.add("segment");
		}

		@Override
		public void bod(final Wgs wgs, final boolean ridici) {
			udalosti.add((ridici ? "řídicí bod " : "bod ") + wgs.lat + "," + wgs.lon);
		}

		@Override
		public void konecSegmentu() {
			udalosti.add("konec segmentu");
		}

		@Override
		public void konecTrasy() {
			udalosti.add("konec trasy");
		}
	}

	private static Waypointy nacti(final String gpx) throws Exception {
		final Waypointy waypointy = new Waypointy();
		new NacitacGpx().nacti(new ByteArrayInputStream(gpx.getBytes(StandardCharsets.UTF_8)), "test.gpx", waypointy, null);
		return waypointy;
	}

	private static List<String> nactiTrasy(final String gpx) throws Exception {
		final Trasy trasy = new Trasy();
		new NacitacGpx().nactiTrasy(new ByteArrayInputStream(gpx.getBytes(StandardCharsets.UTF_8)), "test.gpx", trasy);
		return trasy.udalosti;
	}

	@Test
	public void kesZGeogetu() throws Exception {
		final GpxWpt kes = nacti(GPX_GEOGET).waypointy.get(0);
		Assert.assertEquals("GC12345", kes.name);
		Assert.assertEquals(50.0852, kes.wgs.lat, 1e-9);
		Assert.assertEquals(14.4243, kes.wgs.lon, 1e-9);
		Assert.assertEquals("2015-06-01T00:00:00Z", kes.time);
		Assert.assertEquals("Keš u řeky by Kačer (2/3.5)", kes.desc);
		Assert.assertEquals("https://coord.info/GC12345", kes.link.href);
		Assert.assertEquals("Keš u řeky", kes.link.text);
		Assert.assertEquals("Geocache Found", kes.sym);
		Assert.assertEquals("Geocache|Traditional Cache", kes.type);
	}

	/** GUID vlastníka (Lab Cache) není chyba; jiné nečíselné číslo se hlásí jednou za soubor, ne u každé keše. */
	@Test
	public void nenumerickyVlastnikJednouZaSoubor() throws Exception {
		final int od = GPX_GEOGET.indexOf("<wpt");
		final int po = GPX_GEOGET.indexOf("</wpt>") + "</wpt>".length();
		final String wpt = GPX_GEOGET.substring(od, po);
		final StringBuilder vse = new StringBuilder();
		for (final String id : new String[] { "5b9f3c27-1d3e-4a8b-9c11-2f6e7d8a9b0c", "5B9F3C271D3E4A8B9C112F6E7D8A9B0C", "abc", "xyz" }) {
			vse.append(wpt.replace("owner id=\"1487776\"", "owner id=\"" + id + "\""));
		}
		final String gpx = GPX_GEOGET.substring(0, od) + vse + GPX_GEOGET.substring(po);
		final ch.qos.logback.classic.Logger logger = (ch.qos.logback.classic.Logger) org.slf4j.LoggerFactory.getLogger(NacitacGpx.class);
		final ch.qos.logback.core.read.ListAppender<ch.qos.logback.classic.spi.ILoggingEvent> zachycene = new ch.qos.logback.core.read.ListAppender<>();
		zachycene.start();
		logger.addAppender(zachycene);
		final Waypointy z;
		try {
			z = nacti(gpx);
		} finally {
			logger.detachAppender(zachycene);
		}
		Assert.assertEquals(nacti(GPX_GEOGET).waypointy.size() + 3, z.waypointy.size());
		Assert.assertEquals(-999, z.waypointy.get(0).groundspeak.ownerid);
		Assert.assertEquals("Kačer", z.waypointy.get(0).groundspeak.owner);
		final List<String> varovani = zachycene.list.stream().filter(e -> e.getLevel() == ch.qos.logback.classic.Level.WARN).map(e -> e.getFormattedMessage())
				.collect(java.util.stream.Collectors.toList());
		Assert.assertEquals(Collections.singletonList("Nenumerické číslo vlastníka u 2 kešoidů v test.gpx, například \"abc\""), varovani);
	}

	@Test
	public void groundspeak() throws Exception {
		final Groundspeak gs = nacti(GPX_GEOGET).waypointy.get(0).groundspeak;
		Assert.assertEquals("Keš u řeky", gs.name);
		Assert.assertEquals("Kačer", gs.placedBy);
		Assert.assertEquals("Kačer", gs.owner);
		Assert.assertEquals(1487776, gs.ownerid);
		Assert.assertEquals("Traditional Cache", gs.type);
		Assert.assertEquals("Regular", gs.container);
		Assert.assertEquals("2", gs.difficulty);
		Assert.assertEquals("3.5", gs.terrain);
		Assert.assertEquals("Czech Republic", gs.country);
		Assert.assertEquals("Praha", gs.state);
		Assert.assertEquals("Krátký <b>popis</b>", gs.shortDescription);
		Assert.assertEquals("Pod kamenem", gs.encodedHints);
		Assert.assertTrue(gs.availaible);
		Assert.assertFalse(gs.archived);
	}

	@Test
	public void rozsireniGeogetu() throws Exception {
		final Gpxg g = nacti(GPX_GEOGET).waypointy.get(0).gpxg;
		Assert.assertEquals("2020-05-01T10:00:00", g.found);
		Assert.assertEquals(2, g.flag);
		Assert.assertEquals(80, g.hodnoceni);
		Assert.assertEquals(12, g.hodnoceniPocet);
		Assert.assertEquals(75, g.znamka);
		Assert.assertEquals(3, g.bestOf);
		Assert.assertEquals(15, g.favorites);
		Assert.assertEquals(467, g.elevation);
		Assert.assertEquals("Praha", g.czkraj);
		Assert.assertEquals("Praha", g.czokres);
		Assert.assertEquals(Collections.singletonMap("barva", "modra"), g.userTags);
	}

	@Test
	public void pridavnyWaypointZaKesi() throws Exception {
		final List<GpxWpt> w = nacti(GPX_GEOGET).waypointy;
		Assert.assertEquals(2, w.size());
		final GpxWpt parkoviste = w.get(1);
		Assert.assertEquals("PK12345", parkoviste.name);
		Assert.assertEquals("Parkoviště", parkoviste.cmt);
		Assert.assertEquals("Parking Area", parkoviste.sym);
		Assert.assertNull(parkoviste.groundspeak);
	}

	@Test
	public void gpx11SOdkazemAVyskou() throws Exception {
		final GpxWpt bod = nacti(GPX_11_S_TRASOU).waypointy.get(0);
		Assert.assertEquals("Bod", bod.name);
		Assert.assertEquals(-33.85, bod.wgs.lat, 1e-9);
		Assert.assertEquals(520.5, bod.ele, 1e-9);
		Assert.assertEquals("https://example.org/bod", bod.link.href);
		Assert.assertEquals("Odkaz", bod.link.text);
		Assert.assertEquals("text/html", bod.link.type);
	}

	@Test
	public void trasaSeSegmenty() throws Exception {
		Assert.assertEquals(Arrays.asList("trasa", "název Výlet", "segment", "bod 50.0,14.0", "bod 50.1,14.1", "konec segmentu", "segment", "bod 50.2,14.2", "konec segmentu", "konec trasy"),
				nactiTrasy(GPX_11_S_TRASOU));
	}

	/** Plán trasy je trasa s jedním segmentem; řídicí body nesou {@code gk:bod}, bod s nečitelnými nebo chybějícími souřadnicemi se přeskočí a waypointy cesty nečtou. */
	@Test
	public void planTrasySRidicimiBody() throws Exception {
		Assert.assertEquals(Arrays.asList("trasa", "segment", "název Plán", "řídicí bod 49.0,16.0", "bod 49.1,16.1", "řídicí bod 49.3,16.3", "konec segmentu", "konec trasy"),
				nactiTrasy(GPX_S_PLANEM_A_RIDICIMI_BODY));
	}

	private static final String GPX_S_VNORENYMI_PRVKY = "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n"
			+ "<gpx version=\"1.1\" xmlns=\"http://www.topografix.com/GPX/1/1\">\n"
			+ " <trk><name>Výlet</name><extensions><wpt lat=\"1.0\" lon=\"1.0\"><sym>Waypoint</sym></wpt></extensions>\n"
			+ "  <trkseg><trkpt lat=\"50.0\" lon=\"14.0\"/></trkseg>\n"
			+ " </trk>\n"
			+ " <rte><extensions><wpt lat=\"2.0\" lon=\"2.0\"><sym>Waypoint</sym></wpt></extensions><rtept lat=\"49.0\" lon=\"16.0\"/></rte>\n"
			+ " <wpt lat=\"50.5\" lon=\"15.5\"><name>GC1</name>\n"
			+ "  <extensions><trk><trkseg><trkpt lat=\"3.0\" lon=\"3.0\"/></trkseg></trk><rte><rtept lat=\"4.0\" lon=\"4.0\"/></rte></extensions>\n"
			+ " </wpt>\n"
			+ "</gpx>\n";

	/** Waypoint vnořený v trase nebo plánu trasy není kešoid. */
	@Test
	public void waypointVTraseNeniKesoid() throws Exception {
		final List<GpxWpt> w = nacti(GPX_S_VNORENYMI_PRVKY).waypointy;
		Assert.assertEquals(1, w.size());
		Assert.assertEquals("GC1", w.get(0).name);
	}

	/** Trasa nebo plán trasy vnořený ve waypointu není cesta. */
	@Test
	public void trasaVeWaypointuNeniCesta() throws Exception {
		Assert.assertEquals(Arrays.asList("trasa", "název Výlet", "segment", "bod 50.0,14.0", "konec segmentu", "konec trasy", "trasa", "segment", "bod 49.0,16.0", "konec segmentu", "konec trasy"),
				nactiTrasy(GPX_S_VNORENYMI_PRVKY));
	}

	/** Čtení cest nečte obsah waypointů ani jména bodů trasy, takže je neshodí prvky, kterým čtení keší nerozumí. */
	@Test
	public void cestaSeNacteIPresVadnyObsahWaypointuABodu() throws Exception {
		final String gpx = "<gpx version=\"1.1\" xmlns=\"http://www.topografix.com/GPX/1/1\">\n"
				+ " <wpt lat=\"50.5\" lon=\"15.5\"><name><b>vadné</b></name></wpt>\n"
				+ " <trk><trkseg><trkpt lat=\"50.0\" lon=\"14.0\"><name><b>x</b></name></trkpt><trkpt lat=\"50.1\" lon=\"14.1\"/></trkseg></trk>\n"
				+ "</gpx>\n";
		Assert.assertEquals(Arrays.asList("trasa", "segment", "bod 50.0,14.0", "bod 50.1,14.1", "konec segmentu", "konec trasy"), nactiTrasy(gpx));
	}

	/** Načítání kešoidů dostane jen waypointy, body tras ani plánů tras ne. */
	@Test
	public void kesoidyBezBoduTras() throws Exception {
		final List<GpxWpt> zTrasy = nacti(GPX_11_S_TRASOU).waypointy;
		Assert.assertEquals(1, zTrasy.size());
		Assert.assertEquals("Bod", zTrasy.get(0).name);
		final List<GpxWpt> zPlanu = nacti(GPX_S_PLANEM_A_RIDICIMI_BODY).waypointy;
		Assert.assertEquals(1, zPlanu.size());
		Assert.assertEquals("GC1", zPlanu.get(0).name);
	}

	@Test
	public void groundspeak10() throws Exception {
		final String gpx = GPX_GEOGET.replace("http://www.groundspeak.com/cache/1/0/1", "http://www.groundspeak.com/cache/1/0");
		Assert.assertEquals("Keš u řeky", nacti(gpx).waypointy.get(0).groundspeak.name);
	}

	@Test
	public void staryJmennyProstorGeogetu() throws Exception {
		final String gpx = GPX_GEOGET.replace("https://www.geoget.cz/GpxExtensions/v2", "http://geoget.ararat.cz/GpxExtensions/v2");
		Assert.assertEquals(75, nacti(gpx).waypointy.get(0).gpxg.znamka);
	}

	@Test
	public void waypointBezSouradnicSeNacte() throws Exception {
		final String gpx = "<gpx xmlns=\"http://www.topografix.com/GPX/1/0\"><wpt><name>X</name></wpt><wpt lat=\"abc\" lon=\"1\"><name>Y</name></wpt></gpx>";
		final List<GpxWpt> w = nacti(gpx).waypointy;
		Assert.assertEquals(2, w.size());
		Assert.assertNull(w.get(0).wgs);
		Assert.assertNull(w.get(1).wgs);
	}

	@Test(expected = java.io.IOException.class)
	public void poskozeneXml() throws Exception {
		nacti("<gpx xmlns=\"http://www.topografix.com/GPX/1/0\"><wpt lat=\"1\" lon=\"2\"><name>X</name>");
	}
	@Test
	public void externiEntitaSeNenacte() throws Exception {
		final java.io.File tajny = java.io.File.createTempFile("geokuk-xxe", ".txt");
		tajny.deleteOnExit();
		java.nio.file.Files.write(tajny.toPath(), "TAJNE".getBytes(StandardCharsets.UTF_8));
		final String gpx = "<?xml version=\"1.0\"?>\n<!DOCTYPE gpx [<!ENTITY x SYSTEM \"" + tajny.toURI() + "\">]>\n"
				+ "<gpx version=\"1.0\" xmlns=\"http://www.topografix.com/GPX/1/0\"><wpt lat=\"50\" lon=\"14\"><name>&x;</name></wpt></gpx>";
		try {
			for (final GpxWpt w : nacti(gpx).waypointy) {
				Assert.assertFalse(String.valueOf(w.name).contains("TAJNE"));
			}
		} catch (final java.io.IOException e) {
			// Odmítnutí souboru je v pořádku.
		}
	}

	@Test
	public void doctypeBezEntitSeNacte() throws Exception {
		final String gpx = GPX_GEOGET.replace("<gpx ", "<!DOCTYPE gpx SYSTEM \"http://127.0.0.1:9/gpx.dtd\">\n<gpx ");
		Assert.assertEquals("GC12345", nacti(gpx).waypointy.get(0).name);
	}

	/** Java 24+ omezuje odkazy &lt; &gt; &amp; v celém souboru na 100 000; omezení se tu napodobí systémovými vlastnostmi. */
	@Test
	public void gpxSMnohaOdkazyVTextu() throws Exception {
		final int kesi = 50;
		final int odkazuNaKes = 4_000;
		final String popis = String.join("", Collections.nCopies(odkazuNaKes / 2, "&lt;b&gt;"));
		final StringBuilder gpx = new StringBuilder("<?xml version=\"1.0\" encoding=\"utf-8\"?>\n<gpx version=\"1.0\" xmlns=\"http://www.topografix.com/GPX/1/0\">\n");
		for (int i = 0; i < kesi; i++) {
			gpx.append(" <wpt lat=\"50.0\" lon=\"14.0\"><name>GC").append(i).append("</name><desc>").append(popis).append("</desc></wpt>\n");
		}
		gpx.append("</gpx>\n");

		final String[] vlastnosti = { NacitacGpx.LIMIT_VELIKOSTI_ODKAZU, NacitacGpx.LIMIT_CELKEM_ODKAZU };
		final String[] puvodni = new String[vlastnosti.length];
		for (int i = 0; i < vlastnosti.length; i++) {
			puvodni[i] = System.getProperty(vlastnosti[i]);
			System.setProperty(vlastnosti[i], "100000");
		}
		try {
			final Waypointy zaznam = nacti(gpx.toString());
			Assert.assertEquals(kesi, zaznam.waypointy.size());
			Assert.assertEquals(popis.replace("&lt;", "<").replace("&gt;", ">"), zaznam.waypointy.get(kesi - 1).desc);
		} finally {
			for (int i = 0; i < vlastnosti.length; i++) {
				if (puvodni[i] == null) {
					System.clearProperty(vlastnosti[i]);
				} else {
					System.setProperty(vlastnosti[i], puvodni[i]);
				}
			}
		}
	}
}
