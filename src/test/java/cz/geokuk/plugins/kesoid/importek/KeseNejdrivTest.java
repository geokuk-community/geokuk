package cz.geokuk.plugins.kesoid.importek;

import static com.google.common.truth.Truth.assertThat;

import java.io.File;
import java.nio.file.Files;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

import org.junit.*;
import org.junit.rules.TemporaryFolder;

import cz.geokuk.plugins.kesoid.KesBag;
import cz.geokuk.plugins.kesoid.Wpt;
import cz.geokuk.plugins.kesoid.genetika.Genom;
import cz.geokuk.util.file.Filex;

/** Po startu se nejdřív načtou keše bez složek zdrojů fotek, hned potom znovu i s fotkami. */
public class KeseNejdrivTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private final Genom genom = new Genom();
	private final MultiNacitac nacitac = new MultiNacitac(ZapojeniIndexuFotekTest.model());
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

	private List<String> nacti(final File slozkaGpx) throws Exception {
		nacitac.setRootDirs(false, slozkaGpx, null, null, null, null, fotky, PriponyFotek.VYCHOZI, Collections.<File>emptySet());
		final KesBag bag = nacitac.nacti(new CompletableFuture<Void>(), genom);
		return bag == null ? null : bag.getWpts().stream().map((final Wpt w) -> new File(w.getName()).getName()).sorted().collect(Collectors.toList());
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
