package cz.geokuk.plugins.kesoid.mvc;

import java.io.File;
import java.util.*;
import java.util.function.*;

import org.junit.*;
import org.junit.rules.TemporaryFolder;

import cz.geokuk.util.file.Filex;

/** Umístění souborů: která změna co znovu načte a kde se hledá složka OpenSAKu. */
public class KesoidUmisteniSouboruTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private static KesoidUmisteniSouboru vychozi() {
		final KesoidUmisteniSouboru u = new KesoidUmisteniSouboru();
		u.setKesDir(slozka("kese"));
		u.setCestyDir(slozka("cesty"));
		u.setGeogetDataDir(slozka("geoget"));
		u.setGsakDataDir(slozka("gsak"));
		u.setOpensakDataDir(slozka("opensak"));
		u.setImage3rdPartyDir(slozka("ostatni"));
		u.setImageMyDir(slozka("moje"));
		u.setAnoGgtFile(slozka("lovim.ggt"));
		u.setNeGgtFile(slozka("tedne.ggt"));
		return u;
	}

	private static Filex slozka(final String jmeno) {
		return new Filex(new File("/data/" + jmeno), false, true);
	}

	/** Každá složka patří právě do jedné skupiny: zdroje keší, ikony, výlet, cesty. */
	@Test
	public void zmenaSlozkySePoznaJenVeSveSkupine() {
		final Map<String, BiConsumer<KesoidUmisteniSouboru, Filex>> zmeny = new LinkedHashMap<>();
		zmeny.put("data kesDir", KesoidUmisteniSouboru::setKesDir);
		zmeny.put("data geoget", KesoidUmisteniSouboru::setGeogetDataDir);
		zmeny.put("data gsak", KesoidUmisteniSouboru::setGsakDataDir);
		zmeny.put("data opensak", KesoidUmisteniSouboru::setOpensakDataDir);
		zmeny.put("ikony ostatni", KesoidUmisteniSouboru::setImage3rdPartyDir);
		zmeny.put("ikony moje", KesoidUmisteniSouboru::setImageMyDir);
		zmeny.put("vylet ano", KesoidUmisteniSouboru::setAnoGgtFile);
		zmeny.put("vylet ne", KesoidUmisteniSouboru::setNeGgtFile);
		zmeny.put("cesty", KesoidUmisteniSouboru::setCestyDir);
		final Map<String, BiPredicate<KesoidUmisteniSouboru, KesoidUmisteniSouboru>> skupiny = new LinkedHashMap<>();
		skupiny.put("data", KesoidUmisteniSouboru::equalsDataLocations);
		skupiny.put("ikony", KesoidUmisteniSouboru::equalsImageLocations);
		skupiny.put("vylet", KesoidUmisteniSouboru::equalsGgtLocations);
		skupiny.put("cesty", KesoidUmisteniSouboru::equalsPathLocations);

		Assert.assertEquals(vychozi(), vychozi());
		Assert.assertEquals(vychozi().hashCode(), vychozi().hashCode());
		zmeny.forEach((co, nastav) -> {
			final KesoidUmisteniSouboru zmenene = vychozi();
			nastav.accept(zmenene, slozka("jinde"));
			Assert.assertNotEquals(co, vychozi(), zmenene);
			skupiny.forEach((skupina, stejne) -> Assert.assertEquals(co + " ve skupině " + skupina, !co.startsWith(skupina), stejne.test(vychozi(), zmenene)));
		});
	}

	@Test
	public void predNactenimNastaveniSeLisiOdKazdeho() {
		Assert.assertFalse(vychozi().equalsDataLocations(null));
		Assert.assertFalse(vychozi().equalsImageLocations(null));
		Assert.assertFalse(vychozi().equalsGgtLocations(null));
		Assert.assertFalse(vychozi().equalsPathLocations(null));
	}

	@Test
	public void nenastavenaSlozkaProgramuJeChyba() {
		final KesoidUmisteniSouboru u = new KesoidUmisteniSouboru();
		final List<Supplier<Filex>> povinne = Arrays.asList(u::getKesDir, u::getCestyDir, u::getAnoGgtFile, u::getNeGgtFile);
		povinne.forEach(s -> Assert.assertThrows(RuntimeException.class, s::get));
		Assert.assertNull("složka jiného programu být nemusí", u.getGeogetDataDir());
	}

	@Test
	public void slozkaOpensakuPodleSystemu() throws Exception {
		final File home = tmp.newFolder("home");
		final File appData = new File(home, "Roaming");
		Assert.assertEquals(new File(home, ".local/share/opensak"), KesoidUmisteniSouboru.vychoziSlozkaOpensaku("Linux", home, null));
		Assert.assertEquals(new File(home, "Library/Application Support/opensak"), KesoidUmisteniSouboru.vychoziSlozkaOpensaku("Mac OS X", home, null));
		Assert.assertEquals(new File(appData, "opensak"), KesoidUmisteniSouboru.vychoziSlozkaOpensaku("Windows 11", home, appData.getPath()));
		Assert.assertEquals(new File(home, "AppData/Roaming/opensak"), KesoidUmisteniSouboru.vychoziSlozkaOpensaku("Windows 11", home, null));
		final File dokumenty = new File(home, "Documents/opensak");
		Assert.assertTrue(dokumenty.mkdirs());
		Assert.assertEquals("existující složka v Dokumentech má přednost", dokumenty, KesoidUmisteniSouboru.vychoziSlozkaOpensaku("Windows 11", home, appData.getPath()));
	}
}
