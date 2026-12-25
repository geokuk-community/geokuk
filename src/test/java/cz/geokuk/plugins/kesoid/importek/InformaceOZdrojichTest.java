package cz.geokuk.plugins.kesoid.importek;

import static org.junit.Assert.*;

import java.io.File;
import java.util.*;

import org.junit.Test;

import cz.geokuk.util.file.*;

/** Strom zdrojů keší: skládání do složek, součty waypointů a čas nejnovějších dat. */
public class InformaceOZdrojichTest {

	private static final File KOREN = new File("data").getAbsoluteFile();
	private static final Root ROOT = new Root(KOREN, new Root.Def(Integer.MAX_VALUE, null, null));

	private final InformaceOZdrojich.Builder builder = InformaceOZdrojich.builder();

	private static KeFile soubor(final String cesta, final long cas) {
		return new KeFile(new FileAndTime(new File(KOREN, cesta), cas), ROOT);
	}

	private InformaceOZdroji pridej(final String cesta, final long cas, final boolean nacteno, final int celkem, final int branych) {
		final InformaceOZdroji i = builder.add(soubor(cesta, cas), nacteno);
		i.pocetWaypointuCelkem = celkem;
		i.pocetWaypointuBranych = branych;
		return i;
	}

	private static List<String> jmena(final Collection<InformaceOZdroji> zdroje) {
		final List<String> jmena = new ArrayList<>();
		for (final InformaceOZdroji i : zdroje) {
			jmena.add(i.jmenoZdroje.getFile().getName());
		}
		return jmena;
	}

	@Test
	public void souctySePocitajiPresSlozky() {
		pridej("a/jedna.gpx", 10, true, 5, 4);
		pridej("a/dva.gpx", 20, true, 7, 6);
		final InformaceOZdroji treti = pridej("b.gpx", 30, true, 1, 1);
		final InformaceOZdrojich info = builder.done();
		final InformaceOZdroji a = info.get(soubor("a", 0));
		assertEquals(12, a.getPocetWaypointuCelkemSDetmi());
		assertEquals(10, a.getPocetWaypointuBranychSDetmi());
		assertEquals(13, info.getRoot().getPocetWaypointuCelkemSDetmi());
		assertEquals(11, info.getRoot().getPocetWaypointuBranychSDetmi());
		assertEquals(1, treti.getPocetWaypointuCelkemSDetmi());
		assertEquals("soubor a složka, vlastní počet složka nemá", 0, a.pocetWaypointuCelkem);
	}

	@Test
	public void slozkyPredSouboryBezOhleduNaVelikostPismen() throws Exception {
		final File tmp = java.nio.file.Files.createTempDirectory("zdroje").toFile();
		try {
			final Root root = new Root(tmp, new Root.Def(Integer.MAX_VALUE, null, null));
			for (final String s : new String[] { "Z/x.gpx", "Z/y.gpx" }) {
				final File f = new File(tmp, s);
				f.getParentFile().mkdirs();
				assertTrue(f.createNewFile());
				builder.add(new KeFile(new FileAndTime(f, 0), root), true);
			}
			for (final String s : new String[] { "b.gpx", "A.gpx", "C.gpx" }) {
				final File f = new File(tmp, s);
				assertTrue(f.createNewFile());
				builder.add(new KeFile(new FileAndTime(f, 0), root), true);
			}
			final InformaceOZdroji koren = builder.done().getRoot().getChildren().get(0);
			assertEquals(Arrays.asList("Z", "A.gpx", "b.gpx", "C.gpx"), jmena(koren.getChildren()));
		} finally {
			for (final String s : new String[] { "Z/x.gpx", "Z/y.gpx", "Z", "b.gpx", "A.gpx", "C.gpx", "" }) {
				new File(tmp, s).delete();
			}
		}
	}

	/** Složka s jediným obsahem se ve stromu přeskočí, cesta se ukáže najednou. */
	@Test
	public void nevetvenaCestaSeSlouci() {
		final InformaceOZdroji a = pridej("x/y/a.gpx", 0, true, 1, 1);
		final InformaceOZdroji b = pridej("x/z/b.gpx", 0, true, 1, 1);
		final InformaceOZdrojich info = builder.done();
		final InformaceOZdroji x = info.get(soubor("x", 0));
		assertEquals("ani složka y, ani z", Arrays.asList("a.gpx", "b.gpx"), jmena(x.getChildren()));
		assertSame(x, a.parent);
		assertEquals("cesta od nadřazeného", new File("y", "a.gpx").getPath(), a.getDisplayName());
		assertEquals(new File("z", "b.gpx").getPath(), b.getDisplayName());
		assertSame("kořen dat má jen x, ve stromu ho zastoupí", x, info.getRoot().getChildren().get(0));
		assertEquals("nejvyšší složka celou cestou", new File(KOREN, "x").getPath(), x.getDisplayName());
	}

	@Test
	public void casNejnovejsichDatJenZNactenych() {
		assertEquals("bez zdrojů", 0, InformaceOZdrojich.builder().done().getYungest());
		pridej("a.gpx", 10, true, 1, 1);
		pridej("b.gpx", 30, true, 1, 1);
		pridej("c.gpx", 20, true, 1, 1);
		pridej("vypnuty.gpx", 99, false, 0, 0);
		final InformaceOZdrojich info = builder.done();
		assertEquals(30, info.getYungest());
		assertEquals(3, info.getSourceCount(true));
		assertEquals(1, info.getSourceCount(false));
	}

	@Test
	public void podstromJeSlozkaSeVsimPodNi() {
		pridej("a/jedna.gpx", 0, true, 1, 1);
		pridej("a/b/dva.gpx", 0, true, 1, 1);
		pridej("a/b/tri.gpx", 0, true, 1, 1);
		pridej("jinde.gpx", 0, true, 1, 1);
		final InformaceOZdrojich info = builder.done();
		assertEquals(new HashSet<>(Arrays.asList("a", "b", "jedna.gpx", "dva.gpx", "tri.gpx")), new HashSet<>(jmena(info.getSubtree(soubor("a", 0)))));
		assertEquals(Collections.singletonList("jinde.gpx"), jmena(info.getSubtree(soubor("jinde.gpx", 0))));
	}

	@Test
	public void stejnyZdrojPodruheJeTentyz() {
		final InformaceOZdroji a = pridej("a.gpx", 0, true, 1, 1);
		assertSame(a, builder.add(soubor("a.gpx", 5), true));
		final InformaceOZdrojich info = builder.done();
		assertSame(a, info.get(soubor("a.gpx", 0)));
		assertNull(info.get(soubor("neni.gpx", 0)));
		assertNull("cizí kořen", info.get(new KeFile(new FileAndTime(new File(KOREN, "x"), 0), new Root(new File(KOREN, "x"), new Root.Def(0, null, null)))));
		assertTrue(info.getJmenaZdroju().contains(new File(KOREN, "a.gpx")));
	}
}
