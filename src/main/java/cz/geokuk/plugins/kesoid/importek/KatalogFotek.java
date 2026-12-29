package cz.geokuk.plugins.kesoid.importek;

import java.io.File;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.sql.*;
import java.time.*;
import java.util.*;

import cz.geokuk.core.coordinates.Wgs;
import cz.geokuk.plugins.kesoid.mvc.KesoidUmisteniSouboru;
import lombok.extern.slf4j.Slf4j;

/**
 * Dotazy nad indexem fotek: podle času pořízení, místa a k nálezu keše. Najde i fotky bez polohy, které na mapě nejsou. Vidí jen fotky, které už se jednou načetly,
 * a jen ze složek zdrojů fotek. RAW s JPG téhož snímku je jedna fotka jako na mapě, poloha 0, 0 znamená fotku bez polohy. Když index nejde přečíst, vrací
 * prázdný výsledek. Nevolat z EDT, dotaz čte disk.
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
	/** Složky zdrojů fotek; null = všechny fotky indexu. */
	private volatile Slozky slozky;

	/** Složky zdrojů a v nich složky, jejichž fotky se nepočítají. */
	private record Slozky(List<Path> zdroje, List<Path> vynechane) {}

	public KatalogFotek() {
		this(KesoidUmisteniSouboru.INDEX_FOTEK);
	}

	KatalogFotek(final File soubor) {
		this.soubor = soubor;
	}

	/** Složky, ze kterých se načítají fotky: zdroje fotek a složka keší, zapnuté i vypnuté. */
	public static List<File> slozkyFotek(final KesoidUmisteniSouboru umisteni) {
		final List<File> vysledek = new ArrayList<>();
		if (umisteni.getKesDir() != null) {
			vysledek.add(umisteni.getKesDir().getEffectiveFile());
		}
		umisteni.getZdrojeFotek().forEach(z -> vysledek.add(z.koren()));
		vysledek.removeIf(Objects::isNull);
		return vysledek;
	}

	/** Omezí dotazy na fotky z těchto složek a jejich podsložek. */
	public void setSlozky(final Collection<File> slozkyZdroju) {
		setSlozky(slozkyZdroju, List.of());
	}

	/**
	 * Omezí dotazy na fotky z těchto složek a jejich podsložek kromě fotek ve {@code vynechane}; fotka ve vynechané složce se počítá, když leží v užší složce zdroje.
	 */
	public void setSlozky(final Collection<File> slozkyZdroju, final Collection<File> vynechane) {
		slozky = new Slozky(cesty(slozkyZdroju), cesty(vynechane));
	}

	private static List<Path> cesty(final Collection<File> slozky) {
		return slozky.stream().filter(Objects::nonNull).map(KatalogFotek::cesta).filter(Objects::nonNull).toList();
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
	 * Fotky k nálezu keše, seřazené podle času.
	 *
	 * @param okno
	 *            kdy pořízené fotky s polohou do {@code metru} od keše
	 * @param oknoBezPolohy
	 *            kdy pořízené fotky bez polohy; k nálezu je váže jen čas; null = bez nich
	 */
	public List<FotkaVKatalogu> kNalezu(final Wgs kes, final CasoveOkno okno, final double metru, final CasoveOkno oknoBezPolohy) {
		final List<FotkaVKatalogu> fotky = new ArrayList<>(uBodu(kes, metru, okno));
		if (oknoBezPolohy != null) {
			fotky.addAll(dotaz("f.cas >= ? AND f.cas < ? AND (f.lat IS NULL OR f.lat = 0 AND f.lon = 0)", List.of(UdajeFotky.sekundy(oknoBezPolohy.od()), UdajeFotky.sekundy(oknoBezPolohy.doCasu())), null, 0));
			fotky.sort(PORADI);
		}
		return fotky;
	}

	/**
	 * Čas a poloha všech fotek s časem pořízení, seřazené podle času; pro počty fotek u mnoha nálezů bez dotazu na každý. Prázdný, když index nejde přečíst.
	 */
	public VytahFotek vytah() {
		if (!soubor.isFile()) {
			return VytahFotek.PRAZDNY;
		}
		final Slozky zdroje = slozky;
		try (Connection c = IndexFotek.pripoj(soubor)) {
			if (!jeAktualni(c)) {
				return VytahFotek.PRAZDNY;
			}
			final List<Long> casy = new ArrayList<>();
			final List<double[]> polohy = new ArrayList<>();
			final List<String> klice = new ArrayList<>();
			final List<Snimek> snimky = new ArrayList<>();
			final Map<String, List<Snimek>> podleKlice = new HashMap<>();
			final Map<String, Boolean> veZdrojich = new HashMap<>();
			try (Statement st = c.createStatement();
					ResultSet rs = st.executeQuery("SELECT s.cesta, f.jmeno, f.cas, f.lat, f.lon FROM fotka f JOIN slozka s ON s.id = f.slozka")) {
				while (rs.next()) {
					final String slozka = rs.getString(1);
					if (!veZdrojich.computeIfAbsent(slozka, sl -> jeVeZdrojich(sl, zdroje))) {
						continue;
					}
					final String jmeno = rs.getString(2);
					final long cas = rs.getLong(3);
					final Long casNebo = rs.wasNull() ? null : cas;
					final double la = rs.getDouble(4);
					final boolean bezLat = rs.wasNull();
					final double lo = rs.getDouble(5);
					final boolean naMape = !bezLat && !rs.wasNull() && !(la == 0 && lo == 0);
					final String klic = klicSnimku(slozka, jmeno);
					final Snimek snimek = new Snimek(jmeno, casNebo, naMape);
					podleKlice.computeIfAbsent(klic, k -> new ArrayList<>()).add(snimek);
					if (casNebo == null) {
						continue;
					}
					casy.add(cas);
					polohy.add(new double[] { naMape ? la : Double.NaN, lo });
					klice.add(klic);
					snimky.add(snimek);
				}
			}
			final List<Integer> poradi = new ArrayList<>();
			for (int i = 0; i < casy.size(); i++) {
				if (!snimky.get(i).jeDruhouFotkouSnimku(podleKlice.get(klice.get(i)))) {
					poradi.add(i);
				}
			}
			poradi.sort(Comparator.comparing(casy::get));
			final int n = poradi.size();
			final long[] cas = new long[n];
			final double[] lat = new double[n];
			final double[] lon = new double[n];
			for (int k = 0; k < n; k++) {
				final int i = poradi.get(k);
				cas[k] = casy.get(i);
				lat[k] = polohy.get(i)[0];
				lon[k] = polohy.get(i)[1];
			}
			return new VytahFotek(cas, lat, lon);
		} catch (final SQLException e) {
			log.warn("Index fotek {} nejde přečíst: {}", soubor, e.toString());
			return VytahFotek.PRAZDNY;
		}
	}

	/** Složka fotky leží v některé složce zdrojů; bez nastavených zdrojů každá. */
	private static boolean jeVeZdrojich(final String slozka, final Slozky zdroje) {
		if (zdroje == null) {
			return true;
		}
		final Path p = cesta(new File(slozka));
		if (p == null) {
			return false;
		}
		final int zdroj = nejdelsi(p, zdroje.zdroje());
		return zdroj >= 0 && zdroj > nejdelsi(p, zdroje.vynechane());
	}

	/** Počet částí nejdelší složky, ve které cesta leží, -1 když v žádné. */
	private static int nejdelsi(final Path p, final List<Path> slozky) {
		int nejvic = -1;
		for (final Path s : slozky) {
			if (p.startsWith(s)) {
				nejvic = Math.max(nejvic, s.getNameCount());
			}
		}
		return nejvic;
	}

	/** Null u neplatné cesty (ručně upravené nastavení); taková složka žádné fotky nemá. */
	private static Path cesta(final File f) {
		try {
			return f.toPath();
		} catch (final InvalidPathException e) {
			return null;
		}
	}

	/** Klíč snímku pro párování RAW s JPG: složka a jméno bez přípony, malými písmeny jako na mapě. */
	private static String klicSnimku(final String slozka, final String jmeno) {
		final int tecka = jmeno.lastIndexOf('.');
		return (slozka + File.separator + (tecka > 0 ? jmeno.substring(0, tecka) : jmeno)).toLowerCase(Locale.ROOT);
	}

	/**
	 * Fotka v indexu pro párování RAW s JPG.
	 *
	 * @param cas
	 *            null = bez času pořízení
	 * @param naMape
	 *            má polohu, takže je na mapě
	 */
	private record Snimek(String jmeno, Long cas, boolean naMape) {

		/**
		 * RAW a JPG téhož snímku jsou jedna fotka jako na mapě: JPG, když má polohu, jinak RAW. Vrátí true pro tu druhou, která se nepočítá. Fotka s časem
		 * ustoupí jen fotce se stejným časem, jinak by k nálezu nepatřila ani jedna.
		 *
		 * @param stejneJmeno
		 *            fotky ve stejné složce se stejným jménem bez přípony, i tato
		 */
		boolean jeDruhouFotkouSnimku(final List<Snimek> stejneJmeno) {
			final boolean raw = DvojiceRawJpg.jeRaw(jmeno);
			if (!raw && !DvojiceRawJpg.jeJpg(jmeno) || stejneJmeno == null) {
				return false;
			}
			return stejneJmeno.stream().anyMatch(jina -> jina != this && (raw ? DvojiceRawJpg.jeJpg(jina.jmeno) && (jina.naMape || !naMape)
					: DvojiceRawJpg.jeRaw(jina.jmeno) && !naMape && jina.naMape) && (cas == null || cas.equals(jina.cas)));
		}
	}

	/** Čas pořízení (sekundy místního času jako v indexu) a poloha fotek seřazených podle času; bez polohy má {@code lat} NaN. */
	public record VytahFotek(long[] cas, double[] lat, double[] lon) {

		public static final VytahFotek PRAZDNY = new VytahFotek(new long[0], new double[0], new double[0]);

		public int velikost() {
			return cas.length;
		}

		/** Počet fotek k nálezu, se stejným výsledkem jako {@link KatalogFotek#kNalezu}. */
		public int pocetKNalezu(final Wgs kes, final CasoveOkno okno, final double metru, final CasoveOkno oknoBezPolohy) {
			int pocet = 0;
			final long od = UdajeFotky.sekundy(okno.od());
			final long doCasu = UdajeFotky.sekundy(okno.doCasu());
			for (int i = prvniOd(od); i < cas.length && cas[i] < doCasu; i++) {
				if (!Double.isNaN(lat[i]) && Wgs.vzdalenost(kes, new Wgs(lat[i], lon[i])) <= metru) {
					pocet++;
				}
			}
			if (oknoBezPolohy != null) {
				final long odB = UdajeFotky.sekundy(oknoBezPolohy.od());
				final long doB = UdajeFotky.sekundy(oknoBezPolohy.doCasu());
				for (int i = prvniOd(odB); i < cas.length && cas[i] < doB; i++) {
					if (Double.isNaN(lat[i])) {
						pocet++;
					}
				}
			}
			return pocet;
		}

		/** Index první fotky s časem aspoň {@code od}. */
		private int prvniOd(final long od) {
			int dole = 0;
			int nahore = cas.length;
			while (dole < nahore) {
				final int stred = (dole + nahore) >>> 1;
				if (cas[stred] < od) {
					dole = stred + 1;
				} else {
					nahore = stred;
				}
			}
			return dole;
		}
	}

	/** Ostatní fotky ve stejné složce se stejným jménem bez přípony (RAW a JPG téže fotky). */
	public List<FotkaVKatalogu> dvojice(final String cesta) {
		final String nativni = new File(cesta).getPath();
		final String kmen = new FotkaVKatalogu(nativni, null, null, null, 0, null).kmen();
		return dotaz("s.cesta = ?", List.of(IndexFotek.slozkaFotky(nativni)), null, 0, false).stream().filter(f -> !f.cesta().equals(nativni) && f.kmen().equals(kmen)).toList();
	}

	private static final double METRU_NA_STUPEN = 111_320;
	private static final Comparator<FotkaVKatalogu> PORADI = Comparator.comparing(FotkaVKatalogu::porizeno, Comparator.nullsLast(Comparator.naturalOrder()))
			.thenComparing(FotkaVKatalogu::cesta);

	private List<FotkaVKatalogu> dotaz(final String kde, final List<?> parametry, final Wgs stred, final double metru) {
		return dotaz(kde, parametry, stred, metru, true);
	}

	/**
	 * @param stred
	 *            null = bez kontroly vzdálenosti
	 * @param snimkyJednou
	 *            RAW s JPG téhož snímku jen jako JPG
	 */
	private List<FotkaVKatalogu> dotaz(final String kde, final List<?> parametry, final Wgs stred, final double metru, final boolean snimkyJednou) {
		if (!soubor.isFile()) {
			return List.of();
		}
		final Slozky zdroje = slozky;
		final List<FotkaVKatalogu> fotky = new ArrayList<>();
		try (Connection c = IndexFotek.pripoj(soubor)) {
			if (!jeAktualni(c)) {
				return List.of();
			}
			final Map<String, Boolean> veZdrojich = new HashMap<>();
			try (PreparedStatement ps = c.prepareStatement(IndexFotek.VYBER + " WHERE " + kde)) {
				for (int i = 0; i < parametry.size(); i++) {
					ps.setObject(i + 1, parametry.get(i));
				}
				try (ResultSet rs = ps.executeQuery()) {
					while (rs.next()) {
						if (!veZdrojich.computeIfAbsent(rs.getString(1), sl -> jeVeZdrojich(sl, zdroje))) {
							continue;
						}
						final UdajeFotky u = IndexFotek.udaje(rs);
						final Wgs poloha = u.poloha() == null || u.poloha().lat == 0 && u.poloha().lon == 0 ? null : u.poloha();
						if (stred == null || poloha != null && Wgs.vzdalenost(stred, poloha) <= metru) {
							fotky.add(new FotkaVKatalogu(IndexFotek.cesta(rs), poloha, u.casPorizeni(), UdajeFotky.posunOdUtc(u.posun()), u.orientace(), u.nahled()));
						}
					}
				}
			}
			if (snimkyJednou) {
				jenJednouZeSnimku(c, fotky);
			}
		} catch (final SQLException e) {
			log.warn("Index fotek {} nejde přečíst: {}", soubor, e.toString());
			return List.of();
		}
		fotky.sort(PORADI);
		return fotky;
	}

	/** Z RAW a JPG téhož snímku nechá jen fotku, která je na mapě. */
	private static void jenJednouZeSnimku(final Connection c, final List<FotkaVKatalogu> fotky) throws SQLException {
		final Map<String, List<Snimek>> podleKlice = new HashMap<>();
		final Map<String, Snimek> snimky = new HashMap<>();
		try (PreparedStatement ps = c.prepareStatement("SELECT f.jmeno, f.cas, f.lat IS NOT NULL AND f.lon IS NOT NULL AND NOT (f.lat = 0 AND f.lon = 0) FROM fotka f JOIN slozka s ON s.id = f.slozka WHERE s.cesta = ?")) {
			for (final FotkaVKatalogu f : fotky) {
				final String slozka = IndexFotek.slozkaFotky(f.cesta());
				final String jmeno = new File(f.cesta()).getName();
				if ((DvojiceRawJpg.jeRaw(jmeno) || DvojiceRawJpg.jeJpg(jmeno)) && !snimky.containsKey(slozka)) {
					snimky.put(slozka, null);
					ps.setString(1, slozka);
					try (ResultSet rs = ps.executeQuery()) {
						while (rs.next()) {
							final String j = rs.getString(1);
							final long cas = rs.getLong(2);
							final Snimek snimek = new Snimek(j, rs.wasNull() ? null : cas, rs.getBoolean(3));
							podleKlice.computeIfAbsent(klicSnimku(slozka, j), k -> new ArrayList<>()).add(snimek);
							snimky.put(slozka + File.separator + j, snimek);
						}
					}
				}
			}
		}
		fotky.removeIf(f -> {
			final String slozka = IndexFotek.slozkaFotky(f.cesta());
			final String jmeno = new File(f.cesta()).getName();
			final Snimek snimek = snimky.get(slozka + File.separator + jmeno);
			return snimek != null && snimek.jeDruhouFotkouSnimku(podleKlice.get(klicSnimku(slozka, jmeno)));
		});
	}

	/** Index, který ještě nepřevedlo načítání fotek, se nečte. */
	private static boolean jeAktualni(final Connection c) throws SQLException {
		try (Statement st = c.createStatement(); ResultSet rs = st.executeQuery("PRAGMA user_version")) {
			return rs.getInt(1) == IndexFotek.VERZE;
		}
	}
}
