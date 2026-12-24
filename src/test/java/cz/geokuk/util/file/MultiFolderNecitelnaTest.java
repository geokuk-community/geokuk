package cz.geokuk.util.file;

import java.io.File;
import java.nio.file.Files;

import org.junit.*;
import org.junit.rules.TemporaryFolder;

/** Složku, kterou nejde přečíst ({@link File#list()} vrátí null), prohledávání přeskočí a obsah ostatních složek zůstane. */
public class MultiFolderNecitelnaTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	@Test
	public void necitelnaSlozkaSePreskoci() throws Exception {
		final File citelna = tmp.newFolder("citelna");
		Files.write(new File(citelna, "a.png").toPath(), new byte[1]);
		final File slozka = new File(tmp.newFolder("necitelna").getPath()) {
			private static final long serialVersionUID = 1L;

			@Override
			public boolean isDirectory() {
				return true;
			}

			@Override
			public String[] list() {
				return null;
			}
		};
		final MultiFolder slozky = new MultiFolder();
		slozky.addFolderTree(citelna);
		slozky.addFolderTree(slozka);
		Assert.assertEquals("a.png", slozky.getNode("a.png").getData().name);
	}
}
