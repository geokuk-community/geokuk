package cz.geokuk.plugins.kesoid.importek;

import static com.google.common.truth.Truth.assertThat;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.sql.*;
import java.time.*;
import java.util.List;

import org.junit.*;
import org.junit.rules.TemporaryFolder;

import cz.geokuk.core.coordinates.Wgs;
import cz.geokuk.plugins.kesoid.importek.KatalogFotek.CasoveOkno;
import cz.geokuk.plugins.kesoid.importek.KatalogFotek.FotkaVKatalogu;

/** Dotazy nad indexem fotek podle času, místa a k nálezu. */
public class KatalogFotekTest {

	private static final Wgs KES = new Wgs(49.5, 16.25);
	/** Asi 220 m severně od keše. */
	private static final Wgs BLIZKO = new Wgs(49.502, 16.25);
	/** Asi 5,5 km severně od keše. */
	private static final Wgs DALEKO = new Wgs(49.55, 16.25);

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private File soubor;
	private IndexFotek index;
	private KatalogFotek katalog;

	@Before
	public void setUp() {
		soubor = new File(tmp.getRoot(), "cache/fotky.sqlite");
		index = new IndexFotek(soubor);
		katalog = new KatalogFotek(soubor);
	}

	@Test
	public void vCaseVraciFotkyOkna() {
		uloz("/f/a.jpg", KES, "2026:06:01 10:00:00", null);
		uloz("/f/b.jpg", null, "2026:06:01 23:59:59", null);
		uloz("/f/c.jpg", KES, "2026:06:02 00:00:00", null);
		uloz("/f/d.jpg", KES, null, null);

		final List<FotkaVKatalogu> fotky = katalog.vCase(new CasoveOkno(LocalDateTime.of(2026, 6, 1, 0, 0), LocalDateTime.of(2026, 6, 2, 0, 0)));

		assertThat(cesty(fotky)).containsExactly("/f/a.jpg", "/f/b.jpg").inOrder();
		assertThat(fotky.get(1).poloha()).isNull();
	}

	@Test
	public void uBoduHledaVeVzdalenostiAVOkne() {
		uloz("/f/blizko-ten-den.jpg", BLIZKO, "2026:06:01 10:00:00", null);
		uloz("/f/blizko-jindy.jpg", BLIZKO, "2025:06:01 10:00:00", null);
		uloz("/f/daleko.jpg", DALEKO, "2026:06:01 10:00:00", null);

		assertThat(cesty(katalog.uBodu(KES, 300, null))).containsExactly("/f/blizko-jindy.jpg", "/f/blizko-ten-den.jpg").inOrder();
		assertThat(cesty(katalog.uBodu(KES, 300, CasoveOkno.kolemCasu(LocalDateTime.of(2026, 6, 1, 11, 0), Duration.ofHours(1))))).containsExactly("/f/blizko-ten-den.jpg");
		assertThat(cesty(katalog.uBodu(KES, 300, CasoveOkno.kolemCasu(LocalDateTime.of(2026, 6, 1, 11, 0), Duration.ofMinutes(59))))).isEmpty();
		assertThat(cesty(katalog.uBodu(KES, 10_000, null))).hasSize(3);
	}

	@Test
	public void kNalezuBereDenSPresahemPresPulnoc() {
		uloz("/f/den.jpg", BLIZKO, "2026:06:01 08:00:00", null);
		uloz("/f/po-pulnoci.jpg", BLIZKO, "2026:06:02 02:30:00", null);
		uloz("/f/rano.jpg", BLIZKO, "2026:06:02 03:30:00", null);
		uloz("/f/den-predtim.jpg", BLIZKO, "2026:05:31 23:00:00", null);
		uloz("/f/bez-polohy.jpg", null, "2026:06:01 09:00:00", null);
		uloz("/f/daleko.jpg", DALEKO, "2026:06:01 09:00:00", null);

		assertThat(cesty(kNalezu(LocalDate.of(2026, 6, 1), 0, 300, -1))).containsExactly("/f/den.jpg", "/f/po-pulnoci.jpg").inOrder();
		assertThat(cesty(kNalezu(LocalDate.of(2026, 6, 1), 0, 300, 0))).containsExactly("/f/den.jpg", "/f/bez-polohy.jpg", "/f/po-pulnoci.jpg").inOrder();
		assertThat(cesty(kNalezu(LocalDate.of(2026, 6, 2), 1, 300, 0))).containsExactly("/f/den.jpg", "/f/po-pulnoci.jpg", "/f/rano.jpg").inOrder();
		assertThat(cesty(kNalezu(LocalDate.of(2026, 6, 1), 1, 300, -1))).containsExactly("/f/den-predtim.jpg", "/f/den.jpg", "/f/po-pulnoci.jpg",
				"/f/rano.jpg").inOrder();
	}

	/** Kolem času nálezu: fotky s polohou i bez ní jen v intervalu, včetně jeho hranic. */
	@Test
	public void kNalezuKolemCasu() {
		uloz("/f/pred.jpg", BLIZKO, "2026:06:01 15:59:59", null);
		uloz("/f/od.jpg", BLIZKO, "2026:06:01 16:00:00", null);
		uloz("/f/bez-polohy.jpg", null, "2026:06:01 18:00:00", null);
		uloz("/f/do.jpg", BLIZKO, "2026:06:01 20:00:00", null);
		uloz("/f/po.jpg", null, "2026:06:01 20:00:01", null);
		final CasoveOkno okno = CasoveOkno.kolemCasu(LocalDateTime.of(2026, 6, 1, 18, 0), Duration.ofHours(2));

		assertThat(cesty(katalog.kNalezu(KES, okno, 300, okno))).containsExactly("/f/od.jpg", "/f/bez-polohy.jpg", "/f/do.jpg").inOrder();
		assertThat(katalog.vytah().pocetKNalezu(KES, okno, 300, okno)).isEqualTo(3);
	}

	/** Výtah indexu v paměti spočítá k nálezu stejně fotek jako dotaz. */
	@Test
	public void vytahPocitaJakoDotaz() {
		uloz("/f/den.jpg", BLIZKO, "2026:06:01 08:00:00", null);
		uloz("/f/po-pulnoci.jpg", BLIZKO, "2026:06:02 02:30:00", null);
		uloz("/f/rano.jpg", BLIZKO, "2026:06:02 03:30:00", null);
		uloz("/f/den-predtim.jpg", BLIZKO, "2026:05:31 23:00:00", null);
		uloz("/f/bez-polohy.jpg", null, "2026:06:01 09:00:00", null);
		uloz("/f/bez-casu.jpg", BLIZKO, null, null);
		uloz("/f/daleko.jpg", DALEKO, "2026:06:01 09:00:00", null);
		// Přesně na konci okna dne 1. 6. (tam už nepatří) a na hranicích okna ±2 h kolem 18:00.
		uloz("/f/konec-dne.jpg", BLIZKO, "2026:06:02 03:00:00", null);
		uloz("/f/konec-dne-bez-polohy.jpg", null, "2026:06:02 03:00:00", null);
		uloz("/f/od.jpg", BLIZKO, "2026:06:01 16:00:00", null);
		uloz("/f/do.jpg", null, "2026:06:01 20:00:00", null);
		uloz("/f/za.jpg", BLIZKO, "2026:06:01 20:00:01", null);
		final KatalogFotek.VytahFotek vytah = katalog.vytah();

		assertThat(vytah.velikost()).isEqualTo(11);
		final CasoveOkno prvni = CasoveOkno.kolemDne(LocalDate.of(2026, 6, 1), 0);
		assertThat(vytah.pocetKNalezu(KES, prvni, 300, prvni)).isEqualTo(katalog.kNalezu(KES, prvni, 300, prvni).size());
		final CasoveOkno kolem = CasoveOkno.kolemCasu(LocalDate.of(2026, 6, 1).atTime(18, 0), Duration.ofHours(2));
		assertThat(vytah.pocetKNalezu(KES, kolem, 300, kolem)).isEqualTo(2);
		assertThat(katalog.kNalezu(KES, kolem, 300, kolem)).hasSize(2);
		for (final LocalDate den : List.of(LocalDate.of(2026, 5, 31), LocalDate.of(2026, 6, 1), LocalDate.of(2026, 6, 2))) {
			for (final int dni : new int[] { 0, 1 }) {
				for (final double metru : new double[] { 300, 10_000 }) {
					final CasoveOkno okno = CasoveOkno.kolemDne(den, dni);
					assertThat(vytah.pocetKNalezu(KES, okno, metru, null)).isEqualTo(katalog.kNalezu(KES, okno, metru, null).size());
					final CasoveOkno bez = CasoveOkno.kolemDne(den, 0);
					assertThat(vytah.pocetKNalezu(KES, okno, metru, bez)).isEqualTo(katalog.kNalezu(KES, okno, metru, bez).size());
				}
			}
		}
	}

	/** Neplatný čas pořízení v indexu je jako chybějící: fotka se jen nepočítá k žádnému nálezu, načtení nespadne. */
	@Test
	public void neplatnyCasVIndexuNicNeshodi() {
		uloz("/f/den.jpg", BLIZKO, "2026:06:01 08:00:00", null);
		uloz("/f/mesic.jpg", BLIZKO, "2026:13:01 08:00:00", null);
		uloz("/f/hodina.jpg", null, "2026:06:01 25:00:00", null);
		uloz("/f/text.jpg", BLIZKO, "nevím kdy", null);
		final CasoveOkno den = CasoveOkno.kolemDne(LocalDate.of(2026, 6, 1), 1);
		assertThat(katalog.kNalezu(KES, den, 300, den)).hasSize(1);
		assertThat(katalog.vytah().pocetKNalezu(KES, den, 300, den)).isEqualTo(1);
	}

	/** Fotky ze složky, která už není mezi zdroji, se k nálezu nepočítají; podsložky zdroje ano, složka s podobným jménem ne. */
	@Test
	public void jenFotkyZeSlozekZdroju() {
		uloz("/stara/a.jpg", BLIZKO, "2026:06:01 10:00:00", null);
		uloz("/nova/a.jpg", BLIZKO, "2026:06:01 10:00:00", null);
		uloz("/nova/pod/b.jpg", null, "2026:06:01 11:00:00", null);
		uloz("/novak/c.jpg", BLIZKO, "2026:06:01 12:00:00", null);
		final CasoveOkno den = CasoveOkno.kolemDne(LocalDate.of(2026, 6, 1), 0);
		assertThat(katalog.kNalezu(KES, den, 300, den)).hasSize(4);

		katalog.setSlozky(List.of(new File("/nova")));

		assertThat(cesty(katalog.kNalezu(KES, den, 300, den))).containsExactly("/nova/a.jpg", "/nova/pod/b.jpg").inOrder();
		assertThat(katalog.vytah().pocetKNalezu(KES, den, 300, den)).isEqualTo(2);
		assertThat(cesty(katalog.vCase(den))).containsExactly("/nova/a.jpg", "/nova/pod/b.jpg").inOrder();
	}

	/** Fotky vynechané složky (zdroj, který se teprve čte) se nepočítají; fotky v užší složce jiného zdroje uvnitř ní ano. */
	@Test
	public void vynechanaSlozkaKromeUzsihoZdroje() {
		uloz("/f/a.jpg", BLIZKO, "2026:06:01 10:00:00", null);
		uloz("/f/mobil/b.jpg", BLIZKO, "2026:06:01 11:00:00", null);
		uloz("/g/c.jpg", null, "2026:06:01 12:00:00", null);
		final CasoveOkno den = CasoveOkno.kolemDne(LocalDate.of(2026, 6, 1), 0);

		katalog.setSlozky(List.of(new File("/f"), new File("/f/mobil"), new File("/g")), List.of(new File("/f")));

		assertThat(cesty(katalog.kNalezu(KES, den, 300, den))).containsExactly("/f/mobil/b.jpg", "/g/c.jpg").inOrder();
		assertThat(katalog.vytah().pocetKNalezu(KES, den, 300, den)).isEqualTo(2);

		katalog.setSlozky(List.of(new File("/f"), new File("/f/mobil"), new File("/g")), List.of(new File("/f/mobil")));

		assertThat(cesty(katalog.kNalezu(KES, den, 300, den))).containsExactly("/f/a.jpg", "/g/c.jpg").inOrder();
		assertThat(katalog.vytah().pocetKNalezu(KES, den, 300, den)).isEqualTo(2);
	}

	/** RAW s JPG téhož snímku je jedna fotka jako na mapě (JPG, bez polohy JPG RAW); RAW s jiným časem nebo bez JPG je fotka sama. */
	@Test
	public void rawSJpgTehozSnimkuJednou() {
		uloz("/f/IMG_1.jpg", BLIZKO, "2026:06:01 10:00:00", null);
		uloz("/f/img_1.CR2", BLIZKO, "2026:06:01 10:00:00", null);
		uloz("/f/IMG_2.jpg", BLIZKO, "2026:06:01 10:05:00", null);
		uloz("/f/IMG_2.dng", BLIZKO, null, null);
		uloz("/f/IMG_3.jpg", BLIZKO, "2026:06:01 10:10:00", null);
		uloz("/f/IMG_3.nef", BLIZKO, "2026:06:01 11:10:00", null);
		uloz("/f/IMG_4.arw", BLIZKO, "2026:06:01 10:20:00", null);
		uloz("/g/IMG_1.cr2", BLIZKO, "2026:06:01 10:00:00", null);
		uloz("/f/IMG_5.jpg", null, "2026:06:01 10:30:00", null);
		uloz("/f/IMG_5.cr3", BLIZKO, "2026:06:01 10:30:00", null);
		uloz("/f/IMG_6.jpg", null, "2026:06:01 10:40:00", null);
		uloz("/f/IMG_6.nef", null, "2026:06:01 10:40:00", null);
		final CasoveOkno den = CasoveOkno.kolemDne(LocalDate.of(2026, 6, 1), 0);

		assertThat(cesty(katalog.kNalezu(KES, den, 300, den))).containsExactly("/f/IMG_1.jpg", "/g/IMG_1.cr2", "/f/IMG_2.jpg", "/f/IMG_3.jpg", "/f/IMG_4.arw",
				"/f/IMG_5.cr3", "/f/IMG_6.jpg", "/f/IMG_3.nef").inOrder();
		assertThat(katalog.vytah().pocetKNalezu(KES, den, 300, den)).isEqualTo(8);
		assertThat(cesty(katalog.dvojice("/f/IMG_1.jpg"))).containsExactly("/f/img_1.CR2");
	}

	/** Ve dvojici, kde má čas jen jedna fotka, se počítá ta s časem: JPG s polohou bez času + RAW s časem, JPG s časem bez polohy + RAW s polohou bez času. */
	@Test
	public void zDvojiceSeVzdyPocitaFotkaSCasem() {
		uloz("/f/A.jpg", BLIZKO, null, null);
		uloz("/f/A.cr2", BLIZKO, "2026:06:01 10:00:00", null);
		uloz("/f/B.jpg", null, "2026:06:01 11:00:00", null);
		uloz("/f/B.dng", BLIZKO, "2026:06:01 24:00:00", null);
		final CasoveOkno den = CasoveOkno.kolemDne(LocalDate.of(2026, 6, 1), 0);

		assertThat(cesty(katalog.kNalezu(KES, den, 300, den))).containsExactly("/f/A.cr2", "/f/B.jpg").inOrder();
		assertThat(katalog.vytah().pocetKNalezu(KES, den, 300, den)).isEqualTo(2);
	}

	/** JPG s polohou 0, 0 vedle RAW se skutečnou polohou: k nálezu se počítá RAW, jednou. */
	@Test
	public void jpgNaNuleUstoupiRawSPolohou() {
		uloz("/f/C.jpg", new Wgs(0, 0), "2026:06:01 10:00:00", null);
		uloz("/f/C.nef", BLIZKO, "2026:06:01 10:00:00", null);
		final CasoveOkno den = CasoveOkno.kolemDne(LocalDate.of(2026, 6, 1), 0);

		assertThat(cesty(katalog.kNalezu(KES, den, 300, den))).containsExactly("/f/C.nef");
		assertThat(katalog.vytah().pocetKNalezu(KES, den, 300, den)).isEqualTo(1);
		assertThat(cesty(katalog.kNalezu(KES, den, 300, null))).containsExactly("/f/C.nef");
	}

	/** Neplatná složka zdroje (ručně upravené nastavení) dotazy neshodí, jen v ní žádné fotky nejsou. */
	@Test
	public void neplatnaSlozkaZdrojeNevadi() {
		uloz("/f/a.jpg", BLIZKO, "2026:06:01 10:00:00", null);
		final CasoveOkno den = CasoveOkno.kolemDne(LocalDate.of(2026, 6, 1), 0);

		katalog.setSlozky(List.of(new File("/sp\0atne"), new File("/f")));

		assertThat(cesty(katalog.kNalezu(KES, den, 300, den))).containsExactly("/f/a.jpg");
		assertThat(katalog.vytah().pocetKNalezu(KES, den, 300, den)).isEqualTo(1);
	}

	/** Přesně nulová jen šířka (rovník) nebo jen délka (nultý poledník) je skutečná poloha. */
	@Test
	public void rovnikANultyPolednikJsouPoloha() {
		final Wgs naRovniku = new Wgs(0, 16.25);
		final Wgs naPoledniku = new Wgs(49.5, 0);
		uloz("/f/rovnik.jpg", naRovniku, "2026:06:01 10:00:00", null);
		uloz("/f/polednik.jpg", naPoledniku, "2026:06:01 11:00:00", null);
		final CasoveOkno den = CasoveOkno.kolemDne(LocalDate.of(2026, 6, 1), 0);

		assertThat(cesty(katalog.kNalezu(naRovniku, den, 300, den))).containsExactly("/f/rovnik.jpg");
		assertThat(katalog.vytah().pocetKNalezu(naRovniku, den, 300, den)).isEqualTo(1);
		assertThat(cesty(katalog.kNalezu(naPoledniku, den, 300, den))).containsExactly("/f/polednik.jpg");
		assertThat(katalog.vytah().pocetKNalezu(naPoledniku, den, 300, den)).isEqualTo(1);
	}

	/** Poloha 0, 0 (fotoaparát bez signálu) je jako chybějící poloha. */
	@Test
	public void polohaNulaNulaJeBezPolohy() {
		uloz("/f/nula.jpg", new Wgs(0, 0), "2026:06:01 10:00:00", null);
		uloz("/f/bez.jpg", null, "2026:06:01 11:00:00", null);
		final CasoveOkno den = CasoveOkno.kolemDne(LocalDate.of(2026, 6, 1), 0);

		final List<FotkaVKatalogu> fotky = katalog.kNalezu(KES, den, 300, den);
		assertThat(cesty(fotky)).containsExactly("/f/nula.jpg", "/f/bez.jpg").inOrder();
		assertThat(fotky.get(0).poloha()).isNull();
		assertThat(katalog.vytah().pocetKNalezu(KES, den, 300, den)).isEqualTo(2);
		assertThat(katalog.kNalezu(KES, den, 300, null)).isEmpty();
		assertThat(katalog.uBodu(new Wgs(0, 0), 300, null)).isEmpty();
	}

	@Test
	public void vytahChybejicihoIndexuJePrazdny() {
		assertThat(new KatalogFotek(new File(tmp.getRoot(), "neni.sqlite")).vytah().velikost()).isEqualTo(0);
	}

	private List<FotkaVKatalogu> kNalezu(final LocalDate den, final int dni, final double metru, final int dniBezPolohy) {
		return katalog.kNalezu(KES, CasoveOkno.kolemDne(den, dni), metru, dniBezPolohy < 0 ? null : CasoveOkno.kolemDne(den, dniBezPolohy));
	}

	@Test
	public void dvojiceRawAJpg() {
		uloz("/f/IMG_1.CR3", KES, null, null);
		uloz("/f/img_1.jpg", KES, null, null);
		uloz("/f/IMG_10.jpg", KES, null, null);
		uloz("/g/IMG_1.jpg", KES, null, null);

		assertThat(cesty(katalog.dvojice("/f/img_1.jpg"))).containsExactly("/f/IMG_1.CR3");
	}

	/** Cesta se skládá ze složky a jména, i když fotka leží přímo v kořeni disku. */
	@Test
	public void fotkaVKoreni() {
		final String vKoreni = new File(File.listRoots()[0], "koren.jpg").getPath();
		uloz(vKoreni, KES, null, null);

		assertThat(katalog.uBodu(KES, 10, null).get(0).cesta()).isEqualTo(vKoreni);
		assertThat(index.najdi(new IndexFotek.Klic(vKoreni, 1, 2))).isNotNull();
		index.zavri();
	}

	@Test
	public void casSPosunemDaUtc() {
		uloz("/f/a.jpg", KES, "2026:06:01 10:20:30", "+02:00");
		uloz("/f/b.jpg", KES, "2026:06:01 10:20:30", null);

		final List<FotkaVKatalogu> fotky = katalog.uBodu(KES, 10, null);

		assertThat(fotky.get(0).porizenoUtc()).isEqualTo(Instant.parse("2026-06-01T08:20:30Z"));
		assertThat(fotky.get(1).porizenoUtc()).isNull();
		assertThat(fotky.get(1).porizeno()).isEqualTo(LocalDateTime.of(2026, 6, 1, 10, 20, 30));
	}

	@Test
	public void bezIndexuPrazdne() {
		assertThat(katalog.vCase(CasoveOkno.kolemDne(LocalDate.of(2026, 6, 1), 1))).isEmpty();
		assertThat(soubor.exists()).isFalse();
	}

	@Test
	public void poskozenyIndexPrazdne() throws Exception {
		assertThat(soubor.getParentFile().mkdirs()).isTrue();
		Files.write(soubor.toPath(), "tohle není databáze, jen dlouhý text ".repeat(50).getBytes(StandardCharsets.UTF_8));

		assertThat(katalog.uBodu(KES, 100, null)).isEmpty();
	}

	@Test
	public void neprevedenyIndexPrazdne() throws Exception {
		uloz("/f/a.jpg", KES, "2026:06:01 10:00:00", null);
		try (Connection c = DriverManager.getConnection("jdbc:sqlite:" + soubor); Statement st = c.createStatement()) {
			st.executeUpdate("PRAGMA user_version = 1");
		}

		assertThat(katalog.uBodu(KES, 100, null)).isEmpty();
	}

	/** Dotaz během načítání (otevřená transakce zápisu) vidí zapsané dávky a nečeká. */
	@Test
	public void dotazBehemZapisu() {
		uloz("/f/a.jpg", KES, "2026:06:01 10:00:00", null);
		index.uloz(new IndexFotek.Klic("/f/b.jpg", 1, 2), new UdajeFotky(KES, "2026:06:01 11:00:00", null, 0));

		assertThat(cesty(katalog.uBodu(KES, 100, null))).containsExactly("/f/a.jpg");
		index.zavri();
		assertThat(cesty(katalog.uBodu(KES, 100, null))).containsExactly("/f/a.jpg", "/f/b.jpg");
	}

	@Test
	public void casPorizeniSeCteTolerantne() {
		assertThat(UdajeFotky.casPorizeni("2026:06:01 10:20:30")).isEqualTo(LocalDateTime.of(2026, 6, 1, 10, 20, 30));
		assertThat(UdajeFotky.casPorizeni("2026-06-01T10:20:30.123")).isEqualTo(LocalDateTime.of(2026, 6, 1, 10, 20, 30));
		assertThat(UdajeFotky.casPorizeni("0000:00:00 00:00:00")).isNull();
		assertThat(UdajeFotky.casPorizeni("    :  :     :  :  ")).isNull();
		assertThat(UdajeFotky.posunOdUtc("+02:00")).isEqualTo(ZoneOffset.ofHours(2));
		assertThat(UdajeFotky.posunOdUtc("nesmysl")).isNull();
	}

	private void uloz(final String cesta, final Wgs poloha, final String porizeno, final String posun) {
		index.uloz(new IndexFotek.Klic(cesta, 1, 2), new UdajeFotky(poloha, porizeno, posun, 0));
		index.zavri();
	}

	/** Cesty s „/“, ať test vychází stejně na všech systémech; index vrací cesty s oddělovačem systému. */
	private static List<String> cesty(final List<FotkaVKatalogu> fotky) {
		return fotky.stream().map(f -> f.cesta().replace(File.separatorChar, '/')).toList();
	}
}
