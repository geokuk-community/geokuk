package cz.geokuk.plugins.cesty;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.junit.*;
import org.junit.rules.TemporaryFolder;

import cz.geokuk.core.coordinates.Wgs;
import cz.geokuk.core.program.FPref;
import cz.geokuk.framework.MyPreferences;
import cz.geokuk.plugins.cesty.data.*;

/** Neuložené cesty přežijí ukončení programu kvůli došlé paměti. */
public class ZachranaCestTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private final Doc doc = new Doc();
	private final List<File> otevrene = new ArrayList<>();
	private final List<File> importovane = new ArrayList<>();
	private final List<String> dotazy = new ArrayList<>();
	private final ZachranaCest zachrana = new ZachranaCest();
	private File slozka;

	@Before
	public void setUp() {
		slozka = tmp.getRoot();
		zapomenNabidnutou();
		zachrana.inject(new CestyModel() {
			@Override
			public Doc getDoc() {
				return doc;
			}

			@Override
			File slozkaCest() {
				return slozka;
			}

			@Override
			void otevriZachranene(final File file) {
				otevrene.add(file);
			}

			@Override
			public void importuj(final List<File> files) {
				importovane.addAll(files);
			}
		});
	}

	@After
	public void zapomenNabidnutou() {
		MyPreferences.current().node(FPref.VYLET_node).remove(FPref.NABIDNUTA_ZACHRANA_value);
	}

	private void nakresli(final String nazev) {
		final Updator updator = new Updator();
		final Cesta cesta = Cesta.create();
		updator.xadd(doc, cesta);
		updator.setNazev(cesta, nazev);
		updator.pridejNaKonec(cesta, new Wgs(50, 14).toMou());
		updator.pridejNaKonec(cesta, new Wgs(50.01, 14).toMou());
	}

	private boolean odpovez(final String dotaz, final boolean odpoved) {
		dotazy.add(dotaz);
		return odpoved;
	}

	@Test
	public void zmeneneCestyZapiseVedleAPuvodniSouborNecha() throws Exception {
		final File puvodni = tmp.newFile("vylet.gpx");
		doc.setFile(puvodni);
		nakresli("Okruh");
		final String text = zachrana.zachran();
		final File soubor = ZachranaCest.posledni(slozka, "");
		Assert.assertTrue(text, text.contains(soubor.getPath()));
		final List<Cesta> cesty = new CestyZperzistentnovac().nacti(Collections.singletonList(soubor), null);
		Assert.assertEquals(1, cesty.size());
		Assert.assertEquals("Okruh", cesty.get(0).getNazev());
		Assert.assertEquals(0, puvodni.length());
		Assert.assertEquals(puvodni, doc.getFile());
		Assert.assertTrue(doc.isChanged());
	}

	@Test
	public void dalsiZachranaTehozBehuPrepiseSvujSoubor() throws Exception {
		nakresli("První");
		zachrana.zachran();
		nakresli("Druhá");
		zachrana.zachran();
		Assert.assertEquals(1, slozka.list().length);
		final String gpx = new String(Files.readAllBytes(ZachranaCest.posledni(slozka, "").toPath()), StandardCharsets.UTF_8);
		Assert.assertTrue(gpx, gpx.contains("Druhá"));
	}

	@Test
	public void ulozeneAPrazdneCestySeNezapisuji() throws Exception {
		Assert.assertNull(zachrana.zachran());
		nakresli("Okruh");
		doc.resetChanged();
		Assert.assertNull(zachrana.zachran());
		Assert.assertEquals(0, slozka.list().length);
	}

	@Test
	public void nabidneJednouPosledniZachranuASouborNecha() throws Exception {
		tmp.newFile("zachrana-cest-2026-12-20-10-00-00.gpx");
		final File posledni = tmp.newFile("zachrana-cest-2026-12-21-10-00-00.gpx");
		tmp.newFile("zachrana-cest-2026-12-21-10-00-00 (1).gpx");
		tmp.newFile("Můj výlet.gpx");
		zachrana.nabidni(d -> odpovez(d, true));
		zachrana.nabidni(d -> odpovez(d, true));
		Assert.assertEquals(1, dotazy.size());
		Assert.assertTrue(dotazy.get(0), dotazy.get(0).contains(posledni.getPath()));
		Assert.assertEquals(Collections.singletonList(posledni), otevrene);
		Assert.assertTrue(posledni.exists());
	}

	@Test
	public void odmitnutaNabidkaNicNeotevreANeopakujeSe() throws Exception {
		tmp.newFile("zachrana-cest-2026-12-21-10-00-00.gpx");
		zachrana.nabidni(d -> odpovez(d, false));
		zachrana.nabidni(d -> odpovez(d, false));
		Assert.assertEquals(1, dotazy.size());
		Assert.assertTrue(otevrene.isEmpty());
	}

	@Test
	public void rozkresleneCestyPoStartuZustanou() throws Exception {
		final File zachranene = tmp.newFile("zachrana-cest-2026-12-21-10-00-00.gpx");
		nakresli("Nová");
		zachrana.nabidni(d -> odpovez(d, true));
		Assert.assertTrue(otevrene.isEmpty());
		Assert.assertEquals(Collections.singletonList(zachranene), importovane);
	}

	@Test
	public void bezSlozkyCestSeNicNenabidne() {
		slozka = new File(tmp.getRoot(), "chybi");
		zachrana.nabidni(d -> odpovez(d, true));
		Assert.assertTrue(dotazy.isEmpty());
	}

	/** Zachráněné cesty jsou neuložený dokument bez souboru: Uložit se zeptá kam a příští start otevře to, co předtím. */
	@Test
	public void zachraneneCestySeOtevrouJakoNeulozene() throws Exception {
		nakresli("Okruh");
		zachrana.zachran();
		final File soubor = ZachranaCest.posledni(slozka, "");
		final MyPreferences pref = MyPreferences.current().node("test-zachrana-cest");
		final File vylet = tmp.newFile("Můj výlet.gpx");
		pref.node(FPref.VYLET_node).putFile(FPref.AKTUALNI_SOUBOR_value, vylet);
		final CestyModel model = new CestyModel() {
			@Override
			protected MyPreferences currPrefe() {
				return pref;
			}

			@Override
			File slozkaCest() {
				return slozka;
			}
		};
		model.inject((cz.geokuk.framework.EventFirer) event -> {});
		model.inject(new cz.geokuk.core.coord.PoziceModel() {
			@Override
			public void refreshPozice() {}
		});
		final CestyOtevriSwingWorker w = new CestyOtevriSwingWorker(new CestyZperzistentnovac(), null, model, soubor, true);
		javax.swing.SwingUtilities.invokeAndWait(w::execute);
		w.get();
		final long konec = System.currentTimeMillis() + 5000;
		while (model.getDoc().isEmpty() && System.currentTimeMillis() < konec) {
			javax.swing.SwingUtilities.invokeAndWait(() -> {});
			Thread.sleep(10);
		}
		Assert.assertEquals("Okruh", model.getDoc().getCesty().iterator().next().getNazev());
		Assert.assertTrue(model.getDoc().isChanged());
		Assert.assertNull(model.getDoc().getFile());
		Assert.assertNotEquals("Uložit nenabídne záchranný soubor", soubor, model.getImplicitniVyletNovyFile());
		Assert.assertEquals(vylet, pref.node(FPref.VYLET_node).getFile(FPref.AKTUALNI_SOUBOR_value, null));
	}
}
