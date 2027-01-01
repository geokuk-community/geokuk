package cz.geokuk.plugins.kesoid.importek;

import static com.google.common.truth.Truth.assertThat;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.sql.*;
import java.util.*;
import java.util.concurrent.CompletableFuture;

import org.junit.*;
import org.junit.rules.TemporaryFolder;

import cz.geokuk.core.coordinates.Wgs;
import cz.geokuk.framework.ProgressModel;
import cz.geokuk.plugins.kesoid.sestaveni.Zdroj;

/** Nezměněná fotka se bere z indexu, změněná se čte znovu a nepoužitelný index čtení nezastaví. */
public class IndexFotekTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private File soubor;
	private File fotka;
	private ProgressModel progress;

	@Before
	public void setUp() throws Exception {
		progress = new ProgressModel();
		progress.inject(udalost -> {});
		soubor = new File(tmp.getRoot(), "cache/fotky.sqlite");
		fotka = tmp.newFile("a.nef");
		Files.write(fotka.toPath(), VzorkyFotek.tiff(100));
	}

	@Test
	public void nezmenenaFotkaSePoRestartuNecte() throws Exception {
		assertThat(nacti()).hasSize(1);
		prepisBezeZmenyCasuAVelikosti();
		final List<Fotka> znovu = nacti();
		assertThat(znovu).hasSize(1);
		Assert.assertEquals(VzorkyFotek.LAT, znovu.get(0).bod().wgs().lat, 1e-6);
		Assert.assertEquals(VzorkyFotek.LON, znovu.get(0).bod().wgs().lon, 1e-6);
	}

	@Test
	public void zmenenaFotkaSeCteZnovu() throws Exception {
		assertThat(nacti()).hasSize(1);
		prepisBezeZmenyCasuAVelikosti();
		assertThat(fotka.setLastModified(fotka.lastModified() + 10_000)).isTrue();
		// Přepsaná fotka je v neznámém formátu; výjimka ukazuje, že se četla ze souboru.
		org.junit.Assert.assertThrows(NacitacImageMetadata.NeznamyFormat.class, this::nacti);
	}

	@Test
	public void uklidSmazeJenZmizeleFotkyMimoNedostupneSlozky() throws Exception {
		final File nalezena = new File(tmp.getRoot(), "nalezena.jpg");
		final File zmizela = new File(tmp.getRoot(), "stare/a.jpg");
		final File odpojeny = new File(tmp.getRoot(), "disk");
		final File naOdpojenem = new File(odpojeny, "2026/b.jpg");
		final IndexFotek index = new IndexFotek(soubor);
		for (final File f : List.of(nalezena, fotka, zmizela, naOdpojenem)) {
			index.uloz(new IndexFotek.Klic(f.getPath(), 1, 2), UdajeFotky.ZADNE);
		}

		index.uklid(List.of(nalezena), Set.of(odpojeny));

		assertThat(index.najdi(new IndexFotek.Klic(zmizela.getPath(), 1, 2))).isNull();
		for (final File f : List.of(nalezena, fotka, naOdpojenem)) {
			assertThat(index.najdi(new IndexFotek.Klic(f.getPath(), 1, 2))).isEqualTo(UdajeFotky.ZADNE);
		}
		index.zavri();
	}

	@Test
	public void uklidBezFotekIndexNezalozi() {
		new IndexFotek(soubor).uklid(List.of(), Set.of());
		assertThat(soubor.exists()).isFalse();
	}

	@Test
	public void ulozenyZaznamMaVsechnyUdajeIFotkaBezPolohy() {
		final IndexFotek.Klic sPolohou = new IndexFotek.Klic("a", 1, 2);
		final IndexFotek.Klic bez = new IndexFotek.Klic("b", 1, 2);
		final IndexFotek index = new IndexFotek(soubor);
		index.uloz(sPolohou, new UdajeFotky(new Wgs(49.5, 16.25), "2026:06:01 10:20:30", "+02:00", 6));
		index.uloz(bez, UdajeFotky.ZADNE);
		index.zavri();

		final UdajeFotky udaje = index.najdi(sPolohou);
		assertThat(udaje.poloha().lat).isEqualTo(49.5);
		assertThat(udaje.poloha().lon).isEqualTo(16.25);
		assertThat(udaje.porizeno()).isEqualTo("2026:06:01 10:20:30");
		assertThat(udaje.posun()).isEqualTo("+02:00");
		assertThat(udaje.orientace()).isEqualTo(6);
		assertThat(index.najdi(bez)).isEqualTo(UdajeFotky.ZADNE);
		assertThat(index.najdi(new IndexFotek.Klic("a", 1, 3))).isNull();
		index.zavri();
	}

	@Test
	public void poZavreniJeSouborVolny() throws Exception {
		final IndexFotek index = new IndexFotek(soubor);
		index.uloz(new IndexFotek.Klic("a", 1, 2), UdajeFotky.ZADNE);
		index.zavri();
		final File otevrene = new File("/proc/self/fd");
		if (otevrene.isDirectory()) {
			for (final File f : otevrene.listFiles()) {
				assertThat(f.getCanonicalPath()).isNotEqualTo(soubor.getCanonicalPath());
			}
		}
		Files.delete(soubor.toPath());
	}

	/** Při pádu programu uprostřed velké složky se neztratí všechno. */
	@Test
	public void plnaDavkaSeZapiseHned() throws Exception {
		final IndexFotek index = new IndexFotek(soubor);
		for (int i = 0; i < IndexFotek.DAVKA + 1; i++) {
			index.uloz(new IndexFotek.Klic("f" + i, 1, 2), UdajeFotky.ZADNE);
		}
		try (Connection c = DriverManager.getConnection("jdbc:sqlite:" + soubor); Statement st = c.createStatement(); ResultSet rs = st.executeQuery("SELECT count(*) FROM fotka")) {
			assertThat(rs.getInt(1)).isAtLeast(IndexFotek.DAVKA);
		}
		index.zavri();
	}

	@Test
	public void poskozenyIndexSeZaloziZnovu() throws Exception {
		assertThat(soubor.getParentFile().mkdirs()).isTrue();
		Files.write(soubor.toPath(), "tohle není databáze, jen dlouhý text ".repeat(50).getBytes(StandardCharsets.UTF_8));
		assertThat(nacti()).hasSize(1);
		assertThat(nacti()).hasSize(1);
		prepisBezeZmenyCasuAVelikosti();
		assertThat(nacti()).hasSize(1);
	}

	@Test
	public void indexJineVerzeSeZahodi() throws Exception {
		nacti();
		try (Connection c = DriverManager.getConnection("jdbc:sqlite:" + soubor); Statement st = c.createStatement()) {
			st.executeUpdate("PRAGMA user_version = " + (IndexFotek.VERZE + 1));
		}
		prepisBezeZmenyCasuAVelikosti();
		org.junit.Assert.assertThrows(NacitacImageMetadata.NeznamyFormat.class, this::nacti);
	}

	/** Index starší verze (6.6.0-beta.1 až beta.3) se zahodí a fotky se přečtou znovu; nic nespadne. */
	@Test
	public void indexStarsiVerzeSeZahodiAFotkySePrectouZnovu() throws Exception {
		assertThat(soubor.getParentFile().mkdirs()).isTrue();
		try (Connection c = DriverManager.getConnection("jdbc:sqlite:" + soubor); Statement st = c.createStatement()) {
			st.executeUpdate("CREATE TABLE fotka (cesta TEXT PRIMARY KEY, zmena INTEGER NOT NULL, velikost INTEGER NOT NULL,"
					+ " lat REAL, lon REAL, porizeno TEXT, posun TEXT, orientace INTEGER NOT NULL) WITHOUT ROWID");
			st.executeUpdate("PRAGMA user_version = 1");
			try (PreparedStatement ps = c.prepareStatement("INSERT INTO fotka VALUES (?, ?, ?, 10.0, 10.0, '2020:01:01 00:00:00', '+02:00', 6)")) {
				ps.setString(1, fotka.getPath());
				ps.setLong(2, fotka.lastModified());
				ps.setLong(3, fotka.length());
				ps.executeUpdate();
			}
		}
		assertThat(nacti().get(0).bod().wgs().lat).isNotEqualTo(10.0);

		nacti();
		try (Connection c = DriverManager.getConnection("jdbc:sqlite:" + soubor); Statement st = c.createStatement()) {
			st.executeUpdate("PRAGMA user_version = 2");
			st.executeUpdate("UPDATE fotka SET lat = 10.0, lon = 10.0");
		}
		final List<Fotka> fotky = nacti();
		assertThat(fotky).hasSize(1);
		assertThat(fotky.get(0).bod().wgs().lat).isNotEqualTo(10.0);
		try (Connection c = DriverManager.getConnection("jdbc:sqlite:" + soubor); Statement st = c.createStatement(); ResultSet rs = st.executeQuery("PRAGMA user_version")) {
			assertThat(rs.getInt(1)).isEqualTo(IndexFotek.VERZE);
		}
	}

	/** Úklid za běhu smaže jen fotku, která z disku opravdu zmizela; fotka, která je jen mimo seznam, a fotka v nedostupné složce zůstanou. */
	@Test
	public void uklidZaBehuMazeJenZmizele() throws Exception {
		final File smazana = tmp.newFile("b.nef");
		final File odpojena = new File(tmp.newFolder("sit"), "c.nef");
		final IndexFotek index = new IndexFotek(soubor);
		for (final File f : List.of(fotka, smazana, odpojena)) {
			index.uloz(new IndexFotek.Klic(f.getPath(), 1, 2), UdajeFotky.ZADNE);
		}
		index.zavri();
		final Set<File> nedostupne = Set.of(odpojena.getParentFile());
		index.uklid(List.of(fotka, smazana, odpojena), nedostupne);
		index.zavri();

		Files.delete(smazana.toPath());
		index.uklid(List.of(), nedostupne);
		index.zavri();

		assertThat(index.najdi(new IndexFotek.Klic(fotka.getPath(), 1, 2))).isNotNull();
		assertThat(index.najdi(new IndexFotek.Klic(odpojena.getPath(), 1, 2))).isNotNull();
		assertThat(index.najdi(new IndexFotek.Klic(smazana.getPath(), 1, 2))).isNull();
		index.zavri();
	}

	/**
	 * Fotka nalezená pod cestou s jinou velikostí písmen je tam, kde systém souborů velikost nerozlišuje (Windows), táž a starý záznam se smaže; jinde jsou to dvě
	 * fotky. Stará cesta je v nedostupné složce, ať o smazání nerozhodne disk.
	 */
	@Test
	public void cestaSJinymiPismenyVeWindowsNahradiStarou() throws Exception {
		for (final boolean windows : new boolean[] { true, false }) {
			for (final boolean poprve : new boolean[] { true, false }) {
				final File s = new File(tmp.getRoot(), "index-" + windows + poprve + ".sqlite");
				final IndexFotek index = new IndexFotek(s);
				index.velikostPismenNerozlisuje = windows;
				final File stara = new File("/x/Fotky/a.jpg");
				final File nova = new File("/x/FOTKY/a.jpg");
				index.uloz(new IndexFotek.Klic(stara.getPath(), 1, 2), UdajeFotky.ZADNE);
				index.zavri();
				final Set<File> nedostupne = Set.of(new File("/x/Fotky"));
				if (!poprve) {
					index.uklid(List.of(stara), nedostupne);
					index.zavri();
				}
				index.uloz(new IndexFotek.Klic(nova.getPath(), 1, 2), UdajeFotky.ZADNE);
				index.zavri();

				index.uklid(List.of(nova), nedostupne);
				index.zavri();

				assertThat(index.najdi(new IndexFotek.Klic(nova.getPath(), 1, 2))).isNotNull();
				assertThat(index.najdi(new IndexFotek.Klic(stara.getPath(), 1, 2)) == null).isEqualTo(windows);
				index.zavri();
			}
		}
	}

	/** Klíč ze skenu stačí, čas a velikost se ze souboru znovu nezjišťují. */
	@Test
	public void klicZeSkenuSePouzije() throws Exception {
		final IndexFotek.Klic zeSkenu = new IndexFotek.Klic(fotka.getPath(), 1, 2);
		final IndexFotek index = new IndexFotek(soubor);
		index.uloz(zeSkenu, new UdajeFotky(new Wgs(49.5, 16.25), null, null, 0));
		index.zavri();
		final NacitacImageMetadata nacitac = new NacitacImageMetadata(index);

		nacitac.setKlicZeSkenu(f -> zeSkenu);

		assertThat(nacitac.jeVIndexu(fotka)).isTrue();
		nacitac.setKlicZeSkenu(f -> null);
		assertThat(nacitac.jeVIndexu(fotka)).isFalse();
		nacitac.poNacteni();
	}

	/** Když se klíč ze skenu liší od času a velikosti souboru (jiná přesnost času), rozhodne soubor a fotka se nečte znovu. */
	@Test
	public void jinyKlicZeSkenuNevadi() throws Exception {
		final IndexFotek index = new IndexFotek(soubor);
		index.uloz(IndexFotek.Klic.z(fotka), UdajeFotky.ZADNE);
		index.zavri();
		final NacitacImageMetadata nacitac = new NacitacImageMetadata(index);

		nacitac.setKlicZeSkenu(f -> new IndexFotek.Klic(f.getPath(), f.lastModified() + 1, f.length()));

		assertThat(nacitac.jeVIndexu(fotka)).isTrue();
		nacitac.poNacteni();
	}

	/** Složku indexu nejde založit, na jejím místě je soubor. */
	@Test
	public void bezIndexuSeFotkyCtouPrimo() throws Exception {
		assertThat(soubor.getParentFile().createNewFile()).isTrue();
		assertThat(nacti()).hasSize(1);
	}

	/** Po konci načítání se index zkusí znovu. */
	@Test
	public void indexSePouzijeAzJdeZalozit() throws Exception {
		final IndexFotek.Klic klic = new IndexFotek.Klic("a", 1, 2);
		final IndexFotek index = new IndexFotek(soubor);
		assertThat(soubor.getParentFile().createNewFile()).isTrue();
		index.uloz(klic, UdajeFotky.ZADNE);
		index.zavri();
		Files.delete(soubor.getParentFile().toPath());
		index.uloz(klic, UdajeFotky.ZADNE);
		assertThat(index.najdi(klic)).isEqualTo(UdajeFotky.ZADNE);
		index.zavri();
	}

	/** Obsah bez polohy, podle času a velikosti ale stejný soubor: pozná se, jestli se četl. */
	private void prepisBezeZmenyCasuAVelikosti() throws Exception {
		final long zmena = fotka.lastModified();
		Files.write(fotka.toPath(), new byte[(int) fotka.length()]);
		assertThat(fotka.setLastModified(zmena)).isTrue();
	}

	/** Jedno načtení s novým načítačem, jako po restartu programu. */
	private List<Fotka> nacti() throws Exception {
		final List<Fotka> fotky = new ArrayList<>();
		final IImportBuilder vstup = new IImportBuilder() {
			@Override
			public void pridej(final Zaznam zaznam) {
				fotky.add((Fotka) zaznam);
			}

			@Override
			public Zdroj zdroj() {
				return new Zdroj(fotka);
			}

			@Override
			public String vygenerujJmeno() {
				throw new AssertionError("fotka má jméno vždy");
			}

			@Override
			public void init() {}

			@Override
			public void done() {}
		};
		final NacitacImageMetadata nacitac = new NacitacImageMetadata(new IndexFotek(soubor));
		nacitac.nacti(fotka, vstup, new CompletableFuture<Void>(), progress);
		nacitac.poNacteni();
		return fotky;
	}
}
