package cz.geokuk.util.file;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileSystemException;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.List;

import org.junit.*;
import org.junit.rules.TemporaryFolder;

/** Nečitelné nebo zacyklené místo nesmí shodit celý sken datové složky. */
public class DirScannerTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private static final Root.Def VSE = new Root.Def(10, null, null);

	private List<KeFile> scan() {
		return new DirScanner().scan(new Root(tmp.getRoot(), VSE));
	}

	@Test
	public void najdeSoubory() throws Exception {
		Files.write(tmp.newFile("a.gpx").toPath(), "x".getBytes(StandardCharsets.UTF_8));
		Files.write(new File(tmp.newFolder("podslozka"), "b.gpx").toPath(), "y".getBytes(StandardCharsets.UTF_8));
		Assert.assertEquals(2, scan().size());
	}

	@Test
	public void casAVelikostZeSkenuBezDalsihoCteni() throws Exception {
		final File a = tmp.newFile("a.gpx");
		Files.write(a.toPath(), "xyz".getBytes(StandardCharsets.UTF_8));
		Assert.assertTrue(a.setLastModified(1_600_000_000_000L));
		final KeFile f = scan().get(0);
		Assert.assertEquals("velikost z atributů skenu", 3, f.fat.velikost);
		Assert.assertEquals(1_600_000_000_000L, f.getLastModified());
		Assert.assertEquals(3, f.getVelikost());
	}

	@Test
	public void zacyklenyOdkazNevadi() throws Exception {
		Files.write(tmp.newFile("a.gpx").toPath(), "x".getBytes(StandardCharsets.UTF_8));
		final File podslozka = tmp.newFolder("smycka");
		try {
			Files.createSymbolicLink(Paths.get(podslozka.getPath(), "zpet"), tmp.getRoot().toPath());
		} catch (final UnsupportedOperationException | FileSystemException e) {
			Assume.assumeNoException("systém nebo uživatel odkazy vytvářet neumí", e);
		}
		Assert.assertTrue("ostatní soubory se najdou", scan().size() >= 1);
	}

	/** Složka, kterou nejde projít, se ohlásí jednou, ne při každé kontrole změn; znovu, až se mezitím jednou přečte. */
	@Test
	public void necitelnaSlozkaSeOhlasiJednou() throws Exception {
		Files.write(tmp.newFile("a.gpx").toPath(), "x".getBytes(StandardCharsets.UTF_8));
		final File podslozka = tmp.newFolder("smycka");
		try {
			Files.createSymbolicLink(Paths.get(podslozka.getPath(), "zpet"), tmp.getRoot().toPath());
		} catch (final UnsupportedOperationException | FileSystemException e) {
			Assume.assumeNoException("systém nebo uživatel odkazy vytvářet neumí", e);
		}
		final DirScanner ds = new DirScanner();
		final List<String> hlaseni = new java.util.ArrayList<>();
		ds.ohlasovac = hlaseni::add;
		ds.seRootDirs(true, new Root(tmp.getRoot(), VSE));
		ds.coMamNacist();
		ds.coMamNacist();
		ds.coMamNacist();
		Assert.assertEquals(1, hlaseni.size());

		Files.delete(Paths.get(podslozka.getPath(), "zpet"));
		ds.coMamNacist();
		Files.createSymbolicLink(Paths.get(podslozka.getPath(), "zpet"), tmp.getRoot().toPath());
		ds.coMamNacist();
		Assert.assertEquals(2, hlaseni.size());
	}

	@Test
	public void vynechanaSlozkaSeNeprochazi() throws Exception {
		Files.write(tmp.newFile("a.gpx").toPath(), "x".getBytes(StandardCharsets.UTF_8));
		final File cesty = tmp.newFolder("cesty");
		Files.write(new File(cesty, "cesta.gpx").toPath(), "y".getBytes(StandardCharsets.UTF_8));
		final java.util.Set<File> vynechane = java.util.Collections.singleton(cesty.toPath().toAbsolutePath().normalize().toFile());
		Assert.assertEquals(1, new DirScanner().scan(new Root(tmp.getRoot(), VSE, vynechane)).size());
		Assert.assertEquals("vynechaná složka jako kořen se projde", 1, new DirScanner().scan(new Root(cesty, VSE, vynechane)).size());
	}

	@Test
	public void chybejiciSlozkaDaPrazdnySeznam() {
		Assert.assertTrue(new DirScanner().scan(new Root(new File(tmp.getRoot(), "neni"), VSE)).isEmpty());
	}

	@Test
	public void nedostupneJsouChybejiciKorenANecitelnaPodslozka() throws Exception {
		final File chybejici = new File(tmp.getRoot(), "neni");
		final File slozka = tmp.newFolder("data");
		final File necitelna = new File(slozka, "zamcena");
		Assert.assertTrue(necitelna.mkdirs());
		final DirScanner ds = new DirScanner();
		ds.seRootDirs(true, new Root(chybejici, VSE), new Root(slozka, VSE));
		ds.coMamNacist();
		Assert.assertEquals(java.util.Collections.singleton(chybejici), ds.getNedostupne());

		Assume.assumeTrue("práva složky jdou odebrat", necitelna.setReadable(false) && necitelna.list() == null);
		try {
			ds.coMamNacist();
			Assert.assertEquals(new java.util.HashSet<>(java.util.Arrays.asList(chybejici, necitelna)), ds.getNedostupne());
		} finally {
			necitelna.setReadable(true);
		}
	}

	@Test
	public void prepsanySouborSeNacteZnovu() throws Exception {
		final File gpx = tmp.newFile("a.gpx");
		Files.write(gpx.toPath(), "x".getBytes(StandardCharsets.UTF_8));
		final DirScanner ds = new DirScanner();
		ds.seRootDirs(false, new Root(tmp.getRoot(), new Root.Def(10, null, null, true)));
		Assert.assertNotNull(ds.coMamNacist());
		Assert.assertNull("beze změny se nenačítá", ds.coMamNacist());

		final long cas = gpx.lastModified();
		Files.write(gpx.toPath(), "delsi obsah".getBytes(StandardCharsets.UTF_8));
		Assert.assertTrue(gpx.setLastModified(cas));
		Assert.assertNotNull("jiná velikost, stejný čas", ds.coMamNacist());

		Files.write(gpx.toPath(), "jiny obsah!".getBytes(StandardCharsets.UTF_8));
		Assert.assertTrue(gpx.setLastModified(cas + 10_000));
		Assert.assertNotNull("stejná velikost, jiný čas", ds.coMamNacist());
		Assert.assertNull(ds.coMamNacist());
	}

	/** Kořen s vlastním otiskem pozná změnu podle něj, i když se soubor sám nezměnil. */
	@Test
	public void vlastniOtiskSouboru() throws Exception {
		final File db = tmp.newFile("a.db");
		final String[] otisk = { "1" };
		final DirScanner ds = new DirScanner();
		ds.seRootDirs(false, new Root(tmp.getRoot(), new Root.Def(10, null, null, f -> otisk[0])));
		Assert.assertNotNull(ds.coMamNacist());
		Assert.assertNull("beze změny se nenačítá", ds.coMamNacist());
		otisk[0] = "2";
		Assert.assertNotNull(ds.coMamNacist());
		Assert.assertTrue(db.exists());
	}

	/** Soubor, který predikát kořene odmítne, ve výsledku není a jeho změna nic nespustí. */
	@Test
	public void predikatOdmitnutySouborIgnoruje() throws Exception {
		final File sbirka = tmp.newFile("sbirka.txt");
		Files.write(sbirka.toPath(), "Číslo".getBytes(StandardCharsets.UTF_8));
		final File cizi = tmp.newFile("cizi.txt");
		Files.write(cizi.toPath(), "nic".getBytes(StandardCharsets.UTF_8));
		final Root.Def def = new Root.Def(10, java.util.regex.Pattern.compile(".*\\.txt"), null, true, f -> f.getName().startsWith("sbirka"));
		final DirScanner ds = new DirScanner();
		ds.seRootDirs(true, new Root(tmp.getRoot(), def));
		final List<KeFile> prvni = ds.coMamNacist();
		Assert.assertEquals(1, prvni.size());
		Assert.assertEquals(sbirka, prvni.get(0).getFile());
		Files.write(cizi.toPath(), "jiný obsah".getBytes(StandardCharsets.UTF_8));
		Assert.assertTrue(cizi.setLastModified(cizi.lastModified() + 10_000));
		Assert.assertNull("změna odmítnutého souboru", ds.coMamNacist());
	}

	/** Predikát nepatří do rovnosti definic, podle které se pozná typ zdroje. */
	@Test
	public void predikatNemeniRovnostDefinic() {
		final java.util.regex.Pattern vzor = java.util.regex.Pattern.compile(".*");
		Assert.assertEquals(new Root.Def(1, vzor, null, true), new Root.Def(1, vzor, null, true, f -> false));
	}

	@Test
	public void slozkaVynechanaDefiniciSeNeprochazi() throws Exception {
		Files.write(tmp.newFile("a.gpx").toPath(), "x".getBytes(StandardCharsets.UTF_8));
		final File nahledy = tmp.newFolder("nahledy");
		Files.write(new File(nahledy, "b.gpx").toPath(), "y".getBytes(StandardCharsets.UTF_8));
		final java.util.Set<java.nio.file.Path> navstivene = new java.util.HashSet<>();
		final Root.Def bezNahledu = new Root.Def(10, null, null) {
			@Override
			public boolean vynechatSlozku(final java.nio.file.Path slozka) {
				navstivene.add(slozka.getFileName());
				return "nahledy".equals(slozka.getFileName().toString());
			}
		};
		final List<KeFile> soubory = new DirScanner().scan(new Root(tmp.getRoot(), bezNahledu));
		Assert.assertEquals(1, soubory.size());
		Assert.assertEquals("a.gpx", soubory.get(0).getFile().getName());
		Assert.assertTrue("definice se ptá na podsložky", navstivene.contains(Paths.get("nahledy")));
	}
}

