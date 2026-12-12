package cz.geokuk.plugins.cesty;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

import javax.swing.SwingUtilities;

import org.junit.After;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import cz.geokuk.plugins.cesty.data.Doc;

/** Otevření souboru s cestami, který neexistuje nebo nejde načíst: srozumitelná hláška s cestou k souboru, otevřené cesty zůstanou. */
public class CestyOtevriChybaTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private final List<String> hlasky = new CopyOnWriteArrayList<>();
	private Consumer<String> puvodni;

	@Before
	public void setUp() {
		puvodni = CestyOtevriSwingWorker.oznamChybu;
		CestyOtevriSwingWorker.oznamChybu = hlasky::add;
	}

	@After
	public void tearDown() {
		CestyOtevriSwingWorker.oznamChybu = puvodni;
	}

	private void otevri(final CestyModel model, final File file) throws Exception {
		final CestyOtevriSwingWorker w = new CestyOtevriSwingWorker(new CestyZperzistentnovac(), null, model, file);
		SwingUtilities.invokeAndWait(w::execute);
		// done() s hláškou proběhne ve vláknu událostí po dokončení práce.
		final long konec = System.currentTimeMillis() + 5000;
		while ((!w.isDone() || hlasky.isEmpty()) && System.currentTimeMillis() < konec) {
			SwingUtilities.invokeAndWait(() -> {});
			Thread.sleep(10);
		}
	}

	@Test
	public void neexistujiciSouborUkazeHlaskuACestyNechaPodle() throws Exception {
		final CestyModel model = new CestyModel();
		final Doc predtim = model.getDoc();
		final File nic = new File(tmp.getRoot(), "chybi.gpx");
		otevri(model, nic);
		Assert.assertEquals(1, hlasky.size());
		Assert.assertEquals("Soubor s cestami neexistuje:\n" + nic.getPath(), hlasky.get(0));
		Assert.assertSame("otevřené cesty se nezmění", predtim, model.getDoc());
	}

	private void overNeplatnySoubor(final String jmeno, final String obsah) throws Exception {
		final CestyModel model = new CestyModel();
		final Doc predtim = model.getDoc();
		final File f = tmp.newFile(jmeno);
		Files.write(f.toPath(), obsah.getBytes(StandardCharsets.UTF_8));
		otevri(model, f);
		Assert.assertEquals(1, hlasky.size());
		final String zacatek = "Cesty ze souboru nejde otevřít:\n" + f.getPath() + "\n";
		Assert.assertTrue(hlasky.get(0), hlasky.get(0).startsWith(zacatek));
		// Důvod je zpráva čtení souboru (text parseru závisí na JDK), ne zpráva obalů z CestyZperzistentnovac.
		final String duvod = hlasky.get(0).substring(zacatek.length());
		Assert.assertFalse(hlasky.get(0), duvod.trim().isEmpty());
		Assert.assertFalse(hlasky.get(0), duvod.startsWith("Některé cesty se nenačetly"));
		Assert.assertFalse(hlasky.get(0), duvod.startsWith("Problém se souborem"));
		Assert.assertSame(predtim, model.getDoc());
	}

	@Test
	public void nevalidniGpxUkazeHlaskuSCestou() throws Exception {
		overNeplatnySoubor("nevalidni.gpx", "tohle neni xml");
	}

	@Test
	public void prazdnySouborUkazeHlaskuSCestou() throws Exception {
		overNeplatnySoubor("prazdny-soubor.gpx", "");
	}

	@Test
	public void souborBezTrasUkazeHlaskuSCestou() throws Exception {
		final CestyModel model = new CestyModel();
		final Doc predtim = model.getDoc();
		final File prazdny = tmp.newFile("prazdny.gpx");
		Files.write(prazdny.toPath(), "<?xml version=\"1.0\"?><gpx version=\"1.1\"></gpx>".getBytes(StandardCharsets.UTF_8));
		otevri(model, prazdny);
		Assert.assertEquals(1, hlasky.size());
		Assert.assertTrue(hlasky.get(0), hlasky.get(0).startsWith("Cesty ze souboru nejde otevřít:\n" + prazdny.getPath()));
		Assert.assertSame(predtim, model.getDoc());
	}
}
