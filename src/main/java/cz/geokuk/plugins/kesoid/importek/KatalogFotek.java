package cz.geokuk.plugins.kesoid.importek;

import java.io.File;
import java.sql.*;
import java.time.*;
import java.util.*;

import cz.geokuk.core.coordinates.Wgs;
import cz.geokuk.plugins.kesoid.mvc.KesoidUmisteniSouboru;
import lombok.extern.slf4j.Slf4j;

/**
 * Dotazy nad indexem fotek: podle času pořízení, místa a k nálezu keše. Najde i fotky bez polohy, které na mapě nejsou. Vidí jen fotky, které už se jednou načetly.
 * Když index nejde přečíst, vrací prázdný výsledek. Nevolat z EDT, dotaz čte disk.
 */
@Slf4j
public class KatalogFotek {

	/** Fotka v indexu. */
	public record FotkaVKatalogu(String cesta, Wgs poloha, LocalDateTime porizeno, ZoneOffset posun, int orientace, Boolean nahled) {

		/** Čas pořízení v UTC, null když fotka neuvádí posun od UTC. */
		public Instant porizenoUtc() {
			return porizeno == null || posun == null ? null : porizeno.toInstant(posun);
		}

		/** Jméno souboru bez přípony; podle něj se páruje RAW s JPG. */
		String kmen() {
			final String jmeno = new File(cesta).getName();
			final int tecka = jmeno.lastIndexOf('.');
			return (tecka > 0 ? jmeno.substring(0, tecka) : jmeno).toLowerCase(Locale.ROOT);
		}
	}

	/** Úsek místního času pořízení, od včetně, do bez. */
	public record CasoveOkno(LocalDateTime od, LocalDateTime doCasu) {

		/** Přesah přes půlnoc dne nálezu: datum nálezu bývá v jiném pásmu než místní čas fotky. */
		public static final Duration PRESAH_PRES_PULNOC = Duration.ofHours(3);

		public CasoveOkno {
			Objects.requireNonNull(od);
			Objects.requireNonNull(doCasu);
		}

		/** Den (u nálezu bez času), {@code dni} dní před ním i po něm a {@link #PRESAH_PRES_PULNOC} po posledním dni. */
		public static CasoveOkno kolemDne(final LocalDate den, final int dni) {
			return new CasoveOkno(den.minusDays(dni).atStartOfDay(), den.plusDays(dni + 1L).atStartOfDay().plus(PRESAH_PRES_PULNOC));
		}

		/** Čas ± {@code okoli}. */
		public static CasoveOkno kolemCasu(final LocalDateTime cas, final Duration okoli) {
			return new CasoveOkno(cas.minus(okoli), cas.plus(okoli).plusSeconds(1));
		}
	}

	private final File soubor;

	public KatalogFotek() {
		this(KesoidUmisteniSouboru.INDEX_FOTEK);
	}

	KatalogFotek(final File soubor) {
		this.soubor = soubor;
	}

	/** Fotky pořízené v okně, seřazené podle času. */
	public List<FotkaVKatalogu> vCase(final CasoveOkno okno) {
		return dotaz("f.cas >= ? AND f.cas < ?", List.of(UdajeFotky.sekundy(okno.od()), UdajeFotky.sekundy(okno.doCasu())), null, 0);
	}

	/**
	 * Fotky s polohou do {@code metru} od bodu, seřazené podle času.
	 *
	 * @param okno
	 *            null = kdykoli pořízené
	 */
	public List<FotkaVKatalogu> uBodu(final Wgs stred, final double metru, final CasoveOkno okno) {
		final double dlat = metru / METRU_NA_STUPEN;
		final double dlon = metru / (METRU_NA_STUPEN * Math.max(Math.cos(Math.toRadians(stred.lat)), 0.01));
		final List<Object> parametry = new ArrayList<>();
		final StringBuilder kde = new StringBuilder();
		if (okno != null) {
			kde.append("f.cas >= ? AND f.cas < ? AND ");
			parametry.add(UdajeFotky.sekundy(okno.od()));
			parametry.add(UdajeFotky.sekundy(okno.doCasu()));
		}
		kde.append("f.lat BETWEEN ? AND ? AND f.lon BETWEEN ? AND ?");
		parametry.addAll(List.of(stred.lat - dlat, stred.lat + dlat, stred.lon - dlon, stred.lon + dlon));
		return dotaz(kde.toString(), parametry, stred, metru);
	}

	/**
	 * Fotky k nálezu keše: z okna kolem dne nálezu a do {@code metru} od keše, seřazené podle času.
	 *
	 * @param dniBezPolohy
	 *            přidat fotky bez polohy pořízené v okně kolem dne nálezu s tolika dny; k nálezu je pak váže jen čas; záporné = bez nich
	 */
	public List<FotkaVKatalogu> kNalezu(final Wgs kes, final LocalDate denNalezu, final int dni, final double metru, final int dniBezPolohy) {
		final List<FotkaVKatalogu> fotky = new ArrayList<>(uBodu(kes, metru, CasoveOkno.kolemDne(denNalezu, dni)));
		if (dniBezPolohy >= 0) {
			final CasoveOkno okno = CasoveOkno.kolemDne(denNalezu, dniBezPolohy);
			fotky.addAll(dotaz("f.cas >= ? AND f.cas < ? AND f.lat IS NULL", List.of(UdajeFotky.sekundy(okno.od()), UdajeFotky.sekundy(okno.doCasu())), null, 0));
			fotky.sort(PORADI);
		}
		return fotky;
	}

	/** Ostatní fotky ve stejné složce se stejným jménem bez přípony (RAW a JPG téže fotky). */
	public List<FotkaVKatalogu> dvojice(final String cesta) {
		final String nativni = new File(cesta).getPath();
		final String kmen = new FotkaVKatalogu(nativni, null, null, null, 0, null).kmen();
		return dotaz("s.cesta = ?", List.of(IndexFotek.slozkaFotky(nativni)), null, 0).stream().filter(f -> !f.cesta().equals(nativni) && f.kmen().equals(kmen)).toList();
	}

	private static final double METRU_NA_STUPEN = 111_320;
	private static final Comparator<FotkaVKatalogu> PORADI = Comparator.comparing(FotkaVKatalogu::porizeno, Comparator.nullsLast(Comparator.naturalOrder()))
			.thenComparing(FotkaVKatalogu::cesta);

	/** @param stred null = bez kontroly vzdálenosti */
	private List<FotkaVKatalogu> dotaz(final String kde, final List<?> parametry, final Wgs stred, final double metru) {
		if (!soubor.isFile()) {
			return List.of();
		}
		final List<FotkaVKatalogu> fotky = new ArrayList<>();
		try (Connection c = IndexFotek.pripoj(soubor)) {
			if (!jeAktualni(c)) {
				return List.of();
			}
			try (PreparedStatement ps = c.prepareStatement(IndexFotek.VYBER + " WHERE " + kde)) {
				for (int i = 0; i < parametry.size(); i++) {
					ps.setObject(i + 1, parametry.get(i));
				}
				try (ResultSet rs = ps.executeQuery()) {
					while (rs.next()) {
						final UdajeFotky u = IndexFotek.udaje(rs);
						if (stred == null || Wgs.vzdalenost(stred, u.poloha()) <= metru) {
							fotky.add(new FotkaVKatalogu(IndexFotek.cesta(rs), u.poloha(), u.casPorizeni(), UdajeFotky.posunOdUtc(u.posun()), u.orientace(), u.nahled()));
						}
					}
				}
			}
		} catch (final SQLException e) {
			log.warn("Index fotek {} nejde přečíst: {}", soubor, e.toString());
			return List.of();
		}
		fotky.sort(PORADI);
		return fotky;
	}

	/** Index, který ještě nepřevedlo načítání fotek, se nečte. */
	private static boolean jeAktualni(final Connection c) throws SQLException {
		try (Statement st = c.createStatement(); ResultSet rs = st.executeQuery("PRAGMA user_version")) {
			return rs.getInt(1) == IndexFotek.VERZE;
		}
	}
}
