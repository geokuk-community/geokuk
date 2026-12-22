package cz.geokuk.plugins.cesty.akce.soubor;

import java.io.File;

import javax.swing.JFileChooser;
import javax.swing.SwingUtilities;
import javax.swing.plaf.basic.BasicFileChooserUI;

import org.junit.Assert;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import cz.geokuk.plugins.cesty.CestyModel;

/** Dialogy souborů cest: vybraný filtr GPX (u importu GPX a GGT), Otevřít a Importovat bez navrženého souboru ve složce naposledy otevřeného souboru. */
public class DialogyCestTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private CestyModel model(final File slozka, final File navrh) {
		return new CestyModel() {
			@Override
			public File slozkaDialoguCest() {
				return slozka;
			}

			@Override
			public File getImplicitniVyletNovyFile() {
				return navrh;
			}

			@Override
			public File getImplicitniVyletSaveAsNovyFile() {
				return navrh;
			}

			@Override
			public File getImplicitniVyletSaveCopyNovyFile() {
				return navrh;
			}
		};
	}

	/** Windows může tutéž složku vrátit v krátké podobě 8.3 (RUNNER~1). */
	private static void overSlozku(final File cekana, final File skutecna) {
		try {
			Assert.assertEquals(cekana.getCanonicalFile(), skutecna.getCanonicalFile());
		} catch (final java.io.IOException e) {
			throw new java.io.UncheckedIOException(e);
		}
	}

	/** Pole názvu je vidět jen v UI odvozeném od BasicFileChooserUI (Metal, Windows, GTK); macOS (Aqua) ho nezpřístupní. */
	private static void overPrazdnyNazev(final JFileChooser fc) {
		if (fc.getUI() instanceof final BasicFileChooserUI ui) {
			Assert.assertEquals("", ui.getFileName());
		}
	}

	private static void overGpx(final JFileChooser fc) {
		Assert.assertTrue(fc.getFileFilter().getDescription(), fc.getFileFilter().getDescription().contains("*.gpx"));
		Assert.assertTrue(fc.getFileFilter().accept(new File("cesta.gpx")));
		Assert.assertFalse(fc.getFileFilter().accept(new File("cesta.txt")));
	}

	@Test
	public void otevritZacneVeSlozceSPrazdnymNazvemAFiltremGpx() throws Exception {
		final File slozka = tmp.newFolder("vylety");
		SwingUtilities.invokeAndWait(() -> {
			final OtevriAction a = new OtevriAction();
			a.inject(model(slozka, null));
			final JFileChooser fc = a.dialog();
			overGpx(fc);
			overSlozku(slozka, fc.getCurrentDirectory());
			Assert.assertNull(fc.getSelectedFile());
			overPrazdnyNazev(fc);
			// Dialog se používá znovu: ani podruhé nenabídne dřívější soubor.
			fc.setSelectedFile(new File(slozka, "minule.gpx"));
			a.dialog();
			Assert.assertNull(fc.getSelectedFile());
			overPrazdnyNazev(fc);
		});
	}

	@Test
	public void importovatZacneVeSlozceSPrazdnymNazvemAFiltremGpxAGgt() throws Exception {
		final File slozka = tmp.newFolder("vylety");
		SwingUtilities.invokeAndWait(() -> {
			final ImportujAction a = new ImportujAction();
			a.inject(model(slozka, null));
			final JFileChooser fc = a.dialog();
			Assert.assertTrue(fc.getFileFilter().accept(new File("cesta.gpx")));
			Assert.assertTrue(fc.getFileFilter().accept(new File("lovim.ggt")));
			Assert.assertFalse(fc.getFileFilter().accept(new File("cesta.txt")));
			overSlozku(slozka, fc.getCurrentDirectory());
			Assert.assertNull(fc.getSelectedFile());
		});
	}

	@Test
	public void ulozitDialogyMajiFiltrGpxANavrzenySoubor() throws Exception {
		final File navrh = new File(tmp.newFolder("vylety"), "garmin.gpx");
		SwingUtilities.invokeAndWait(() -> {
			final UlozJakoAction jako = new UlozJakoAction();
			jako.inject(model(null, navrh));
			final UlozKopiiAction kopie = new UlozKopiiAction();
			kopie.inject(model(null, navrh));
			for (final JFileChooser fc : new JFileChooser[] { jako.dialog(), kopie.dialog(), jako.dialogUlozit() }) {
				overGpx(fc);
				Assert.assertEquals(navrh, fc.getSelectedFile());
			}
		});
	}
}
