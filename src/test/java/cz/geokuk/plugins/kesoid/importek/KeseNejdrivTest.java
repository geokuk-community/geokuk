package cz.geokuk.plugins.kesoid.importek;

import static com.google.common.truth.Truth.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.io.File;
import java.nio.file.Files;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Collectors;

import org.junit.*;
import org.junit.rules.TemporaryFolder;

import cz.geokuk.plugins.kesoid.KesBag;
import cz.geokuk.plugins.kesoid.Wpt;
import cz.geokuk.plugins.kesoid.genetika.Genom;
import cz.geokuk.plugins.kesoid.mvc.KesoidModel;
import cz.geokuk.util.file.Filex;
import cz.geokuk.util.file.KeFile;

/** Po startu se nejdřív načtou keše bez složek zdrojů fotek, hned potom znovu i s fotkami. */
public class KeseNejdrivTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private final Genom genom = new Genom();
	/** Zdroj b.gpx je vypnutý. */
	private final AtomicBoolean bVypnuto = new AtomicBoolean();
	private final KesoidModel model = model();
	private final MultiNacitac nacitac = new MultiNacitac(model);
	private File kese;
	private File fotky;

	@Before
	public void data() throws Exception {
		kese = tmp.newFolder("kese");
		fotky = tmp.newFolder("fotky");
		Files.writeString(new File(kese, "a.gpx").toPath(),
				"<?xml version=\"1.0\"?><gpx version=\"1.0\" creator=\"t\" xmlns=\"http://www.topografix.com/GPX/1/0\"><wpt lat=\"50\" lon=\"15\"><name>B1</name></wpt></gpx>");
		Files.write(new File(fotky, "a.nef").toPath(), VzorkyFotek.tiff(100));
	}

	private KesoidModel model() {
		final KesoidModel m = spy(ZapojeniIndexuFotekTest.model());
		doAnswer(i -> !(bVypnuto.get() && ((File) i.getArgument(0)).getName().equals("b.gpx"))).when(m).maSeNacist(any(File.class));
		doAnswer(i -> !(bVypnuto.get() && ((KeFile) i.getArgument(0)).getFile().getName().equals("b.gpx"))).when(m).maSeNacist(any(KeFile.class));
		return m;
	}

	private List<String> nacti(final File slozkaGpx) throws Exception {
		return nacti(slozkaGpx, new CompletableFuture<Void>());
	}

	private List<String> nacti(final File slozkaGpx, final CompletableFuture<Void> future) throws Exception {
		nacitac.setRootDirs(false, slozkaGpx, null, null, null, null, fotky, PriponyFotek.VYCHOZI, Collections.<File>emptySet());
		final KesBag bag = nacitac.nacti(future, genom);
		return bag == null ? null : bag.getWpts().stream().map((final Wpt w) -> new File(w.getName()).getName()).sorted().collect(Collectors.toList());
	}

	private void druhaKes() throws Exception {
		Files.writeString(new File(kese, "b.gpx").toPath(),
				"<?xml version=\"1.0\"?><gpx version=\"1.0\" creator=\"t\" xmlns=\"http://www.topografix.com/GPX/1/0\"><wpt lat=\"50\" lon=\"15.1\"><name>B2</name></wpt></gpx>");
	}

	/**
	 * Vypnutý zdroj během prvního čtení fotek zmizí hned: zrušené čtení fotek nahradí rychlé načtení keší bez fotek, fotky se pak dočtou bez nového průchodu
	 * disku.
	 */
	@Test
	public void vypnutiZdrojeBehemPrvnihoCteniFotekNecekaNaFotky() throws Exception {
		druhaKes();
		nacitac.nejdrivBezFotek();
		assertThat(nacti(kese)).containsExactly("B1", "B2");
		// Čtení fotek zruší přepnutí zdroje.
		final CompletableFuture<Void> zrusene = new CompletableFuture<>();
		zrusene.cancel(false);
		assertThat(nacti(kese, zrusene)).isNull();
		bVypnuto.set(true);
		nacitac.zmenaZapnuti();

		assertThat(nacti(kese)).containsExactly("B1");
		assertThat(nacitac.isCekajiFotky()).isTrue();
		assertThat(nacti(kese)).containsExactly("B1", "a.nef");
		assertThat(nacitac.isCekajiFotky()).isFalse();
	}

	/** Po zobrazení fotek přepnutí zdroje fotky nevynechá. */
	@Test
	public void vypnutiZdrojePoNacteniFotekJeNecha() throws Exception {
		druhaKes();
		nacitac.nejdrivBezFotek();
		assertThat(nacti(kese)).containsExactly("B1", "B2");
		assertThat(nacti(kese)).containsExactly("B1", "B2", "a.nef");
		bVypnuto.set(true);
		nacitac.zmenaZapnuti();
		assertThat(nacti(kese)).containsExactly("B1", "a.nef");
		assertThat(nacitac.isCekajiFotky()).isFalse();
	}

	@Test
	public void kesePredFotkami() throws Exception {
		nacitac.nejdrivBezFotek();
		assertThat(nacti(kese)).containsExactly("B1");
		assertThat(nacitac.isCekajiFotky()).isTrue();
		assertThat(nacitac.getSlozkyFotek()).isEmpty();
		assertThat(nacitac.getRegistr().getSnimek().getProblemSlozky(TypZdroje.FOTKY)).isNull();

		assertThat(nacti(kese)).containsExactly("B1", "a.nef");
		assertThat(nacitac.isCekajiFotky()).isFalse();
		assertThat(nacti(kese)).isNull();
	}

	/** Fotky ve složce zdroje Fotky, které najde i složka GPX, přijdou až se zdrojem Fotky. */
	@Test
	public void fotkyVeSlozceGpxTakeAzPotom() throws Exception {
		nacitac.nejdrivBezFotek();
		assertThat(nacti(tmp.getRoot())).containsExactly("B1");
		assertThat(nacti(tmp.getRoot())).containsExactly("B1", "a.nef");
	}

	/** Se dvěma zdroji fotek v různých složkách vynechá první načítání obě složky a fotky obou přijdou až potom. */
	@Test
	public void dvaZdrojeFotekAzPoKesich() throws Exception {
		final File mobil = tmp.newFolder("mobil");
		Files.write(new File(mobil, "PXL_1.nef").toPath(), VzorkyFotek.tiff(101));
		final List<ZdrojFotek> zdroje = List.of(ZdrojFotek.novy("f1", "Foťák", new Filex(fotky, false, true)),
				ZdrojFotek.novy("f2", "Mobil", new Filex(mobil, false, true)));
		nacitac.nejdrivBezFotek();
		nacitac.setRootDirs(false, tmp.getRoot(), null, null, null, null, zdroje, Collections.<File>emptySet());
		assertThat(jmena(nacitac.nacti(new CompletableFuture<Void>(), genom))).containsExactly("B1");
		assertThat(nacitac.isCekajiFotky()).isTrue();
		nacitac.setRootDirs(false, tmp.getRoot(), null, null, null, null, zdroje, Collections.<File>emptySet());
		assertThat(jmena(nacitac.nacti(new CompletableFuture<Void>(), genom))).containsExactly("B1", "PXL_1.nef", "a.nef");
		assertThat(nacitac.getSlozkyFotek()).hasSize(2);
	}

	private static List<String> jmena(final KesBag bag) {
		return bag.getWpts().stream().map((final Wpt w) -> new File(w.getName()).getName()).sorted().collect(Collectors.toList());
	}

	@Test
	public void bezZdrojeFotekNicNececka() throws Exception {
		nacitac.nejdrivBezFotek();
		nacitac.setRootDirs(false, kese, null, null, null, null, null, PriponyFotek.VYCHOZI, Collections.<File>emptySet());
		assertThat(nacitac.nacti(new CompletableFuture<Void>(), genom).getWpts()).hasSize(1);
		assertThat(nacitac.isCekajiFotky()).isFalse();
	}
}
