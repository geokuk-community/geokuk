package cz.geokuk.plugins.kesoid.mapicon;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import org.junit.*;
import org.junit.rules.TemporaryFolder;

import cz.geokuk.framework.Atom;

/** Chybějící vybraná sada ikon nesmí zablokovat načtení ikon ani keší. */
public class IkonNacitacLoaderTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private void zapis(final String cesta, final String text) throws Exception {
		final File f = new File(tmp.getRoot(), "map/" + cesta);
		Files.createDirectories(f.getParentFile().toPath());
		Files.write(f.toPath(), text.getBytes(StandardCharsets.UTF_8));
	}

	private Sada nacti(final String sada) throws Exception {
		final IkonNacitacLoader loader = new IkonNacitacLoader();
		loader.setImageMyDir(tmp.getRoot());
		final IkonBag bag = loader.nacti(true, Atom.valueOf(ASada.class, sada), Zvyrazneni.BEZ);
		Assert.assertNotNull("bez ikon se nenačtou keše", bag);
		return bag.getSada();
	}

	@Test
	public void vadnyRadekSkelSeVynecha() throws Exception {
		zapis("Moje/skla.txt", "bez tecky\nsklo.NEZNAMA\nsklo.VSE\n");
		zapis("Moje/sklo/vrstva/_.properties", "class=cz.geokuk.api.mapicon.RoundRectDrawer\n");
		final Sada sada = nacti("Moje");
		Assert.assertEquals("Moje", sada.getName());
		Assert.assertEquals(1, sada.skloAplikanti.size());
		Assert.assertEquals(EAplikaceSkla.VSE, sada.skloAplikanti.iterator().next().aplikaceSkla);
	}

	@Test
	public void vadnaIkonaSeVynecha() throws Exception {
		zapis("Moje/skla.txt", "sklo.VSE\n");
		zapis("Moje/groups.properties", "a=\\uXYZW\n");
		zapis("Moje/iconofsada.png", "to není obrázek");
		zapis("Moje/sklo/vrstva/bez.properties", "width=1\n");
		zapis("Moje/sklo/vrstva/neznama.properties", "class=cz.geokuk.Neexistuje\n");
		zapis("Moje/sklo/vrstva/velikost.properties", "class=cz.geokuk.api.mapicon.roundrectdrawer\n");
		zapis("Moje/sklo/vrstva/jina.properties", "class=java.lang.Object\n");
		zapis("Moje/sklo/vrstva/znaky.properties", "class=\\uXYZW\n");
		zapis("Moje/sklo/vrstva/dobra.properties", "class=cz.geokuk.api.mapicon.RoundRectDrawer\n");
		final Sada sada = nacti("Moje");
		Assert.assertEquals("Moje", sada.getName());
		final String alely = sada.skloAplikanti.iterator().next().sklo.vrstvy.get(0).getPouziteAlely().toString();
		Assert.assertTrue(alely, alely.contains("dobra"));
		for (final String vadna : new String[] { "bez", "neznama", "velikost", "jina", "znaky" }) {
			Assert.assertFalse(alely, alely.contains(vadna));
		}
	}

	@Test
	public void sadaBezPouzitelnehoSklaSeNahradiStandardni() throws Exception {
		zapis("Moje/skla.txt", "nesmysl\n");
		Assert.assertEquals(ASada.STANDARD.name(), nacti("Moje").getName());
	}

	/** Soubory ze složky ikon překrývají i sadu Standard. */
	@Test
	public void vadnyPrekryvStandardniSadySeNepouzije() throws Exception {
		zapis("Standard/skla.txt", "nesmysl\n");
		Assert.assertFalse(nacti(ASada.STANDARD.name()).skloAplikanti.isEmpty());
		Assert.assertFalse(nacti("Neexistující sada").skloAplikanti.isEmpty());
	}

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
}
