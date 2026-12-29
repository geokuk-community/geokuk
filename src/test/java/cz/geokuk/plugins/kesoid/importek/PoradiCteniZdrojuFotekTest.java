package cz.geokuk.plugins.kesoid.importek;

import static com.google.common.truth.Truth.assertThat;

import java.io.File;
import java.nio.file.Files;
import java.util.*;
import java.util.concurrent.CompletableFuture;

import org.junit.*;
import org.junit.rules.TemporaryFolder;

import cz.geokuk.plugins.kesoid.genetika.Genom;
import cz.geokuk.util.file.Filex;

/** Zdroj fotek, který se ještě nikdy celý nepřečetl, se čte až po ostatních zdrojích, menší nový dřív než velký. */
public class PoradiCteniZdrojuFotekTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private final Genom genom = new Genom();
	private final MultiNacitac nacitac = new MultiNacitac(ZapojeniIndexuFotekTest.model());
	/** Zdroje fotek v pořadí, v jakém se začaly číst. */
	private final Set<File> zacaly = new LinkedHashSet<>();
	private File kese;

	@Before
	public void data() throws Exception {
		kese = tmp.newFolder("kese");
		Files.writeString(new File(kese, "a.gpx").toPath(),
				"<?xml version=\"1.0\"?><gpx version=\"1.0\" creator=\"t\" xmlns=\"http://www.topografix.com/GPX/1/0\"><wpt lat=\"50\" lon=\"15\"><name>B1</name></wpt></gpx>");
		nacitac.getRegistr().setPosluchac(() -> {
			for (final StavPolozky p : nacitac.getRegistr().getSnimek().getPolozky(TypZdroje.FOTKY)) {
				if (p.getStav() == StavZdroje.NACITA_SE) {
					zacaly.add(p.getSoubor());
				}
			}
		});
	}

	private File slozka(final String jmeno, final int fotek, final long casZmeny) throws Exception {
		final File slozka = tmp.newFolder(jmeno);
		for (int i = 0; i < fotek; i++) {
			final File f = new File(slozka, jmeno + i + ".nef");
			Files.write(f.toPath(), VzorkyFotek.tiff(100 + i));
			assertThat(f.setLastModified(casZmeny)).isTrue();
		}
		assertThat(slozka.setLastModified(casZmeny)).isTrue();
		return slozka;
	}

	private static ZdrojFotek zdroj(final String id, final File slozka) {
		return ZdrojFotek.novy(id, id, new Filex(slozka, false, true));
	}

	/** Jako program: po načtení bez fotek hned načte i fotky. */
	private void nacti(final ZdrojFotek... zdroje) throws Exception {
		nacitac.setRootDirs(false, kese, null, null, null, null, List.of(zdroje), Collections.<File>emptySet());
		nacitac.nacti(new CompletableFuture<Void>(), genom);
		while (nacitac.isCekajiFotky()) {
			nacitac.nacti(new CompletableFuture<Void>(), genom);
		}
	}

	@Test
	public void novyVelkyZdrojSeCtePosledni() throws Exception {
		final File stary = slozka("stary", 1, 1_000_000_000_000L);
		nacti(zdroj("f1", stary));
		assertThat((Iterable<File>) zacaly).containsExactly(stary);

		final File velky = slozka("velky", 3, 3_000_000_000_000L);
		final File maly = slozka("maly", 2, 2_000_000_000_000L);
		final File pridana = new File(stary, "pridana.nef");
		Files.write(pridana.toPath(), VzorkyFotek.tiff(300));
		assertThat(pridana.setLastModified(1_000_000_000_000L)).isTrue();
		zacaly.clear();
		nacti(zdroj("f1", stary), zdroj("f2", velky), zdroj("f3", maly));
		assertThat((Iterable<File>) zacaly).containsExactly(stary, maly, velky).inOrder();
	}
}
