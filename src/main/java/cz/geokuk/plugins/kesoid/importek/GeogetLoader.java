package cz.geokuk.plugins.kesoid.importek;

import java.io.*;
import java.sql.*;
import java.util.*;
import java.util.concurrent.Future;
import java.util.zip.*;

import com.google.common.base.Joiner;
import com.google.common.collect.ImmutableMap;
import com.google.common.collect.ImmutableSet;
import com.google.common.io.Files;

import cz.geokuk.core.coordinates.Wgs;
import cz.geokuk.framework.ProgressModel;
import cz.geokuk.framework.Progressor;
import cz.geokuk.plugins.kesoid.sestaveni.Nalez;
import cz.geokuk.plugins.kesoid.sestaveni.Vyska;
import cz.geokuk.util.exception.EExceptionSeverity;
import cz.geokuk.util.exception.FExceptionDumper;
import cz.geokuk.util.lang.ATimestamp;
import lombok.extern.slf4j.Slf4j;

/**
 * Loads data from a GeoGet database.
 *
 * <p>
 * Information about GeoGet DB schema: http://geoget.ararat.cz/doku.php/user:databaze
 */
@Slf4j
public class GeogetLoader extends Nacitac0 {



	private static int PROGRESS_VAHA_CACHES = 1;
	private static int PROGRESS_VAHA_WAYPOINTS = 16;
	private static int PROGRESS_VAHA_TAGS = 18;

	private static final String[] SLOUPCE_GEOCACHE = { "x as lat", "y as lon", "name", "author", "cachetype", "cachesize", "difficulty", "terrain", "cachestatus", "gs_ownerid", "dthidden",
			"country", "state", "dtfound", "dtfoundtime" };

	/** Bez nich by keše skončily bez kódu nebo na souřadnicích 0, 0. */
	private static final Map<String, List<String>> POVINNE_SLOUPCE = ImmutableMap.of("geocache", Arrays.asList("id", "x", "y"), "waypoint", Arrays.asList("id", "x", "y"));

	private static final String GEOGET_CACHES_COUNT = "SELECT count(*) FROM geocache";

	private static final String[] SLOUPCE_WAYPOINT = { "x as lat", "y as lon", "prefixid", "wpttype", "name" };

	// Pořadí sloupců v dotazech: id, pak sloupce z pole; čtení podle indexu nehledá jméno sloupce na každém řádku.
	private static final int K_ID = 1, K_LAT = sloupec(SLOUPCE_GEOCACHE, "lat"), K_LON = sloupec(SLOUPCE_GEOCACHE, "lon"), K_NAME = sloupec(SLOUPCE_GEOCACHE, "name"),
			K_AUTHOR = sloupec(SLOUPCE_GEOCACHE, "author"), K_CACHETYPE = sloupec(SLOUPCE_GEOCACHE, "cachetype"), K_CACHESIZE = sloupec(SLOUPCE_GEOCACHE, "cachesize"),
			K_DIFFICULTY = sloupec(SLOUPCE_GEOCACHE, "difficulty"), K_TERRAIN = sloupec(SLOUPCE_GEOCACHE, "terrain"), K_CACHESTATUS = sloupec(SLOUPCE_GEOCACHE, "cachestatus"),
			K_OWNERID = sloupec(SLOUPCE_GEOCACHE, "gs_ownerid"), K_DTHIDDEN = sloupec(SLOUPCE_GEOCACHE, "dthidden"), K_COUNTRY = sloupec(SLOUPCE_GEOCACHE, "country"),
			K_STATE = sloupec(SLOUPCE_GEOCACHE, "state"), K_DTFOUND = sloupec(SLOUPCE_GEOCACHE, "dtfound"),
			K_DTFOUNDTIME = sloupec(SLOUPCE_GEOCACHE, "dtfoundtime");
	private static final int W_ID = 1, W_LAT = sloupec(SLOUPCE_WAYPOINT, "lat"), W_LON = sloupec(SLOUPCE_WAYPOINT, "lon"), W_PREFIXID = sloupec(SLOUPCE_WAYPOINT, "prefixid"),
			W_WPTTYPE = sloupec(SLOUPCE_WAYPOINT, "wpttype"), W_NAME = sloupec(SLOUPCE_WAYPOINT, "name");

	/** Texty keše a waypointu čtené jedním voláním JDBC ({@link SpojeneTexty}), za sloupci z polí. */
	private static final String[] TEXTY_GEOCACHE = { "name", "author", "cachetype", "cachesize", "difficulty", "terrain", "country", "state" };
	private static final int K_TEXTY = SLOUPCE_GEOCACHE.length + 2;
	private static final String[] TEXTY_WAYPOINT = { "prefixid", "wpttype", "name" };
	private static final int W_TEXTY = SLOUPCE_WAYPOINT.length + 2;

	private static final String GEOGET_WAYPOINTS_COUNT = "SELECT count(*) FROM waypoint";


	private static final ImmutableSet<String> SUPPORTED_FILE_EXTENSIONS = ImmutableSet.of("db3");
	private static final ImmutableSet<String> EXPECTED_TABLES = ImmutableSet.of("geolist", "geocache", "waypoint", "geotag", "geotagcategory", "geotagvalue");

	/** Kategorie čtených tagů. Tagy se pak čtou podle klíče kategorie, bez spojení s tabulkou kategorií na každém řádku. */
	private static final String GEOGET_TAG_CATEGORIES_QUERY = "SELECT c.key, c.value FROM geotagcategory c WHERE (c.value IN ('favorites', 'Hodnoceni-Pocet', 'Hodnoceni', 'BestOf', 'Znamka') or c.value like '"
			+ PREFIX_USERDEFINOANYCH_GENU + "%')";

	private static int sloupec(final String[] sloupce, final String alias) {
		for (int i = 0; i < sloupce.length; i++) {
			if (sloupce[i].equals(alias) || sloupce[i].endsWith(" as " + alias)) {
				return i + 2;
			}
		}
		throw new IllegalArgumentException(alias);
	}

	@Override
	protected void nacti(final File file, final IImportBuilder builder, final Future<?> future, final ProgressModel aProgressModel) throws IOException {
		if (!GsakDbLoader.dbFileContains(file, EXPECTED_TABLES, DatabazeJinehoProgramu.CEKANI_NA_ZAMEK_MS)) {
			throw new IllegalArgumentException("Soubor není databáze GeoGetu");
		}
		try (Connection c = DatabazeJinehoProgramu.otevri(file); Statement statement = c.createStatement(); ZpracovaniNaPozadi vstup = new ZpracovaniNaPozadi(builder)) {
			DatabazeJinehoProgramu.zkontrolujSloupce(statement, file, "GeoGetu", POVINNE_SLOUPCE, Collections.emptySet());
			final int pocet = count(statement, GEOGET_CACHES_COUNT) * PROGRESS_VAHA_CACHES + count(statement, GEOGET_WAYPOINTS_COUNT) * PROGRESS_VAHA_WAYPOINTS;
			final Progressor progressor = zahajPrubeh(aProgressModel, pocet, file.toString());
			// Tagy před kešemi, keš si hodnoty přebírá už při přidání.
			// Bez tagů a popisů se keše dají zobrazit, jejich poškození nesmí připravit uživatele o celou databázi.
			Map<String, TagyKese> tagy;
			try {
				final Map<Integer, String> kategorie = kategorieTagu(statement);
				final String klice = Joiner.on(',').join(kategorie.keySet());
				progressor.setMax(pocet + (kategorie.isEmpty() ? 0 : count(statement, "SELECT count(*) FROM geotag WHERE ptrkat IN (" + klice + ")")) * PROGRESS_VAHA_TAGS);
				tagy = kategorie.isEmpty() ? new HashMap<>() : loadTags(statement, kategorie, klice, future, progressor);
			} catch (final SQLException e) {
				ohlasPoskozeni(file, "Tagy (hodnocení, favority)", e);
				tagy = new HashMap<>();
			}
			loadCaches(file, statement, vstup, tagy, future, progressor);
			loadWaypoints(statement, vstup, future, progressor);
			progressor.finish();
		} catch (final SQLException e) {
			throw new IOException("Databázi GeoGetu nejde přečíst", e);
		}
	}

	@Override
	protected void nacti(final ZipFile zipFile, final ZipEntry zipEntry, final IImportBuilder builder, final Future<?> f, final ProgressModel aProgressModel) throws IOException {
		throw new UnsupportedOperationException();
	}

	@Override
	boolean umiNacist(final File file) {
		if (SUPPORTED_FILE_EXTENSIONS.contains(Files.getFileExtension(file.getAbsolutePath().toLowerCase()))) {
			// LATER: Metodu by chtělo dát někem jinam, pro minimalizaci zásahů do cizího kódu zatím řeším takto. [2016-04-05, BRoz]
			return GsakDbLoader.dbFileContains(file, EXPECTED_TABLES);
		}
		return false;
	}

	@Override
	boolean umiNacist(final ZipEntry zipEntry) {
		// JDBC can't access zipped files.
		return false;
	}

	private static void ohlasPoskozeni(final File file, final String co, final SQLException e) throws SQLException {
		if (DatabazeJinehoProgramu.jeZamcena(e)) {
			throw e;
		}
		ohlasChybuCasti(co + " nejde přečíst, keše se načetly bez nich. Databáze je asi poškozená, spusťte v GeoGetu její údržbu.", file, e);
	}

	private int count(final Statement statement, final String countQuery) throws SQLException {
		try (ResultSet rs = statement.executeQuery(countQuery)) {
			return rs.getInt(1);
		}
	}

	private void loadCaches(final File file, final Statement statement, final ZpracovaniNaPozadi builder, final Map<String, TagyKese> tagy, final Future<?> future, final Progressor progressor) throws SQLException, IOException {
		final DotahovacZDatabaze hint = HintZDatabaze.dotahovac(file, HintZDatabaze.GEOGET, HintZDatabaze.GEOGET_VYSKA);
		final ATimestamp startTime = ATimestamp.now();
		final Preskocene preskocene = new Preskocene("keš");
		int citac = 0;
		final String dotaz = "SELECT geocache.id as id, " + DatabazeJinehoProgramu.vyber(statement, "geocache", SLOUPCE_GEOCACHE) + ", "
				+ SpojeneTexty.vyraz(sTextem("geocache.id", DatabazeJinehoProgramu.sloupceNeboNull(statement, "geocache", TEXTY_GEOCACHE))) + " FROM geocache";
		final SpojeneTexty texty = new SpojeneTexty(K_TEXTY, K_ID, K_NAME, K_AUTHOR, K_CACHETYPE, K_CACHESIZE, K_DIFFICULTY, K_TERRAIN, K_COUNTRY, K_STATE);
		try (ResultSet rs = statement.executeQuery(dotaz)) {
			while (rs.next()) {
				if (future != null && future.isCancelled()) {
					return;
				}
				progressor.addProgress(PROGRESS_VAHA_CACHES);
				texty.nacti(rs);
				final String kod = texty.get(K_ID);
				try {
					final Wgs wgs = new Wgs(rs.getDouble(K_LAT), rs.getDouble(K_LON));
					final String nazev = texty.get(K_NAME);
					final String autor = intern(texty.get(K_AUTHOR));
					final String obtiznost = intern(texty.get(K_DIFFICULTY));
					final String teren = intern(texty.get(K_TERRAIN));
					final long dtfound = rs.getLong(K_DTFOUND);
					final Nalez nalez = dtfound == 0 ? null : new Nalez(zapisNalezu(dtfound, rs.getLong(K_DTFOUNDTIME)));
					final Vyska vyska = hint.ctouVyskuAzPriZobrazeni() ? Vyska.NENACTENA : Vyska.NEUVEDENA;
					final GeogetKes.GeogetKesBuilder kes = GeogetKes.builder()
							.bod(bod(builder, kod, wgs, nazev + " by " + autor + " (" + obtiznost + " / " + teren + ")", vyska, nalez))
							.nazev(nazev)
							.autor(autor)
							.typ(intern(texty.get(K_CACHETYPE)))
							.velikost(intern(texty.get(K_CACHESIZE)))
							.obtiznost(obtiznost)
							.teren(teren)
							.stav(rs.getInt(K_CACHESTATUS))
							.idVlastnika(rs.getInt(K_OWNERID))
							.zalozeno(rs.getInt(K_DTHIDDEN))
							.zeme(intern(texty.get(K_COUNTRY)))
							.kraj(intern(texty.get(K_STATE)))
							.nalezeno(dtfound)
							.dotahovac(hint);
					final TagyKese tagyKese = kod == null ? BEZ_TAGU : tagy.getOrDefault(kod, BEZ_TAGU);
					kes.hodnoceni(tagyKese.hodnoceni).hodnoceniPocet(tagyKese.hodnoceniPocet).bestOf(tagyKese.bestOf).favority(tagyKese.favority).znamka(tagyKese.znamka)
							.uzivatelskeTagy(tagyKese.uzivatelskeTagy());
					builder.pridej(kes.build());
					citac++;
				} catch (final RuntimeException e) {
					preskocene.preskoc(kod, e);
				}
			}
		} finally {
			progressor.finish();
			citac -= builder.dokonci(preskocene);
			preskocene.ohlas();
			logResult("Geocaches", startTime, citac);
		}
		preskocene.ohlasVetsinuKesi(citac, file, "GeoGetu");
	}

	private static Map<Integer, String> kategorieTagu(final Statement statement) throws SQLException {
		final Map<Integer, String> kategorie = new LinkedHashMap<>();
		try (ResultSet rs = statement.executeQuery(GEOGET_TAG_CATEGORIES_QUERY)) {
			while (rs.next()) {
				kategorie.put(rs.getInt(1), rs.getString(2));
			}
		}
		return kategorie;
	}

	private Map<String, TagyKese> loadTags(final Statement statement, final Map<Integer, String> kategorie, final String klice, final Future<?> future, final Progressor progressor)
			throws SQLException {
		final ATimestamp startTime = ATimestamp.now();
		final Preskocene preskocene = new Preskocene("tag");
		final Map<String, TagyKese> tagy = new HashMap<>();
		int citac = 0;
		// Unární + nechá SQLite projít geotag popořadě místo hledání po kategoriích v indexu.
		try (ResultSet rs = statement.executeQuery("SELECT t.id, t.ptrkat, v.value FROM geotag t LEFT JOIN geotagvalue v ON t.ptrvalue = v.key WHERE +t.ptrkat IN (" + klice + ")")) {
			while (rs.next()) {
				if (future != null && future.isCancelled()) {
					return tagy;
				}
				progressor.addProgress(PROGRESS_VAHA_TAGS);

				final String name = rs.getString(1);
				final String category = kategorie.get(rs.getInt(2));
				final String value = rs.getString(3);
				if (name == null || category == null || value == null) {
					continue;
				}
				final TagyKese tagyKese = tagy.computeIfAbsent(name, k -> new TagyKese());

				try {
					if (category.startsWith(PREFIX_USERDEFINOANYCH_GENU)) {
						tagyKese.uzivatelske.put(category.substring(PREFIX_USERDEFINOANYCH_GENU.length()), value);
					} else {
						switch (category) {
						case "favorites":
							tagyKese.favority = Integer.parseInt(value);
							break;
						case "BestOf":
							tagyKese.bestOf = Integer.parseInt(value);
							break;
						case "Hodnoceni":
							if (!value.isEmpty()) {
								tagyKese.hodnoceni = Integer.parseInt(value.substring(0, value.length() - 1)); // odříznout procenta
							}
							break;
						case "Hodnoceni-Pocet":
							if (!value.isEmpty()) {
								tagyKese.hodnoceniPocet = Integer.parseInt(value.substring(0, value.length() - 1)); // odříznout x
							}
							break;
						case "Znamka":
							tagyKese.znamka = Integer.parseInt(value);
							break;
						default:
							log.warn("Unknown tag category: {}", category);
						}
					}
				} catch (final NumberFormatException e) {
					preskocene.preskoc(name + "/" + category, e);
				}
				citac++;
			}
		} finally {
			progressor.finish();
			preskocene.ohlas();
			logResult("Tags", startTime, citac);
		}
		return tagy;
	}

	private void loadWaypoints(final Statement statement, final ZpracovaniNaPozadi builder, final Future<?> future, final Progressor progressor) throws SQLException {
		final ATimestamp startTime = ATimestamp.now();
		final Preskocene preskocene = new Preskocene("waypoint");
		int citac = 0;
		final String dotaz = "SELECT id, " + DatabazeJinehoProgramu.vyber(statement, "waypoint", SLOUPCE_WAYPOINT) + ", "
				+ SpojeneTexty.vyraz(sTextem("waypoint.id", DatabazeJinehoProgramu.sloupceNeboNull(statement, "waypoint", TEXTY_WAYPOINT))) + " FROM waypoint";
		final SpojeneTexty texty = new SpojeneTexty(W_TEXTY, W_ID, W_PREFIXID, W_WPTTYPE, W_NAME);
		try (ResultSet rs = statement.executeQuery(dotaz)) {
			while (rs.next()) {
				if (future != null && future.isCancelled()) {
					return;
				}
				progressor.addProgress(PROGRESS_VAHA_WAYPOINTS);
				texty.nacti(rs);
				final String parentId = texty.get(W_ID);
				try {
					final Wgs wgs = new Wgs(rs.getDouble(W_LAT), rs.getDouble(W_LON));
					final String prefix = texty.get(W_PREFIXID);
					final String nazev = texty.get(W_NAME);
					builder.pridej(new GeogetWpt(bod(builder, GeogetWpt.jmeno(prefix, parentId), wgs, nazev == null ? "?" : nazev, Vyska.NEUVEDENA, null), parentId, prefix,
							texty.get(W_WPTTYPE), nazev));
					citac++;
				} catch (final RuntimeException e) {
					preskocene.preskoc(parentId, e);
				}
			}
		} finally {
			progressor.finish();
			citac -= builder.dokonci(preskocene);
			preskocene.ohlas();
			logResult("Waypoints", startTime, citac);
		}
	}

	private static List<String> sTextem(final String prvni, final List<String> dalsi) {
		final List<String> vysledek = new ArrayList<>();
		vysledek.add(prvni);
		vysledek.addAll(dalsi);
		return vysledek;
	}

	private void logResult(final String nazev, final ATimestamp startTime, final int pocet) {
		final double trvani = ATimestamp.now().diff(startTime);
		log.info("{} {} loaded in {} s, it is {} items/s. ", pocet, nazev, trvani / 1000.0, pocet * 1000 / trvani);
	}

	/** Kódy keší a waypointů; jméno waypointu je prefix a stejná přípona jako kód keše. */
	@Override
	Collection<String> jmenaPredem(final File file) throws SQLException {
		return DatabazeJinehoProgramu.jmena(file, "SELECT id FROM geocache UNION SELECT id FROM waypoint");
	}

	private static final TagyKese BEZ_TAGU = new TagyKese();

	/** Tagy jedné keše z tabulky {@code geotag}. Uživatelské tagy jsou v pořadí čtení, podle něj se zakládají geny. */
	private static final class TagyKese {
		int hodnoceni = Gpxg.NEUVEDENO;
		int hodnoceniPocet = Gpxg.NEUVEDENO;
		int bestOf = Gpxg.NEUVEDENO;
		int favority = Gpxg.NEUVEDENO;
		int znamka = Gpxg.NEUVEDENO;
		final Map<String, String> uzivatelske = new LinkedHashMap<>();

		Map<String, String> uzivatelskeTagy() {
			return uzivatelske.isEmpty() ? Map.of() : Collections.unmodifiableMap(uzivatelske);
		}
	}

	/**
	 * Zápis nálezu z GeoGetu: den RRRRMMDD, a když GeoGet zná čas (HHMM, 0 = neuveden), „RRRR-MM-DDTHH:MM“ v místním čase.
	 */
	static String zapisNalezu(final long den, final long hhmm) {
		final String d = Long.toString(den);
		final long hodin = hhmm / 100;
		final long minut = hhmm % 100;
		if (d.length() != 8 || hhmm <= 0 || hodin > 23 || minut > 59) {
			return d;
		}
		return String.format(java.util.Locale.ROOT, "%s-%s-%sT%02d:%02d", d.substring(0, 4), d.substring(4, 6), d.substring(6, 8), hodin, minut);
	}
}
