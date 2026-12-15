package cz.geokuk.plugins.kesoid.importek;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.Future;
import java.util.zip.ZipEntry;

import javax.xml.stream.XMLInputFactory;
import javax.xml.stream.XMLStreamConstants;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamReader;

import cz.geokuk.core.coordinates.Wgs;
import cz.geokuk.plugins.kesoid.sestaveni.Vyska;
import lombok.extern.slf4j.Slf4j;

/**
 * Veřejný feed turistických známek ({@code https://turisticke-znamky.cz/api/feeds/tourist-stamps.xml}, schema_version 1). Za každou známku se souřadnicemi
 * vydá {@link ZnamkaZFeedu}. Neznámé elementy přeskakuje, jak kontrakt feedu požaduje; feed jiné verze nečte.
 */
@Slf4j
public class NacitacFeeduZnamek extends NacitacInputStream0 {

	/** Jméno souboru feedu v datové složce. */
	public static final String JMENO_SOUBORU = "tourist-stamps.xml";
	static final String PODPOROVANA_VERZE = "1";

	@Override
	boolean umiNacist(final File file) {
		return JMENO_SOUBORU.equals(file.getName());
	}

	@Override
	boolean umiNacist(final ZipEntry zipEntry) {
		return false;
	}

	@Override
	protected void nacti(final InputStream istm, final String name, final IImportBuilder builder, final Future<?> future) throws IOException {
		final XMLInputFactory inputFactory = XMLInputFactory.newInstance();
		inputFactory.setProperty(XMLInputFactory.SUPPORT_DTD, false);
		inputFactory.setProperty(XMLInputFactory.IS_SUPPORTING_EXTERNAL_ENTITIES, false);
		try {
			final XMLStreamReader r = inputFactory.createXMLStreamReader(istm);
			try {
				cti(r, name, builder, future);
			} finally {
				r.close();
			}
		} catch (final XMLStreamException e) {
			throw new IOException("Feed turistických známek " + name + " nejde přečíst: " + e.getMessage(), e);
		}
	}

	private void cti(final XMLStreamReader r, final String name, final IImportBuilder builder, final Future<?> future) throws XMLStreamException {
		final Deque<String> cesta = new ArrayDeque<>();
		final StringBuilder text = new StringBuilder();
		Znamka znamka = null;
		Misto misto = null;
		int bezSouradnic = 0;
		int vydano = 0;
		while (r.hasNext()) {
			final int udalost = r.next();
			if (udalost == XMLStreamConstants.START_ELEMENT) {
				final String el = r.getLocalName();
				if (cesta.isEmpty()) {
					if (!"tourist_stamp_feed".equals(el)) {
						log.warn("{} není feed turistických známek (kořen {}), nečtu.", name, el);
						return;
					}
					final String verze = r.getAttributeValue(null, "schema_version");
					if (!PODPOROVANA_VERZE.equals(verze)) {
						log.warn("Neznámá verze feedu turistických známek {} (schema_version {}), aktualizujte Geokuk. Feed nečtu.", name, verze);
						return;
					}
				} else if ("tourist_stamp".equals(el) && "tourist_stamps".equals(cesta.peek())) {
					znamka = new Znamka();
					znamka.id = cislo(r.getAttributeValue(null, "id"));
				} else if ("salespoint".equals(el) && znamka != null && "salespoints".equals(cesta.peek())) {
					misto = new Misto();
					misto.id = cislo(r.getAttributeValue(null, "id"));
					misto.systemove = "true".equals(r.getAttributeValue(null, "system"));
				}
				cesta.push(el);
				text.setLength(0);
			} else if (udalost == XMLStreamConstants.CHARACTERS || udalost == XMLStreamConstants.CDATA) {
				text.append(r.getText());
			} else if (udalost == XMLStreamConstants.END_ELEMENT) {
				final String el = cesta.pop();
				final String rodic = cesta.peek();
				final String hodnota = text.toString().trim();
				text.setLength(0);
				if (misto != null) {
					if ("salespoint".equals(el)) {
						znamka.mista.add(misto.zaznam());
						misto = null;
					} else if ("salespoint".equals(rodic)) {
						switch (el) {
						case "name" -> misto.nazev = hodnota;
						case "website" -> misto.web = prazdnyNaNull(hodnota);
						default -> {}
						}
					} else if ("location".equals(rodic)) {
						misto.souradnice(el, hodnota);
					}
				} else if (znamka != null) {
					if ("tourist_stamp".equals(el)) {
						if (future != null && future.isCancelled()) {
							return;
						}
						if (znamka.lat == null || znamka.lon == null) {
							bezSouradnic++;
						} else {
							builder.pridej(znamka.zaznam(builder));
							vydano++;
						}
						znamka = null;
					} else if ("tourist_stamp".equals(rodic)) {
						switch (el) {
						case "number" -> znamka.cislo = (int) Math.min(Integer.MAX_VALUE, cislo(hodnota));
						case "name" -> znamka.nazev = hodnota;
						case "description" -> znamka.popis = prazdnyNaNull(hodnota);
						default -> {}
						}
					} else if ("country".equals(rodic)) {
						switch (el) {
						case "code" -> znamka.kodZeme = prazdnyNaNull(hodnota);
						case "name" -> znamka.nazevZeme = prazdnyNaNull(hodnota);
						default -> {}
						}
					} else if ("location".equals(rodic)) {
						switch (el) {
						case "latitude" -> znamka.lat = desetinne(hodnota);
						case "longitude" -> znamka.lon = desetinne(hodnota);
						default -> {}
						}
					} else if ("links".equals(rodic)) {
						switch (el) {
						case "detail" -> znamka.detail = prazdnyNaNull(hodnota);
						case "website" -> znamka.web = prazdnyNaNull(hodnota);
						case "wikipedia" -> znamka.wikipedie = prazdnyNaNull(hodnota);
						case "facebook" -> znamka.facebook = prazdnyNaNull(hodnota);
						default -> {}
						}
					} else if ("primary_image".equals(rodic) && "url".equals(el)) {
						znamka.obrazek = prazdnyNaNull(hodnota);
					}
				}
			}
		}
		log.info("Feed turistických známek {}: {} známek, {} bez souřadnic vynecháno.", name, vydano, bezSouradnic);
	}

	private static String prazdnyNaNull(final String s) {
		return s == null || s.isEmpty() ? null : s;
	}

	private static long cislo(final String s) {
		if (s == null) {
			return 0;
		}
		try {
			return Long.parseLong(s.trim());
		} catch (final NumberFormatException e) {
			return 0;
		}
	}

	private static Double desetinne(final String s) {
		try {
			return Double.valueOf(s);
		} catch (final NumberFormatException e) {
			return null;
		}
	}

	/** Rozepsaná známka během čtení. */
	private static final class Znamka {
		long id;
		int cislo;
		String nazev;
		String popis;
		String kodZeme;
		String nazevZeme;
		Double lat;
		Double lon;
		String detail;
		String web;
		String wikipedie;
		String facebook;
		String obrazek;
		final List<ZnamkaZFeedu.ProdejniMisto> mista = new ArrayList<>();

		ZnamkaZFeedu zaznam(final IImportBuilder builder) {
			return new ZnamkaZFeedu(bod(builder, ZnamkaZFeedu.PREFIX_JMENA + id, new Wgs(lat, lon), nazev, Vyska.NEUVEDENA, null), id, kodZeme, nazevZeme, cislo, popis,
					detail, web, wikipedie, facebook, obrazek, List.copyOf(mista));
		}
	}

	/** Rozepsané prodejní místo během čtení. */
	private static final class Misto {
		long id;
		boolean systemove;
		String nazev;
		String web;
		Double lat;
		Double lon;

		void souradnice(final String el, final String hodnota) {
			if ("latitude".equals(el)) {
				lat = desetinne(hodnota);
			} else if ("longitude".equals(el)) {
				lon = desetinne(hodnota);
			}
		}

		ZnamkaZFeedu.ProdejniMisto zaznam() {
			return new ZnamkaZFeedu.ProdejniMisto(id, systemove, nazev, lat == null || lon == null ? null : new Wgs(lat, lon), web);
		}
	}
}
