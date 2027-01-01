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

import cz.geokuk.framework.ProgressModel;
import cz.geokuk.framework.Progressor;
import cz.geokuk.plugins.kesoid.KesBag;
import cz.geokuk.plugins.kesoid.Wpt;
import cz.geokuk.plugins.kesoid.genetika.Genom;
import cz.geokuk.plugins.kesoid.mvc.KesoidModel;
import cz.geokuk.plugins.kesoid.mvc.KesoidUmisteniSouboru;
import cz.geokuk.util.exception.*;
import cz.geokuk.util.file.Filex;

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

	/** Po přidání zdroje bez záznamu za běhu: první bag je bez jeho fotek a hned po něm se načte i nový zdroj. */
	private KesBag nactiSNovymZdrojem(final String... bezNoveho) throws Exception {
		assertThat((Iterable<String>) jmena(nacti())).containsExactlyElementsIn(Arrays.asList(bezNoveho));
		assertThat(nacitac.isCekajiFotky()).isTrue();
		return nacti();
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

	/** Zdroj s neplatnou cestou (ručně upravené nastavení) se přeskočí; keše i fotky ostatních zdrojů se načtou. */
	@Test
	public void zdrojSNeplatnouCestouSePreskoci() throws Exception {
		zapis(kese, "body.gpx", GPX.getBytes("UTF-8"));
		fotka(fotky, "a.nef");
		final File jine = tmp.newFolder("jine");
		fotka(jine, "b.nef");
		final List<ZdrojFotek> zdroje = List.of(ZdrojFotek.novy("f1", "", new Filex(new File(tmp.getRoot(), "a\0b"), false, true)),
				new ZdrojFotek("f2", "", new Filex(jine, false, true), PriponyFotek.VYCHOZI, "", "", List.of(new File(jine, "x\0y")), true, null),
				ZdrojFotek.novy("f3", "", new Filex(fotky, false, true)));

		nacitac.setRootDirs(true, kese, null, null, null, null, zdroje, Collections.<File>emptySet());

		final KesBag bag = nacti();
		assertThat(bag.getWpts()).hasSize(2);
		assertThat(jmena(bag)).contains("a.nef");
		assertThat(ZdrojFotek.zdrojFotky(zdroje, new File(fotky, "a.nef")).id()).isEqualTo("f3");
	}

	/** Neplatný zdroj se ohlásí jednou, ne při každé kontrole změn; znovu až po změně zdrojů. */
	@Test
	public void neplatnyZdrojSeOhlasiJednou() throws Exception {
		final List<String> hlaseni = new ArrayList<>();
		nacitac.ohlasovac = hlaseni::add;
		final ZdrojFotek neplatny = ZdrojFotek.novy("f1", "", new Filex(new File(tmp.getRoot(), "a\0b"), false, true));
		final ZdrojFotek platny = ZdrojFotek.novy("f2", "", new Filex(fotky, false, true));

		nacitac.setRootDirs(true, kese, null, null, null, null, List.of(neplatny, platny), Collections.<File>emptySet());
		nacitac.setRootDirs(false, kese, null, null, null, null, List.of(neplatny, platny), Collections.<File>emptySet());
		assertThat(hlaseni).hasSize(1);
		assertThat(hlaseni.get(0)).contains("f1");

		nacitac.setRootDirs(false, kese, null, null, null, null, List.of(neplatny), Collections.<File>emptySet());
		nacitac.setRootDirs(false, kese, null, null, null, null, List.of(platny), Collections.<File>emptySet());
		nacitac.setRootDirs(false, kese, null, null, null, null, List.of(neplatny, platny), Collections.<File>emptySet());
		assertThat(hlaseni).hasSize(2);
	}

	/** Zdroj fotek pro testy úklidu: složka a zapnutí. */
	private record Zdroj(File slozka, boolean zapnuty) {}

	private static Zdroj zapnuty(final File slozka) {
		return new Zdroj(slozka, true);
	}

	private static Zdroj vypnuty(final File slozka) {
		return new Zdroj(slozka, false);
	}

	private void nastavZdroje(final boolean prenacti, final Zdroj... zdroje) {
		final List<ZdrojFotek> zdrojeFotek = new ArrayList<>();
		for (final Zdroj z : zdroje) {
			zdrojeFotek.add(ZdrojFotek.novy("f" + (zdrojeFotek.size() + 1), "", new Filex(z.slozka(), false, z.zapnuty())));
		}
		nacitac.setRootDirs(prenacti, kese, null, null, null, null, zdrojeFotek, Collections.<File>emptySet());
	}

	private int vIndexu(final File slozka) throws Exception {
		try (Connection c = DriverManager.getConnection("jdbc:sqlite:" + KesoidUmisteniSouboru.INDEX_FOTEK);
				PreparedStatement ps = c.prepareStatement("SELECT count(*) FROM fotka f JOIN slozka s ON s.id = f.slozka WHERE s.cesta = ?")) {
			ps.setString(1, slozka.getPath());
			try (ResultSet rs = ps.executeQuery()) {
				return rs.getInt(1);
			}
		}
	}

	/** Vypnutý zdroj na odpojeném disku: údaje jeho fotek v indexu zůstanou, i po restartu. */
	@Test
	public void uklidNesahaNaVypnutyZdroj() throws Exception {
		fotka(fotky, "a.nef");
		final File usb = tmp.newFolder("usb");
		fotka(usb, "b.nef");
		nastavZdroje(true, zapnuty(fotky), zapnuty(usb));
		nacti();
		assertThat(vIndexu(usb)).isEqualTo(1);

		final File odpojeny = new File(tmp.getRoot(), "usb-pryc");
		assertThat(usb.renameTo(odpojeny)).isTrue();
		nastavZdroje(true, zapnuty(fotky), vypnuty(usb));
		nacti();
		assertThat(vIndexu(usb)).isEqualTo(1);

		final MultiNacitac poRestartu = new MultiNacitac(ZapojeniIndexuFotekTest.model());
		poRestartu.setRootDirs(true, kese, null, null, null, null, List.of(ZdrojFotek.novy("f1", "", new Filex(fotky, false, true)),
				ZdrojFotek.novy("f2", "", new Filex(usb, false, false))), Collections.<File>emptySet());
		poRestartu.nacti(new CompletableFuture<Void>(), genom);
		assertThat(vIndexu(usb)).isEqualTo(1);
		assertThat(vIndexu(fotky)).isEqualTo(1);
	}

	/** Odebraný zdroj, jehož složka na disku zůstala: údaje jeho fotek se smažou, za běhu i po restartu. */
	@Test
	public void uklidSmazeOdebranyZdroj() throws Exception {
		fotka(fotky, "a.nef");
		final File stara = tmp.newFolder("stara");
		fotka(stara, "b.nef");
		final File starsi = tmp.newFolder("starsi");
		fotka(starsi, "c.nef");
		nastavZdroje(true, zapnuty(fotky), zapnuty(stara), zapnuty(starsi));
		nacti();
		assertThat(vIndexu(stara)).isEqualTo(1);

		nastavZdroje(true, zapnuty(fotky), zapnuty(starsi));
		nacti();
		assertThat(vIndexu(stara)).isEqualTo(0);
		assertThat(vIndexu(starsi)).isEqualTo(1);

		final MultiNacitac poRestartu = new MultiNacitac(ZapojeniIndexuFotekTest.model());
		poRestartu.setRootDirs(true, kese, null, null, null, null, List.of(ZdrojFotek.novy("f1", "", new Filex(fotky, false, true))), Collections.<File>emptySet());
		poRestartu.nacti(new CompletableFuture<Void>(), genom);
		assertThat(vIndexu(starsi)).isEqualTo(0);
		assertThat(vIndexu(fotky)).isEqualTo(1);
	}

	/** Odpojená složka zapnutého zdroje: úklid při načítání dostane nedostupné složky a údaje fotek nesmaže; po připojení se fotky nečtou znovu. */
	@Test
	public void odpojenaSlozkaZdrojeIndexNesmaze() throws Exception {
		final File usb = tmp.newFolder("usb");
		fotka(usb, "b.nef");
		nastavZdroje(true, zapnuty(usb));
		nacti();
		assertThat(vIndexu(usb)).isEqualTo(1);

		final File pryc = new File(tmp.getRoot(), "usb-pryc");
		assertThat(usb.renameTo(pryc)).isTrue();
		nastavZdroje(false, zapnuty(usb));
		nacti();
		assertThat(vIndexu(usb)).isEqualTo(1);

		final MultiNacitac poRestartu = new MultiNacitac(ZapojeniIndexuFotekTest.model());
		poRestartu.setRootDirs(true, kese, null, null, null, null, List.of(ZdrojFotek.novy("f1", "", new Filex(usb, false, true))), Collections.<File>emptySet());
		poRestartu.nacti(new CompletableFuture<Void>(), genom);
		assertThat(vIndexu(usb)).isEqualTo(1);
	}

	/** Podsložka složky GPX, kterou nejde přečíst: údaje jejích fotek v indexu zůstanou stejně jako u zdroje fotek. */
	@Test
	public void necitelnaPodslozkaGpxIndexNesmaze() throws Exception {
		final File pod = new File(kese, "pod");
		fotka(pod, "a.nef");
		nastavZdroje(true);
		nacti();
		assertThat(vIndexu(pod)).isEqualTo(1);

		final File pryc = new File(tmp.getRoot(), "pod-pryc");
		assertThat(pod.renameTo(pryc)).isTrue();
		try {
			Files.createSymbolicLink(pod.toPath(), kese.toPath());
		} catch (final UnsupportedOperationException | java.nio.file.FileSystemException e) {
			Assume.assumeNoException("systém nebo uživatel odkazy vytvářet neumí", e);
		}
		nacitac.nactiHned();
		nacti();
		assertThat(vIndexu(pod)).isEqualTo(1);

		Files.delete(pod.toPath());
		assertThat(pryc.renameTo(pod)).isTrue();
		nacitac.nactiHned();
		nacti();
		assertThat(vIndexu(pod)).isEqualTo(1);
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
			assertThat((Iterable<String>) jmena(nactiSNovymZdrojem("B1"))).containsExactly("B1", "uvnitr.nef", "venku.nef");
			assertThat((Iterable<StavPolozky>) polozky(TypZdroje.GPX)).hasSize(1);
			assertThat(polozky(TypZdroje.FOTKY).get(0).getWpBrano()).isEqualTo(2);
		}

		nastav((File) null);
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

	/** Fotka, kterou se nepodařilo přečíst (krátký výpadek disku), se dočte při další kontrole změn, i když se ve složce nic nezměnilo; trvale vadná jen jednou. */
	@Test
	public void neprectenaFotkaSeDocteBezZmenySlozky() throws Exception {
		fotka(fotky, "a.nef");
		final byte[] dobra = VzorkyFotek.tiff(100);
		final byte[] vadna = new byte[dobra.length];
		// JPG, jehož první část tvrdí, že je delší než soubor
		System.arraycopy(new byte[] { (byte) 0xff, (byte) 0xd8, (byte) 0xff, (byte) 0xe1, 0x40, 0, 'E' }, 0, vadna, 0, 7);
		zapis(fotky, "b.nef", vadna);
		nastav(fotky);
		assertThat((Iterable<String>) jmena(nacti())).containsExactly("a.nef");
		assertThat(polozky(TypZdroje.FOTKY).get(0).getStav()).isEqualTo(StavZdroje.CHYBA);

		zapis(fotky, "b.nef", dobra);
		nacitac.nactiHned();
		assertThat((Iterable<String>) jmena(zkontroluj())).containsExactly("a.nef", "b.nef");
		assertThat(polozky(TypZdroje.FOTKY).get(0).getStav()).isNotEqualTo(StavZdroje.CHYBA);

		zapis(fotky, "c.nef", vadna);
		nacitac.nactiHned();
		assertThat((Iterable<String>) jmena(zkontroluj())).containsExactly("a.nef", "b.nef");
		nacitac.nactiHned();
		assertThat((Iterable<String>) jmena(zkontroluj())).containsExactly("a.nef", "b.nef");
		assertThat((Iterable<File>) nacitac.getPosledniPrectene()).containsExactly(fotky);
		nacitac.nactiHned();
		assertThat(zkontroluj()).isNull();
	}

	/** Stejná chyba, která se objeví znovu po opraveném zdroji, se zase jednou dočte. */
	@Test
	public void stejnaChybaPoOpraveSeZnovuDocte() throws Exception {
		fotka(fotky, "a.nef");
		final byte[] vadna = { (byte) 0xff, (byte) 0xd8, (byte) 0xff, (byte) 0xe1, 0x40, 0, 'E' };
		final File b = zapis(fotky, "b.nef", vadna);
		nastav(fotky);
		nacti();
		nacitac.nactiHned();
		assertThat(zkontroluj()).isNotNull();
		assertThat(polozky(TypZdroje.FOTKY).get(0).getStav()).isEqualTo(StavZdroje.CHYBA);

		Files.write(b.toPath(), VzorkyFotek.tiff(100));
		assertThat(b.setLastModified(1_100_000_000_000L)).isTrue();
		nacitac.nactiHned();
		assertThat((Iterable<String>) jmena(zkontroluj())).containsExactly("a.nef", "b.nef");
		nacitac.nactiHned();
		assertThat(zkontroluj()).isNull();

		Files.write(b.toPath(), vadna);
		assertThat(b.setLastModified(1_200_000_000_000L)).isTrue();
		nacitac.nactiHned();
		zkontroluj();
		assertThat(polozky(TypZdroje.FOTKY).get(0).getStav()).isEqualTo(StavZdroje.CHYBA);
		nacitac.nactiHned();
		assertThat(zkontroluj()).isNotNull();
		assertThat((Iterable<File>) nacitac.getPosledniPrectene()).containsExactly(fotky);
	}

	/** Zdroj keší s chybou čtení se bez změny znovu nečte; dočítají se jen zdroje fotek. */
	@Test
	public void vadnyGpxSeBezZmenyZnovuNecte() throws Exception {
		fotka(fotky, "a.nef");
		zapis(kese, "vadny.gpx", "<gpx><wpt lat=".getBytes(java.nio.charset.StandardCharsets.UTF_8));
		nastav(fotky);
		nacti();
		assertThat(polozky(TypZdroje.GPX).get(0).getStav()).isEqualTo(StavZdroje.CHYBA);
		nacitac.nactiHned();
		assertThat(zkontroluj()).isNull();
	}

	/** Nepřečtené fotky zdroje (výpadek disku uprostřed čtení) jdou do logu a do informací pro hlášení chyby jedním souhrnem, ne každá zvlášť. */
	@Test
	public void neprecteneFotkyJednimSouhrnem() throws Exception {
		fotka(fotky, "a.nef");
		for (final String jmeno : List.of("b.jpg", "c.jpg", "d.jpg")) {
			// JPG, jehož první část tvrdí, že je delší než soubor
			zapis(fotky, jmeno, new byte[] { (byte) 0xff, (byte) 0xd8, (byte) 0xff, (byte) 0xe1, 0x40, 0, 'E' });
		}
		final List<String> hlaseni = new ArrayList<>();
		FExceptionDumper.setExceptionDumper(new ExceptionDumper() {
			@Override
			public synchronized AExcId dump(final Throwable t, final EExceptionSeverity s, final String okolnost, final ExceptionDumperRepositorySpi r) {
				hlaseni.add(okolnost);
				return null;
			}
		});
		try {
			nastav(fotky);
			assertThat((Iterable<String>) jmena(nacti())).containsExactly("a.nef");
		} finally {
			FExceptionDumper.setExceptionDumper(null);
		}
		assertThat(hlaseni).hasSize(1);
		assertThat(hlaseni.get(0)).contains("Nepřečtené fotky (3): b.jpg, c.jpg, d.jpg");
		assertThat(polozky(TypZdroje.FOTKY).get(0).getChyba()).isEqualTo("Nepřečtené fotky (3): b.jpg, c.jpg, d.jpg");
	}

	private List<String> hlasSouhrny() {
		final List<String> hlaseni = Collections.synchronizedList(new ArrayList<>());
		FExceptionDumper.setExceptionDumper(new ExceptionDumper() {
			@Override
			public synchronized AExcId dump(final Throwable t, final EExceptionSeverity s, final String okolnost, final ExceptionDumperRepositorySpi r) {
				hlaseni.add(okolnost);
				return null;
			}
		});
		return hlaseni;
	}

	/**
	 * Nezměněná nečitelná fotka se za běhu programu znovu nečte a nehlásí, i když se zdroj fotek čte znovu kvůli jiné fotce; po změně fotky se přečte.
	 * Obsah fotky se mění beze změny času a velikosti, aby bylo vidět, jestli se četla.
	 */
	@Test
	public void necitelnaFotkaSeZnovuCteAzPoZmene() throws Exception {
		fotka(fotky, "a.nef");
		final byte[] dobra = VzorkyFotek.tiff(100);
		final byte[] vadna = new byte[dobra.length];
		// JPG, jehož první část tvrdí, že je delší než soubor
		System.arraycopy(new byte[] { (byte) 0xff, (byte) 0xd8, (byte) 0xff, (byte) 0xe1, 0x40, 0, 'E' }, 0, vadna, 0, 7);
		final File b = zapis(fotky, "b.nef", vadna);
		zapis(kese, "body.gpx", GPX.getBytes("UTF-8"));
		final List<String> hlaseni = hlasSouhrny();
		try {
			nastav(fotky);
			assertThat((Iterable<String>) jmena(nacti())).containsExactly("a.nef", "B1");
			nacitac.nactiHned();
			assertThat(zkontroluj()).isNotNull();
			nacitac.nactiHned();
			assertThat(zkontroluj()).isNull();
			assertThat(hlaseni).hasSize(1);

			zapis(fotky, "b.nef", dobra);
			fotka(fotky, "c.nef");
			nacitac.nactiHned();
			assertThat((Iterable<String>) jmena(zkontroluj())).containsExactly("a.nef", "c.nef", "B1");
			assertThat((Iterable<File>) nacitac.getPosledniPrectene()).containsExactly(fotky);
			assertThat(polozky(TypZdroje.FOTKY).get(0).getChyba()).isEqualTo("Nepřečtené fotky (1): b.nef");
			nacitac.nactiHned();
			assertThat(zkontroluj()).isNull();

			fotka(fotky, "d.nef");
			nacitac.nactiHned();
			assertThat((Iterable<String>) jmena(zkontroluj())).containsExactly("a.nef", "c.nef", "d.nef", "B1");
			assertThat(hlaseni).hasSize(1);
			assertThat(hlaseni).hasSize(1);

			assertThat(b.setLastModified(1_100_000_000_000L)).isTrue();
			nacitac.nactiHned();
			assertThat((Iterable<String>) jmena(zkontroluj())).containsExactly("a.nef", "b.nef", "c.nef", "d.nef", "B1");
		} finally {
			FExceptionDumper.setExceptionDumper(null);
		}
	}

	/** Soubor s příponou fotky v neznámém formátu je mezi nepřečtenými fotkami s důvodem, hlásí se bez zásobníku a za běhu se znovu nečte. */
	@Test
	public void fotkaVNeznamemFormatuJeNeprectena() throws Exception {
		fotka(fotky, "a.nef");
		final byte[] dobra = VzorkyFotek.tiff(100);
		final byte[] text = new byte[dobra.length];
		Arrays.fill(text, (byte) 'x');
		zapis(fotky, "b.jpg", text);
		final List<String> hlaseni = hlasSouhrny();
		try {
			nastav(fotky);
			assertThat((Iterable<String>) jmena(nacti())).containsExactly("a.nef");
			assertThat(polozky(TypZdroje.FOTKY).get(0).getStav()).isEqualTo(StavZdroje.CHYBA);
			assertThat(polozky(TypZdroje.FOTKY).get(0).getChyba()).isEqualTo("Nepřečtené fotky (1): b.jpg (neznámý formát)");

			zapis(fotky, "b.jpg", dobra);
			fotka(fotky, "c.nef");
			nacitac.nactiHned();
			assertThat((Iterable<String>) jmena(zkontroluj())).containsExactly("a.nef", "c.nef");
			assertThat(polozky(TypZdroje.FOTKY).get(0).getChyba()).isEqualTo("Nepřečtené fotky (1): b.jpg (neznámý formát)");
		} finally {
			FExceptionDumper.setExceptionDumper(null);
		}
		assertThat(hlaseni).isEmpty();
	}

	/** Obrázek v neznámém formátu ve složce GPX mimo zdroj fotek se nehlásí jako chyba a podruhé se nečte. */
	@Test
	public void obrazekVNeznamemFormatuVeSlozceGpx() throws Exception {
		fotka(fotky, "a.nef");
		zapis(kese, "body.gpx", GPX.getBytes("UTF-8"));
		final byte[] text = new byte[200];
		Arrays.fill(text, (byte) 'x');
		final File obrazek = zapis(kese, "obrazek.jpg", text);
		final List<String> hlaseni = hlasSouhrny();
		try {
			nastav(fotky);
			assertThat((Iterable<String>) jmena(nacti())).containsExactly("a.nef", "B1");
			assertThat(nacitac.getRegistr().getSnimek().getPolozky().stream().filter(p -> p.getStav() == StavZdroje.CHYBA).toList()).isEmpty();

			zapis(kese, "dalsi.gpx", GPX.replace("B1", "B22").getBytes("UTF-8"));
			nacitac.nactiHned();
			assertThat((Iterable<String>) jmena(zkontroluj())).containsExactly("a.nef", "B1", "B22");
			assertThat(nacitac.getRegistr().getSnimek().getPolozky().stream().filter(p -> p.getStav() == StavZdroje.CHYBA).toList()).isEmpty();
			assertThat((Iterable<File>) nacitac.getPosledniPrectene()).doesNotContain(obrazek);
		} finally {
			FExceptionDumper.setExceptionDumper(null);
		}
		assertThat(hlaseni).isEmpty();
	}

	/** Chyba GPX se hlásí sama i vedle souhrnu chyb fotek, a to i při další kontrole ve stejném vlákně po přečtení zdroje fotek. */
	@Test
	public void chybaGpxNejdeDoSouhrnuFotek() throws Exception {
		fotka(fotky, "a.nef");
		zapis(fotky, "b.jpg", new byte[] { (byte) 0xff, (byte) 0xd8, (byte) 0xff, (byte) 0xe1, 0x40, 0, 'E' });
		zapis(kese, "body.gpx", GPX.getBytes("UTF-8"));
		final byte[] vadne = "<gpx><wpt lat=".getBytes("UTF-8");
		zapis(kese, "vadne1.gpx", vadne);
		final List<String> hlaseni = new ArrayList<>();
		FExceptionDumper.setExceptionDumper(new ExceptionDumper() {
			@Override
			public synchronized AExcId dump(final Throwable t, final EExceptionSeverity s, final String okolnost, final ExceptionDumperRepositorySpi r) {
				hlaseni.add(okolnost);
				return null;
			}
		});
		try {
			nastav(fotky);
			nacti();
			assertThat(hlaseni.stream().filter(h -> h.contains("vadne1.gpx")).count()).isEqualTo(1);
			assertThat(hlaseni.stream().filter(h -> h.contains("Nepřečtené fotky (1): b.jpg")).count()).isEqualTo(1);
			assertThat(hlaseni.stream().filter(h -> h.contains("Nepřečtené fotky")).noneMatch(h -> h.contains(".gpx"))).isTrue();

			hlaseni.clear();
			zapis(kese, "vadne2.gpx", vadne);
			nacitac.nactiHned();
			assertThat(zkontroluj()).isNotNull();
			assertThat(hlaseni.stream().filter(h -> h.contains("vadne2.gpx")).count()).isEqualTo(1);
		} finally {
			FExceptionDumper.setExceptionDumper(null);
		}
		final Map<String, StavZdroje> stavy = new TreeMap<>();
		polozky(TypZdroje.GPX).forEach(p -> stavy.put(p.getSoubor().getName(), p.getStav()));
		assertThat(stavy).isEqualTo(Map.of("body.gpx", StavZdroje.NACTENO, "vadne1.gpx", StavZdroje.CHYBA, "vadne2.gpx", StavZdroje.CHYBA));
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
		fotka(fotky, "$RECYCLE.BIN/S-1-5-21/$R1A2B3C.jpg");
		fotka(fotky, "System Volume Information/c.jpg");
		nastav(fotky);
		assertThat((Iterable<String>) jmena(nacti())).containsExactly("a.nef");

		kese = fotky;
		nastav(fotky);
		nacitac.nactiHned();
		assertThat((Iterable<String>) jmena(nacti())).containsExactly("a.nef");
		assertThat(polozky(TypZdroje.FOTKY).get(0).getWpBrano()).isEqualTo(1);
	}

	private static ZdrojFotek zdroj(final String id, final String nazev, final File slozka, final String zahrnout, final String vyloucit, final File... vynechane) {
		return new ZdrojFotek(id, nazev, new Filex(slozka, false, true), PriponyFotek.VYCHOZI, zahrnout, vyloucit, List.of(vynechane), true, null);
	}

	private void nastav(final ZdrojFotek... zdroje) {
		nacitac.setRootDirs(true, kese, null, null, null, null, List.of(zdroje), Collections.<File>emptySet());
	}

	private Map<String, List<String>> poZdrojich() {
		final Map<String, List<String>> vysledek = new TreeMap<>();
		for (final SlozkaFotek s : nacitac.getSlozkyFotek()) {
			vysledek.put(s.zdrojFotek.id(), s.fotky.stream().map(File::getName).sorted().toList());
		}
		return vysledek;
	}

	/** Foťák a mobil v jedné složce: zdroj 1 bez fotek mobilu, zdroj 2 jen mobil; v přehledu jsou dvě položky. */
	@Test
	public void jednaSlozkaVeDvouZdrojichRozdelenaMaskou() throws Exception {
		fotka(fotky, "2026/IMG_1.nef");
		fotka(fotky, "2026/PXL_2.dng");
		fotka(fotky, "pxl_3.nef");
		nastav(zdroj("f1", "Foťák", fotky, "", "PXL_*"), zdroj("f2", "Mobil", fotky, "PXL_*", ""));

		assertThat((Iterable<String>) jmena(nacti())).containsExactly("IMG_1.nef", "PXL_2.dng", "pxl_3.nef");
		assertThat(poZdrojich()).isEqualTo(Map.of("f1", List.of("IMG_1.nef"), "f2", List.of("PXL_2.dng", "pxl_3.nef")));
		final List<StavPolozky> polozky = polozky(TypZdroje.FOTKY);
		assertThat(polozky.stream().map(StavPolozky::getSoubor).toList()).containsExactly(new File(fotky, "#f1"), new File(fotky, "#f2"));
		assertThat(polozky.stream().map(StavPolozky::getNazev).toList()).containsExactly("Foťák (" + fotky + ")", "Mobil (" + fotky + ")");
		assertThat(polozky.stream().map(StavPolozky::getWpBrano).toList()).containsExactly(1, 2);
		assertThat(nacti()).isNull();
	}

	/** Zdroj, jehož maska nevyhoví žádné fotce, je v přehledu zdrojů s nulou fotek; zdroj nad chybějící složkou v něm není. */
	@Test
	public void zdrojBezFotekJeVPrehledu() throws Exception {
		fotka(fotky, "IMG_1.nef");
		nastav(zdroj("f1", "Foťák", fotky, "", "WhatsApp*"), zdroj("f2", "WhatsApp", fotky, "WhatsApp Image*", ""), zdroj("f3", "Chybí", new File(fotky, "neni"), "", ""));

		assertThat((Iterable<String>) jmena(nacti())).containsExactly("IMG_1.nef");
		final List<StavPolozky> polozky = polozky(TypZdroje.FOTKY);
		assertThat(polozky.stream().map(StavPolozky::getNazev).toList()).containsExactly("Foťák (" + fotky + ")", "WhatsApp (" + fotky + ")");
		assertThat(polozky.stream().map(StavPolozky::getWpBrano).toList()).containsExactly(1, 0);
		assertThat(polozky.stream().map(StavPolozky::getStav).toList()).containsExactly(StavZdroje.NACTENO, StavZdroje.NACTENO);
		assertThat(nacitac.getRegistr().getSnimek().getProblemSlozky(TypZdroje.FOTKY)).isNull();
		assertThat(nacti()).isNull();
	}

	/** Fotku, kterou přijme víc zdrojů, má jen první zapnutý zdroj v pořadí; vypnutý zdroj ji přenechá dalšímu. */
	@Test
	public void prekryvZdrojuMaPrvniZapnuty() throws Exception {
		fotka(fotky, "IMG_1.nef");
		fotka(fotky, "PXL_2.nef");
		final ZdrojFotek vse = zdroj("f1", "Vše", fotky, "", "");
		final ZdrojFotek mobil = zdroj("f2", "Mobil", fotky, "PXL_*", "");
		nastav(vse, mobil);
		assertThat((Iterable<String>) jmena(nacti())).containsExactly("IMG_1.nef", "PXL_2.nef");
		assertThat(poZdrojich()).isEqualTo(Map.of("f1", List.of("IMG_1.nef", "PXL_2.nef"), "f2", List.of()));

		nastav(mobil, vse);
		assertThat((Iterable<String>) jmena(nacti())).containsExactly("IMG_1.nef", "PXL_2.nef");
		assertThat(poZdrojich()).isEqualTo(Map.of("f1", List.of("IMG_1.nef"), "f2", List.of("PXL_2.nef")));

		final ZdrojFotek vypnuty = new ZdrojFotek("f1", "Vše", new Filex(fotky, false, false), PriponyFotek.VYCHOZI, "", "", List.of(), true, null);
		nastav(vypnuty, mobil);
		// Jediný zapnutý zdroj nad složkou má jinou identitu, a tak je bez záznamu.
		assertThat((Iterable<String>) jmena(nactiSNovymZdrojem())).containsExactly("PXL_2.nef");
		assertThat(poZdrojich()).isEqualTo(Map.of("f2", List.of("PXL_2.nef")));
		// Jediný zapnutý zdroj nad složkou má v přehledu složku samu.
		assertThat(polozky(TypZdroje.FOTKY).get(0).getSoubor()).isEqualTo(fotky);
	}

	/** Vynechaná podsložka se neprochází ani s podsložkami; jiný zdroj nad stejnou složkou ji projde. */
	@Test
	public void vynechanePodslozkySeNeprochazeji() throws Exception {
		fotka(fotky, "a.nef");
		fotka(fotky, "skeny/b.nef");
		fotka(fotky, "skeny/2019/c.nef");
		fotka(fotky, "skenyx/d.nef");
		nastav(zdroj("f1", "", fotky, "", "", new File(fotky, "skeny")));
		assertThat((Iterable<String>) jmena(nacti())).containsExactly("a.nef", "d.nef");

		kese = fotky;
		nastav(zdroj("f1", "", fotky, "", "", new File(fotky, "skeny")));
		nacitac.nactiHned();
		assertThat((Iterable<String>) jmena(nacti())).containsExactly("a.nef", "d.nef");

		nastav(zdroj("f1", "", fotky, "", "", new File(fotky, "skeny")), zdroj("f2", "Skeny", new File(fotky, "skeny"), "", ""));
		assertThat((Iterable<String>) jmena(nactiSNovymZdrojem("a.nef", "d.nef"))).containsExactly("a.nef", "b.nef", "c.nef", "d.nef");
		assertThat(poZdrojich()).isEqualTo(Map.of("f1", List.of("a.nef", "d.nef"), "f2", List.of("b.nef", "c.nef")));
	}

	/** Podsložku, kterou vynechá jen jeden ze zdrojů nad stejnou složkou, sken projde a její fotky dostane druhý zdroj. */
	@Test
	public void podslozkuVynechanouJenJednimZdrojemDostaneDruhy() throws Exception {
		fotka(fotky, "IMG_1.nef");
		fotka(fotky, "mobil/PXL_2.nef");
		fotka(fotky, "mobil/IMG_3.nef");
		nastav(zdroj("f1", "Foťák", fotky, "", "PXL_*", new File(fotky, "mobil")), zdroj("f2", "Mobil", fotky, "PXL_*", ""));
		assertThat((Iterable<String>) jmena(nacti())).containsExactly("IMG_1.nef", "PXL_2.nef");
		assertThat(poZdrojich()).isEqualTo(Map.of("f1", List.of("IMG_1.nef"), "f2", List.of("PXL_2.nef")));
	}

	/** Vypnuté vestavěné vynechání náhledů načte i fotky ve složkách náhledů. */
	@Test
	public void vynechaniNahleduJdeVypnout() throws Exception {
		fotka(fotky, "a.nef");
		fotka(fotky, "@eaDir/b.nef");
		nastav(new ZdrojFotek("f1", "", new Filex(fotky, false, true), PriponyFotek.VYCHOZI, "", "", List.of(), false, null));
		assertThat((Iterable<String>) jmena(nacti())).containsExactly("a.nef", "b.nef");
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

	/** Zdroj, který se čte poprvé, hlásí počet přečtených fotek včetně těch, které už jsou v indexu; při dalším čtení jen procento. */
	@Test
	public void prvniCteniZdrojeHlasiPocetFotek() throws Exception {
		final File nadrazena = tmp.newFolder("vse");
		final File cast = new File(nadrazena, "cast");
		fotka(cast, "a.nef");
		fotka(cast, "b.nef");
		nastav(zdroj("f1", "Část", cast, "", ""));
		assertThat(nacti().getWpts()).hasSize(2);

		fotka(nadrazena, "c.nef");
		fotka(nadrazena, "d.nef");
		nacitac.hodiny = () -> ted += MultiNacitac.OHLASENI_POCTU_FOTEK_MS;
		final List<StavPolozky.PocetFotek> pocty = new ArrayList<>();
		nacitac.getRegistr().setPosluchac(() -> polozky(TypZdroje.FOTKY).stream().filter(p -> p.getStav() == StavZdroje.NACITA_SE && p.getPocetFotek() != null)
				.map(StavPolozky::getPocetFotek).filter(p -> pocty.isEmpty() || !pocty.get(pocty.size() - 1).equals(p)).forEach(pocty::add));
		nastav(zdroj("f2", "Vše", nadrazena, "", ""));
		// Zdroj přidaný za běhu se v prvním načtení vynechá (nedočtený), fotky přečte až další.
		assertThat(nacti().getWpts()).isEmpty();
		assertThat(nacti().getWpts()).hasSize(4);
		assertThat(pocty).containsExactly(new StavPolozky.PocetFotek(2, 4), new StavPolozky.PocetFotek(3, 4), new StavPolozky.PocetFotek(4, 4)).inOrder();
		assertThat(polozky(TypZdroje.FOTKY).get(0).getPocetFotek()).isNull();

		pocty.clear();
		fotka(nadrazena, "e.nef");
		nacitac.nactiHned();
		assertThat(zkontrolujZdroj(nadrazena, "f2")).isNotNull();
		assertThat(pocty).isEmpty();
	}

	private KesBag zkontrolujZdroj(final File slozka, final String id) throws Exception {
		nacitac.setRootDirs(false, kese, null, null, null, null, List.of(zdroj(id, "Vše", slozka, "", "")), Collections.<File>emptySet());
		return nacti();
	}

	@Test
	public void prazdnaAChybejiciSlozkaMaDuvod() throws Exception {
		nastav(fotky);
		nacti();
		assertThat(nacitac.getRegistr().getSnimek().getProblemSlozky(TypZdroje.FOTKY)).isEqualTo("Ve složkách zdrojů nejsou žádné fotky, které by zdroje přijaly.");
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

	/** Fotka ve zdroji fotek nezakládá vlastní průběh; ve stavovém řádku je jeden pruh na zdroj, ne druhý se stejným popisem. */
	@Test
	public void jedenPrubehNaZdrojFotek() throws Exception {
		fotka(fotky, "a.nef");
		fotka(fotky, "b.nef");
		final List<String> prubehy = new ArrayList<>();
		final ProgressModel pocitany = new ProgressModel() {
			@Override
			public Progressor start(final int max, final String text) {
				synchronized (prubehy) {
					prubehy.add(text);
				}
				return super.start(max, text);
			}
		};
		pocitany.inject(udalost -> {});
		final KesoidModel model = ZapojeniIndexuFotekTest.model();
		model.inject(pocitany);
		final MultiNacitac vlastni = new MultiNacitac(model);
		vlastni.setRootDirs(true, kese, null, null, null, null, List.of(zdroj("f1", "Dovolená", fotky, "", "")), Collections.<File>emptySet());

		assertThat(vlastni.nacti(new CompletableFuture<Void>(), genom).getWpts()).hasSize(2);
		final List<String> fotek;
		synchronized (prubehy) {
			fotek = prubehy.stream().filter(t -> t.contains("Dovolená")).toList();
		}
		assertThat(fotek).hasSize(1);
	}

	@Test
	public void hlidajiSePodslozkyNactenychFotek() throws Exception {
		fotka(fotky, "2026/leto/a.nef");
		nastav(fotky);
		nacti();
		final StavZdroju stav = nacitac.getRegistr().getSnimek();
		assertThat((Iterable<File>) HlidaniDatabazi.slozkyFotek(stav, kese, nacitac.getSlozkyFotek())).containsExactly(fotky, new File(fotky, "2026"), new File(fotky, "2026/leto"));
		assertThat((Iterable<File>) HlidaniDatabazi.hlidane(stav, f -> false)).isEmpty();
		// Otisk obsahu se neporovnává s časem složky na disku, první kontrola by jinak vždy hlásila změnu.
		assertThat(new HlidaniDatabazi(nacitac::getPosledniOtisk).zmenilaSe(HlidaniDatabazi.otisky(Set.of(fotky)))).isFalse();

		nacitac.getRegistr().prepisZapnuti(f -> true, t -> t == TypZdroje.FOTKY);
		assertThat((Iterable<File>) HlidaniDatabazi.slozkyFotek(nacitac.getRegistr().getSnimek(), kese, nacitac.getSlozkyFotek())).isEmpty();
	}
}
