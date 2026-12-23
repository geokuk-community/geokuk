package cz.geokuk.util.file;

import static org.junit.Assert.*;

import java.io.File;
import java.nio.file.Files;
import java.util.*;

import org.junit.*;
import org.junit.rules.TemporaryFolder;

public class CloudFileTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private static boolean os(final String prefix) {
		return System.getProperty("os.name").startsWith(prefix);
	}

	private static void run(final String... command) throws Exception {
		assertEquals(0, new ProcessBuilder(command).inheritIO().start().waitFor());
	}

	private File file(final String name) throws Exception {
		final File file = tmp.newFile(name);
		Files.write(file.toPath(), new byte[] { 1, 2, 3 });
		return file;
	}

	@Test
	public void ordinaryAndMissingFilesAreNotOnlineOnly() throws Exception {
		assertEquals(Set.of(), CloudFile.onlineOnly(List.of(file("a.gpx"), file("žluťoučký kůň.gpx"), new File(tmp.getRoot(), "missing.gpx"))));
		assertEquals(Set.of(), CloudFile.onlineOnly(List.of()));
	}

	@Test
	public void offlineAttributeOnWindows() throws Exception {
		Assume.assumeTrue("atribut offline mají jen Windows", os("Windows"));
		final File cloud = file("cloud.db3");
		run("attrib", "+O", cloud.getPath());
		assertEquals(Set.of(cloud), CloudFile.onlineOnly(List.of(cloud, file("local.db3"))));
	}

	@Test
	public void flagsOnMac() throws Exception {
		Assume.assumeTrue("příznaky souborů čte stat z macOS", os("Mac"));
		final List<File> files = new ArrayList<>();
		for (int i = 0; i < 450; i++) {
			files.add(file("soubor č. " + i + ".gpx"));
		}
		run("chflags", "hidden", files.get(420).getPath());
		final Map<File, Long> flags = CloudFile.macFlags(files);
		assertEquals(new HashSet<>(files), flags.keySet());
		assertEquals("UF_HIDDEN", 0x8000L, flags.get(files.get(420)) & 0x8000L);
		assertEquals(0, flags.get(files.get(0)) & 0x8000L);
	}

	@Test
	public void parsesFlagsWithPath() {
		assertEquals(Map.of("/a b/c.db3", 1073741856L, "/d", 0L), CloudFile.parse("1073741856 /a b/c.db3\n0 /d\nchyba\nx /e\n"));
	}
}
