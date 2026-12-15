package cz.geokuk.plugins.kesoid.kind.znamka;

import static com.google.common.truth.Truth.assertThat;

import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import javax.swing.SwingUtilities;

import org.junit.*;
import org.junit.rules.TemporaryFolder;

import cz.geokuk.core.onoffline.OnofflineModelChangeEvent;
import cz.geokuk.util.net.ConditionalGet;

/** Model stahuje jen v online režimu a jen se sbírkou. */
public class ZnamkyModelTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private final CountDownLatch stazeno = new CountDownLatch(1);
	private ZnamkyModel model;

	@Before
	public void setUp() {
		final Path slozka = tmp.getRoot().toPath().resolve("znamky");
		final SpravaFeeduZnamek sprava = new SpravaFeeduZnamek(slozka, (uri, etag, cil) -> {
			stazeno.countDown();
			return new ConditionalGet.NotModified();
		});
		model = new ZnamkyModel(sprava, Clock.fixed(Instant.parse("2026-12-15T10:00:00Z"), ZoneOffset.UTC));
	}

	private void naEdt(final Runnable r) throws Exception {
		SwingUtilities.invokeAndWait(r);
	}

	@Test
	public void offlineNestahuje() throws Exception {
		naEdt(() -> {
			model.onEvent(new OnofflineModelChangeEvent(false));
			model.hlaseni(new ZnamkaProcak.Vysledek(true, false, 0, 0));
			model.tik();
		});
		assertThat(stazeno.await(200, TimeUnit.MILLISECONDS)).isFalse();
	}

	@Test
	public void bezSbirkyNestahuje() throws Exception {
		naEdt(() -> {
			model.onEvent(new OnofflineModelChangeEvent(true));
			model.hlaseni(new ZnamkaProcak.Vysledek(false, true, 0, 0));
			model.tik();
		});
		assertThat(stazeno.await(200, TimeUnit.MILLISECONDS)).isFalse();
	}

	@Test
	public void seSbirkouOnlineStahne() throws Exception {
		naEdt(() -> {
			model.onEvent(new OnofflineModelChangeEvent(true));
			model.hlaseni(new ZnamkaProcak.Vysledek(true, false, 0, 0));
		});
		assertThat(stazeno.await(10, TimeUnit.SECONDS)).isTrue();
	}

	/** Přechod do online režimu stáhne feed, když už načtení sbírku našlo. */
	@Test
	public void prechodDoOnlineStahne() throws Exception {
		naEdt(() -> {
			model.onEvent(new OnofflineModelChangeEvent(false));
			model.hlaseni(new ZnamkaProcak.Vysledek(true, false, 0, 0));
			model.onEvent(new OnofflineModelChangeEvent(true));
		});
		assertThat(stazeno.await(10, TimeUnit.SECONDS)).isTrue();
	}
}
