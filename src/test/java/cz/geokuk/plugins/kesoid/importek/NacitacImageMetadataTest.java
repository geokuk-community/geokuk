package cz.geokuk.plugins.kesoid.importek;

import static com.google.common.truth.Truth.assertThat;

import java.io.*;
import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

/** Načtení fotky s GPS souřadnicemi v EXIF. */
public class NacitacImageMetadataTest {

	private static final File FOTKA = new File("testData/dev1/gkuk/fotky/fotky - Chřiby/DSC04946.jpg");

	/** Bez úlohy ({@code future == null}) se fotka načte stejně jako u ostatních načítačů, nespadne na NPE. */
	@Test
	public void fotkaSeNacteIBezUlohy() throws Exception {
		final List<GpxWpt> w = new ArrayList<>();
		try (InputStream istm = new FileInputStream(FOTKA)) {
			new NacitacImageMetadata().nacti(istm, FOTKA.getPath(), new Builder(w), null);
		}
		assertThat(w).hasSize(1);
		assertThat(w.get(0).name).isEqualTo(FOTKA.getName());
		assertThat(w.get(0).sym).isEqualTo("Photo");
		assertThat(w.get(0).wgs).isNotNull();
	}

	/** Fotka v zipu má v cestě oba oddělovače; jméno waypointu je jen jméno souboru, ve Windows i jinde. */
	@Test
	public void jmenoFotkyZeZipuJeBezCestyKZipu() {
		assertThat(NacitacImageMetadata.jmenoSouboru("C:\\data\\fotky.zip/DSC05432.jpg", '\\')).isEqualTo("DSC05432.jpg");
		assertThat(NacitacImageMetadata.jmenoSouboru("/home/data/fotky.zip/DSC05432.jpg", '/')).isEqualTo("DSC05432.jpg");
	}

	/** Fotka mimo zip má jméno jako dřív. */
	@Test
	public void jmenoFotkyMimoZipJeJmenoSouboru() {
		assertThat(NacitacImageMetadata.jmenoSouboru("C:\\data\\fotky\\DSC05432.jpg", '\\')).isEqualTo("DSC05432.jpg");
		assertThat(NacitacImageMetadata.jmenoSouboru("/home/data/fotky/DSC05432.jpg", '/')).isEqualTo("DSC05432.jpg");
		assertThat(NacitacImageMetadata.jmenoSouboru("DSC05432.jpg", '\\')).isEqualTo("DSC05432.jpg");
	}

	private static final class Builder implements IImportBuilder {
		private final List<GpxWpt> w;

		Builder(final List<GpxWpt> w) {
			this.w = w;
		}

		@Override
		public void addGpxWpt(final GpxWpt g) {
			w.add(g);
		}

		@Override
		public void init() {}

		@Override
		public void done() {}

		@Override
		public void addTrackWpt(final GpxWpt wpt) {}

		@Override
		public void begTrack() {}

		@Override
		public void begTrackSegment() {}

		@Override
		public void endTrack() {}

		@Override
		public void endTrackSegment() {}

		@Override
		public void setTrackName(final String nazev) {}
	}
}
