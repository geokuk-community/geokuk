package cz.geokuk.plugins.kesoid.importek;

import static com.google.common.truth.Truth.assertThat;
import static org.mockito.ArgumentMatchers.anySet;
import static org.mockito.Mockito.*;

import java.io.File;
import java.nio.file.Files;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.*;
import org.junit.rules.TemporaryFolder;

import cz.geokuk.plugins.kesoid.KesBag;
import cz.geokuk.plugins.kesoid.genetika.Genom;
import cz.geokuk.plugins.kesoid.mvc.KesoidModel;
import cz.geokuk.util.file.Filex;

/** Zdroj fotek, který se ještě nikdy celý nepřečetl, nese načtený bag, aby jeho fotky z rozečteného indexu nebyly u nálezu. */
public class NedocteneZdrojeFotekTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private final Genom genom = new Genom();
	/** Záznamy zdrojů, které by program uložil do nastavení. */
	private final AtomicReference<Set<String>> casy = new AtomicReference<>(Set.of());
	private final KesoidModel model = model();
	private File kese;
	private File fotky;
	private List<ZdrojFotek> zdroje;

	@Before
	public void data() throws Exception {
		kese = tmp.newFolder("kese");
		fotky = tmp.newFolder("fotky");
		Files.writeString(new File(kese, "a.gpx").toPath(),
				"<?xml version=\"1.0\"?><gpx version=\"1.0\" creator=\"t\" xmlns=\"http://www.topografix.com/GPX/1/0\"><wpt lat=\"50\" lon=\"15\"><name>B1</name></wpt></gpx>");
		Files.write(new File(fotky, "a.nef").toPath(), VzorkyFotek.tiff(100));
		zdroje = List.of(ZdrojFotek.novy("f1", "Fotky", new Filex(fotky, false, true)));
	}

	private KesoidModel model() {
		final KesoidModel m = spy(ZapojeniIndexuFotekTest.model());
		doAnswer(i -> casy.get()).when(m).getCasyDatZdroju();
		doAnswer(i -> {
			final Set<String> zaznamy = i.getArgument(0);
			casy.set(Set.copyOf(zaznamy));
			return null;
		}).when(m).setCasyDatZdroju(anySet());
		return m;
	}

	private KesBag nacti(final MultiNacitac nacitac) throws Exception {
		nacitac.setRootDirs(false, kese, null, null, null, null, zdroje, Collections.<File>emptySet());
		return nacitac.nacti(new CompletableFuture<Void>(), genom);
	}

	@Test
	public void novyZdrojJeNedoctenyDokudSeCelyNeprecte() throws Exception {
		final MultiNacitac nacitac = new MultiNacitac(model);
		nacitac.nejdrivBezFotek();
		assertThat(nacti(nacitac).getNedocteneZdrojeFotek()).containsExactly(fotky);
		final KesBag sFotkami = nacti(nacitac);
		assertThat(sFotkami.getWpts()).hasSize(2);
		assertThat(sFotkami.getNedocteneZdrojeFotek()).isEmpty();
	}

	/** Zdroj přečtený v minulém běhu programu je dočtený i v rychlém načtení bez fotek po startu. */
	@Test
	public void zdrojPrectenyMinuleJeDoctenyHnedPoStartu() throws Exception {
		assertThat(nacti(new MultiNacitac(model)).getNedocteneZdrojeFotek()).isEmpty();

		final MultiNacitac poStartu = new MultiNacitac(model);
		poStartu.nejdrivBezFotek();
		final KesBag bezFotek = nacti(poStartu);
		assertThat(bezFotek.getWpts()).hasSize(1);
		assertThat(bezFotek.getNedocteneZdrojeFotek()).isEmpty();
		assertThat((Iterable<String>) casy.get()).hasSize(2);
	}

	/** Zdroj uvnitř jiného zdroje, jehož fotky patří tomu prvnímu, žádné fotky nemá a nečeká se na něj. */
	@Test
	public void vnorenyZdrojBezFotekNeniNedocteny() throws Exception {
		final File mobil = new File(fotky, "mobil");
		assertThat(mobil.mkdir()).isTrue();
		Files.write(new File(mobil, "m.nef").toPath(), VzorkyFotek.tiff(200));
		zdroje = List.of(zdroje.get(0), ZdrojFotek.novy("f2", "Fotky z mobilu", new Filex(mobil, false, true)));
		final KesBag bag = nacti(new MultiNacitac(model));
		assertThat(bag.getWpts()).hasSize(3);
		assertThat(bag.getNedocteneZdrojeFotek()).isEmpty();
	}
}
