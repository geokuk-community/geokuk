package cz.geokuk.plugins.kesoid.importek;

import static com.google.common.truth.Truth.assertThat;

import java.io.File;
import java.nio.file.Files;
import java.util.*;
import java.util.concurrent.CompletableFuture;

import org.junit.*;
import org.junit.rules.TemporaryFolder;

import cz.geokuk.framework.*;
import cz.geokuk.plugins.kesoid.KesBag;
import cz.geokuk.plugins.kesoid.Wpt;
import cz.geokuk.plugins.kesoid.genetika.Genom;
import cz.geokuk.plugins.kesoid.kind.KesoidPluginManager;
import cz.geokuk.plugins.kesoid.mvc.*;
import cz.geokuk.util.file.KeFile;

/** Načítání keší používá index fotek a na konci ho zapíše a zavře. */
public class ZapojeniIndexuFotekTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	@Test
	public void nezmenenaFotkaSePoRestartuVezmeZIndexu() throws Exception {
		final File fotka = tmp.newFile("a.nef");
		Files.write(fotka.toPath(), VzorkyFotek.tiff(100));
		final Genom genom = new Genom();
		assertThat(nacti(genom).getWpts()).hasSize(1);

		// Obsah bez polohy, podle času a velikosti ale stejný soubor.
		final long zmena = fotka.lastModified();
		Files.write(fotka.toPath(), new byte[(int) fotka.length()]);
		assertThat(fotka.setLastModified(zmena)).isTrue();

		final List<Wpt> wpts = new ArrayList<>(nacti(genom).getWpts());
		assertThat(wpts).hasSize(1);
		Assert.assertEquals(VzorkyFotek.LAT, wpts.get(0).getWgs().lat, 1e-5);
		Assert.assertEquals(VzorkyFotek.LON, wpts.get(0).getWgs().lon, 1e-5);
	}

	/** Načtení s novým načítačem, jako po restartu programu. */
	private KesBag nacti(final Genom genom) throws Exception {
		final MultiNacitac nacitac = new MultiNacitac(model());
		nacitac.setRootDirs(true, tmp.getRoot(), null, null, Collections.<File>emptySet());
		return nacitac.nacti(new CompletableFuture<Void>(), genom);
	}

	private static KesoidModel model() {
		final ProgressModel progress = new ProgressModel();
		progress.inject(udalost -> {});
		final KesoidModel model = new KesoidModel() {
			@Override
			public GccomNick getGccomNick() {
				return new GccomNick("Ja", 42);
			}

			@Override
			public GsakParametryNacitani getGsakParametryNacitani() {
				return new GsakParametryNacitani();
			}

			@Override
			public KesBag getVsechnyKesoidy() {
				return null;
			}

			@Override
			public void fire(final Event0<?> udalost) {}

			@Override
			public void setNacitaneZdroje(final InformaceOZdrojich zdroje) {}

			@Override
			public void zaradGsakDatabaze(final Set<File> databaze, final Set<File> nedostupne) {}

			@Override
			public void zaradOpensakDatabaze(final Set<File> databaze, final Set<File> nedostupne) {}

			@Override
			public void zaradGeogetDatabaze(final Set<File> databaze, final Set<File> nedostupne) {}

			@Override
			public boolean jeZdrojZapnut(final File zdroj) {
				return true;
			}

			@Override
			public boolean maSeNacist(final File zdroj) {
				return true;
			}

			@Override
			public boolean maSeNacist(final KeFile zdroj) {
				return true;
			}

			@Override
			public synchronized Set<String> getCasyDatZdroju() {
				return new LinkedHashSet<>();
			}

			@Override
			public synchronized void setCasyDatZdroju(final Set<String> zaznamy) {}
		};
		model.inject(progress);
		model.inject(new KesoidPluginManager());
		return model;
	}
}
