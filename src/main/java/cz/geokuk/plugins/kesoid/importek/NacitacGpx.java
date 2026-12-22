package cz.geokuk.plugins.kesoid.importek;

import java.io.*;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Future;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;

import javax.xml.namespace.QName;
import javax.xml.stream.*;

import com.google.common.collect.Sets;

import cz.geokuk.core.coordinates.Wgs;
import cz.geokuk.plugins.kesoid.mvc.GccomNick;
import cz.geokuk.plugins.kesoid.sestaveni.Nalez;
import lombok.extern.slf4j.Slf4j;

/**
 *
 */

/**
 * @author Martin Veverka
 */
@Slf4j
public class NacitacGpx extends NacitacInputStream0 {



	private static String TOPOGRAFIC_NAMESPACE_1_0 = "http://www.topografix.com/GPX/1/0";
	private static String TOPOGRAFIC_NAMESPACE_1_1 = "http://www.topografix.com/GPX/1/1";
	private static String GROUNSPEAK_NAMESPACE_1_0 = "http://www.groundspeak.com/cache/1/0";
	private static String GROUNSPEAK_NAMESPACE_1_0_1 = "http://www.groundspeak.com/cache/1/0/1";
	private static String GROUNSPEAK_NAMESPACE_1_0_2 = "http://www.groundspeak.com/cache/1/0/2";
	static final String LIMIT_VELIKOSTI_ODKAZU = "jdk.xml.maxGeneralEntitySizeLimit";
	static final String LIMIT_CELKEM_ODKAZU = "jdk.xml.totalEntitySizeLimit";
	/** Strop počtu znaků z odkazů v celém souboru; shodný s výchozí hodnotou Javy 21. */
	static final int MAX_ODKAZU = 50_000_000;

	private static final String GEOKUK_NAMESPACE = "http://geokuk.cz/gpx/1";
	private static Set<String> GPXG_NAMESPACES = Sets.newHashSet("https://www.geoget.cz/GpxExtensions/v2", "http://geoget.ararat.cz/GpxExtensions/v2");

	private static QName URL = new QName(TOPOGRAFIC_NAMESPACE_1_0, "url");

	private static QName LINK = new QName(TOPOGRAFIC_NAMESPACE_1_1, "link");
	private static QName LINK_TEXT = new QName(TOPOGRAFIC_NAMESPACE_1_1, "text");
	private static QName LINK_TYPE = new QName(TOPOGRAFIC_NAMESPACE_1_1, "type");
	// <gpxg:GeogetExtension xmlns:gpxg="http://geoget.ararat.cz/GpxExtensions/v2">
	private static GpxgName GPXG_GEOGET_EXTENSION = new GpxgName("GeogetExtension");
	// <gpxg:Found>2009-10-30T16:16:00.000</gpxg:Found>
	private static GpxgName GPXG_FOUND = new GpxgName("Found");
	// <gpxg:Tag Category="attribute"><![CDATA[quads-no]]></gpxg:Tag>
	private static GpxgName GPXG_TAG = new GpxgName("Tag");
	// <gpxg:Flag>1</gpxg:Flag>
	private static GpxgName GPXG_FLAG = new GpxgName("Flag");
	// pro cesty
	private static QName TRK;

	private static QName TRKSEG;

	private static QName TRKPT;

	private static QName RTE;

	private static QName RTEPT;

	private QName WPT;

	private QName TYPE;

	private QName TIME;

	private QName NAME;

	private QName DESC;

	private QName CMT;

	private QName URLNAME;

	private QName SYM;

	private QName ELE;

	private QName GS_CACHE;

	// <groundspeak:name>Vyroba vapna</groundspeak:name>
	private QName GS_NAME;
	// <groundspeak:placed_by>rodinka veverek</groundspeak:placed_by>
	private QName GS_PLACED_BY;
	// <groundspeak:owner id;
	private QName GS_OWNER;
	// <groundspeak:type>Unknown Cache</groundspeak:type>
	private QName GS_TYPE;

	// <groundspeak:container>Regular</groundspeak:container>
	private QName GS_CONTAINER;

	// <groundspeak:difficulty>2.5</groundspeak:difficulty>
	private QName GS_DIFFICULTY;

	// <groundspeak:terrain>4</groundspeak:terrain>
	private QName GS_TERREAIN;

	// <gpxg:Tag Category="attribute"><![CDATA[available-yes]]></gpxg:Tag>
	// <gpxg:Tag Category="attribute"><![CDATA[bicycles-yes]]></gpxg:Tag>
	// <gpxg:Tag Category="attribute"><![CDATA[dogs-yes]]></gpxg:Tag>
	// <gpxg:Tag Category="attribute"><![CDATA[jeeps-no]]></gpxg:Tag>
	// <gpxg:Tag Category="attribute"><![CDATA[motorcycles-no]]></gpxg:Tag>
	// <gpxg:Tag Category="attribute"><![CDATA[quads-no]]></gpxg:Tag>
	// <gpxg:Tag Category="attribute"><![CDATA[ticks-yes]]></gpxg:Tag>
	// <gpxg:Tag Category="CZ kraj"><![CDATA[Jihomoravsky]]></gpxg:Tag>
	// <gpxg:Tag Category="CZ okres"><![CDATA[Brno-venkov]]></gpxg:Tag>
	// <gpxg:Tag Category="Elevation"><![CDATA[467]]></gpxg:Tag>
	// <gpxg:Tag Category="Hodnoceni"><![CDATA[50%]]></gpxg:Tag>
	// <gpxg:Tag Category="Hodnoceni-Pocet"><![CDATA[2x]]></gpxg:Tag>
	// <gpxg:Tag Category="import"><![CDATA[3747098.gpx]]></gpxg:Tag>
	// <gpxg:Tag Category="PocketQuery"><![CDATA[rank 8: 21.10.2009 - ********]]></gpxg:Tag>
	// <gpxg:Tag Category="Znamka"><![CDATA[75]]></gpxg:Tag>
	// </gpxg:Tags>
	// </gpxg:GeogetExtension>

	// <groundspeak:country>Czech Republic</groundspeak:country>
	private QName GS_COUNTRY;

	// <groundspeak:state>Jihomoravsky kraj</groundspeak:state>
	private QName GS_STATE;
	// <groundspeak:encoded_hints>U balvanu. Hluboko zastrcit levou ruku a doprava.</groundspeak:encoded_hints>
	private QName GS_ENCODED_HINTS;
	// logy a travel bugy mají vlastní groundspeak:type a groundspeak:name
	private QName GS_LOGS;
	private QName GS_TRAVELBUGS;
	// <groundspeak:log id="565032054">
	private QName GS_LOG;
	// <groundspeak:date>2015-12-30T20:00:00Z</groundspeak:date>
	private QName GS_DATE;
	// <groundspeak:finder id="1200841">hrabosek</groundspeak:finder>
	private QName GS_FINDER;
	// <groundspeak:short_description html;
	private QName GS_SHORT_DESCRIPTION;

	/** Typy logů, které znamenají nález. */
	private static final Set<String> LOGY_NALEZU = Set.of("Found it", "Attended", "Webcam Photo Taken");
	private static final java.util.regex.Pattern DEN = java.util.regex.Pattern.compile("\\d{4}-\\d{2}-\\d{2}");

	/** Číslo vlastníka v podobě GUID (třeba u Lab Cache); není chyba, číslo vlastníka prostě není. */
	private static final java.util.regex.Pattern GUID = java.util.regex.Pattern.compile("[0-9a-fA-F]{8}-?[0-9a-fA-F]{4}-?[0-9a-fA-F]{4}-?[0-9a-fA-F]{4}-?[0-9a-fA-F]{12}");
	/** Nečíselná čísla vlastníka v právě čteném souboru; hlásí se jednou za soubor, ne u každé keše. */
	private int nenumerickychVlastniku;
	private String prikladVlastnika;
	/** Jméno čteného souboru pro hlášení. */
	private String jmenoSouboru;
	/** Nick uživatele, podle kterého se v logách pozná jeho nález. */
	private GccomNick nick;

	/**
	 * Čte celý soubor. Waypointy předává {@code builder}, trasy {@code prijemceTras}; vždy je zadaný právě jeden z nich, druhou část souboru parser přeskočí.
	 */
	private void nactiVse(final XMLStreamReader rdr, final IImportBuilder builder, final PrijemceTras prijemceTras, final Future<?> future) throws XMLStreamException {
		while (rdr.hasNext()) {
			if (future != null && future.isCancelled()) {
				return;
			}
			if (rdr.isStartElement()) {
				if (rdr.getName().getLocalPart().equals("gpx")) {
					initNamesTopografic(rdr.getNamespaceURI());
				}
				final QName jmeno = rdr.getName();
				if (jmeno.equals(WPT)) {
					if (builder != null) {
						final GpxWpt wpt = new GpxWpt();
						readWpt(rdr, wpt);
						doplnZdrojAJmeno(wpt, builder);
						builder.pridej(wpt);
					} else {
						preskoc(rdr);
					}
				} else if (jmeno.equals(TRK)) {
					if (prijemceTras != null) {
						nactiTrk(rdr, prijemceTras);
					} else {
						preskoc(rdr);
					}
				} else if (jmeno.equals(RTE)) {
					if (prijemceTras != null) {
						nactiRte(rdr, prijemceTras);
					} else {
						preskoc(rdr);
					}
				}
			}
			rdr.next();
		}
	}

	/** Přeskočí celý prvek, na jehož začátku čtení stojí, i s vnořenými prvky; skončí na jeho konci. */
	private static void preskoc(final XMLStreamReader rdr) throws XMLStreamException {
		int hloubka = 1;
		while (hloubka > 0) {
			final int udalost = rdr.next();
			if (udalost == XMLStreamConstants.START_ELEMENT) {
				hloubka++;
			} else if (udalost == XMLStreamConstants.END_ELEMENT) {
				hloubka--;
			}
		}
	}

	private void nactiTrk(final XMLStreamReader rdr, final PrijemceTras prijemce) throws XMLStreamException {
		prijemce.zacniTrasu();
		for (; !(rdr.isEndElement() && rdr.getName().equals(TRK)); rdr.next()) {
			if (rdr.isStartElement() && rdr.getName().equals(NAME)) {
				prijemce.nazevTrasy(rdr.getElementText());
			}
			if (rdr.isStartElement() && rdr.getName().equals(TRKSEG)) {
				prijemce.zacniSegment();
				for (; !(rdr.isEndElement() && rdr.getName().equals(TRKSEG)); rdr.next()) {
					if (rdr.isStartElement() && rdr.getName().equals(TRKPT)) {
						nactiBodTrasy(rdr, TRKPT, prijemce);
					}
				}
				prijemce.konecSegmentu();
			}
		}
		prijemce.konecTrasy();
	}

	/** Plán trasy (rte) je pro cesty totéž co trasa s jedním segmentem. */
	private void nactiRte(final XMLStreamReader rdr, final PrijemceTras prijemce) throws XMLStreamException {
		prijemce.zacniTrasu();
		prijemce.zacniSegment();
		for (; !(rdr.isEndElement() && rdr.getName().equals(RTE)); rdr.next()) {
			if (rdr.isStartElement() && rdr.getName().equals(NAME)) {
				prijemce.nazevTrasy(rdr.getElementText());
			}
			if (rdr.isStartElement() && rdr.getName().equals(RTEPT)) {
				nactiBodTrasy(rdr, RTEPT, prijemce);
			}
		}
		prijemce.konecSegmentu();
		prijemce.konecTrasy();
	}

	/** Bod s nečitelnými souřadnicemi se přeskočí, zbytek trasy se načte. */
	private void nactiBodTrasy(final XMLStreamReader rdr, final QName tag, final PrijemceTras prijemce) throws XMLStreamException {
		final Wgs wgs = souradnice(rdr);
		boolean ridici = false;
		for (; !(rdr.isEndElement() && rdr.getName().equals(tag)); rdr.next()) {
			if (rdr.isStartElement() && GEOKUK_NAMESPACE.equals(rdr.getName().getNamespaceURI()) && "bod".equals(rdr.getName().getLocalPart())) {
				ridici = true;
			}
		}
		if (wgs != null) {
			prijemce.bod(wgs, ridici);
		}
	}

	/** Souřadnice z atributů {@code lat} a {@code lon}, null když chybí nebo nejdou přečíst. */
	private Wgs souradnice(final XMLStreamReader rdr) {
		final String lat = rdr.getAttributeValue(null, "lat");
		final String lon = rdr.getAttributeValue(null, "lon");
		if (lat == null || lon == null) {
			log.warn("The waypoint in {} doesn't have latitude or longitude defined!", jmenoSouboru);
			return null;
		}
		try {
			return new Wgs(Double.parseDouble(lat), Double.parseDouble(lon));
		} catch (final RuntimeException e) {
			// i NaN a nekonečno
			log.error("Invalid latitude or longitude string in " + jmenoSouboru + "! Lat : [" + lat + "], lon : [" + lon + "]", e);
			return null;
		}
	}

	/** Do limitů JDK se počítají i odkazy &lt; &gt; &amp; v textu, sčítané přes celý soubor; velké GPX s HTML popisy je překročí. */
	private static void nastavLimityOdkazu(final XMLInputFactory inputFactory) {
		for (final String vlastnost : new String[] { LIMIT_VELIKOSTI_ODKAZU, LIMIT_CELKEM_ODKAZU }) {
			try {
				inputFactory.setProperty(vlastnost, MAX_ODKAZU);
			} catch (final IllegalArgumentException e) {
				// Jiná implementace StAX tuto vlastnost nezná.
			}
		}
	}

	/** Čte waypointy pro načítání kešoidů; trasy a plány tras ({@code trk}, {@code rte}) přeskočí. */
	@Override
	public void nacti(final InputStream istm, final String name, final IImportBuilder builder, final Future<?> future) throws FactoryConfigurationError, IOException {
		nenumerickychVlastniku = 0;
		prikladVlastnika = null;
		jmenoSouboru = name;
		nick = builder.getGccomNick();
		try {
			cti(istm, builder, null, future);
		} finally {
			if (nenumerickychVlastniku > 0) {
				log.warn("Nenumerické číslo vlastníka u {} kešoidů v {}, například \"{}\"", nenumerickychVlastniku, jmenoSouboru, prikladVlastnika);
			}
			jmenoSouboru = null;
		}
	}

	/**
	 * Čte trasy ({@code trk}) a plány tras ({@code rte}) pro cesty; waypointy ({@code wpt}) přeskočí. Plán trasy předá jako trasu s jedním segmentem.
	 *
	 * @param jmeno
	 *            jméno čteného souboru pro hlášení
	 */
	public void nactiTrasy(final InputStream istm, final String jmeno, final PrijemceTras prijemce) throws IOException {
		jmenoSouboru = jmeno;
		try {
			cti(istm, null, prijemce, null);
		} finally {
			jmenoSouboru = null;
		}
	}

	private void cti(final InputStream istm, final IImportBuilder builder, final PrijemceTras prijemceTras, final Future<?> future) throws IOException {
		final XMLInputFactory inputFactory = XMLInputFactory.newInstance();
		// GPX nepotřebuje DTD ani externí entity; s nimi by soubor mohl číst jiné soubory nebo volat URL.
		inputFactory.setProperty(XMLInputFactory.SUPPORT_DTD, false);
		inputFactory.setProperty(XMLInputFactory.IS_SUPPORTING_EXTERNAL_ENTITIES, false);
		nastavLimityOdkazu(inputFactory);
		try {
			nactiVse(inputFactory.createXMLStreamReader(istm), builder, prijemceTras, future);
		} catch (final XMLStreamException e) {
			throw new IOException(e);
		}
	}

	@Override
	boolean umiNacist(final File file) {
		return umiNacist(file.getName());
	}

	@Override
	boolean umiNacist(final ZipEntry zipEntry) {
		return umiNacist(zipEntry.getName());
	}

	private void initNamesGroundspeak(final String groundspeakNameSpaceUri) {
		GS_CACHE = new QName(groundspeakNameSpaceUri, "cache");
		GS_LOGS = new QName(groundspeakNameSpaceUri, "logs");
		GS_TRAVELBUGS = new QName(groundspeakNameSpaceUri, "travelbugs");
		GS_LOG = new QName(groundspeakNameSpaceUri, "log");
		GS_DATE = new QName(groundspeakNameSpaceUri, "date");
		GS_FINDER = new QName(groundspeakNameSpaceUri, "finder");

		// <groundspeak:name>Vyroba vapna</groundspeak:name>
		GS_NAME = new QName(groundspeakNameSpaceUri, "name");

		// <groundspeak:placed_by>rodinka veverek</groundspeak:placed_by>
		GS_PLACED_BY = new QName(groundspeakNameSpaceUri, "placed_by");

		// <groundspeak:owner id="1487776">rodinka veverek</groundspeak:owner>
		GS_OWNER = new QName(groundspeakNameSpaceUri, "owner");

		// <groundspeak:type>Unknown Cache</groundspeak:type>
		GS_TYPE = new QName(groundspeakNameSpaceUri, "type");

		// <groundspeak:container>Regular</groundspeak:container>
		GS_CONTAINER = new QName(groundspeakNameSpaceUri, "container");

		// <groundspeak:difficulty>2.5</groundspeak:difficulty>
		GS_DIFFICULTY = new QName(groundspeakNameSpaceUri, "difficulty");

		// <groundspeak:terrain>4</groundspeak:terrain>
		GS_TERREAIN = new QName(groundspeakNameSpaceUri, "terrain");

		// <groundspeak:country>Czech Republic</groundspeak:country>
		GS_COUNTRY = new QName(groundspeakNameSpaceUri, "country");

		// <groundspeak:state>Jihomoravsky kraj</groundspeak:state>
		GS_STATE = new QName(groundspeakNameSpaceUri, "state");

		// <groundspeak:encoded_hints>U balvanu. Hluboko zastrcit levou ruku a doprava.</groundspeak:encoded_hints>
		GS_ENCODED_HINTS = new QName(groundspeakNameSpaceUri, "encoded_hints");

		// <groundspeak:short_description html="True"><![CDATA[http://dataz.cuzk.cz/gu/ztl_01/tl_0114/0114002a.gif]]></groundspeak:short_description>
		GS_SHORT_DESCRIPTION = new QName(groundspeakNameSpaceUri, "short_description");
	}

	private void initNamesTopografic(final String topograficNamespaceUri) {
		WPT = new QName(topograficNamespaceUri, "wpt");
		TYPE = new QName(topograficNamespaceUri, "type");
		TIME = new QName(topograficNamespaceUri, "time");
		NAME = new QName(topograficNamespaceUri, "name");
		DESC = new QName(topograficNamespaceUri, "desc");
		CMT = new QName(topograficNamespaceUri, "cmt");
		URL = new QName(topograficNamespaceUri, "url");
		URLNAME = new QName(topograficNamespaceUri, "urlname");
		SYM = new QName(topograficNamespaceUri, "sym");
		ELE = new QName(topograficNamespaceUri, "ele");

		TRK = new QName(topograficNamespaceUri, "trk");
		TRKSEG = new QName(topograficNamespaceUri, "trkseg");
		TRKPT = new QName(topograficNamespaceUri, "trkpt");
		RTE = new QName(topograficNamespaceUri, "rte");
		RTEPT = new QName(topograficNamespaceUri, "rtept");
	}

	private void readGeogetExtension(final XMLStreamReader rdr, final GpxWpt wpt) throws XMLStreamException {
		for (; !(rdr.isEndElement() && GPXG_GEOGET_EXTENSION.is(rdr.getName())); rdr.next()) {
			if (!rdr.isStartElement()) {
				continue;
			}
			final QName jmeno4 = rdr.getName();
			if (GPXG_FOUND.is(jmeno4)) {
				wpt.gpxg.found = rdr.getElementText();
			}
			if (GPXG_TAG.is(jmeno4)) {
				final String category = rdr.getAttributeValue(null, "Category");
				final String value = rdr.getElementText();
				if ("Hodnoceni".equals(category)) {
					wpt.gpxg.hodnoceni = parseCislo(value);
				}
				if ("Hodnoceni-Pocet".equals(category)) {
					wpt.gpxg.hodnoceniPocet = parseCislo(value);
				}
				if ("BestOf".equals(category)) {
					wpt.gpxg.bestOf = parseCislo(value);
				}
				if ("favorites".equals(category)) {
					wpt.gpxg.favorites = parseCislo(value);
				}
				if ("Znamka".equals(category)) {
					wpt.gpxg.znamka = parseCislo(value);
				}
				if ("Elevation".equals(category)) {
					wpt.gpxg.elevation = parseCislo(value);
				}
				if ("CZ kraj".equals(category)) {
					wpt.gpxg.czkraj = value;
				}
				if ("CZ okres".equals(category)) {
					wpt.gpxg.czokres = value;
				}
				if (category != null && category.startsWith(PREFIX_USERDEFINOANYCH_GENU)) {
					wpt.gpxg.putUserTag(category.substring(PREFIX_USERDEFINOANYCH_GENU.length()), value);
				}
			}
			if (GPXG_FLAG.is(jmeno4)) {
				wpt.gpxg.flag = parseCislo(rdr.getElementText());
			}
		}
	}

	/** Výška je nepovinná a pro keše nepodstatná, nečitelná nesmí zahodit zbytek souboru. */
	private static double vyska(final String text, final double puvodni) {
		try {
			return Double.parseDouble(text.trim().replace(',', '.'));
		} catch (final NumberFormatException e) {
			return puvodni;
		}
	}

	private void readGroudspeak(final XMLStreamReader rdr, final GpxWpt wpt) throws XMLStreamException {
		wpt.groundspeak = new Groundspeak();
		wpt.groundspeak.availaible = Boolean.valueOf(rdr.getAttributeValue(null, "available"));
		wpt.groundspeak.archived = Boolean.valueOf(rdr.getAttributeValue(null, "archived"));
		for (; !(rdr.isEndElement() && rdr.getName().equals(GS_CACHE)); rdr.next()) {
			if (!rdr.isStartElement()) {
				continue;
			}
			final QName jmeno2 = rdr.getName();
			if (jmeno2.equals(GS_NAME)) {
				wpt.groundspeak.name = rdr.getElementText();
			}
			if (jmeno2.equals(GS_PLACED_BY)) {
				wpt.groundspeak.placedBy = rdr.getElementText();
			}
			if (jmeno2.equals(GS_OWNER)) {
				final String ownerIdStr = rdr.getAttributeValue(null, "id");
				if (ownerIdStr != null && ownerIdStr.length() > 0) {
					try {
						wpt.groundspeak.ownerid = Integer.parseInt(ownerIdStr);
					} catch (final NumberFormatException e) {
						if (!GUID.matcher(ownerIdStr).matches()) {
							if (nenumerickychVlastniku++ == 0) {
								prikladVlastnika = ownerIdStr;
							}
						}
						wpt.groundspeak.ownerid = -999;
					}
				}
				wpt.groundspeak.owner = rdr.getElementText();
			}
			if (jmeno2.equals(GS_TYPE)) {
				wpt.groundspeak.type = rdr.getElementText();
			}
			if (jmeno2.equals(GS_CONTAINER)) {
				wpt.groundspeak.container = rdr.getElementText().intern();
			}
			if (jmeno2.equals(GS_DIFFICULTY)) {
				wpt.groundspeak.difficulty = rdr.getElementText().intern();
			}
			if (jmeno2.equals(GS_TERREAIN)) {
				wpt.groundspeak.terrain = rdr.getElementText().intern();
			}
			if (jmeno2.equals(GS_COUNTRY)) {
				wpt.groundspeak.country = rdr.getElementText().intern();
			}
			if (jmeno2.equals(GS_STATE)) {
				wpt.groundspeak.state = rdr.getElementText().intern();
			}
			if (jmeno2.equals(GS_SHORT_DESCRIPTION)) {
				final String shortDescription = rdr.getElementText();
				// if (shortDescription.startsWith("http")
				// || (wpt.name.length() == 8 && wpt.name.startsWith("GC")) ) { // Tent test je výkonnostní optimalizace, protože víme, že krátké popisky potřebujeme jen pro České Geodetické Body a je zde URL
				wpt.groundspeak.shortDescription = shortDescription;
				// }
			}
			if (jmeno2.equals(GS_ENCODED_HINTS)) {
				wpt.groundspeak.encodedHints = rdr.getElementText();
				break; // už mě ten cyklus kolem groundspeak:cache nezajímá
			}
			if (jmeno2.equals(GS_LOGS)) {
				readLogy(rdr, wpt);
			}
			if (jmeno2.equals(GS_LOGS) || jmeno2.equals(GS_TRAVELBUGS)) {
				break; // keš bez nápovědy, typ a jméno dál patří logům a travel bugům
			}
		}
	}

	/** Z logů nalezené keše vezme den uživatelova nálezu, při více nálezech nejstarší. Čas se nebere, protože platí v místě keše, ne v uvedené zóně. */
	private void readLogy(final XMLStreamReader rdr, final GpxWpt wpt) throws XMLStreamException {
		if (nick == null || wpt.groundspeak == null || !GpxWpt.GEOCACHE_FOUND.equals(wpt.sym)) {
			return;
		}
		String datum = null;
		String typ = null;
		boolean muj = false;
		for (; !(rdr.isEndElement() && rdr.getName().equals(GS_LOGS)); rdr.next()) {
			if (rdr.isEndElement() && rdr.getName().equals(GS_LOG)) {
				if (muj && typ != null && LOGY_NALEZU.contains(typ) && datum != null) {
					wpt.groundspeak.denNalezuZLogu = Nalez.starsiDatum(wpt.groundspeak.denNalezuZLogu, datum);
				}
			}
			if (!rdr.isStartElement()) {
				continue;
			}
			final QName jmeno = rdr.getName();
			if (jmeno.equals(GS_LOG)) {
				datum = null;
				typ = null;
				muj = false;
			} else if (jmeno.equals(GS_DATE)) {
				final java.util.regex.Matcher m = DEN.matcher(rdr.getElementText().trim());
				datum = m.lookingAt() ? m.group() : null;
			} else if (jmeno.equals(GS_TYPE)) {
				typ = rdr.getElementText().trim();
			} else if (jmeno.equals(GS_FINDER)) {
				final String id = rdr.getAttributeValue(null, "id");
				final String jmenoNalezce = rdr.getElementText().trim();
				muj = jmenoNalezce.equals(nick.name) || nick.id > 0 && String.valueOf(nick.id).equals(id);
			}
		}
	}

	private void readWpt(final XMLStreamReader rdr, final GpxWpt wpt) throws XMLStreamException {
		wpt.wgs = souradnice(rdr); // waypoint bez souřadnic se přeskočí, zbytek souboru se načte
		// pro celý wayipoint
		for (; !(rdr.isEndElement() && rdr.getName().equals(WPT)); rdr.next()) {
			if (rdr.isStartElement()) {
				final QName jmeno = rdr.getName();
				if (jmeno.equals(TIME)) {
					wpt.time = rdr.getElementText(); // nemůžeme to hend použít
				}
				if (jmeno.equals(ELE)) {
					wpt.ele = vyska(rdr.getElementText(), wpt.ele);
				}
				if (jmeno.equals(NAME)) {
					wpt.name = rdr.getElementText();
				}
				if (jmeno.equals(URL)) {
					wpt.link.href = rdr.getElementText();
				}
				if (jmeno.equals(LINK)) {
					wpt.link.href = rdr.getAttributeValue(null, "href");
					for (; !(rdr.isEndElement() && rdr.getName().equals(LINK)); rdr.next()) {
						if (!rdr.isStartElement()) {
							continue;
						}
						final QName jmeno3 = rdr.getName();
						if (jmeno3.equals(LINK_TEXT)) {
							wpt.link.text = rdr.getElementText();
						}
						if (jmeno3.equals(LINK_TYPE)) {
							wpt.link.type = rdr.getElementText();
						}
					}

				}
				if (jmeno.equals(URLNAME)) {
					wpt.link.text = rdr.getElementText();
				}
				if (jmeno.equals(SYM)) {
					wpt.sym = rdr.getElementText();
				}
				if (jmeno.equals(TYPE)) {
					wpt.type = rdr.getElementText();
				}
				if (jmeno.equals(CMT)) {
					wpt.cmt = rdr.getElementText();
				}
				if (jmeno.equals(DESC)) {
					wpt.desc = rdr.getElementText();
				}
				if (rdr.getName().getNamespaceURI().equals(GROUNSPEAK_NAMESPACE_1_0)) {
					initNamesGroundspeak(GROUNSPEAK_NAMESPACE_1_0);
				}
				if (rdr.getName().getNamespaceURI().equals(GROUNSPEAK_NAMESPACE_1_0_1)) {
					initNamesGroundspeak(GROUNSPEAK_NAMESPACE_1_0_1);
				}
				if (rdr.getName().getNamespaceURI().equals(GROUNSPEAK_NAMESPACE_1_0_2)) {
					initNamesGroundspeak(GROUNSPEAK_NAMESPACE_1_0_2);
				}
				if (jmeno.equals(GS_CACHE)) {
					readGroudspeak(rdr, wpt);
				} // konec GROUND_SPEAK
				if (jmeno.equals(GS_LOGS)) {
					readLogy(rdr, wpt);
				}
				if (GPXG_GEOGET_EXTENSION.is(jmeno)) {
					readGeogetExtension(rdr, wpt);
				} // konec GPXG
			} // start element
		} // konec wpt cyklu
	}

	private boolean umiNacist(final String resourceName) {
		return resourceName.toLowerCase().trim().endsWith(".gpx");
	}

	private static class GpxgName {
		private final List<QName> qNames;

		GpxgName(final String name) {
			qNames = GPXG_NAMESPACES.stream().map(ns -> new QName(ns, name)).collect(Collectors.toList());
		}

		private boolean is(final QName qname) {
			return qNames.stream().anyMatch(q -> q.equals(qname));
		}

	}
}
