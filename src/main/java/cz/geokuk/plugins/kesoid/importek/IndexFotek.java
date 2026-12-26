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

	static final String SLOUPCE = "cesta, zmena, velikost, lat, lon, porizeno, posun, orientace, nahled";

	private final File soubor;
	private Connection spojeni;
	private PreparedStatement slozka;
	private PreparedStatement zapis;
	private int nezapsano;
	private long posledniZapis;
	private boolean uklizeno;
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
			nastav(zapis, klic, nadrazena, udaje);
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
	 * Smaže údaje fotek, které už na disku nejsou. Stačí jednou za běh programu.
	 *
	 * @param nalezene
	 *            soubory, které na disku určitě jsou
	 * @param nedostupne
	 *            složky, které teď nejde přečíst; údaje fotek v nich zůstanou
	 */
	synchronized void uklid(final Collection<File> nalezene, final Set<File> nedostupne) {
		if (uklizeno || !soubor.isFile() || !otevri()) {
			return;
		}
		uklizeno = true;
		slozky.clear();
		final Set<String> jsou = nalezene.stream().map(File::getPath).collect(Collectors.toSet());
		final List<String> zmizele = new ArrayList<>();
		try (Statement vse = spojeni.createStatement(); PreparedStatement mazani = spojeni.prepareStatement("DELETE FROM fotka WHERE cesta = ?")) {
			try (ResultSet rs = vse.executeQuery("SELECT cesta FROM fotka")) {
				while (rs.next()) {
					final String cesta = rs.getString(1);
					if (!jsou.contains(cesta) && nedostupne.stream().noneMatch(n -> new File(cesta).toPath().startsWith(n.toPath())) && !new File(cesta).exists()) {
						zmizele.add(cesta);
					}
				}
			}
			for (final String cesta : zmizele) {
				mazani.setString(1, cesta);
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

	/** Údaje řádku výsledku se sloupci {@link #SLOUPCE} od sloupce cesta. */
	static UdajeFotky udaje(final ResultSet rs) throws SQLException {
		final double lat = rs.getDouble(4);
		final Wgs poloha = rs.wasNull() ? null : new Wgs(lat, rs.getDouble(5));
		final int nahled = rs.getInt(9);
		return new UdajeFotky(poloha, rs.getString(6), rs.getString(7), rs.getInt(8), rs.wasNull() ? null : nahled != 0);
	}

	private Map<String, Radek> slozka(final String nadrazena) throws SQLException {
		Map<String, Radek> radky = slozky.get(nadrazena);
		if (radky == null) {
			radky = new HashMap<>();
			slozka.setString(1, nadrazena);
			try (ResultSet rs = slozka.executeQuery()) {
				while (rs.next()) {
					radky.put(rs.getString(1), new Radek(rs.getLong(2), rs.getLong(3), udaje(rs)));
				}
			}
			slozky.put(nadrazena, radky);
		}
		return radky;
	}

	private static void nastav(final PreparedStatement ps, final Klic klic, final String nadrazena, final UdajeFotky udaje) throws SQLException {
		final LocalDateTime cas = udaje.casPorizeni();
		ps.setString(1, klic.cesta());
		ps.setString(2, nadrazena);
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

	private static final String VLOZENI = "INSERT OR REPLACE INTO fotka (cesta, slozka, zmena, velikost, lat, lon, porizeno, posun, cas, orientace, nahled)"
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
			priprav(spojeni);
			spojeni.commit();
			slozka = spojeni.prepareStatement("SELECT " + SLOUPCE + " FROM fotka WHERE slozka = ?");
			zapis = spojeni.prepareStatement(VLOZENI);
			posledniZapis = System.currentTimeMillis();
			return true;
		} catch (final SQLException e) {
			selhal(e);
			return false;
		}
	}

	/** Založí tabulku; index verze 1 převede bez čtení fotek, jinou verzi zahodí. */
	private static void priprav(final Connection c) throws SQLException {
		try (Statement st = c.createStatement()) {
			final int verze;
			try (ResultSet rs = st.executeQuery("PRAGMA user_version")) {
				verze = rs.getInt(1);
			}
			if (verze == VERZE) {
				return;
			}
			final boolean prevest = verze == 1 && maTabulku(st);
			if (prevest) {
				st.executeUpdate("ALTER TABLE fotka RENAME TO fotka1");
			} else {
				st.executeUpdate("DROP TABLE IF EXISTS fotka");
			}
			st.executeUpdate("CREATE TABLE fotka (cesta TEXT NOT NULL UNIQUE, slozka TEXT NOT NULL, zmena INTEGER NOT NULL, velikost INTEGER NOT NULL,"
					+ " lat REAL, lon REAL, porizeno TEXT, posun TEXT, cas INTEGER, orientace INTEGER NOT NULL, nahled INTEGER)");
			st.executeUpdate("CREATE INDEX fotka_cas ON fotka(cas) WHERE cas IS NOT NULL");
			st.executeUpdate("CREATE INDEX fotka_lat ON fotka(lat) WHERE lat IS NOT NULL");
			st.executeUpdate("CREATE INDEX fotka_slozka ON fotka(slozka)");
			if (prevest) {
				prevedVerzi1(c, st);
			}
			st.executeUpdate("PRAGMA user_version = " + VERZE);
		}
	}

	private static boolean maTabulku(final Statement st) throws SQLException {
		try (ResultSet rs = st.executeQuery("SELECT count(*) FROM sqlite_master WHERE type = 'table' AND name = 'fotka'")) {
			return rs.getInt(1) > 0;
		}
	}

	private static void prevedVerzi1(final Connection c, final Statement st) throws SQLException {
		int prevedeno = 0;
		try (ResultSet rs = st.executeQuery("SELECT cesta, zmena, velikost, lat, lon, porizeno, posun, orientace FROM fotka1");
				PreparedStatement vloz = c.prepareStatement(VLOZENI)) {
			while (rs.next()) {
				final double lat = rs.getDouble(4);
				final Wgs poloha = rs.wasNull() ? null : new Wgs(lat, rs.getDouble(5));
				final Klic klic = new Klic(rs.getString(1), rs.getLong(2), rs.getLong(3));
				nastav(vloz, klic, slozkaFotky(klic.cesta()), new UdajeFotky(poloha, rs.getString(6), rs.getString(7), rs.getInt(8)));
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
		zapis = null;
	}
}
