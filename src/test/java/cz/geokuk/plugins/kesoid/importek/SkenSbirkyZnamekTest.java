package cz.geokuk.plugins.kesoid.importek;

import static com.google.common.truth.Truth.assertThat;

import java.io.File;
import java.nio.file.Files;
import java.util.List;

import org.junit.*;
import org.junit.rules.TemporaryFolder;

import cz.geokuk.util.file.DirScanner;
import cz.geokuk.util.file.KeFile;
import cz.geokuk.util.file.Root;

/** Ve složce kešoidů se z csv a txt berou jen exporty sbírky známek; cizí soubory (výlety v datové složce) nejsou zdroji a jejich změna nic nespustí. */
public class SkenSbirkyZnamekTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	@Before
	public void setUp() {
		RozpoznaniSbirkyZnamek.zapomen();
	}

	@Test
	public void ciziTxtNeniZdrojemANespoustiNacteni() throws Exception {
		final File slozka = tmp.getRoot();
		Files.writeString(new File(slozka, "a.gpx").toPath(), "<gpx/>");
		final File vylety = new File(tmp.newFolder("vylety"), "vylety.txt");
		Files.writeString(vylety.toPath(), "výlet 1\n");
		Files.writeString(new File(slozka, "sbirka.csv").toPath(), "﻿\"Číslo\";\"Název\";\"Mám ve sbírce\"\n\"1\";\"A\";\"1\"\n");

		final DirScanner ds = new DirScanner();
		ds.seRootDirs(true, new Root(slozka, MultiNacitac.FILE_NAME_REGEX_GEOKUK_DIR));
		final List<KeFile> soubory = ds.coMamNacist();
		assertThat(soubory.stream().map(f -> f.getFile().getName()).toList()).containsExactly("a.gpx", "sbirka.csv");

		Files.writeString(vylety.toPath(), "výlet 1\nvýlet 2\n");
		assertThat(vylety.setLastModified(vylety.lastModified() + 10_000)).isTrue();
		assertThat(ds.coMamNacist()).isNull();
	}

	@Test
	public void sbirkaJenVClouduSePosoudiAzPoStazeni() throws Exception {
		Assume.assumeTrue("atribut offline mají jen Windows", System.getProperty("os.name").startsWith("Windows"));
		final File sbirka = new File(tmp.getRoot(), "sbirka.csv");
		Files.writeString(sbirka.toPath(), "\"Číslo\";\"Název\";\"Mám ve sbírce\"\n");
		assertThat(new ProcessBuilder("attrib", "+O", sbirka.getPath()).start().waitFor()).isEqualTo(0);
		assertThat(RozpoznaniSbirkyZnamek.jeSbirka(sbirka)).isFalse();
		assertThat(new ProcessBuilder("attrib", "-O", sbirka.getPath()).start().waitFor()).isEqualTo(0);
		assertThat(RozpoznaniSbirkyZnamek.jeSbirka(sbirka)).isTrue();
	}

	@Test
	public void feedJeVeVlastnimKoreni() throws Exception {
		final File znamky = tmp.newFolder("znamky");
		Files.writeString(new File(znamky, NacitacFeeduZnamek.JMENO_SOUBORU).toPath(), "<x/>");
		Files.writeString(new File(znamky, "tourist-stamps.stav").toPath(), "etag=x\n");
		Files.writeString(new File(znamky, "tourist-stamps.xml.123.tmp").toPath(), "rozepsáno");
		final List<KeFile> soubory = new DirScanner().scan(new Root(znamky, MultiNacitac.ZNAMKY_ROOTDIR_DEF));
		assertThat(soubory.stream().map(f -> f.getFile().getName()).toList()).containsExactly(NacitacFeeduZnamek.JMENO_SOUBORU);
	}
}
