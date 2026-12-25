package cz.geokuk.plugins.refbody;

import java.io.File;
import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.Assert;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import cz.geokuk.core.coordinates.Wgs;
import cz.geokuk.framework.ChybyVDiagnostice;

/** Referenční body z geohome.ini GeoGetu. */
public class RefbodyModelTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	@Test
	public void bodySePrectouVKodovaniGeogetu() throws Exception {
		final File ini = tmp.newFile("geohome.ini");
		Files.write(ini.toPath(), "50.08 14.42 Domů v Praze\nšpatný řádek\n49.19 16.6  Brno střed\n".getBytes(Charset.forName("CP1250")));
		final List<RefbodyModel.RefBod> body = RefbodyModel.precti(ini);
		Assert.assertEquals(2, body.size());
		Assert.assertEquals("Domů v Praze", body.get(0).nazev);
		Assert.assertEquals(50.08, body.get(0).wgs.lat, 1e-9);
		Assert.assertEquals(14.42, body.get(0).wgs.lon, 1e-9);
		Assert.assertEquals("Brno střed", body.get(1).nazev);
	}

	@Test
	public void souborVUtf8SeZnackouBom() throws Exception {
		final File ini = tmp.newFile("geohome.ini");
		final byte[] text = "50.0197 14.42 Domů\n".getBytes(StandardCharsets.UTF_8);
		final byte[] sBom = new byte[text.length + 3];
		sBom[0] = (byte) 0xEF;
		sBom[1] = (byte) 0xBB;
		sBom[2] = (byte) 0xBF;
		System.arraycopy(text, 0, sBom, 3, text.length);
		Files.write(ini.toPath(), sBom);
		final List<RefbodyModel.RefBod> body = RefbodyModel.precti(ini);
		Assert.assertEquals(1, body.size());
		Assert.assertEquals("Domů", body.get(0).nazev);
		Assert.assertEquals(50.0197, body.get(0).wgs.lat, 1e-9);
	}

	/** Poznámkový blok ve Windows umí uložit i v UTF-16 (Unicode); domácí body se načtou stejně. */
	@Test
	public void souborVUtf16() throws Exception {
		for (final Charset kodovani : new Charset[] { StandardCharsets.UTF_16LE, StandardCharsets.UTF_16BE }) {
			final File ini = tmp.newFile("geohome-" + kodovani + ".ini");
			final boolean le = kodovani == StandardCharsets.UTF_16LE;
			final byte[] text = "49.5625 15.9392 Domov Žďár\r\n50.0197 14.42 Chata\r\n".getBytes(kodovani);
			final byte[] sBom = new byte[text.length + 2];
			sBom[0] = (byte) (le ? 0xFF : 0xFE);
			sBom[1] = (byte) (le ? 0xFE : 0xFF);
			System.arraycopy(text, 0, sBom, 2, text.length);
			Files.write(ini.toPath(), sBom);
			final List<RefbodyModel.RefBod> body = RefbodyModel.precti(ini);
			Assert.assertEquals(kodovani.toString(), 2, body.size());
			Assert.assertEquals("Domov Žďár", body.get(0).nazev);
			Assert.assertEquals(15.9392, body.get(0).wgs.lon, 1e-9);
		}
	}

	@Test
	public void souborVUtf8BezZnackyBom() throws Exception {
		final File ini = tmp.newFile("geohome.ini");
		Files.write(ini.toPath(), "49.19 16.6 Brno střed\n".getBytes(StandardCharsets.UTF_8));
		final List<RefbodyModel.RefBod> body = RefbodyModel.precti(ini);
		Assert.assertEquals(1, body.size());
		Assert.assertEquals("Brno střed", body.get(0).nazev);
	}

	/** Složka GeoGetu bez geohome.ini nebo neexistující složka: žádné body, žádná chyba. */
	@Test
	public void chybejiciSouborDaPrazdnySeznam() {
		Assert.assertTrue(RefbodyModel.precti(new File(tmp.getRoot(), "neni/geohome.ini")).isEmpty());
	}

	private static byte[] seZnackou(final int[] znacka, final byte[] text) {
		final byte[] vysledek = new byte[znacka.length + text.length];
		for (int i = 0; i < znacka.length; i++) {
			vysledek[i] = (byte) znacka[i];
		}
		System.arraycopy(text, 0, vysledek, znacka.length, text.length);
		return vysledek;
	}

	/** Soubor useknutý kdekoli, i uprostřed čísla nebo znaku: body, které se načtou, leží tam, kde v celém souboru. */
	@Test
	public void useknutySouborNedaBodSeSpatnouPolohou() throws Exception {
		final String text = "50.08123 14.42456 Domů v Praze\r\n49.19 16.6 Žďár\r\n-33.8571 151.2152 Šídník\r\n";
		final List<Wgs> polohy = Arrays.asList(new Wgs(50.08123, 14.42456), new Wgs(49.19, 16.6), new Wgs(-33.8571, 151.2152));
		final Map<String, byte[]> soubory = new LinkedHashMap<>();
		soubory.put("cp1250", text.getBytes(Charset.forName("CP1250")));
		soubory.put("UTF-8 s BOM", seZnackou(new int[] { 0xEF, 0xBB, 0xBF }, text.getBytes(StandardCharsets.UTF_8)));
		soubory.put("UTF-16LE", seZnackou(new int[] { 0xFF, 0xFE }, text.getBytes(StandardCharsets.UTF_16LE)));
		final File ini = tmp.newFile("geohome.ini");
		for (final Map.Entry<String, byte[]> s : soubory.entrySet()) {
			for (int delka = 0; delka <= s.getValue().length; delka++) {
				Files.write(ini.toPath(), Arrays.copyOf(s.getValue(), delka));
				final List<RefbodyModel.RefBod> body = RefbodyModel.precti(ini);
				final String kde = s.getKey() + ", " + delka + " bajtů";
				for (final RefbodyModel.RefBod bod : body) {
					Assert.assertTrue(kde + ": " + bod.wgs, polohy.contains(bod.wgs));
				}
			}
			Assert.assertEquals(s.getKey() + ": celý soubor má všechny body", polohy.size(), RefbodyModel.precti(ini).size());
		}
	}

	@Test
	public void prazdnySouborDaPrazdnySeznam() throws Exception {
		Assert.assertTrue(RefbodyModel.precti(tmp.newFile("geohome.ini")).isEmpty());
	}

	/** Řádek s nesmyslným číslem se přeskočí, ostatní body zůstanou. */
	@Test
	public void nesmyslnaCislaSePreskoci() throws Exception {
		final File ini = tmp.newFile("geohome.ini");
		Files.write(ini.toPath(), "50,08 14,42 Čárky\nNaN 14.42 Není číslo\n50.08 1e999 Nekonečno\n49.19 16.6 Brno\n".getBytes(Charset.forName("CP1250")));
		final List<RefbodyModel.RefBod> body = RefbodyModel.precti(ini);
		Assert.assertEquals(1, body.size());
		Assert.assertEquals("Brno", body.get(0).nazev);
	}

	/** Soubor jen v cloudu se zkouší číst znovu a po stažení se body načtou, bez hlášení chyby. */
	@Test
	public void souborJenVCloudu() throws Exception {
		final File ini = tmp.newFile("geohome.ini");
		final int chybPred = ChybyVDiagnostice.pocet("geohome.ini");
		final AtomicInteger cteni = new AtomicInteger();
		final AtomicInteger cekani = new AtomicInteger();
		final List<RefbodyModel.RefBod> body = RefbodyModel.precti(ini, f -> {
			if (cteni.incrementAndGet() < 3) {
				throw new IOException("Operation timed out");
			}
			return "49.19 16.6 Brno střed\n";
		}, f -> true, () -> cekani.incrementAndGet() < 10);
		Assert.assertEquals(1, body.size());
		Assert.assertEquals("před každým dalším čtením se čeká", 2, cekani.get());
		Assert.assertEquals("čekání na cloud není chyba", chybPred, ChybyVDiagnostice.pocet("geohome.ini"));
	}

	/** Po změně složky GeoGetu se na soubor v cloudu přestane čekat. */
	@Test
	public void naSouborVClouduJdePrestatCekat() throws Exception {
		final AtomicInteger cteni = new AtomicInteger();
		Assert.assertTrue(RefbodyModel.precti(tmp.newFile("geohome.ini"), f -> {
			cteni.incrementAndGet();
			throw new IOException("Operation timed out");
		}, f -> true, () -> false).isEmpty());
		Assert.assertEquals(1, cteni.get());
	}

	/** Chyba čtení souboru, který v cloudu není, se ohlásí a čtení se neopakuje. */
	@Test
	public void chybaCteniMimoCloudSeOhlasi() throws Exception {
		final int chybPred = ChybyVDiagnostice.pocet("geohome.ini");
		final AtomicInteger cteni = new AtomicInteger();
		Assert.assertTrue(RefbodyModel.precti(tmp.newFile("geohome.ini"), f -> {
			cteni.incrementAndGet();
			throw new IOException("vadný disk");
		}, f -> false, () -> cteni.get() < 10).isEmpty());
		Assert.assertEquals(1, cteni.get());
		Assert.assertTrue(ChybyVDiagnostice.pribude("geohome.ini", chybPred));
	}
}
