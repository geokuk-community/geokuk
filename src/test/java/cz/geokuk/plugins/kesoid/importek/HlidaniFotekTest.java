package cz.geokuk.plugins.kesoid.importek;

import static com.google.common.truth.Truth.assertThat;

import java.io.File;
import java.nio.file.Files;
import java.util.*;
import java.util.concurrent.CompletableFuture;

import org.junit.*;
import org.junit.rules.TemporaryFolder;
import org.mockito.Mockito;

import cz.geokuk.plugins.kesoid.KesBag;
import cz.geokuk.plugins.kesoid.genetika.Genom;
import cz.geokuk.plugins.kesoid.mvc.KesoidModel;
import cz.geokuk.util.file.KeFile;

/** Nová fotka se pozná podle času složky a fotky, které pořád přibývají, se načtou najednou. */
public class HlidaniFotekTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private final Genom genom = new Genom();
	private final MultiNacitac nacitac = new MultiNacitac(ZapojeniIndexuFotekTest.model());
	private long ted = 1_000_000;

	@Before
	public void nactiPrvniFotku() throws Exception {
		nacitac.hodiny = () -> ted;
		nacitac.setRootDirs(true, tmp.getRoot(), null, null, Collections.<File>emptySet());
		fotka("a.nef", 100);
		assertThat(nacti().getWpts()).hasSize(1);
	}

	private File fotka(final String jmeno, final int navic) throws Exception {
		final File soubor = new File(tmp.getRoot(), jmeno);
		Files.createDirectories(soubor.getParentFile().toPath());
		Files.write(soubor.toPath(), VzorkyFotek.tiff(navic));
		assertThat(soubor.setLastModified(1_000_000_000_000L)).isTrue(); // kopie má čas původní fotky
		return soubor;
	}

	private KesBag nacti() throws Exception {
		return nacitac.nacti(new CompletableFuture<Void>(), genom);
	}

	private long kontrola() {
		return nacitac.getRegistr().getSnimek().kontrolaZmenenych();
	}

	@Test
	public void noveFotkySeNactouAzPrestanouPribyvat() throws Exception {
		fotka("b.nef", 100);
		assertThat(nacti()).isNull();
		assertThat(kontrola()).isEqualTo(ted + MultiNacitac.KLID_FOTEK_MS);
		ted += 4_000;
		fotka("c.nef", 100);
		assertThat(nacti()).isNull();
		ted += 4_000;
		assertThat(nacti()).isNull();
		ted += 1_000;
		assertThat(nacti().getWpts()).hasSize(3);
		assertThat(kontrola()).isEqualTo(StavZdroju.ZMENA_KONTROLA);
		assertThat(nacti()).isNull();
	}

	@Test
	public void pribyvajiciFotkySeNactouNejpozdejiPoMinute() throws Exception {
		final long zacatek = ted;
		KesBag bag = null;
		for (int i = 0; bag == null; i++) {
			fotka("nova" + i + ".nef", 100);
			bag = nacti();
			ted += 3_000;
			assertThat(ted - zacatek).isAtMost(66_000L);
		}
		assertThat(ted - zacatek).isEqualTo(MultiNacitac.NEJDELSI_ODKLAD_FOTEK_MS + 3_000);
	}

	@Test
	public void prepsanaASmazanaFotkaTakePocka() throws Exception {
		final File a = fotka("a.nef", 200);
		assertThat(nacti()).isNull();
		ted += MultiNacitac.KLID_FOTEK_MS;
		assertThat(nacti().getWpts()).hasSize(1);
		assertThat(a.delete()).isTrue();
		assertThat(nacti()).isNull();
		ted += MultiNacitac.KLID_FOTEK_MS;
		assertThat(nacti().getWpts()).isEmpty();
	}

	@Test
	public void nacistHnedAZmenaJinehoSouboruNecekaji() throws Exception {
		fotka("b.nef", 100);
		assertThat(nacti()).isNull();
		nacitac.nactiHned();
		assertThat(nacti().getWpts()).hasSize(2);

		fotka("c.nef", 100);
		Files.writeString(new File(tmp.getRoot(), "body.gpx").toPath(),
				"<?xml version=\"1.0\"?><gpx version=\"1.0\" creator=\"t\" xmlns=\"http://www.topografix.com/GPX/1/0\"><wpt lat=\"50\" lon=\"15\"><name>B1</name></wpt></gpx>");
		assertThat(nacti().getWpts()).hasSize(4);
	}

	/** Zapnutí zdroje nečeká, ani když zrovna přibyla fotka. */
	@Test
	public void zapnutiZdrojeNeceka() throws Exception {
		final File a = new File(tmp.getRoot(), "a.nef");
		final KesoidModel model = Mockito.spy(ZapojeniIndexuFotekTest.model());
		final Set<File> vypnute = new HashSet<>(Set.of(a));
		Mockito.doAnswer(i -> !vypnute.contains(i.<File>getArgument(0))).when(model).maSeNacist(Mockito.any(File.class));
		Mockito.doAnswer(i -> !vypnute.contains(i.<KeFile>getArgument(0).getFile())).when(model).maSeNacist(Mockito.any(KeFile.class));
		final MultiNacitac vypnuty = new MultiNacitac(model);
		vypnuty.hodiny = () -> ted;
		vypnuty.setRootDirs(true, tmp.getRoot(), null, null, Collections.<File>emptySet());
		assertThat(vypnuty.nacti(new CompletableFuture<Void>(), genom).getWpts()).isEmpty();

		fotka("b.nef", 100);
		vypnute.clear();
		assertThat(vypnuty.nacti(new CompletableFuture<Void>(), genom).getWpts()).hasSize(2);
	}

	@Test
	public void hlidajiSeSlozkyFotekAzPoKoren() {
		final RegistrStavuZdroju registr = new RegistrStavuZdroju();
		final File koren = new File("data", "gpx");
		final File fotka = new File(koren, "2026/leto/a.jpg");
		final File vypnuta = new File(koren, "stare/b.jpg");
		final File gpx = new File(koren, "kese/c.gpx");
		registr.prepis(Arrays.asList(fotka, vypnuta, gpx), f -> TypZdroje.GPX, File::getName, f -> f != vypnuta, t -> false, f -> 0L);
		assertThat((Iterable<File>) HlidaniDatabazi.slozkyFotek(registr.getSnimek(), koren, null)).containsExactly(new File(koren, "2026/leto"), new File(koren, "2026"), koren);
		assertThat((Iterable<File>) HlidaniDatabazi.slozkyFotek(registr.getSnimek(), null, null)).isEmpty();
	}

	/** Přidání a smazání fotky změní otisk složky. */
	@Test
	public void zmenaVeSlozceZmeniJejiOtisk() throws Exception {
		final HlidaniDatabazi hlidani = new HlidaniDatabazi(f -> null);
		final Set<File> slozky = Set.of(tmp.getRoot());
		assertThat(tmp.getRoot().setLastModified(1_000_000_000_000L)).isTrue();
		assertThat(hlidani.zmenilaSe(HlidaniDatabazi.otisky(slozky))).isFalse();
		final File b = fotka("b.nef", 100);
		assertThat(hlidani.zmenilaSe(HlidaniDatabazi.otisky(slozky))).isTrue();
		assertThat(hlidani.zmenilaSe(HlidaniDatabazi.otisky(slozky))).isFalse();
		assertThat(tmp.getRoot().setLastModified(1_000_000_000_000L)).isTrue();
		hlidani.zmenilaSe(HlidaniDatabazi.otisky(slozky));
		assertThat(b.delete()).isTrue();
		assertThat(hlidani.zmenilaSe(HlidaniDatabazi.otisky(slozky))).isTrue();
	}
}
