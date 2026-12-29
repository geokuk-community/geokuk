package cz.geokuk.plugins.kesoid.importek;

import static com.google.common.truth.Truth.assertThat;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.zip.ZipFile;

import org.junit.*;
import org.junit.rules.TemporaryFolder;

import cz.geokuk.core.coordinates.Wgs;
import cz.geokuk.framework.ProgressModel;
import cz.geokuk.plugins.kesoid.*;
import cz.geokuk.plugins.kesoid.genetika.Genom;
import cz.geokuk.plugins.kesoid.kind.KesoidPluginManager;
import cz.geokuk.plugins.kesoid.kind.photo.Photo;
import cz.geokuk.plugins.kesoid.mvc.GccomNick;
import cz.geokuk.plugins.kesoid.sestaveni.*;
import cz.geokuk.util.file.*;

/** Načtení fotky s GPS souřadnicemi v EXIF: nativní záznam {@link Fotka} a identita fotky podle cesty. */
public class NacitacImageMetadataTest {

	private static final File FOTKY = new File("testData/dev1/gkuk/fotky/fotky - Chřiby");
	private static final File FOTKA = new File(FOTKY, "DSC04946.jpg");
	private static final File ZIP = new File("testData/dev1/gkuk/fotky/fotky - Kralický Sněžník.zip");

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private ProgressModel progress;

	@Before
	public void setUp() {
		progress = new ProgressModel();
		progress.inject(udalost -> {});
	}

	/** Zaznamenává záznamy, které načítač předá vstupu. */
	private static final class Zaznamy implements IImportBuilder {
		final Zdroj zdroj;
		final List<Zaznam> zaznamy = new ArrayList<>();

		Zaznamy(final File soubor) {
			zdroj = new Zdroj(soubor);
		}

		@Override
		public void pridej(final Zaznam zaznam) {
			zaznamy.add(zaznam);
		}

		@Override
		public Zdroj zdroj() {
			return zdroj;
		}

		@Override
		public String vygenerujJmeno() {
			throw new AssertionError("fotka má jméno vždy");
		}

		@Override
		public void init() {}

		@Override
		public void done() {}
	}

	@Test
	public void fotkaZeSouboruMaJmenemBoduCestu() throws Exception {
		final Zaznamy z = new Zaznamy(FOTKA);
		new NacitacImageMetadata().nacti(FOTKA, z, new CompletableFuture<Void>(), progress);

		assertThat(z.zaznamy).hasSize(1);
		final Fotka fotka = (Fotka) z.zaznamy.get(0);
		assertThat(fotka.cesta()).isEqualTo(FOTKA.toString());
		assertThat(fotka.jmenoSouboru()).isEqualTo("DSC04946.jpg");
		final BodZdroje bod = fotka.bod();
		assertThat(bod.jmeno()).isEqualTo(FOTKA.toString());
		assertThat(bod.jmenoVygenerovane()).isFalse();
		assertThat(BodZdroje.platneSouradnice(bod.wgs())).isTrue();
		assertThat(bod.nazev()).isEqualTo("EXIF coordinates");
		assertThat(bod.vyska()).isEqualTo(Vyska.NEUVEDENA);
		assertThat(bod.nalez()).isNull();
		assertThat(bod.zdroj()).isSameAs(z.zdroj);
	}

	/** Bez úlohy ({@code future == null}) se fotka načte stejně jako u ostatních načítačů, nespadne na NPE. */
	@Test
	public void fotkaSeNacteIBezUlohy() throws Exception {
		final Zaznamy z = new Zaznamy(FOTKA);
		try (InputStream istm = new FileInputStream(FOTKA)) {
			new NacitacImageMetadata().nacti(istm, FOTKA.getPath(), z, null);
		}
		assertThat(z.zaznamy).hasSize(1);
		assertThat(((Fotka) z.zaznamy.get(0)).jmenoSouboru()).isEqualTo(FOTKA.getName());
	}

	@Test
	public void fotkaZeZipuMaVCesteZipIVnitrniCestu() throws Exception {
		final Zaznamy z = new Zaznamy(ZIP);
		try (ZipFile zf = new ZipFile(ZIP)) {
			new NacitacImageMetadata().nacti(zf, zf.getEntry("DSC05430.jpg"), z, new CompletableFuture<Void>(), progress);
		}

		assertThat(z.zaznamy).hasSize(1);
		final Fotka fotka = (Fotka) z.zaznamy.get(0);
		assertThat(fotka.cesta()).isEqualTo(ZIP.getPath() + "/DSC05430.jpg");
		assertThat(fotka.bod().jmeno()).isEqualTo(fotka.cesta());
		assertThat(fotka.jmenoSouboru()).isEqualTo("DSC05430.jpg");
	}

	@Test
	public void obrazekBezExifNicNepreda() throws Exception {
		final File soubor = tmp.newFile("bez-exif.jpg");
		Files.write(soubor.toPath(), "není obrázek".getBytes(StandardCharsets.UTF_8));
		final Zaznamy z = new Zaznamy(soubor);
		try {
			new NacitacImageMetadata().nacti(soubor, z, new CompletableFuture<Void>(), progress);
		} catch (final IOException e) {
			// nečitelný obrázek smí načítač ohlásit výjimkou, jen nesmí nic předat
		}
		assertThat(z.zaznamy).isEmpty();
	}

	/** Fotka v zipu má v cestě oba oddělovače; jméno waypointu je jen jméno souboru, ve Windows i jinde. */
	@Test
	public void jmenoFotkyZeZipuJeBezCestyKZipu() {
		assertThat(Fotka.jmenoSouboru("C:\\data\\fotky.zip/DSC05432.jpg", '\\')).isEqualTo("DSC05432.jpg");
		assertThat(Fotka.jmenoSouboru("/home/data/fotky.zip/DSC05432.jpg", '/')).isEqualTo("DSC05432.jpg");
	}

	/** Fotka mimo zip má jméno jako dřív. */
	@Test
	public void jmenoFotkyMimoZipJeJmenoSouboru() {
		assertThat(Fotka.jmenoSouboru("C:\\data\\fotky\\DSC05432.jpg", '\\')).isEqualTo("DSC05432.jpg");
		assertThat(Fotka.jmenoSouboru("/home/data/fotky/DSC05432.jpg", '/')).isEqualTo("DSC05432.jpg");
		assertThat(Fotka.jmenoSouboru("DSC05432.jpg", '\\')).isEqualTo("DSC05432.jpg");
	}

	/** Z5: dvě fotky IMG_0001.jpg ve dvou složkách jsou dva kešoidy, oba s waypointem IMG_0001.jpg. */
	@Test
	public void fotkySeStejnymJmenemVeDvouSlozkachSeNactouObe() throws Exception {
		final File prvni = new File(tmp.newFolder("vylet-a"), "IMG_0001.jpg");
		final File druha = new File(tmp.newFolder("vylet-b"), "IMG_0001.jpg");
		Files.copy(new File(FOTKY, "DSC04938.jpg").toPath(), prvni.toPath());
		Files.copy(new File(FOTKY, "DSC04996.jpg").toPath(), druha.toPath());

		final KesBag bag = nacti(prvni, druha);

		final Map<String, String> jmenaPodleIdentifikatoru = new HashMap<>();
		for (final Kesoid k : bag.getKesoidy()) {
			assertThat(k).isInstanceOf(Photo.class);
			jmenaPodleIdentifikatoru.put(k.getIdentifier(), k.getFirstWpt().getName());
		}
		final Map<String, String> ocekavane = new HashMap<>();
		ocekavane.put(prvni.toString(), "IMG_0001.jpg");
		ocekavane.put(druha.toString(), "IMG_0001.jpg");
		assertThat(jmenaPodleIdentifikatoru).isEqualTo(ocekavane);
		assertThat(bag.getWpts()).hasSize(2);
	}

	/** Táž fotka čtená dvakrát je dál duplicita. */
	@Test
	public void tataFotkaDvakratJeDuplicita() throws Exception {
		final File fotka = new File(FOTKY, "DSC04938.jpg");
		final KesBag bag = nacti(fotka, fotka);
		assertThat(bag.getKesoidy()).hasSize(1);
	}

	/** NEF, DNG a ARW mají před blokem Exif s časem pořízení blok obrazových dat; čas i posun se vezmou z bloku, který čas má. */
	@Test
	public void rawMaCasZDalsihoBlokuExif() throws Exception {
		final UdajeFotky udaje = precti(VzorkyFotek.tiffSDalsimBlokem());
		assertThat(udaje.porizeno()).isEqualTo(VzorkyFotek.PORIZENO);
		assertThat(udaje.posun()).isEqualTo("+02:00");
		Assert.assertEquals(VzorkyFotek.LAT, udaje.poloha().lat, 1e-9);
	}

	@Test
	public void nulovyCasVPrvnimBlokuNahradiPlatnyZDalsiho() throws Exception {
		assertThat(precti(VzorkyFotek.tiffSNulovymCasemVPrvnimBloku()).porizeno()).isEqualTo(VzorkyFotek.PORIZENO);
	}

	/** Výpadek disku nebo sítě při čtení HEIC (na začátku i uprostřed metadat) skončí chybou a fotka se do indexu nezapíše, takže se příště přečte znovu. */
	@Test
	public void vypadekCteniHeicSeDoIndexuNezapise() throws Exception {
		final File fotka = new File(tmp.getRoot(), "a.heic");
		try (InputStream in = getClass().getResourceAsStream("/fotky/fotka.heic")) {
			Files.copy(in, fotka.toPath());
		}
		final IndexFotek index = new IndexFotek(new File(tmp.getRoot(), "fotky.sqlite"));
		try {
			for (final int po : new int[] { 30, 9000, 16000, 19000 }) {
				final NacitacImageMetadata nacitac = new NacitacImageMetadata(index) {
					@Override
					InputStream otevri(final File f) throws IOException {
						return new Vypadek(new FileInputStream(f), po);
					}
				};
				Assert.assertThrows("výpadek po " + po + " B", IOException.class, () -> nacitac.nacti(fotka, new Zaznamy(fotka), new CompletableFuture<Void>(), progress));
				assertThat(index.najdi(IndexFotek.Klic.z(fotka))).isNull();
			}
			new NacitacImageMetadata(index).nacti(fotka, new Zaznamy(fotka), new CompletableFuture<Void>(), progress);
			assertThat(index.najdi(IndexFotek.Klic.z(fotka)).porizeno()).isEqualTo("2015:05:08 11:50:56");
		} finally {
			index.zavri();
		}
	}

	/** Proud, který po {@code limit} bajtech hlásí chybu čtení. */
	private static final class Vypadek extends FilterInputStream {
		private final int limit;
		private int precteno;

		Vypadek(final InputStream in, final int limit) {
			super(in);
			this.limit = limit;
		}

		@Override
		public int read() throws IOException {
			final byte[] b = new byte[1];
			return read(b, 0, 1) < 0 ? -1 : b[0] & 0xff;
		}

		@Override
		public int read(final byte[] b, final int off, final int len) throws IOException {
			if (precteno >= limit) {
				throw new IOException("výpadek čtení");
			}
			final int n = super.read(b, off, Math.min(len, limit - precteno));
			if (n > 0) {
				precteno += n;
			}
			return n;
		}

		@Override
		public long skip(final long n) throws IOException {
			final byte[] b = new byte[(int) Math.min(n, 8192)];
			final int r = read(b, 0, b.length);
			return Math.max(r, 0);
		}
	}

	/** DNG z Androidu má čas pořízení jen v IFD0. */
	@Test
	public void dngZAndroiduMaCasZIfd0() throws Exception {
		final UdajeFotky udaje = precti(VzorkyFotek.dngSCasemVIfd0());
		assertThat(udaje.porizeno()).isEqualTo(VzorkyFotek.PORIZENO);
		assertThat(udaje.posun()).isEqualTo("+02:00");
	}

	/** Čas změny (DateTime) čas pořízení nenahradí; čas z bloku Exif má přednost před IFD0. */
	@Test
	public void casZmenyNeniCasPorizeniAExifPredIfd0() throws Exception {
		final UdajeFotky zmena = precti(VzorkyFotek.sCasemZmenyVIfd0());
		assertThat(zmena.porizeno()).isNull();
		assertThat(zmena.casPorizeni()).isNull();
		assertThat(precti(VzorkyFotek.sCasemVExifIIfd0()).porizeno()).isEqualTo(VzorkyFotek.PORIZENO);
		assertThat(precti(VzorkyFotek.dngSCasemVIfd0()).porizeno()).isEqualTo(VzorkyFotek.PORIZENO);
	}

	/** PNG (snímek obrazovky) se čte jako fotka, čas pořízení z bloku eXIf, bez polohy; ze složky GPX ne. */
	@Test
	public void pngMaCasBezPolohy() throws Exception {
		assertThat(NacitacImageMetadata.jeFotka(new File("Screenshot_20260601-102030.png"))).isTrue();
		Assert.assertTrue(PriponyFotek.VYCHOZI.contains("png"));
		Assert.assertFalse(MultiNacitac.SOUBORY_VE_SLOZCE_GPX.matcher("x.png").matches());
		Assert.assertFalse(MultiNacitac.SOUBORY_VE_SLOZCE_GPX.matcher("X.PNG").matches());
		Assert.assertTrue(MultiNacitac.SOUBORY_VE_SLOZCE_GPX.matcher("x.jpg").matches());
		final byte[] png = VzorkyFotek.pngSCasem();
		final UdajeFotky udaje = NacitacImageMetadata.precti(new ByteArrayInputStream(png), png.length, "snimek.png");
		assertThat(udaje.porizeno()).isEqualTo(VzorkyFotek.PORIZENO);
		assertThat(udaje.posun()).isEqualTo("+02:00");
		assertThat(udaje.poloha()).isNull();
	}

	/** Světová strana platí podle prvního písmene, i když je zapsaná slovem; znaménko čísel ji nemění. */
	@Test
	public void svetovaStranaSlovemAZaporneZlomky() throws Exception {
		final double zapad = -(9 + 12 / 60d + 36 / 3600d);
		final double sever = 49 + 30 / 60d + 30 / 3600d;
		final int[] sirka = { 49, 30, 30 };
		Assert.assertEquals(zapad, precti(VzorkyFotek.sPolohou("North", sirka, "West", new int[] { 9, 12, 36 })).poloha().lon, 1e-9);
		Assert.assertEquals(zapad, precti(VzorkyFotek.sPolohou("N", sirka, "West", new int[] { -9, -12, -36 })).poloha().lon, 1e-9);
		Assert.assertEquals(zapad, precti(VzorkyFotek.sPolohou("N", sirka, "W", new int[] { 9, -12, -36 })).poloha().lon, 1e-9);
		Assert.assertEquals(zapad, precti(VzorkyFotek.sPolohou("N", sirka, "w", new int[] { 9, 12, 36 })).poloha().lon, 1e-9);
		Assert.assertEquals(-sever, precti(VzorkyFotek.sPolohou("South", sirka, "East", new int[] { 9, 12, 36 })).poloha().lat, 1e-9);
		Assert.assertEquals(-zapad, precti(VzorkyFotek.sPolohou("North", sirka, "East", new int[] { 9, 12, 36 })).poloha().lon, 1e-9);
	}

	/** Přesně 90° šířky a 180° délky je platná poloha. */
	@Test
	public void polohaNaHraniciRozsahu() throws Exception {
		final Wgs pol = precti(VzorkyFotek.sPolohou("S", new int[] { 90, 0, 0 }, "W", new int[] { 180, 0, 0 })).poloha();
		assertThat(pol).isNotNull();
		Assert.assertEquals(-90, pol.lat, 1e-9);
		Assert.assertEquals(180, Math.abs(pol.lon), 1e-9);
	}

	/** Poloha bez světové strany, s neznámou stranou nebo mimo rozsah stupňů se nepoužije. */
	@Test
	public void neplatnaPolohaSeZahodi() throws Exception {
		final int[] delka = { 9, 12, 36 };
		assertThat(precti(VzorkyFotek.sPolohou(null, new int[] { 49, 30, 30 }, "E", delka)).poloha()).isNull();
		assertThat(precti(VzorkyFotek.sPolohou("X", new int[] { 49, 30, 30 }, "E", delka)).poloha()).isNull();
		assertThat(precti(VzorkyFotek.sPolohou("", new int[] { 49, 30, 30 }, "E", delka)).poloha()).isNull();
		assertThat(precti(VzorkyFotek.sPolohou(" ", new int[] { 49, 30, 30 }, "E", delka)).poloha()).isNull();
		assertThat(precti(VzorkyFotek.sPolohou("N", new int[] { 49, 30, 30 }, " ", delka)).poloha()).isNull();
		assertThat(precti(VzorkyFotek.sPolohou("N", new int[] { 90, 0, 1 }, "E", delka)).poloha()).isNull();
		assertThat(precti(VzorkyFotek.sPolohou("N", new int[] { 49, 30, 30 }, "W", new int[] { 180, 0, 1 })).poloha()).isNull();
		assertThat(precti(VzorkyFotek.sPolohou("N", new int[] { 95, 30, 0 }, "E", delka)).poloha()).isNull();
		assertThat(precti(VzorkyFotek.sPolohou("N", new int[] { 49, 30, 30 }, "E", new int[] { 181, 0, 0 })).poloha()).isNull();
	}

	/** Čas zapsaný s pomlčkami nebo s pásmem má i fotka na mapě, nejen index. */
	@Test
	public void fotkaNaMapeMaCasSPomlckami() throws Exception {
		final File s9 = new File(tmp.newFolder("s9"), "20260601_102030.dng");
		Files.write(s9.toPath(), VzorkyFotek.sCasem("2026-06-01 10:20:30"));
		final File pasmo = new File(tmp.newFolder("pasmo"), "a.dng");
		Files.write(pasmo.toPath(), VzorkyFotek.sCasem("2026:06:01T10:20:31+02:00"));

		final Map<String, LocalDateTime> casy = new HashMap<>();
		for (final Kesoid k : nacti(s9, pasmo).getKesoidy()) {
			casy.put(k.getIdentifier(), ((Photo) k).getPorizeno());
		}
		Assert.assertEquals(Map.of(s9.toString(), LocalDateTime.of(2026, 6, 1, 10, 20, 30), pasmo.toString(), LocalDateTime.of(2026, 6, 1, 10, 20, 31)), casy);
	}

	private static UdajeFotky precti(final byte[] fotka) throws IOException {
		return NacitacImageMetadata.precti(new ByteArrayInputStream(fotka), fotka.length, "fotka.dng");
	}

	private KesBag nacti(final File... soubory) throws Exception {
		final KesoidImportBuilder builder = new KesoidImportBuilder(new Genom(), new GccomNick("Ja", 42), progress, new KesoidPluginManager());
		builder.init();
		final NacitacImageMetadata nacitac = new NacitacImageMetadata();
		for (final File soubor : soubory) {
			builder.setCurrentlyLoading(new KeFile(new FileAndTime(soubor, 0), new Root(soubor.getParentFile(), new Root.Def(0, null, null))), true);
			nacitac.nacti(soubor, builder, new CompletableFuture<Void>(), progress);
		}
		builder.done();
		return builder.getKesBag();
	}
}
