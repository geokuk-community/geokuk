package cz.geokuk.plugins.kesoid.importek;

import java.io.File;
import java.sql.*;
import java.util.*;

import cz.geokuk.core.coordinates.Wgs;
import lombok.extern.slf4j.Slf4j;

/**
 * Údaje přečtené z fotek, uložené na disk: fotka se stejnou cestou, časem změny a velikostí se znovu nečte. Soubor indexu jde kdykoli smazat, naplní se znovu. Když s ním
 * nejde pracovat, fotky se čtou přímo.
 */
@Slf4j
class IndexFotek {

	/** Fotka ve stavu, ve kterém se četla. */
	record Klic(String cesta, long zmena, long velikost) {
		static Klic z(final File fotka) {
			return new Klic(fotka.getPath(), fotka.lastModified(), fotka.length());
		}
	}

	/** Zvýší se, když se z fotek čte něco navíc nebo jinak; starší index se zahodí. */
	static final int VERZE = 1;
	private static final int DAVKA = 500;

	private final File soubor;
	private Connection spojeni;
	private PreparedStatement hledani;
	private PreparedStatement zapis;
	private int nezapsano;
	/** Do konce tohoto načítání se index nepoužije. */
	private boolean nejde;

	IndexFotek(final File soubor) {
		this.soubor = soubor;
	}

	/** Údaje nezměněné fotky, null = v indexu nejsou a fotka se musí přečíst. */
	synchronized UdajeFotky najdi(final Klic klic) {
		if (!otevri()) {
			return null;
		}
		try {
			hledani.setString(1, klic.cesta());
			hledani.setLong(2, klic.zmena());
			hledani.setLong(3, klic.velikost());
			try (ResultSet rs = hledani.executeQuery()) {
				if (!rs.next()) {
					return null;
				}
				final double lat = rs.getDouble(1);
				final Wgs poloha = rs.wasNull() ? null : new Wgs(lat, rs.getDouble(2));
				return new UdajeFotky(poloha, rs.getString(3), rs.getString(4), rs.getInt(5));
			}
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
			zapis.setString(1, klic.cesta());
			zapis.setLong(2, klic.zmena());
			zapis.setLong(3, klic.velikost());
			zapis.setObject(4, udaje.poloha() == null ? null : udaje.poloha().lat);
			zapis.setObject(5, udaje.poloha() == null ? null : udaje.poloha().lon);
			zapis.setString(6, udaje.porizeno());
			zapis.setString(7, udaje.posun());
			zapis.setInt(8, udaje.orientace());
			zapis.executeUpdate();
			if (++nezapsano >= DAVKA) {
				spojeni.commit();
				nezapsano = 0;
			}
		} catch (final SQLException e) {
			selhal(e);
		}
	}

	/**
	 * Smaže údaje fotek, které ze složky zmizely.
	 *
	 * @param fotky
	 *            fotky, které ve složce i v podsložkách jsou
	 */
	synchronized void uklid(final File slozka, final Collection<File> fotky) {
		if (!otevri()) {
			return;
		}
		final Set<String> jsou = new HashSet<>();
		fotky.forEach(f -> jsou.add(f.getPath()));
		final String cesta = slozka.getPath();
		final String zacatek = cesta.endsWith(File.separator) ? cesta : cesta + File.separator;
		final List<String> zmizele = new ArrayList<>();
		try (PreparedStatement vse = spojeni.prepareStatement("SELECT cesta FROM fotka WHERE cesta >= ? AND cesta < ?")) {
			vse.setString(1, zacatek);
			vse.setString(2, zacatek.substring(0, zacatek.length() - 1) + (char) (File.separatorChar + 1));
			try (ResultSet rs = vse.executeQuery()) {
				while (rs.next()) {
					// Fotka s nevybranou příponou ve složce zůstává.
					if (!jsou.contains(rs.getString(1)) && !new File(rs.getString(1)).exists()) {
						zmizele.add(rs.getString(1));
					}
				}
			}
			try (PreparedStatement mazani = spojeni.prepareStatement("DELETE FROM fotka WHERE cesta = ?")) {
				for (final String zmizela : zmizele) {
					mazani.setString(1, zmizela);
					mazani.addBatch();
				}
				mazani.executeBatch();
			}
		} catch (final SQLException e) {
			selhal(e);
		}
	}

	/** Zapíše nové údaje a pustí soubor; další použití ho zase otevře. */
	synchronized void zavri() {
		nejde = false;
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

	private boolean otevri() {
		if (spojeni != null) {
			return true;
		}
		if (nejde) {
			return false;
		}
		final File slozka = soubor.getAbsoluteFile().getParentFile();
		if (!slozka.isDirectory() && !slozka.mkdirs()) {
			log.warn("Složku indexu fotek {} nejde založit", slozka);
			nejde = true;
			return false;
		}
		try {
			spojeni = DriverManager.getConnection("jdbc:sqlite:" + soubor.getAbsolutePath());
			try (Statement st = spojeni.createStatement()) {
				final int verze;
				try (ResultSet rs = st.executeQuery("PRAGMA user_version")) {
					verze = rs.getInt(1);
				}
				if (verze != VERZE) {
					st.executeUpdate("DROP TABLE IF EXISTS fotka");
					st.executeUpdate("PRAGMA user_version = " + VERZE);
				}
				st.executeUpdate("CREATE TABLE IF NOT EXISTS fotka (cesta TEXT PRIMARY KEY, zmena INTEGER NOT NULL, velikost INTEGER NOT NULL,"
						+ " lat REAL, lon REAL, porizeno TEXT, posun TEXT, orientace INTEGER NOT NULL) WITHOUT ROWID");
			}
			spojeni.setAutoCommit(false);
			hledani = spojeni.prepareStatement("SELECT lat, lon, porizeno, posun, orientace FROM fotka WHERE cesta = ? AND zmena = ? AND velikost = ?");
			zapis = spojeni.prepareStatement("INSERT OR REPLACE INTO fotka (cesta, zmena, velikost, lat, lon, porizeno, posun, orientace) VALUES (?, ?, ?, ?, ?, ?, ?, ?)");
			return true;
		} catch (final SQLException e) {
			selhal(e);
			return false;
		}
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
		if (spojeni == null) {
			return;
		}
		try {
			spojeni.close();
		} catch (final SQLException e) {
			log.warn("Index fotek se nepodařilo zavřít: {}", e.toString());
		}
		spojeni = null;
		hledani = null;
		zapis = null;
	}
}
