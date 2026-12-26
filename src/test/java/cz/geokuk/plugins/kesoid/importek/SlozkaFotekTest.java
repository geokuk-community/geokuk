package cz.geokuk.plugins.kesoid.importek;

import static com.google.common.truth.Truth.assertThat;

import java.io.File;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.sql.*;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

import org.junit.*;
import org.junit.rules.TemporaryFolder;

import cz.geokuk.plugins.kesoid.KesBag;
import cz.geokuk.plugins.kesoid.Wpt;
import cz.geokuk.plugins.kesoid.genetika.Genom;
import cz.geokuk.plugins.kesoid.mvc.KesoidUmisteniSouboru;

/** Zdroj Fotky: celá složka je v přehledu zdrojů jedna položka a fotky v ní nepatří složce GPX. */
public class SlozkaFotekTest {

	private static final String GPX = "<?xml version=\"1.0\"?><gpx version=\"1.0\" creator=\"t\" xmlns=\"http://www.topografix.com/GPX/1/0\"><wpt lat=\"50\" lon=\"15\"><name>B1</name></wpt></gpx>";

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private final Genom genom = new Genom();
	private final MultiNacitac nacitac = new MultiNacitac(ZapojeniIndexuFotekTest.model());
	private long ted = 1_000_000;
	private File kese;
	private File fotky;

	@Before
	public void slozky() throws Exception {
		nacitac.hodiny = () -> ted;
		kese = tmp.newFolder("kese");
		fotky = tmp.newFolder("fotky");
	}

	private static File zapis(final File slozka, final String jmeno, final byte[] obsah) throws Exception {
		final File soubor = new File(slozka, jmeno);
		Files.createDirectories(soubor.getParentFile().toPath());
		Files.write(soubor.toPath(), obsah);
		assertThat(soubor.setLastModified(1_000_000_000_000L)).isTrue();
		return soubor;
	}

	private static File fotka(final File slozka, final String jmeno) throws Exception {
		return zapis(slozka, jmeno, VzorkyFotek.tiff(100));
	}

	private void nastav(final File slozkaFotek, final String... pripony) {
		nacitac.setRootDirs(true, kese, null, null, null, null, slozkaFotek, pripony.length == 0 ? PriponyFotek.VYCHOZI : Set.of(pripony), Collections.<File>emptySet());
	}

	/** Pravidelná kontrola změn ve stejné složce se stejnými příponami. */
	private KesBag zkontroluj() throws Exception {
		nacitac.setRootDirs(false, kese, null, null, null, null, fotky, new LinkedHashSet<>(PriponyFotek.VYCHOZI), Collections.<File>emptySet());
		return nacti();
	}

	private KesBag nacti() throws Exception {
		return nacitac.nacti(new CompletableFuture<Void>(), genom);
	}

	private static List<String> jmena(final KesBag bag) {
		return bag.getWpts().stream().map((final Wpt w) -> new File(w.getKesoid().getIdentifier()).getName()).sorted().collect(Collectors.toList());
	}

	private List<StavPolozky> polozky(final TypZdroje typ) {
		return nacitac.getRegistr().getSnimek().getPolozky(typ);
	}

	@Test
	public void slozkaSPodslozkamiJeJednaPolozka() throws Exception {
		final long velikost = fotka(fotky, "a.nef").length();
		fotka(fotky, "2026/leto/b.NEF");
		fotka(fotky, "2026/c.dng");
		zapis(fotky, "body.gpx", GPX.getBytes("UTF-8"));
		nastav(fotky);

		assertThat((Iterable<String>) jmena(nacti())).containsExactly("a.nef", "b.NEF", "c.dng");
		assertThat((Iterable<StavPolozky>) nacitac.getRegistr().getSnimek().getPolozky()).hasSize(1);
		final StavPolozky p = polozky(TypZdroje.FOTKY).get(0);
		assertThat(p.getSoubor()).isEqualTo(fotky);
		assertThat(p.getNazev()).isEqualTo(fotky.getPath());
		assertThat(p.getStav()).isEqualTo(StavZdroje.NACTENO);
		assertThat(p.getWpBrano()).isEqualTo(3);
		assertThat(p.getVelikostNaDisku()).isEqualTo(3 * velikost);
		assertThat(nacti()).isNull();
	}

	@Test
	public void poRestartuSeZIndexuSmazouZmizeleFotkySlozky() throws Exception {
		fotka(fotky, "a.nef");
		final File b = fotka(fotky, "leto/b.nef");
		nastav(fotky);
		nacti();
		assertThat(vIndexu()).isEqualTo(2);

		Files.delete(b.toPath());
		final MultiNacitac poRestartu = new MultiNacitac(ZapojeniIndexuFotekTest.model());
		poRestartu.setRootDirs(true, kese, null, null, null, null, fotky, PriponyFotek.VYCHOZI, Collections.<File>emptySet());
		poRestartu.nacti(new CompletableFuture<Void>(), genom);
		assertThat(vIndexu()).isEqualTo(1);
	}

	private int vIndexu() throws Exception {
		try (Connection c = DriverManager.getConnection("jdbc:sqlite:" + KesoidUmisteniSouboru.INDEX_FOTEK);
				PreparedStatement ps = c.prepareStatement("SELECT count(*) FROM fotka f JOIN slozka s ON s.id = f.slozka WHERE instr(s.cesta, ?) = 1")) {
			ps.setString(1, fotky.getPath());
			try (ResultSet rs = ps.executeQuery()) {
				return rs.getInt(1);
			}
		}
	}

	@Test
	public void jenVybranePriponyAZmenaPriponSeNacteHned() throws Exception {
		fotka(fotky, "a.nef");
		fotka(fotky, "b.dng");
		nastav(fotky, "nef");
		assertThat((Iterable<String>) jmena(nacti())).containsExactly("a.nef");
		nastav(fotky, "dng");
		assertThat((Iterable<String>) jmena(nacti())).containsExactly("b.dng");
	}

	/** Ve složce GPX je každý soubor samostatný zdroj, po změně jednoho z dvojice se musí přečíst oba. */
	@Test
	public void rawAJpgJsouJednaFotkaIPoZmeneJednohoZNich() throws Exception {
		for (final File slozka : new File[] { fotky, kese }) {
			nastav(fotky);
			fotka(slozka, "jina.nef");
			fotka(slozka, "a.nef");
			nacitac.nactiHned();
			assertThat((Iterable<String>) jmena(nacti())).containsExactly("a.nef", "jina.nef");

			final File jpg = fotka(slozka, "a.jpg");
			nacitac.nactiHned();
			assertThat((Iterable<String>) jmena(nacti())).containsExactly("a.jpg", "jina.nef");

			zapis(slozka, "a.nef", VzorkyFotek.tiff(200));
			nacitac.nactiHned();
			assertThat((Iterable<String>) jmena(nacti())).containsExactly("a.jpg", "jina.nef");

			Files.delete(jpg.toPath());
			nacitac.nactiHned();
			assertThat((Iterable<String>) jmena(nacti())).containsExactly("a.nef", "jina.nef");

			Files.delete(new File(slozka, "a.nef").toPath());
			Files.delete(new File(slozka, "jina.nef").toPath());
			nacitac.nactiHned();
			nacti();
		}
	}

	/** Složka uvnitř složky GPX, nad ní i stejná: žádná fotka dvakrát, soubory GPX zůstanou. */
	@Test
	public void prekryvSeSlozkouGpx() throws Exception {
		final File vnitrni = new File(kese, "foto");
		fotka(kese, "venku.nef");
		fotka(vnitrni, "uvnitr.nef");
		fotka(vnitrni, "vynechana.dng");
		zapis(vnitrni, "body.gpx", GPX.getBytes("UTF-8"));

		nastav(vnitrni, "nef");
		assertThat((Iterable<String>) jmena(nacti())).containsExactly("B1", "uvnitr.nef", "venku.nef");
		assertThat((Iterable<StavPolozky>) polozky(TypZdroje.GPX)).hasSize(2);

		for (final File stejnaANadrazena : new File[] { kese, tmp.getRoot() }) {
			nastav(stejnaANadrazena, "nef");
			assertThat((Iterable<String>) jmena(nacti())).containsExactly("B1", "uvnitr.nef", "venku.nef");
			assertThat((Iterable<StavPolozky>) polozky(TypZdroje.GPX)).hasSize(1);
			assertThat(polozky(TypZdroje.FOTKY).get(0).getWpBrano()).isEqualTo(2);
		}

		nastav(null);
		assertThat((Iterable<String>) jmena(nacti())).containsExactly("B1", "uvnitr.nef", "venku.nef", "vynechana.dng");
		assertThat((Iterable<StavPolozky>) polozky(TypZdroje.FOTKY)).isEmpty();
	}

	@Test
	public void novaPrepsanaISmazanaFotkaSeNacteAzVKlidu() throws Exception {
		fotka(fotky, "a.nef");
		nastav(fotky);
		nacti();
		final File b = fotka(fotky, "b.nef");
		assertThat(zkontroluj()).isNull();
		ted += MultiNacitac.KLID_FOTEK_MS;
		assertThat(nacti().getWpts()).hasSize(2);

		zapis(fotky, "b.nef", new byte[50]);
		assertThat(zkontroluj()).isNull();
		ted += MultiNacitac.KLID_FOTEK_MS;
		assertThat(nacti().getWpts()).hasSize(1);

		assertThat(b.delete()).isTrue();
		assertThat(zkontroluj()).isNull();
		ted += MultiNacitac.KLID_FOTEK_MS;
		assertThat(nacti().getWpts()).hasSize(1);
	}

	/** Změna fotky nečte znovu soubory GPX a naopak. */
	@Test
	public void fotkyAKeseSeCtouNezavisle() throws Exception {
		fotka(fotky, "a.nef");
		final File gpx = zapis(kese, "body.gpx", GPX.getBytes("UTF-8"));
		nastav(fotky);
		nacti();
		fotka(fotky, "b.nef");
		nacitac.nactiHned();
		assertThat(nacti().getWpts()).hasSize(3);
		assertThat((Iterable<File>) nacitac.getPosledniPrectene()).containsExactly(fotky);
		zapis(kese, "body.gpx", GPX.replace("B1", "B22").getBytes("UTF-8"));
		assertThat(nacti().getWpts()).hasSize(3);
		assertThat((Iterable<File>) nacitac.getPosledniPrectene()).containsExactly(gpx);
	}

	@Test
	public void vadnaFotkaNezastaviOstatni() throws Exception {
		fotka(fotky, "a.nef");
		// JPG, jehož první část tvrdí, že je delší než soubor
		zapis(fotky, "b.jpg", new byte[] { (byte) 0xff, (byte) 0xd8, (byte) 0xff, (byte) 0xe1, 0x40, 0, 'E' });
		fotka(fotky, "c.nef");
		nastav(fotky);
		assertThat((Iterable<String>) jmena(nacti())).containsExactly("a.nef", "c.nef");
		final StavPolozky p = polozky(TypZdroje.FOTKY).get(0);
		assertThat(p.getStav()).isEqualTo(StavZdroje.CHYBA);
		assertThat(p.getChyba()).isEqualTo("Nepřečtené fotky (1): b.jpg");
		assertThat(p.getWpBrano()).isEqualTo(2);
	}

	/** Záznamy v paměti potřebuje jen skupina s databází, která se po změně databáze přehrává; složka fotek databáze není. */
	@Test
	public void skupinaSeSlozkouFotekSeVPametiNedrzi() throws Exception {
		final File a = fotka(fotky, "a.nef");
		zapis(kese, "body.gpx", GPX.replace("B1", a.getPath()).getBytes("UTF-8"));
		zapis(kese, "dalsi.gpx", GPX.replace("B1", "B2").getBytes("UTF-8"));
		nastav(fotky);
		nacti();
		assertThat((Iterable<File>) nacitac.zaznamyZdroju.soubory()).isEmpty();
	}

	/** Bez databáze se záznamy při čtení ani nesbírají; sběr by držel záznamy všech GPX v paměti až do konce načítání. */
	@Test
	public void sSlozkouFotekSeZaznamyNesbiraji() throws Exception {
		final File a = fotka(fotky, "a.nef");
		zapis(kese, "body.gpx", GPX.replace("B1", a.getPath()).getBytes("UTF-8"));
		zapis(kese, "dalsi.gpx", GPX.replace("B1", "B2").getBytes("UTF-8"));
		final Set<File> sebrane = new HashSet<>();
		final Field zdroje = ZaznamyZdroju.class.getDeclaredField("zdroje");
		zdroje.setAccessible(true);
		zdroje.set(nacitac.zaznamyZdroju, new HashMap<File, ZaznamyZdroju.Zdroj>() {
			private static final long serialVersionUID = 1L;

			@Override
			public ZaznamyZdroju.Zdroj put(final File soubor, final ZaznamyZdroju.Zdroj zdroj) {
				sebrane.add(soubor);
				return super.put(soubor, zdroj);
			}
		});
		nastav(fotky);
		assertThat(jmena(nacti())).containsExactly("B2", "a.nef");
		assertThat((Iterable<File>) sebrane).isEmpty();
	}

	/** Vedle databáze se záznamy sbírají, v paměti ale zůstanou jen u skupiny s databází; skupina GPX se složkou fotek se po změně databáze nepřehrává. */
	@Test
	public void sDatabaziSeSkupinaSeSlozkouFotekVPametiNedrzi() throws Exception {
		final File a = fotka(fotky, "a.nef");
		zapis(kese, "body.gpx", GPX.replace("B1", a.getPath()).getBytes("UTF-8"));
		zapis(kese, "dalsi.gpx", GPX.replace("B1", "GC00001").getBytes("UTF-8"));
		final File geoget = tmp.newFolder("geoget");
		final File db = new File(geoget, "geoget.db3");
		ZamcenaDatabazeNezdrziTest.zalozGeoget(db);
		nacitac.setRootDirs(true, kese, geoget, null, null, null, fotky, PriponyFotek.VYCHOZI, Collections.<File>emptySet());
		nacti();
		assertThat((Iterable<File>) nacitac.zaznamyZdroju.soubory()).containsExactly(db, new File(kese, "dalsi.gpx"));
	}

	/** Skryté složky a složky náhledů jiných programů se neprocházejí, ani když zdroj Fotky leží ve složce GPX. */
	@Test
	public void slozkyNahleduSeVynechaji() throws Exception {
		fotka(fotky, "2026/a.nef");
		fotka(fotky, "thumbnails.exfoto/0a1b2c/a.jpg");
		fotka(fotky, "2026/@eaDir/a.nef");
		fotka(fotky, ".thumbnails/a.jpg");
		fotka(fotky, "2026/.picasaoriginals/b.nef");
		nastav(fotky);
		assertThat((Iterable<String>) jmena(nacti())).containsExactly("a.nef");

		kese = fotky;
		nastav(fotky);
		nacitac.nactiHned();
		assertThat((Iterable<String>) jmena(nacti())).containsExactly("a.nef");
		assertThat(polozky(TypZdroje.FOTKY).get(0).getWpBrano()).isEqualTo(1);
	}

	/** Zrušené načítání (vypnutý zdroj) skončí po skenu a nezdržuje další kontrolou fotek a cloudu. */
	@Test
	public void zruseneNacitaniPoSkenuSkonci() throws Exception {
		fotka(fotky, "a.nef");
		final List<Collection<File>> kontroly = new ArrayList<>();
		nacitac.cloud = new StahovaniZCloudu(soubory -> {
			kontroly.add(soubory);
			return Collections.emptySet();
		}, () -> ted, Runnable::run);
		nastav(fotky);
		final CompletableFuture<Void> zrusene = new CompletableFuture<>();
		zrusene.cancel(false);
		assertThat(nacitac.nacti(zrusene, genom)).isNull();
		assertThat(kontroly).isEmpty();

		assertThat((Iterable<String>) jmena(nacti())).containsExactly("a.nef");
		assertThat(kontroly).hasSize(1);
	}

	@Test
	public void vypisNeprectenychFotekJeKratky() {
		assertThat(MultiNacitac.popisNeprectenych(Arrays.asList("1", "2", "3", "4", "5"))).isEqualTo("Nepřečtené fotky (5): 1, 2, 3, 4, 5");
		assertThat(MultiNacitac.popisNeprectenych(Arrays.asList("1", "2", "3", "4", "5", "6"))).isEqualTo("Nepřečtené fotky (6): 1, 2, 3, 4, 5…");
	}

	@Test
	public void prazdnaAChybejiciSlozkaMaDuvod() throws Exception {
		nastav(fotky);
		nacti();
		assertThat(nacitac.getRegistr().getSnimek().getProblemSlozky(TypZdroje.FOTKY)).isEqualTo("Ve složce nejsou žádné fotky s vybranou příponou.");
		nastav(new File(fotky, "neni"));
		nacti();
		assertThat(nacitac.getRegistr().getSnimek().getProblemSlozky(TypZdroje.FOTKY)).isEqualTo("Složka není dostupná.");
		fotka(fotky, "a.nef");
		nastav(fotky);
		nacti();
		assertThat(nacitac.getRegistr().getSnimek().getProblemSlozky(TypZdroje.FOTKY)).isNull();
	}

	/** Postup položky je podíl přečtených fotek, ne postup čtení jedné z nich. */
	@Test
	public void postupPodlePoctuFotek() throws Exception {
		for (int i = 0; i < 4; i++) {
			zapis(fotky, i + ".nef", VzorkyFotek.tiff(100 + i));
		}
		nastav(fotky);
		final Set<Integer> postup = new TreeSet<>();
		nacitac.getRegistr().setPosluchac(() -> polozky(TypZdroje.FOTKY).stream().filter(p -> p.getStav() == StavZdroje.NACITA_SE).forEach(p -> postup.add(p.getPostup())));
		nacti();
		assertThat((Iterable<Integer>) postup).containsExactly(0, 25, 50, 75, 99);
	}

	@Test
	public void hlidajiSePodslozkyNactenychFotek() throws Exception {
		fotka(fotky, "2026/leto/a.nef");
		nastav(fotky);
		nacti();
		final StavZdroju stav = nacitac.getRegistr().getSnimek();
		assertThat((Iterable<File>) HlidaniDatabazi.slozkyFotek(stav, kese, nacitac.getSlozkaFotek())).containsExactly(fotky, new File(fotky, "2026"), new File(fotky, "2026/leto"));
		assertThat((Iterable<File>) HlidaniDatabazi.hlidane(stav, f -> false)).isEmpty();
		// Otisk obsahu se neporovnává s časem složky na disku, první kontrola by jinak vždy hlásila změnu.
		assertThat(new HlidaniDatabazi(nacitac::getPosledniOtisk).zmenilaSe(HlidaniDatabazi.otisky(Set.of(fotky)))).isFalse();

		nacitac.getRegistr().prepisZapnuti(f -> true, t -> t == TypZdroje.FOTKY);
		assertThat((Iterable<File>) HlidaniDatabazi.slozkyFotek(nacitac.getRegistr().getSnimek(), kese, nacitac.getSlozkaFotek())).isEmpty();
	}
}
