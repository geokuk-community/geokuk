package cz.geokuk.plugins.kesoid.mvc;

import java.io.File;

import org.junit.After;
import org.junit.Assert;
import org.junit.Test;

import cz.geokuk.core.program.FPref;
import cz.geokuk.framework.MyPreferences;
import cz.geokuk.util.file.Filex;

/** Výchozí datová složka GeoGetu: na Windows beze změny, jinde smysluplná cesta ve Wine; uložené nastavení zůstane. */
public class GeogetVychoziSlozkaTest {

	private final MyPreferences pref = MyPreferences.current().node("test-geoget-vychozi");
	private final KesoidModel model = new KesoidModel() {
		@Override
		protected MyPreferences currPrefe() {
			return pref;
		}
	};

	@After
	public void uklid() throws Exception {
		pref.removeNode();
	}

	@Test
	public void naWindowsBezeZmeny() {
		Assert.assertEquals(new File("C:\\geoget\\data"), KesoidUmisteniSouboru.vychoziSlozkaGeogetu("Windows 10", new File("C:\\Users\\kuk")));
		Assert.assertEquals(new File("C:\\geoget\\data"), KesoidUmisteniSouboru.vychoziSlozkaGeogetu("Windows 11", new File("C:\\Users\\kuk")));
	}

	@Test
	public void jindeVeWine() {
		final File home = new File("kuk").getAbsoluteFile();
		for (final String os : new String[] { "Linux", "Mac OS X" }) {
			final File slozka = KesoidUmisteniSouboru.vychoziSlozkaGeogetu(os, home);
			Assert.assertEquals(os, new File(home, ".wine/drive_c/geoget/data"), slozka);
			Assert.assertTrue(os, slozka.isAbsolute());
			Assert.assertTrue(os, slozka.toPath().endsWith(java.nio.file.Paths.get(".wine", "drive_c", "geoget", "data")));
			Assert.assertNotEquals(os, new File("C:\\geoget\\data"), slozka);
		}
	}

	@Test
	public void vychoziSlozkaJeNeaktivni() {
		Assert.assertFalse(KesoidUmisteniSouboru.GEOGET_DATA_DIR.isActive());
	}

	/** Uložené nastavení, i původní výchozí „C:\geoget\data“ uložené mimo Windows, se načte beze změny. */
	@Test
	public void ulozeneNastaveniZustane() {
		for (final Filex ulozena : new Filex[] { new Filex(new File("C:\\geoget\\data"), false, false), new Filex(new File("/data/geoget"), false, true) }) {
			pref.node(FPref.UMISTENI_SOUBORU_node).putFilex(FPref.GEOGET_DATA_DIR_value, ulozena);
			// Uložená hodnota se čte jako dosud (relativní cesta vůči složce programu), výchozí složka do ní nevstoupí.
			final Filex ulozenaVNastaveni = pref.node(FPref.UMISTENI_SOUBORU_node).getFilex(FPref.GEOGET_DATA_DIR_value, null);
			final Filex nactena = model.loadUmisteniSouboru().getGeogetDataDir();
			Assert.assertEquals(ulozenaVNastaveni.getFile(), nactena.getFile());
			Assert.assertEquals(ulozena.isActive(), nactena.isActive());
		}
	}

	@Test
	public void bezUlozenehoNastaveniVychozi() {
		Assert.assertEquals(KesoidUmisteniSouboru.GEOGET_DATA_DIR.getFile(), model.loadUmisteniSouboru().getGeogetDataDir().getFile());
	}
}
