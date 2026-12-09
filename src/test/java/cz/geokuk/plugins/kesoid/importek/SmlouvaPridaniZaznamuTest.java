package cz.geokuk.plugins.kesoid.importek;

import static com.google.common.truth.Truth.assertThat;

import java.io.File;

import org.junit.*;

import cz.geokuk.core.coordinates.Wgs;
import cz.geokuk.framework.ProgressModel;
import cz.geokuk.plugins.kesoid.genetika.Genom;
import cz.geokuk.plugins.kesoid.kind.KesoidPluginManager;
import cz.geokuk.plugins.kesoid.mvc.GccomNick;
import cz.geokuk.util.file.*;

/** Vstup načítání přijme jen záznam, kterému načítač doplnil zdroj a jméno. */
public class SmlouvaPridaniZaznamuTest {

	private KesoidImportBuilder builder;

	@Before
	public void setUp() {
		final ProgressModel progress = new ProgressModel();
		progress.inject(udalost -> {});
		builder = new KesoidImportBuilder(new Genom(), new GccomNick("Ja", 42), progress, new KesoidPluginManager());
		builder.init();
		final File adresar = new File("data");
		builder.setCurrentlyLoading(new KeFile(new FileAndTime(new File(adresar, "test.gpx"), 0), new Root(adresar, new Root.Def(0, null, null))), true);
	}

	private static GpxWpt wpt(final String jmeno) {
		final GpxWpt wpt = new GpxWpt();
		wpt.name = jmeno;
		wpt.wgs = new Wgs(50.1, 14.4);
		wpt.sym = "Waypoint";
		return wpt;
	}

	@Test
	public void zaznamBezZdrojeOdmitne() {
		final IllegalStateException e = Assert.assertThrows(IllegalStateException.class, () -> builder.pridej(wpt("WP1")));
		assertThat(e.getMessage()).contains("zdroj");
	}

	@Test
	public void zaznamBezJmenaOdmitne() {
		final GpxWpt wpt = wpt(null);
		wpt.zdroj = builder.zdroj();
		final IllegalStateException e = Assert.assertThrows(IllegalStateException.class, () -> builder.pridej(wpt));
		assertThat(e.getMessage()).contains("jméno");
	}

	@Test
	public void doplnenyZaznamPrijme() {
		final GpxWpt wpt = wpt(null);
		Nacitac0.doplnZdrojAJmeno(wpt, builder);
		builder.pridej(wpt);
		assertThat(builder.getPoctyCurrent()).asList().containsExactly(1, 1).inOrder();
		assertThat(wpt.name).startsWith("Geokuk");
	}
}
