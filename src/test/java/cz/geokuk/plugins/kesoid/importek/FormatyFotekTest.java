package cz.geokuk.plugins.kesoid.importek;

import static com.google.common.truth.Truth.assertThat;

import java.io.*;
import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;

import org.junit.*;
import org.junit.rules.TemporaryFolder;

import com.drew.metadata.Metadata;
import com.drew.metadata.exif.GpsDirectory;

import cz.geokuk.util.file.*;

/** Poloha, čas pořízení a otočení z formátů fotek a výběr souborů podle přípony. */
public class FormatyFotekTest {

	private static final double PRESNOST = 1e-6;

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	@Test
	public void rawZalozenyNaTiff() throws Exception {
		zkontroluj(precti(VzorkyFotek.tiff(100)));
	}

	@Test
	public void canonCr3() throws Exception {
		zkontroluj(precti(VzorkyFotek.cr3()));
	}

	@Test
	public void heic() throws Exception {
		try (InputStream istm = getClass().getResourceAsStream("/fotky/fotka.heic")) {
			final UdajeFotky udaje = precti(istm.readAllBytes());
			Assert.assertEquals(49.184782, udaje.poloha().lat, PRESNOST);
			Assert.assertEquals(17.367755, udaje.poloha().lon, PRESNOST);
			assertThat(udaje.porizeno()).isEqualTo("2015:05:08 11:50:56");
		}
	}

	/** Část před metadaty smí mít délku zapsanou 64 bity. */
	@Test
	public void cr3SDlouhouHlavickou() throws Exception {
		final byte[] cely = VzorkyFotek.cr3();
		final ByteBuffer b = ByteBuffer.allocate(cely.length + 20);
		b.putInt(1).putInt(0x66726565).putLong(20).putInt(0).put(cely); // box free
		final Metadata metadata = MetadataCr3.precti(new ByteArrayInputStream(b.array()));
		Assert.assertEquals(VzorkyFotek.LAT, metadata.getFirstDirectoryOfType(GpsDirectory.class).getGeoLocation().getLatitude(), PRESNOST);
	}

	/** Poškozený soubor CR3 skončí chybou čtení, ne zacyklením nebo obří alokací. */
	@Test
	public void useknutyAVadnyCr3HlasiChybu() {
		final byte[] cely = VzorkyFotek.cr3();
		Assert.assertThrows(IOException.class, () -> precti(Arrays.copyOf(cely, 60)));
		assertThat(chybaPriDelce(cely, 24, 0x7fffffff)).contains("délka metadat"); // moov
		assertThat(chybaPriDelce(cely, 32, 0x7fffffff)).contains("délka metadat"); // uuid uvnitř moov
		assertThat(chybaPriDelce(cely, 32, 4)).contains("délka metadat");
		assertThat(chybaPriDelce(cely, 24, 4)).contains("délka části");
	}

	private static String chybaPriDelce(final byte[] cr3, final int kde, final int delka) {
		final byte[] vadny = cr3.clone();
		ByteBuffer.wrap(vadny).putInt(kde, delka);
		return Assert.assertThrows(IOException.class, () -> precti(vadny)).getMessage();
	}

	@Test
	public void vZipuSeNectouRawFotoaparatu() {
		final NacitacImageMetadata nacitac = new NacitacImageMetadata();
		assertThat(NacitacImageMetadata.PRIPONY.stream().filter(p -> nacitac.umiNacist(new ZipEntry("výlet/IMG." + p))).collect(Collectors.toList()))
				.containsExactly("jpg", "jpeg", "heic", "heif", "tif", "raw");
		assertThat(nacitac.umiNacist(new ZipEntry("IMG.JPG"))).isTrue();
	}

	/** Z velkého RAW se přečte jen část s metadaty. */
	@Test
	public void zRawSeCteJenZacatek() throws Exception {
		final byte[] raw = VzorkyFotek.tiff(5_000_000);
		final ByteArrayInputStream istm = new ByteArrayInputStream(raw);
		zkontroluj(NacitacImageMetadata.precti(istm, raw.length, "velky.nef"));
		assertThat(raw.length - istm.available()).isLessThan(100_000);
	}

	@Test
	public void skenNajdeFotkyVPodslozkachPodlePripony() throws Exception {
		final File podslozka = tmp.newFolder("2026", "leto");
		for (final String jmeno : new String[] { "a.JPG", "b.jpeg", "c.HEIC", "d.CR2", "e.cr3", "f.nef", "g.dng", "h.xmp", "i.mov" }) {
			assertThat(new File(podslozka, jmeno).createNewFile()).isTrue();
		}
		final DirScanner ds = new DirScanner();
		ds.seRootDirs(true, new Root(tmp.getRoot(), MultiNacitac.FILE_NAME_REGEX_GEOKUK_DIR));
		assertThat(ds.coMamNacist().stream().map(f -> f.getFile().getName()).collect(Collectors.toList()))
				.containsExactly("a.JPG", "b.jpeg", "c.HEIC", "d.CR2", "e.cr3", "f.nef", "g.dng");
	}

	private static UdajeFotky precti(final byte[] data) throws IOException {
		return NacitacImageMetadata.precti(new ByteArrayInputStream(data), data.length, "vzorek");
	}

	private static void zkontroluj(final UdajeFotky udaje) {
		Assert.assertEquals(VzorkyFotek.LAT, udaje.poloha().lat, PRESNOST);
		Assert.assertEquals(VzorkyFotek.LON, udaje.poloha().lon, PRESNOST);
		assertThat(udaje.porizeno()).isEqualTo(VzorkyFotek.PORIZENO);
		assertThat(udaje.posun()).isEqualTo("+02:00");
		assertThat(udaje.orientace()).isEqualTo(6);
	}
}
