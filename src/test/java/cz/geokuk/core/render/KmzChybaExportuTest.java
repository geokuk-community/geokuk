package cz.geokuk.core.render;

import static com.google.common.truth.Truth.assertThat;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutionException;

import javax.swing.SwingUtilities;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import cz.geokuk.framework.Progressor;

/** Chyba při exportu KMZ ukončí rendrování (dialog se uvolní) a nedokončený soubor nezůstane. */
public class KmzChybaExportuTest {

	@Rule
	public final TemporaryFolder slozka = new TemporaryFolder();

	@Test
	public void chybaExportuUkonciRendrovaniASmazeSoubor() throws Exception {
		final RenderModel model = mock(RenderModel.class, RETURNS_DEEP_STUBS);
		when(model.getOutputFolder()).thenReturn(slozka.getRoot());
		when(model.getRenderSettings().getPureFileName().getText()).thenReturn("export");
		when(model.createRenderedCoord()).thenThrow(new IllegalStateException("chyba při rendrování"));
		final GoogleEarthRenderSwingWorker worker = new GoogleEarthRenderSwingWorker();
		worker.inject(model);
		worker.progressor = mock(Progressor.class);

		// Chyba práce na pozadí se hlásí jako nezachycená výjimka na EDT; tady je očekávaná.
		final List<Throwable> nezachycene = Collections.synchronizedList(new ArrayList<>());
		final Thread.UncaughtExceptionHandler puvodni = Thread.getDefaultUncaughtExceptionHandler();
		Thread.setDefaultUncaughtExceptionHandler((vlakno, t) -> nezachycene.add(t));
		try {
			worker.execute();
			try {
				worker.get();
			} catch (final ExecutionException e) {
				// Očekávané, ověřuje se níž.
			}
			// done() běží na EDT až po dokončení práce na pozadí.
			for (int i = 0; i < 100 && nezachycene.isEmpty(); i++) {
				SwingUtilities.invokeAndWait(() -> {});
				Thread.sleep(20);
			}
		} finally {
			Thread.setDefaultUncaughtExceptionHandler(puvodni);
		}

		assertThat(nezachycene).hasSize(1);
		assertThat(nezachycene.get(0).getMessage()).contains("chyba při rendrování");
		verify(model).rendrovaniSkoncilo(null);
		assertThat(new File(slozka.getRoot(), "export.kmz").exists()).isFalse();
	}
}
