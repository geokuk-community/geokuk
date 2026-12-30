package cz.geokuk.plugins.kesoid.kind.photo;

import static com.google.common.truth.Truth.assertThat;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.InputStream;
import java.nio.file.Files;

import org.junit.*;
import org.junit.rules.TemporaryFolder;

/** Zmenšení a otočení fotky a náhledy vložené v RAW. */
public class ObrazekFotkyTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	@Test
	public void jpgPngATiffSeZmensi() throws Exception {
		for (final String format : new String[] { "jpg", "png", "tif" }) {
			final BufferedImage nahled = nacti("a." + format, ObrazkyProTesty.obrazek(1200, 800, format.equals("tif") ? "tiff" : format), 0);
			assertThat(nahled.getWidth()).isEqualTo(240);
			assertThat(nahled.getHeight()).isEqualTo(160);
			zkontrolujRohy(nahled, "0123");
		}
	}

	@Test
	public void malyObrazekSeNezvetsuje() throws Exception {
		assertThat(nacti("a.png", ObrazkyProTesty.obrazek(60, 40, "png"), 0).getWidth()).isEqualTo(60);
	}

	/** Rohy uloženého obrázku podle EXIF: například 6 = otočit o 90° po směru hodin, vlevo nahoře je pak uložený levý dolní roh. */
	@Test
	public void otoceniPodleExif() throws Exception {
		final String[] rohy = { "0123", "1032", "3210", "2301", "0213", "2031", "3120", "1302" };
		final byte[] png = ObrazkyProTesty.obrazek(600, 400, "png");
		for (int orientace = 1; orientace <= 8; orientace++) {
			final BufferedImage nahled = nacti("a.png", png, orientace);
			assertThat(nahled.getWidth()).isEqualTo(orientace < 5 ? 240 : 160);
			assertThat(nahled.getHeight()).isEqualTo(orientace < 5 ? 160 : 240);
			zkontrolujRohy(nahled, rohy[orientace - 1]);
		}
	}

	/** Z vložených obrázků RAW se vezme nejmenší, který na náhled stačí. */
	@Test
	public void rawZalozenyNaTiff() throws Exception {
		final byte[] maly = ObrazkyProTesty.obrazek(160, 120, "jpg");
		final byte[] velky = ObrazkyProTesty.obrazek(960, 640, "jpg");
		assertThat(nacti("a.nef", ObrazkyProTesty.tiff(velky, maly), 0).getWidth()).isEqualTo(240);
		assertThat(nacti("b.nef", ObrazkyProTesty.tiff(new byte[50], maly), 0).getWidth()).isEqualTo(160);
		assertThat(nacti("c.nef", ObrazkyProTesty.tiff(new byte[50], new byte[50]), 0)).isNull();
	}

	/** Bezeztrátový JPG s obrazovými daty Java nepřečte, náhled se vezme z dalšího. */
	@Test
	public void nectitelnyJpgVRawSePreskoci() throws Exception {
		final byte[] bezeztratovy = { (byte) 0xff, (byte) 0xd8, (byte) 0xff, (byte) 0xc3, 0, 11, 14, 1, 0, 1, 0, 1, 1, 0x11, 0, (byte) 0xff, (byte) 0xd9 };
		assertThat(nacti("a.nef", ObrazkyProTesty.tiff(bezeztratovy, ObrazkyProTesty.obrazek(960, 640, "jpg")), 0).getWidth()).isEqualTo(240);
	}

	@Test
	public void cr3ARaf() throws Exception {
		final byte[] jpg = ObrazkyProTesty.obrazek(960, 640, "jpg");
		zkontrolujRohy(nacti("a.cr3", ObrazkyProTesty.cr3(jpg), 6), "2031");
		zkontrolujRohy(nacti("a.raf", ObrazkyProTesty.raf(jpg), 0), "0123");
	}

	/** Načtený obrázek zná delší stranu fotky v souboru, i když se četl zmenšený. */
	@Test
	public void zmensenyZnaPuvodniDelsi() throws Exception {
		final File soubor = new File(tmp.getRoot(), "velka.jpg");
		Files.write(soubor.toPath(), ObrazkyProTesty.obrazek(3000, 2000, "jpg"));
		final ObrazekFotky.Nacteny n = ObrazekFotky.nactiSPuvodni(soubor, 6, 512);
		assertThat(Math.max(n.obrazek().getWidth(), n.obrazek().getHeight())).isEqualTo(512);
		assertThat(n.obrazek().getHeight()).isGreaterThan(n.obrazek().getWidth());
		assertThat(n.puvodniDelsi()).isEqualTo(3000);
	}

	@Test
	public void heicNahledNema() throws Exception {
		try (InputStream istm = getClass().getResourceAsStream("/fotky/fotka.heic")) {
			assertThat(nacti("a.heic", istm.readAllBytes(), 0)).isNull();
		}
	}

	private BufferedImage nacti(final String jmeno, final byte[] obsah, final int orientace) throws Exception {
		final File soubor = new File(tmp.getRoot(), jmeno);
		Files.write(soubor.toPath(), obsah);
		return ObrazekFotky.nacti(soubor, orientace, 240);
	}

	private static void zkontrolujRohy(final BufferedImage obrazek, final String ocekavane) {
		final int w = obrazek.getWidth();
		final int h = obrazek.getHeight();
		final StringBuilder rohy = new StringBuilder();
		for (int i = 0; i < 4; i++) {
			final Color c = new Color(obrazek.getRGB(w / 4 + i % 2 * w / 2, h / 4 + i / 2 * h / 2));
			for (int b = 0; b < 4; b++) {
				final Color vzor = ObrazkyProTesty.BARVY[b];
				if (Math.abs(c.getRed() - vzor.getRed()) + Math.abs(c.getGreen() - vzor.getGreen()) + Math.abs(c.getBlue() - vzor.getBlue()) < 60) {
					rohy.append(b);
				}
			}
		}
		assertThat(rohy.toString()).isEqualTo(ocekavane);
	}
}
