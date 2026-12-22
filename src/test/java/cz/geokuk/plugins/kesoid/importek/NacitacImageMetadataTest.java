package cz.geokuk.plugins.kesoid.importek;

import static com.google.common.truth.Truth.assertThat;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.zip.ZipFile;

import org.junit.*;
import org.junit.rules.TemporaryFolder;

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
