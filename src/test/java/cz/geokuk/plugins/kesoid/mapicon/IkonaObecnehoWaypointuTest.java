package cz.geokuk.plugins.kesoid.mapicon;

import java.io.*;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import org.junit.*;
import org.junit.rules.TemporaryFolder;

import cz.geokuk.framework.Atom;
import cz.geokuk.plugins.kesoid.Wpt;
import cz.geokuk.plugins.kesoid.genetika.Genotyp;
import cz.geokuk.plugins.kesoid.kind.simplewaypoint.SimpleWaypoint;

/**
 * Obecný waypoint z databáze má sym podle typu kešoidu ve zdroji (#932, Z4). Typ s ikonou dostane ikonu typu, typ bez ikony obecnou ikonu; ikona se hledá jen podle sym,
 * ne podle druhu kešoidu.
 */
public class IkonaObecnehoWaypointuTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	@Test
	public void sadaStandard() throws Exception {
		final IkonBag bag = new IkonNacitacLoader().nacti(true, ASada.STANDARD, Zvyrazneni.VYCHOZI);
		Assert.assertEquals("gc!Traditional Cache.gif", ikona(bag, "Traditional Cache"));
		Assert.assertEquals("typ bez ikony dostane obecnou ikonu", "_p3.png", ikona(bag, "Project APE Cache"));
		Assert.assertEquals("dnešní sym výlevky", "_p3.png", ikona(bag, "Waypoint"));
	}

	@Test
	public void sadaRoze() throws Exception {
		final File map = tmp.newFolder("map");
		rozbal(new File("testData/roze.zip"), map);
		final IkonNacitacLoader loader = new IkonNacitacLoader();
		loader.setImageMyDir(tmp.getRoot());
		final IkonBag bag = loader.nacti(true, Atom.valueOf(ASada.class, "roze"), Zvyrazneni.VYCHOZI);
		Assert.assertEquals("roze", bag.getSada().getName());
		Assert.assertEquals("gc!Traditional Cache.gif", ikona(bag, "Traditional Cache"));
		Assert.assertEquals("typ bez ikony dostane obecnou ikonu", "_p3.png", ikona(bag, "Project APE Cache"));
	}

	/** Soubor ikony vrstvy typů, kterou dostane obecný waypoint se sym. */
	private static String ikona(final IkonBag bag, final String sym) throws UnsupportedEncodingException {
		final Wpt wpt = new Wpt();
		wpt.setSym(sym);
		new SimpleWaypoint().addWpt(wpt);
		wpt.computeGenotypIfNotExistsForAllRing(bag.getGenom());
		final Genotyp genotyp = wpt.getGenotyp();
		for (final SkloAplikant aplikant : bag.getSada().getSkloAplikanti()) {
			for (final Vrstva vrstva : aplikant.sklo.vrstvy) {
				if ("5typy".equals(vrstva.nazev)) {
					final IconDef def = vrstva.locate(genotyp);
					Assert.assertNotNull("ikona pro " + sym, def);
					final String cesta = URLDecoder.decode(def.idp.url.getPath(), "UTF-8");
					return cesta.substring(cesta.lastIndexOf('/') + 1);
				}
			}
		}
		throw new AssertionError("sada nemá vrstvu 5typy");
	}

	private static void rozbal(final File zip, final File kam) throws IOException {
		try (ZipInputStream in = new ZipInputStream(new FileInputStream(zip), StandardCharsets.UTF_8)) {
			for (ZipEntry e; (e = in.getNextEntry()) != null;) {
				final File f = new File(kam, e.getName());
				if (!f.getCanonicalPath().startsWith(kam.getCanonicalPath() + File.separator)) {
					throw new IOException("položka mimo složku: " + e.getName());
				}
				if (e.isDirectory()) {
					f.mkdirs();
				} else {
					f.getParentFile().mkdirs();
					Files.copy(in, f.toPath());
				}
			}
		}
	}
}
