package cz.geokuk.core.program;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Collections;
import java.util.Map;

import org.junit.Assert;
import org.junit.Assume;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import cz.geokuk.plugins.mapy.KachleUmisteniSouboru;
import cz.geokuk.plugins.mapy.kachle.data.UzivatelskeMapy;

public class KontrolaUmisteniTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private static final Map<String, String> NIC = Collections.emptyMap();

	@Test
	public void poznaSynchronizovaneSlozky() {
		Assert.assertEquals("OneDrive", KontrolaUmisteni.synchronizovanaSluzba(new File("/home/kacer/OneDrive - Firma/Plocha/GeoKuk"), NIC));
		Assert.assertEquals("Dropbox", KontrolaUmisteni.synchronizovanaSluzba(new File("/home/kacer/Dropbox/GeoKuk"), NIC));
		Assert.assertEquals("Google Disk", KontrolaUmisteni.synchronizovanaSluzba(new File("/G/Můj disk/GeoKuk"), NIC));
		Assert.assertEquals("OneDrive", KontrolaUmisteni.synchronizovanaSluzba(new File("/home/kacer/Dokumenty/GeoKuk"),
				Collections.singletonMap("OneDrive", "/home/kacer/Dokumenty")));
	}

	@Test
	public void poznaSynchronizovaneSlozkyMacu() {
		Assert.assertEquals("iCloud", KontrolaUmisteni.synchronizovanaSluzba(new File("/Users/kacer/Library/Mobile Documents/com~apple~CloudDocs/GeoKuk"), NIC));
		Assert.assertEquals("OneDrive", KontrolaUmisteni.synchronizovanaSluzba(new File("/Users/kacer/Library/CloudStorage/OneDrive-Osobní/GeoKuk"), NIC));
		Assert.assertEquals("Google Disk", KontrolaUmisteni.synchronizovanaSluzba(new File("/Users/kacer/Library/CloudStorage/GoogleDrive-kacer@example.com/GeoKuk"), NIC));
		Assert.assertNull(KontrolaUmisteni.synchronizovanaSluzba(new File("/Users/kacer/GeoKuk"), NIC));
	}

	@Test
	public void textNoveJavyMimoMac() {
		Assert.assertTrue(KontrolaUmisteni.textNoveJavy("21.0.9", "21.0.8").contains("nový zip"));
		Assert.assertTrue(UmisteniProgramu.jakNovyBalik(true).contains("GeoKuk.app"));
		Assert.assertTrue(UmisteniProgramu.jakNovyBalik(false).contains("rozbalte"));
	}

	@Test
	public void pripraviSlozkuUzivatelskychMap() {
		final File mapy = UzivatelskeMapy.slozka();
		mapy.delete();
		Assume.assumeFalse("složka už obsahuje soubory", mapy.exists());
		KontrolaUmisteni.pripravSlozky();
		Assert.assertTrue(mapy.isDirectory());
		Assert.assertEquals(new File(FConst.DATA_DIR, "mapy"), mapy);
	}

	@Test
	public void pripraviSlozkuOfflineMap() {
		final File offline = KachleUmisteniSouboru.OFFLINE_MAPY_DIR.getFile();
		offline.delete();
		Assume.assumeFalse("složka už obsahuje soubory", offline.exists());
		KontrolaUmisteni.pripravSlozky();
		Assert.assertTrue(offline.isDirectory());
		Assert.assertEquals(new File(FConst.DATA_DIR, "offline-mapy"), offline);
	}

	@Test
	public void beznaSlozkaNeniSynchronizovana() {
		Assert.assertNull(KontrolaUmisteni.synchronizovanaSluzba(new File("/home/kacer/GeoKuk"), Collections.singletonMap("OneDrive", "/home/kacer/OneDrive")));
	}

	@Test
	public void ukazkyMapSeDoplniAObnovi() throws Exception {
		final File slozka = tmp.newFolder("mapy-priklady");
		final File osm = new File(slozka, "osm.mapa");
		Files.write(osm.toPath(), "stará verze".getBytes(StandardCharsets.UTF_8));
		final File vlastni = new File(slozka, "moje.mapa");
		Files.write(vlastni.toPath(), "moje".getBytes(StandardCharsets.UTF_8));
		KontrolaUmisteni.doplnUkazkyMap(slozka);
		for (final String jmeno : KontrolaUmisteni.UKAZKY_MAP) {
			Assert.assertArrayEquals(jmeno, Files.readAllBytes(new File("priklady/mapy", jmeno).toPath()), Files.readAllBytes(new File(slozka, jmeno).toPath()));
		}
		Assert.assertEquals("moje", new String(Files.readAllBytes(vlastni.toPath()), StandardCharsets.UTF_8));
	}

	@Test
	public void seznamUkazekOdpovidaSlozcePriklady() {
		final String[] soubory = new File("priklady/mapy").list();
		Arrays.sort(soubory);
		Assert.assertEquals(Arrays.asList(soubory), KontrolaUmisteni.UKAZKY_MAP);
	}

	@Test
	public void slozkaOneDrivuZProstredi() {
		final File koren = new File(tmp.getRoot(), "Dokumenty");
		for (final String promenna : new String[] { "OneDrive", "OneDriveConsumer", "OneDriveCommercial" }) {
			final Map<String, String> prostredi = Collections.singletonMap(promenna, koren.getPath());
			Assert.assertEquals(promenna, "OneDrive", KontrolaUmisteni.synchronizovanaSluzba(koren, prostredi));
			Assert.assertEquals(promenna, "OneDrive", KontrolaUmisteni.synchronizovanaSluzba(new File(koren, "GeoKuk"), prostredi));
			Assert.assertNull("jiná složka se stejným začátkem", KontrolaUmisteni.synchronizovanaSluzba(new File(koren.getPath() + "2/GeoKuk"), prostredi));
		}
		Assert.assertEquals("Windows velikost písmen nerozlišují", "OneDrive",
				KontrolaUmisteni.synchronizovanaSluzba(new File(tmp.getRoot(), "dokumenty/GeoKuk"), Collections.singletonMap("OneDrive", koren.getPath())));
		Assert.assertNull("prázdná proměnná", KontrolaUmisteni.synchronizovanaSluzba(koren, Collections.singletonMap("OneDrive", "")));
	}

	@Test
	public void ostatniSlozkyICloudu() {
		Assert.assertEquals("iCloud", KontrolaUmisteni.synchronizovanaSluzba(new File("/C/Users/kacer/iCloudDrive/GeoKuk"), NIC));
		Assert.assertEquals("iCloud", KontrolaUmisteni.synchronizovanaSluzba(new File("/Users/kacer/com~apple~CloudDocs/GeoKuk"), NIC));
		Assert.assertNull("jen podobné jméno", KontrolaUmisteni.synchronizovanaSluzba(new File("/home/kacer/Dropbox-záloha/GeoKuk"), NIC));
	}
}
