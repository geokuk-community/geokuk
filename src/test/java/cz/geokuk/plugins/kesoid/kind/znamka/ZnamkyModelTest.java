package cz.geokuk.plugins.kesoid.kind.znamka;

import static com.google.common.truth.Truth.assertThat;

import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import javax.swing.SwingUtilities;

import org.junit.*;
import org.junit.rules.TemporaryFolder;

import cz.geokuk.core.onoffline.OnofflineModelChangeEvent;
import cz.geokuk.core.program.FPref;
import cz.geokuk.framework.MyPreferences;
import cz.geokuk.plugins.kesoid.KesoidFilterModel;
import cz.geokuk.plugins.kesoid.genetika.Genom;
import cz.geokuk.plugins.kesoid.genetika.QualAlelaNames;
import cz.geokuk.plugins.kesoid.mvc.KesoidModel;
import cz.geokuk.util.net.ConditionalGet;

/** Model stahuje jen v online režimu a jen se sbírkou; prodejní místa ve filtru zhasne jednou. */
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
		model = new ZnamkyModel(sprava, Clock.fixed(Instant.parse("2026-12-15T10:00:00Z"), ZoneOffset.UTC)) {
			@Override
			protected MyPreferences currPrefe() {
				return uzel();
			}
		};
		// Uzly jsou trvalé (target/test-data), příznak z minulého běhu by test zkreslil: zhasniMistaPoprve ho píše přímo do uzlu,
		// hlášení modelu do jeho uzlu filtru.
		uzel().remove(FPref.KESOID_FILTER_PRODEJNI_MISTA_ZHASNUTA_value);
		uzel().node(FPref.KESOID_FILTR_node).remove(FPref.KESOID_FILTER_PRODEJNI_MISTA_ZHASNUTA_value);
	}

	private static MyPreferences uzel() {
		return MyPreferences.current().node("test-znamky-zhasnuti");
	}

	/** Model filtru nad testovacím uzlem; bez bagu filtrování nespouští. */
	private static final class FiltrModel extends KesoidModel {
		FiltrModel(final String... nechtene) {
			inject(new KesoidFilterModel());
			setJmenaNechtenychAlel(new QualAlelaNames(nechtene));
		}

		@Override
		public void fire(final cz.geokuk.framework.Event0<?> udalost) {}

		@Override
		protected MyPreferences currPrefe() {
			return MyPreferences.current().node("test-znamky-zhasnuti-model");
		}

		Iterable<String> nechtene() {
			return getFilter().getJmenaNechtenychAlel().getQualNames();
		}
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

	@Test
	public void mistaSeZhasnouJednou() {
		final List<String> zhasnute = new ArrayList<>();
		assertThat(ZnamkyModel.zhasniMistaPoprve(uzel(), zhasnute::add)).isTrue();
		assertThat(zhasnute).containsExactly("tzp:druh");
		assertThat(ZnamkyModel.zhasniMistaPoprve(uzel(), zhasnute::add)).isFalse();
		assertThat(zhasnute).containsExactly("tzp:druh");
	}

	@Test
	public void ulozenyFiltrBezMistSeDoplni() {
		final FiltrModel filtr = new FiltrModel("fnd:vztah", "dsbl:stav");
		ZnamkyModel.zhasniMistaPoprve(uzel(), a -> filtr.filtrujDleAlely(a, false));
		assertThat(filtr.nechtene()).containsExactly("fnd:vztah", "dsbl:stav", "tzp:druh");
	}

	@Test
	public void vychoziFiltrSMistyJenZapisePriznak() {
		final FiltrModel filtr = new FiltrModel("fnd:vztah", "dsbl:stav", "arch:stav", "tzp:druh");
		assertThat(ZnamkyModel.zhasniMistaPoprve(uzel(), a -> filtr.filtrujDleAlely(a, false))).isTrue();
		assertThat(filtr.nechtene()).containsExactly("fnd:vztah", "dsbl:stav", "arch:stav", "tzp:druh");
		assertThat(uzel().getBoolean(FPref.KESOID_FILTER_PRODEJNI_MISTA_ZHASNUTA_value, false)).isTrue();
		assertThat(ZnamkyModel.zhasniMistaPoprve(uzel(), a -> filtr.filtrujDleAlely(a, false))).isFalse();
	}

	@Test
	public void uzivatelZapnulMistaZustanou() {
		final FiltrModel filtr = new FiltrModel("fnd:vztah");
		ZnamkyModel.zhasniMistaPoprve(uzel(), a -> filtr.filtrujDleAlely(a, false));
		filtr.filtrujDleAlely("tzp:druh", true);
		ZnamkyModel.zhasniMistaPoprve(uzel(), a -> filtr.filtrujDleAlely(a, false));
		assertThat(filtr.nechtene()).containsExactly("fnd:vztah");
	}

	@Test
	public void hlaseniBezFeeduNezhasina() throws Exception {
		final FiltrModel filtr = new FiltrModel("fnd:vztah");
		model.inject(filtr);
		naEdt(() -> model.hlaseni(new ZnamkaProcak.Vysledek(true, false, 0, 0)));
		assertThat(filtr.nechtene()).containsExactly("fnd:vztah");
	}

	/** Hlášení načtení s feedem i sbírkou zhasne místa jednou a zapíše příznak do uzlu filtru. */
	@Test
	public void hlaseniSFeedemISbirkouZhasneMistaJednou() throws Exception {
		final FiltrModel filtr = new FiltrModel("fnd:vztah");
		model.inject(filtr);
		naEdt(() -> model.hlaseni(new ZnamkaProcak.Vysledek(true, true, 4, 0)));
		assertThat(filtr.nechtene()).containsExactly("fnd:vztah", "tzp:druh");
		assertThat(uzel().node(FPref.KESOID_FILTR_node).getBoolean(FPref.KESOID_FILTER_PRODEJNI_MISTA_ZHASNUTA_value, false)).isTrue();
		filtr.filtrujDleAlely("tzp:druh", true);
		naEdt(() -> model.hlaseni(new ZnamkaProcak.Vysledek(true, true, 4, 0)));
		assertThat(filtr.nechtene()).containsExactly("fnd:vztah");
	}

	/** Výchozí filtr zhasíná místa; jména výchozích nechtěných alel (v KesoidModel jako text) musí v genomu existovat. */
	@Test
	public void vychoziFiltrZhasinaMista() {
		final FiltrModel filtr = new FiltrModel();
		filtr.nastavImplicitniFiltr();
		final Set<String> nechtene = new java.util.HashSet<>();
		filtr.nechtene().forEach(nechtene::add);
		assertThat(nechtene.contains(ZnamkaPlugin.QUAL_ALELA_MISTA)).isTrue();
		assertThat(new Genom().searchAlelasByQualNames(new QualAlelaNames(nechtene)).size()).isEqualTo(nechtene.size());
	}

	@Test
	public void qualJmenoAlelyMista() {
		assertThat(ZnamkaPlugin.QUAL_ALELA_MISTA).isEqualTo(new Genom().ALELA_tzp.qualName());
	}
}
