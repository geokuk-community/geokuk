package cz.geokuk.plugins.vylety;

import java.awt.*;
import java.io.File;
import java.io.IOException;
import java.nio.file.FileSystemException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import javax.swing.*;

import org.junit.*;
import org.junit.rules.TemporaryFolder;

import cz.geokuk.plugins.kesoid.mvc.KesoidModel;
import cz.geokuk.plugins.kesoid.mvc.KesoidUmisteniSouboru;
import cz.geokuk.util.file.Filex;

/**
 * Soubor aktivního výletu nejde přečíst (ve Windows ho zamkl jiný program): popup výletů místo výjimky ukáže hlášku, nic nepřepíše a po uvolnění
 * souboru se seznam načte bez restartu. Zámek napodobuje úložiště, které při čtení hodí stejnou výjimku jako Windows u zamčeného souboru.
 */
public class VyletyZamcenySouborTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private File ano;
	private File ne;
	private VyletModel model;
	private volatile boolean zamceno;

	@Before
	public void setUp() throws Exception {
		final File slozka = tmp.newFolder("vylety");
		ano = new File(slozka, "lovim.ggt");
		ne = new File(slozka, "tedne.ggt");
		final KesoidUmisteniSouboru umisteni = new KesoidUmisteniSouboru();
		umisteni.setAnoGgtFile(new Filex(ano, false, true));
		umisteni.setNeGgtFile(new Filex(ne, false, true));
		final VyletovyZperzistentnovac soubory = new VyletovyZperzistentnovac() {
			@Override
			VyletyUlozisko ulozisko() {
				return new VyletyUlozisko(ano, ne) {
					@Override
					List<VyletInfo> seznam() throws IOException {
						if (zamceno) {
							throw new FileSystemException(ne.getPath(), null, "Proces nemá přístup k souboru, neboť jej využívá jiný proces.");
						}
						return super.seznam();
					}
				};
			}
		};
		soubory.inject(new KesoidModel() {
			@Override
			public KesoidUmisteniSouboru getUmisteniSouboru() {
				return umisteni;
			}
		});
		model = new VyletModel();
		model.inject(soubory);
		Files.write(ano.toPath(), Arrays.asList("GC1", "GC2"), StandardCharsets.UTF_8);
		Files.write(ne.toPath(), Collections.singletonList("GC3"), StandardCharsets.UTF_8);
		// Index výletů vznikne při prvním otevření, jako po spuštění programu.
		Assert.assertEquals(1, model.getVylety().size());
		zamceno = true;
	}

	private void odemkni() {
		zamceno = false;
	}

	@Test
	public void popupMistoVyjimkyUkazeHlaskuAPoOdemceniSeznam() throws Exception {
		final JVyletyPopup popup = new JVyletyPopup();
		popup.setVyletModel(model);
		SwingUtilities.invokeAndWait(() -> {
			popup.obnov();
			Assert.assertNotNull(popup.getChybaNacteni());
			Assert.assertNotNull(text(popup, JVyletyPopup.TEXT_NELZE_NACIST));
			Assert.assertNull("bez seznamu se s výlety nedá pracovat", tlacitko(popup, "Nový výlet…"));
		});
		Assert.assertEquals(Arrays.asList("GC1", "GC2"), Files.readAllLines(ano.toPath(), StandardCharsets.UTF_8));
		Assert.assertEquals(Collections.singletonList("GC3"), Files.readAllLines(ne.toPath(), StandardCharsets.UTF_8));

		odemkni();
		SwingUtilities.invokeAndWait(() -> {
			popup.obnov();
			Assert.assertNull(popup.getChybaNacteni());
			Assert.assertEquals(1, popup.getVylety().size());
			Assert.assertEquals(2, popup.getVylety().get(0).getPocetLovim());
			Assert.assertEquals(1, popup.getVylety().get(0).getPocetTedne());
			Assert.assertNotNull(tlacitko(popup, "Nový výlet…"));
		});
	}

	@Test
	public void popisekSiNechaJmeno() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			final JPopisekVyletu popisek = new JPopisekVyletu();
			popisek.inject(model);
			popisek.setText("Výlet: Výchozí");
			popisek.obnovJmeno();
			Assert.assertEquals("Výlet: Výchozí", popisek.getText());
		});
	}

	/** Popup nad popiskem se otevře s hláškou a po odemčení znovu se seznamem. */
	@Test
	public void popupNadPopiskemJdeOtevritZnovu() throws Exception {
		Assume.assumeFalse("bez displeje", GraphicsEnvironment.isHeadless());
		final JFrame[] okno = new JFrame[1];
		final JPopisekVyletu popisek = new JPopisekVyletu();
		try {
			SwingUtilities.invokeAndWait(() -> {
				popisek.inject(model);
				okno[0] = new JFrame();
				okno[0].add(popisek, BorderLayout.SOUTH);
				okno[0].setSize(800, 400);
				okno[0].setVisible(true);
			});
			SwingUtilities.invokeAndWait(() -> {
				popisek.ukaz();
				Assert.assertSame(popisek.getObsah(), popisek.getPopup().viditelny());
				Assert.assertNotNull(popisek.getObsah().getChybaNacteni());
				popisek.zavri();
			});
			odemkni();
			SwingUtilities.invokeAndWait(() -> {
				popisek.ukaz();
				Assert.assertSame(popisek.getObsah(), popisek.getPopup().viditelny());
				Assert.assertNull(popisek.getObsah().getChybaNacteni());
				Assert.assertEquals(1, popisek.getObsah().getVylety().size());
			});
		} finally {
			SwingUtilities.invokeAndWait(() -> {
				popisek.zavri();
				if (okno[0] != null) {
					okno[0].dispose();
				}
			});
		}
	}

	private static JButton tlacitko(final Container c, final String text) {
		for (final Component k : c.getComponents()) {
			if (k instanceof JButton && text.equals(((JButton) k).getText())) {
				return (JButton) k;
			}
			if (k instanceof Container) {
				final JButton b = tlacitko((Container) k, text);
				if (b != null) {
					return b;
				}
			}
		}
		return null;
	}

	private static JLabel text(final Container c, final String text) {
		for (final Component k : c.getComponents()) {
			if (k instanceof JLabel && text.equals(((JLabel) k).getText())) {
				return (JLabel) k;
			}
		}
		return null;
	}
}
