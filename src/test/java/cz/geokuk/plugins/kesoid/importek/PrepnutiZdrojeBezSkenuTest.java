package cz.geokuk.plugins.kesoid.importek;

import static com.google.common.truth.Truth.assertThat;

import java.io.File;
import java.nio.file.Files;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

import org.junit.*;
import org.junit.rules.TemporaryFolder;
import org.mockito.Mockito;

import cz.geokuk.plugins.kesoid.KesBag;
import cz.geokuk.plugins.kesoid.Wpt;
import cz.geokuk.plugins.kesoid.genetika.Genom;
import cz.geokuk.plugins.kesoid.mvc.KesoidModel;
import cz.geokuk.util.file.KeFile;

/** Zapnutí a vypnutí zdroje neprochází znovu disk ani nekontroluje každou fotku; změny na disku najde až pravidelná kontrola. */
public class PrepnutiZdrojeBezSkenuTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private final Genom genom = new Genom();
	private final Set<File> vypnute = new HashSet<>();
	private MultiNacitac nacitac;
	private File kese;
	private File fotky;

	@Before
	public void nacti() throws Exception {
		kese = tmp.newFolder("kese");
		fotky = tmp.newFolder("fotky");
		final KesoidModel model = Mockito.spy(ZapojeniIndexuFotekTest.model());
		Mockito.doAnswer(i -> !vypnute.contains(i.<File>getArgument(0))).when(model).maSeNacist(Mockito.any(File.class));
		Mockito.doAnswer(i -> !vypnute.contains(i.<KeFile>getArgument(0).getFile())).when(model).maSeNacist(Mockito.any(KeFile.class));
		nacitac = new MultiNacitac(model);
		Files.write(new File(fotky, "a.nef").toPath(), VzorkyFotek.tiff(100));
		gpx("a.gpx", "B1");
		kontrola();
	}

	private File gpx(final String jmeno, final String bod) throws Exception {
		return gpx(kese, jmeno, bod);
	}

	private static File gpx(final File slozka, final String jmeno, final String bod) throws Exception {
		final File soubor = new File(slozka, jmeno);
		Files.writeString(soubor.toPath(), "<?xml version=\"1.0\"?><gpx version=\"1.0\" creator=\"t\" xmlns=\"http://www.topografix.com/GPX/1/0\"><wpt lat=\"50\" lon=\"15\"><name>"
				+ bod + "</name></wpt></gpx>");
		return soubor;
	}

	/** Pravidelná kontrola změn: stejné složky, sken disku. */
	private List<String> kontrola() throws Exception {
		nacitac.setRootDirs(false, kese, null, null, null, null, fotky, PriponyFotek.VYCHOZI, Collections.<File>emptySet());
		return jmena(nacitac.nacti(new CompletableFuture<Void>(), genom));
	}

	private List<String> prepnuti() throws Exception {
		nacitac.zmenaZapnuti();
		return nacti(false, kese);
	}

	private List<String> nacti(final boolean prenacti, final File slozkaKesi) throws Exception {
		nacitac.setRootDirs(prenacti, slozkaKesi, null, null, null, null, fotky, PriponyFotek.VYCHOZI, Collections.<File>emptySet());
		return jmena(nacitac.nacti(new CompletableFuture<Void>(), genom));
	}

	private static List<String> jmena(final KesBag bag) {
		return bag == null ? null : bag.getWpts().stream().map((final Wpt w) -> new File(w.getName()).getName()).sorted().collect(Collectors.toList());
	}

	@Test
	public void prepnutiVezmeSouboryZPoslednihoSkenu() throws Exception {
		final File a = new File(kese, "a.gpx");
		gpx("b.gpx", "B2");
		vypnute.add(a);
		assertThat(prepnuti()).containsExactly("a.nef");
		vypnute.clear();
		assertThat(prepnuti()).containsExactly("B1", "a.nef");
		assertThat(kontrola()).containsExactly("B1", "B2", "a.nef");
	}

	@Test
	public void prepnutiFotekTakeBezSkenu() throws Exception {
		Files.write(new File(fotky, "b.nef").toPath(), VzorkyFotek.tiff(100));
		vypnute.add(fotky);
		assertThat(prepnuti()).containsExactly("B1");
		vypnute.clear();
		assertThat(prepnuti()).containsExactly("B1", "a.nef");
	}

	@Test
	public void prenactiPoPrepnutiProjdeDisk() throws Exception {
		gpx("b.gpx", "B2");
		nacitac.zmenaZapnuti();
		assertThat(nacti(true, kese)).containsExactly("B1", "B2", "a.nef");
	}

	@Test
	public void zmenaSlozkyPoPrepnutiProjdeDisk() throws Exception {
		final File jine = tmp.newFolder("jine");
		gpx(jine, "c.gpx", "C1");
		nacitac.zmenaZapnuti();
		assertThat(nacti(false, jine)).containsExactly("C1", "a.nef");
	}

	@Test
	public void prepnutiPoZmeneSlozkyNevezmeStaryKoren() throws Exception {
		final File jine = tmp.newFolder("jine");
		gpx(jine, "c.gpx", "C1");
		nacitac.setRootDirs(false, jine, null, null, null, null, fotky, PriponyFotek.VYCHOZI, Collections.<File>emptySet());
		nacitac.zmenaZapnuti();
		assertThat(nacti(false, jine)).containsExactly("C1", "a.nef");
	}
}
