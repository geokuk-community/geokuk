package cz.geokuk.plugins.kesoid.mapicon;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.*;
import org.junit.rules.TemporaryFolder;

import cz.geokuk.framework.Atom;

/** Chybějící vybraná sada ikon nesmí zablokovat načtení ikon ani keší. */
public class IkonNacitacLoaderTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	@Test
	public void chybejiciSadaSeNahradiStandardni() throws Exception {
		final IkonBag bag = new IkonNacitacLoader().nacti(true, Atom.valueOf(ASada.class, "Neexistující sada"), Zvyrazneni.VYCHOZI);
		Assert.assertNotNull(bag);
		Assert.assertEquals(ASada.STANDARD.name(), bag.getSada().getName());
	}

	/** Genom je součástí kontextu načtených keší; nový by při změně zvýraznění vynutil přečtení všech zdrojů. */
	@Test
	public void zmenaZvyrazneniZachovaGenom() throws Exception {
		final IkonNacitacLoader loader = new IkonNacitacLoader();
		final IkonBag prvni = loader.nacti(true, ASada.STANDARD, Zvyrazneni.VYCHOZI);
		final IkonBag druhy = loader.nacti(true, ASada.STANDARD, Zvyrazneni.BEZ);
		Assert.assertNotSame(prvni, druhy);
		Assert.assertSame(prvni.getGenom(), druhy.getGenom());
	}

	/** Vlastní ikona s krátkým jménem terénu a obtížnosti nesmí shodit celou sadu, bez ní se nenačtou ani keše. */
	@Test
	public void vlastniIkonaPodleTerenuAObtiznosti() throws Exception {
		final File moje = tmp.getRoot().getAbsoluteFile();
		final Path vrstva = moje.toPath().resolve("map/Standard/skloNormal/5typy");
		Files.createDirectories(vrstva);
		Files.write(vrstva.resolve("Geocache_ter45_dif25.png"), new byte[0]);
		final IkonNacitacLoader loader = new IkonNacitacLoader();
		loader.setImageMyDir(moje);
		Assert.assertNotNull(loader.nacti(true, ASada.STANDARD, Zvyrazneni.VYCHOZI));
	}
}
