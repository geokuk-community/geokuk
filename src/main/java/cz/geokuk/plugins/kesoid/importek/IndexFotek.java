package cz.geokuk.plugins.kesoid.importek;

import java.io.File;
import java.sql.*;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

import cz.geokuk.core.coordinates.Wgs;
import lombok.extern.slf4j.Slf4j;

/**
 * Údaje přečtené z fotek, uložené na disk: fotka se stejnou cestou, časem změny a velikostí se znovu nečte. Soubor indexu jde kdykoli smazat, naplní se znovu. Když s ním
 * nejde pracovat, fotky se čtou přímo. Dotazy nad indexem dělá {@link KatalogFotek}.
 */
@Slf4j
class IndexFotek {

	/** Fotka ve stavu, ve kterém se četla. */
	record Klic(String cesta, long zmena, long velikost) {
		static Klic z(final File fotka) {
			return new Klic(fotka.getPath(), fotka.lastModified(), fotka.length());
		}
	}

	/** Zvýší se, když se z fotek čte něco navíc nebo jinak; starší index se převede, nebo zahodí. */
	static final int VERZE = 2;
	static final int DAVKA = 500;
	/** Déle se zápis nedrží, aby druhý GeoKuk nad stejnými daty nečekal na zámek. */
	static final long NEJDELE_BEZ_ZAPISU_MS = 2000;
	/** Jak dlouho se čeká na zámek, který drží druhý GeoKuk. */
	static final int CEKANI_NA_ZAMEK_MS = 2000;
	/** Kolik složek se drží v paměti; fotky přicházejí seřazené podle cesty. */
	private static final int SLOZEK_V_PAMETI = 4;

	/** Sloupce a tabulky dotazu na fotky; začíná složkou a jménem fotky, viz {@link #cesta(ResultSet)} a {@link #udaje(ResultSet)}. */
	static final String VYBER = "SELECT s.cesta, f.jmeno, f.zmena, f.velikost, f.lat, f.lon, f.porizeno, f.posun, f.orientace, f.nahled FROM fotka f JOIN slozka s ON s.id = f.slozka";

	private final File soubor;
	private Connection spojeni;
	private PreparedStatement slozka;
	private PreparedStatement idSlozky;
	private PreparedStatement novaSlozka;
	private PreparedStatement zapis;
	/** Id složek v tabulce slozka podle cesty. */
	private final Map<String, Long> idSlozek = new HashMap<>();
	private int nezapsano;
	private long posledniZapis;
	/** Fotky nalezené při minulém úklidu; null = úklid ještě neproběhl. */
	private Set<String> minuleNalezene;
	/** Do konce tohoto načítání se index nepoužije. */
	private boolean nejde;
	/** Záznamy naposled použitých složek podle cesty fotky. */
	private final LinkedHashMap<String, Map<String, Radek>> slozky = new LinkedHashMap<>(8, 0.75f, true) {
		private static final long serialVersionUID = 1L;

		@Override
		protected boolean removeEldestEntry(final Map.Entry<String, Map<String, Radek>> eldest) {
			return size() > SLOZEK_V_PAMETI;
		}
	};

	/** Záznam indexu. */
	record Radek(long zmena, long velikost, UdajeFotky udaje) {}

	IndexFotek(final File soubor) {
		this.soubor = soubor;
	}

	/** Údaje nezměněné fotky, null = v indexu nejsou a fotka se musí přečíst. */
	synchronized UdajeFotky najdi(final Klic klic) {
		if (!otevri()) {
			return null;
		}
		try {
			final Radek r = slozka(slozkaFotky(klic.cesta())).get(klic.cesta());
			return r != null && r.zmena() == klic.zmena() && r.velikost() == klic.velikost() ? r.udaje() : null;
		} catch (final SQLException e) {
			selhal(e);
			return null;
		}
	}

	synchronized void uloz(final Klic klic, final UdajeFotky udaje) {
		if (!otevri()) {
			return;
		}
		try {
			final String nadrazena = slozkaFotky(klic.cesta());
			nastav(zapis, idSlozky(nadrazena), klic, udaje);
			zapis.executeUpdate();
			final Map<String, Radek> vPameti = slozky.get(nadrazena);
			if (vPameti != null) {
				vPameti.put(klic.cesta(), new Radek(klic.zmena(), klic.velikost(), udaje));
			}
			if (++nezapsano >= DAVKA || System.currentTimeMillis() - posledniZapis >= NEJDELE_BEZ_ZAPISU_MS) {
				spojeni.commit();
				nezapsano = 0;
				posledniZapis = System.currentTimeMillis();
			}
		} catch (final SQLException e) {
			selhal(e);
		}
	}

	/**
	 * Smaže údaje fotek, které už na disku nejsou. Poprvé za běh programu projde celý index, potom jen fotky, které od minulého úklidu zmizely ze seznamu.
	 *
	 * @param nalezene
	 *            soubory, které na disku určitě jsou
	 * @param nedostupne
	 *            složky, které teď nejde přečíst; údaje fotek v nich zůstanou
	 */
	synchronized void uklid(final Collection<File> nalezene, final Set<File> nedostupne) {
		final Set<String> jsou = nalezene.stream().map(File::getPath).collect(Collectors.toSet());
		if (!soubor.isFile() || !otevri()) {
			return;
		}
		final Set<String> minule = minuleNalezene;
		minuleNalezene = jsou;
		slozky.clear();
		if (minule != null) {
			uklidZmizele(minule.stream().filter(c -> !jsou.contains(c) && jeZmizela(c, nedostupne)).toList());
			return;
		}
		final List<String> zmizele = new ArrayList<>();
		final List<Long> slozkyZmizelych = new ArrayList<>();
		try (Statement vse = spojeni.createStatement(); PreparedStatement mazani = spojeni.prepareStatement("DELETE FROM fotka WHERE slozka = ? AND jmeno = ?")) {
			try (ResultSet rs = vse.executeQuery("SELECT s.cesta, f.jmeno, f.slozka FROM fotka f JOIN slozka s ON s.id = f.slozka")) {
				while (rs.next()) {
					final String cesta = cesta(rs);
					if (!jsou.contains(cesta) && jeZmizela(cesta, nedostupne)) {
						zmizele.add(rs.getString(2));
						slozkyZmizelych.add(rs.getLong(3));
					}
				}
			}
			for (int i = 0; i < zmizele.size(); i++) {
				mazani.setLong(1, slozkyZmizelych.get(i));
				mazani.setString(2, zmizele.get(i));
				mazani.addBatch();
			}
			mazani.executeBatch();
			vse.executeUpdate("DELETE FROM slozka WHERE id NOT IN (SELECT slozka FROM fotka)");
			idSlozek.clear();
		} catch (final SQLException e) {
			selhal(e);
		}
	}

	private static boolean jeZmizela(final String cesta, final Set<File> nedostupne) {
		return nedostupne.stream().noneMatch(n -> new File(cesta).toPath().startsWith(n.toPath())) && !new File(cesta).exists();
	}

	private void uklidZmizele(final List<String> zmizele) {
		if (zmizele.isEmpty()) {
			return;
		}
		try (PreparedStatement mazani = spojeni.prepareStatement("DELETE FROM fotka WHERE slozka = (SELECT id FROM slozka WHERE cesta = ?) AND jmeno = ?")) {
			for (final String cesta : zmizele) {
				mazani.setString(1, slozkaFotky(cesta));
				mazani.setString(2, new File(cesta).getName());
				mazani.addBatch();
			}
			mazani.executeBatch();
		} catch (final SQLException e) {
			selhal(e);
		}
	}

	/** Zapíše nové údaje a pustí soubor; další použití ho zase otevře. */
	synchronized void zavri() {
		nejde = false;
		slozky.clear();
		if (spojeni == null) {
			return;
		}
		try {
			spojeni.commit();
		} catch (final SQLException e) {
			log.warn("Index fotek se nepodařilo zapsat: {}", e.toString());
		} finally {
			zavriSpojeni();
		}
	}

	/** Složka, podle které se fotky v indexu seskupují; u fotky bez složky prázdný text. */
	static String slozkaFotky(final String cesta) {
		final String rodic = new File(cesta).getParent();
		return rodic == null ? "" : rodic;
	}

	/** Cesta fotky ze složky a jména v prvních dvou sloupcích řádku. */
	static String cesta(final ResultSet rs) throws SQLException {
		final String nadrazena = rs.getString(1);
		final String jmeno = rs.getString(2);
		return nadrazena.isEmpty() ? jmeno : nadrazena.endsWith(File.separator) ? nadrazena + jmeno : nadrazena + File.separator + jmeno;
	}

	static Connection pripoj(final File soubor) throws SQLException {
		final Connection c = DriverManager.getConnection("jdbc:sqlite:" + soubor.getAbsolutePath());
		try (Statement st = c.createStatement()) {
			st.executeUpdate("PRAGMA busy_timeout = " + CEKANI_NA_ZAMEK_MS);
		} catch (final SQLException e) {
			c.close();
			throw e;
		}
		return c;
	}

	/** Údaje řádku výsledku {@link #VYBER}. */
	static UdajeFotky udaje(final ResultSet rs) throws SQLException {
		final double lat = rs.getDouble(5);
		final Wgs poloha = rs.wasNull() ? null : new Wgs(lat, rs.getDouble(6));
		final int nahled = rs.getInt(10);
		return new UdajeFotky(poloha, rs.getString(7), rs.getString(8), rs.getInt(9), rs.wasNull() ? null : nahled != 0);
	}

	private long idSlozky(final String nadrazena) throws SQLException {
		final Long id = idSlozek.get(nadrazena);
		if (id != null) {
			return id;
		}
		idSlozky.setString(1, nadrazena);
		try (ResultSet rs = idSlozky.executeQuery()) {
			if (rs.next()) {
				idSlozek.put(nadrazena, rs.getLong(1));
				return rs.getLong(1);
			}
		}
		novaSlozka.setString(1, nadrazena);
		novaSlozka.executeUpdate();
		try (ResultSet rs = novaSlozka.getGeneratedKeys()) {
			rs.next();
			idSlozek.put(nadrazena, rs.getLong(1));
			return rs.getLong(1);
		}
	}

	private Map<String, Radek> slozka(final String nadrazena) throws SQLException {
		Map<String, Radek> radky = slozky.get(nadrazena);
		if (radky == null) {
			radky = new HashMap<>();
			slozka.setString(1, nadrazena);
			try (ResultSet rs = slozka.executeQuery()) {
				while (rs.next()) {
					radky.put(cesta(rs), new Radek(rs.getLong(3), rs.getLong(4), udaje(rs)));
				}
			}
			slozky.put(nadrazena, radky);
		}
		return radky;
	}

	private static void nastav(final PreparedStatement ps, final long idSlozky, final Klic klic, final UdajeFotky udaje) throws SQLException {
		final LocalDateTime cas = udaje.casPorizeni();
		ps.setLong(1, idSlozky);
		ps.setString(2, new File(klic.cesta()).getName());
		ps.setLong(3, klic.zmena());
		ps.setLong(4, klic.velikost());
		ps.setObject(5, udaje.poloha() == null ? null : udaje.poloha().lat);
		ps.setObject(6, udaje.poloha() == null ? null : udaje.poloha().lon);
		ps.setString(7, udaje.porizeno());
		ps.setString(8, udaje.posun());
		ps.setObject(9, cas == null ? null : UdajeFotky.sekundy(cas));
		ps.setInt(10, udaje.orientace());
		ps.setObject(11, udaje.nahled() == null ? null : udaje.nahled() ? 1 : 0);
	}

	private static final String VLOZENI = "INSERT OR REPLACE INTO fotka (slozka, jmeno, zmena, velikost, lat, lon, porizeno, posun, cas, orientace, nahled)"
			+ " VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

	private boolean otevri() {
		if (spojeni != null) {
			return true;
		}
		if (nejde) {
			return false;
		}
		final File nadrazena = soubor.getAbsoluteFile().getParentFile();
		if (!nadrazena.isDirectory() && !nadrazena.mkdirs()) {
			log.warn("Složku indexu fotek {} nejde založit", nadrazena);
			nejde = true;
			return false;
		}
		try {
			spojeni = pripoj(soubor);
			spojeni.setAutoCommit(false);
			final boolean prevedeno = priprav(spojeni);
			spojeni.commit();
			if (prevedeno) {
				// Místo po indexu verze 1 se vrátí systému.
				spojeni.setAutoCommit(true);
				try (Statement st = spojeni.createStatement()) {
					st.executeUpdate("VACUUM");
				}
				spojeni.setAutoCommit(false);
			}
			slozka = spojeni.prepareStatement(VYBER + " WHERE s.cesta = ?");
			idSlozky = spojeni.prepareStatement("SELECT id FROM slozka WHERE cesta = ?");
			novaSlozka = spojeni.prepareStatement("INSERT INTO slozka (cesta) VALUES (?)", Statement.RETURN_GENERATED_KEYS);
			zapis = spojeni.prepareStatement(VLOZENI);
			posledniZapis = System.currentTimeMillis();
			return true;
		} catch (final SQLException e) {
			selhal(e);
			return false;
		}
	}

	/**
	 * Založí tabulky; index verze 1 převede bez čtení fotek, jinou verzi zahodí.
	 *
	 * @return index verze 1 se převedl
	 */
	private static boolean priprav(final Connection c) throws SQLException {
		try (Statement st = c.createStatement()) {
			final int verze;
			try (ResultSet rs = st.executeQuery("PRAGMA user_version")) {
				verze = rs.getInt(1);
			}
			if (verze == VERZE) {
				return false;
			}
			final boolean prevest = verze == 1 && maTabulku(st);
			if (prevest) {
				st.executeUpdate("ALTER TABLE fotka RENAME TO fotka1");
			} else {
				st.executeUpdate("DROP TABLE IF EXISTS fotka");
			}
			st.executeUpdate("DROP TABLE IF EXISTS slozka");
			// Cesta složky je jen jednou v tabulce slozka, fotka nese id složky a jméno; index je tak menší.
			st.executeUpdate("CREATE TABLE slozka (id INTEGER PRIMARY KEY, cesta TEXT NOT NULL UNIQUE)");
			st.executeUpdate("CREATE TABLE fotka (slozka INTEGER NOT NULL, jmeno TEXT NOT NULL, zmena INTEGER NOT NULL, velikost INTEGER NOT NULL,"
					+ " lat REAL, lon REAL, porizeno TEXT, posun TEXT, cas INTEGER, orientace INTEGER NOT NULL, nahled INTEGER, PRIMARY KEY (slozka, jmeno)) WITHOUT ROWID");
			st.executeUpdate("CREATE INDEX fotka_cas ON fotka(cas) WHERE cas IS NOT NULL");
			st.executeUpdate("CREATE INDEX fotka_lat ON fotka(lat) WHERE lat IS NOT NULL");
			if (prevest) {
				prevedVerzi1(c, st);
			}
			st.executeUpdate("PRAGMA user_version = " + VERZE);
			return prevest;
		}
	}

	private static boolean maTabulku(final Statement st) throws SQLException {
		try (ResultSet rs = st.executeQuery("SELECT count(*) FROM sqlite_master WHERE type = 'table' AND name = 'fotka'")) {
			return rs.getInt(1) > 0;
		}
	}

	private static void prevedVerzi1(final Connection c, final Statement st) throws SQLException {
		int prevedeno = 0;
		final Map<String, Long> slozky = new HashMap<>();
		try (ResultSet rs = st.executeQuery("SELECT cesta, zmena, velikost, lat, lon, porizeno, posun, orientace FROM fotka1");
				PreparedStatement vloz = c.prepareStatement(VLOZENI);
				PreparedStatement novaSlozka = c.prepareStatement("INSERT INTO slozka (id, cesta) VALUES (?, ?)")) {
			while (rs.next()) {
				final double lat = rs.getDouble(4);
				final Wgs poloha = rs.wasNull() ? null : new Wgs(lat, rs.getDouble(5));
				final Klic klic = new Klic(rs.getString(1), rs.getLong(2), rs.getLong(3));
				final String nadrazena = slozkaFotky(klic.cesta());
				Long id = slozky.get(nadrazena);
				if (id == null) {
					id = slozky.size() + 1L;
					slozky.put(nadrazena, id);
					novaSlozka.setLong(1, id);
					novaSlozka.setString(2, nadrazena);
					novaSlozka.executeUpdate();
				}
				nastav(vloz, id, klic, new UdajeFotky(poloha, rs.getString(6), rs.getString(7), rs.getInt(8)));
				vloz.addBatch();
				if (++prevedeno % DAVKA == 0) {
					vloz.executeBatch();
				}
			}
			vloz.executeBatch();
		}
		try (Statement zahozeni = c.createStatement()) {
			zahozeni.executeUpdate("DROP TABLE fotka1");
		}
		log.info("Index fotek převeden na verzi {}: {} fotek", VERZE, prevedeno);
	}

	private void selhal(final SQLException e) {
		log.warn("Index fotek {} nejde použít, fotky se čtou přímo: {}", soubor, e.toString());
		nejde = true;
		zavriSpojeni();
		final int kod = e.getErrorCode() & 0xff;
		if ((kod == org.sqlite.SQLiteErrorCode.SQLITE_CORRUPT.code || kod == org.sqlite.SQLiteErrorCode.SQLITE_NOTADB.code) && !soubor.delete()) {
			log.warn("Poškozený index fotek {} nejde smazat", soubor);
		}
	}

	private void zavriSpojeni() {
		nezapsano = 0;
		slozky.clear();
		if (spojeni == null) {
			return;
		}
		try {
			spojeni.close();
		} catch (final SQLException e) {
			log.warn("Index fotek se nepodařilo zavřít: {}", e.toString());
		}
		spojeni = null;
		slozka = null;
		idSlozky = null;
		novaSlozka = null;
		zapis = null;
		idSlozek.clear();
	}
}
