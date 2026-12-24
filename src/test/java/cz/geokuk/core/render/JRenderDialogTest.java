package cz.geokuk.core.render;

import static com.google.common.truth.Truth.assertThat;

import java.awt.*;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import javax.swing.*;

import org.junit.*;

import cz.geokuk.core.coord.Coord;
import cz.geokuk.core.coord.VyrezChangedEvent;
import cz.geokuk.core.coordinates.Wgs;
import cz.geokuk.core.hledani.RefreshorVysledkuHledani;
import cz.geokuk.core.hledani.VysledekHledani;
import cz.geokuk.framework.*;
import cz.geokuk.plugins.geocoding.GeocodingModel;
import cz.geokuk.plugins.geocoding.Nalezenec;
import cz.geokuk.plugins.mapy.ZmenaMapNastalaEvent;
import cz.geokuk.plugins.mapy.kachle.data.EKaType;
import cz.geokuk.plugins.refbody.ReferencniBodSeZmenilEvent;

/** Dialog exportu s modelem: volby se propíšou do nastavení a zpátky, co se ukazuje pro který výstup, jména z adresy a tlačítka. */
public class JRenderDialogTest {

	private static final Wgs STRED = new Wgs(49.2, 16.6);

	private final MyPreferences pref = MyPreferences.current().node("test-dialog-exportu");
	private final EventManager udalosti = new EventManager();
	private final List<String> spusteno = new ArrayList<>();
	private final List<Wgs> hledano = new ArrayList<>();
	private RefreshorVysledkuHledani<Nalezenec> prijemceAdres;
	private RenderModel model;
	private JRenderDialog dialog;

	/** Náhled mapy se vyřadí, akce tlačítek zůstanou nezapojené. */
	private class Tovarna implements Factory {
		@Override
		public <T> T init(final T obj) {
			if (obj instanceof JNastavovecMeritka meritko) {
				meritko.inject(model);
				udalosti.registerWeakly(meritko, false);
				meritko.initAfterEventReceiverRegistration();
			} else if (obj instanceof JRenderNahledKachlovnik nahled) {
				nahled.getParent().remove(nahled);
			}
			return obj;
		}

		@Override
		public <T> T initNow(final T obj) {
			return init(obj);
		}
	}

	private interface Prace {
		void proved() throws Exception;
	}

	private static void naEdt(final Prace prace) throws Exception {
		final Throwable[] chyba = new Throwable[1];
		SwingUtilities.invokeAndWait(() -> {
			try {
				prace.proved();
			} catch (final Throwable e) {
				chyba[0] = e;
			}
		});
		if (chyba[0] != null) {
			throw new AssertionError(chyba[0].getMessage(), chyba[0]);
		}
	}

	@Before
	public void setUp() throws Exception {
		Assume.assumeFalse("bez displeje", GraphicsEnvironment.isHeadless());
		naEdt(() -> {
			model = new RenderModel() {
				@Override
				protected MyPreferences currPrefe() {
					return pref;
				}

				@Override
				public void spustRendrovani() {
					spusteno.add(getRenderSettings().getKmzFolderDescription());
				}
			};
			model.inject(udalosti);
			model.initAndFire();
			model.onEvent(new VyrezChangedEvent(vyrez(13)));
			model.uschovejAktualniMeritko();
			dialog = new JRenderDialog();
			// V programu ho dědí ze zobrazeného hlavního okna.
			dialog.setFont(new JLabel().getFont());
			dialog.inject(udalosti);
			dialog.inject(new Tovarna());
			dialog.inject(model);
			dialog.inject(new GeocodingModel() {
				@Override
				public synchronized void spustHledani(final Wgs wgs, final RefreshorVysledkuHledani<Nalezenec> refreshor) {
					hledano.add(wgs);
					prijemceAdres = refreshor;
				}
			});
			dialog.initAfterInject();
			udalosti.registerWeakly(dialog, false);
			dialog.initAfterEventReceiverRegistration();
			posunMapu(STRED);
		});
	}

	@After
	public void uklid() throws Exception {
		if (dialog != null) {
			naEdt(dialog::dispose);
		}
		pref.removeNode();
	}

	private static Coord vyrez(final int moumer) {
		return new Coord(moumer, STRED.toMou(), new Dimension(800, 600), 0);
	}

	private void posunMapu(final Wgs wgs) {
		udalosti.fire(new ReferencniBodSeZmenilEvent(wgs, vyrez(13)));
	}

	private static Stream<Component> vse(final Container kde) {
		return Stream.of(kde.getComponents()).flatMap(c -> c instanceof Container dal ? Stream.concat(Stream.of(c), vse(dal)) : Stream.of(c));
	}

	private <T extends Component> List<T> prvky(final Class<T> typ) {
		return vse(dialog.getContentPane()).filter(typ::isInstance).map(typ::cast).toList();
	}

	private AbstractButton tlacitko(final String text) {
		return prvky(AbstractButton.class).stream().filter(b -> b.getText() != null && b.getText().contains(text)).findFirst().orElseThrow(() -> new AssertionError("chybí " + text));
	}

	private <T extends Component> T prvekVRadku(final Class<T> typ, final String popisek) {
		final JLabel popis = prvky(JLabel.class).stream().filter(l -> popisek.equals(l.getText())).findFirst().orElseThrow(() -> new AssertionError("chybí " + popisek));
		final List<Component> sousedi = List.of(popis.getParent().getComponents());
		final Component prvek = sousedi.get(sousedi.indexOf(popis) + 1);
		return typ.isInstance(prvek) ? typ.cast(prvek) : vse((Container) prvek).filter(typ::isInstance).map(typ::cast).findFirst().orElseThrow();
	}

	private boolean jeVidet(final Component prvek) {
		for (Component c = prvek; c != dialog.getContentPane(); c = c.getParent()) {
			if (!c.isVisible()) {
				return false;
			}
		}
		return true;
	}

	private boolean jeVidetPopisek(final String text) {
		return prvky(JLabel.class).stream().anyMatch(l -> text.equals(l.getText()) && jeVidet(l));
	}

	private JGeocodingComboBox jmenoSouboru() {
		return prvekVRadku(JGeocodingComboBox.class, "Výstupní soubor: ");
	}

	@Test
	public void podleVystupuSeUkazujiJehoVolby() throws Exception {
		naEdt(() -> {
			tlacitko("<i>KMZ</i>").setSelected(true);
			assertThat(model.getRenderSettings().getWhatRender()).isEqualTo(EWhatRender.GOOGLE_EARTH);
			assertThat(jeVidetPopisek("Dlaždice X:")).isTrue();
			assertThat(jeVidetPopisek("Počet kalibračních bodů")).isFalse();
			assertThat(jeVidet(tlacitko("<i>PNG</i>"))).isTrue();
			assertThat(jeVidetPopisek(".kmz")).isTrue();
			assertThat(jeVidet(tlacitko("Rendrovat"))).isTrue();

			tlacitko("<i>OziExplorer</i>").setSelected(true);
			assertThat(jeVidetPopisek("Dlaždice X:")).isFalse();
			assertThat(jeVidetPopisek("Počet kalibračních bodů")).isTrue();
			assertThat(jeVidetPopisek(".map")).isTrue();

			tlacitko("<i>Obrázek mapy</i>").setSelected(true);
			tlacitko("<i>JPG</i>").setSelected(true);
			assertThat(model.getRenderSettings().getImageType()).isEqualTo(EImageType.jpg);
			assertThat(jeVidetPopisek("Dlaždice X:")).isFalse();
			assertThat(jeVidetPopisek("Počet kalibračních bodů")).isFalse();
			assertThat(jeVidetPopisek(".jpg")).isTrue();

			tlacitko("<i>Tisk</i>").setSelected(true);
			assertThat(jeVidet(tlacitko("<i>PNG</i>"))).isFalse();
			assertThat(jeVidet(jmenoSouboru())).isFalse();
			assertThat(jeVidetPopisek("Výstupní složka:")).isFalse();
			assertThat(jeVidet(tlacitko("Tisknout"))).isTrue();
		});
	}

	@Test
	public void volbyDojdouDoNastaveni() throws Exception {
		naEdt(() -> {
			prvekVRadku(JSpinner.class, "Dlaždice X:").setValue(500);
			prvekVRadku(JSpinner.class, "Dlaždice Y:").setValue(300);
			prvekVRadku(JSpinner.class, "Pořadí vykreslení:").setValue(9);
			prvekVRadku(JSpinner.class, "Počet kalibračních bodů").setValue(6);
			prvekVRadku(JPapirMeritkoComboBox.class, "Papírové měřítko:").setSelectedItem("25000");
			prvekVRadku(JSpinner.class, "Měřítko:").setValue(15);
			tlacitko("Srovnat do severu").setSelected(false);

			final RenderSettings nastaveni = model.getRenderSettings();
			assertThat(nastaveni.getKmzMaxDlazdiceX()).isEqualTo(500);
			assertThat(nastaveni.getKmzMaxDlazdiceY()).isEqualTo(300);
			assertThat(nastaveni.getKmzDrawOrder()).isEqualTo(9);
			assertThat(nastaveni.getKalibrBodu()).isEqualTo(6);
			assertThat(nastaveni.getPapiroveMeritko()).isEqualTo(25_000);
			assertThat(nastaveni.getRenderedMoumer()).isEqualTo(15);
			assertThat(nastaveni.isSrovnatDoSeveru()).isFalse();
		});
	}

	@Test
	public void nastaveniZModeluSeUkaze() throws Exception {
		naEdt(() -> {
			final RenderSettings nastaveni = model.getRenderSettings();
			nastaveni.setWhatRender(EWhatRender.OZI_EXPLORER);
			nastaveni.setImageType(EImageType.bmp);
			nastaveni.setKmzMaxDlazdiceX(640);
			nastaveni.setKmzMaxDlazdiceY(480);
			nastaveni.setKalibrBodu(9);
			nastaveni.setKmzDrawOrder(3);
			nastaveni.setRenderedMoumer(12);
			model.setRenderSettings(nastaveni);
			assertThat(tlacitko("<i>OziExplorer</i>").isSelected()).isTrue();
			assertThat(tlacitko("<i>BMP</i>").isSelected()).isTrue();
			assertThat(prvekVRadku(JSpinner.class, "Dlaždice X:").getValue()).isEqualTo(640);
			assertThat(prvekVRadku(JSpinner.class, "Dlaždice Y:").getValue()).isEqualTo(480);
			assertThat(prvekVRadku(JSpinner.class, "Počet kalibračních bodů").getValue()).isEqualTo(9);
			assertThat(prvekVRadku(JSpinner.class, "Pořadí vykreslení:").getValue()).isEqualTo(3);
			assertThat(prvekVRadku(JSpinner.class, "Měřítko:").getValue()).isEqualTo(12);
			assertThat(tlacitko("Rendrovat").getText()).contains(model.getDim().width + " * " + model.getDim().height + " px");
		});
	}

	@Test
	public void meritkoMapySePrevezmeTlacitkem() throws Exception {
		naEdt(() -> {
			final AbstractButton prevzit = tlacitko("Nastavit na měřítko");
			assertThat(prevzit.isEnabled()).isFalse();
			prvekVRadku(JSpinner.class, "Měřítko:").setValue(11);
			assertThat(prevzit.isEnabled()).isTrue();
			assertThat(prevzit.getText()).endsWith(" 13");
			prevzit.doClick(0);
			assertThat(model.getRenderedMoumer()).isEqualTo(13);
			assertThat(prevzit.isEnabled()).isFalse();
		});
	}

	@Test
	public void meritkoSeDrziRozsahuPodkladu() throws Exception {
		naEdt(() -> {
			final EKaType podklad = EKaType.OPEN_STREET;
			udalosti.fire(new ZmenaMapNastalaEvent(podklad));
			final SpinnerNumberModel rozsah = (SpinnerNumberModel) prvekVRadku(JSpinner.class, "Měřítko:").getModel();
			assertThat(rozsah.getMinimum()).isEqualTo(podklad.getMinMoumer());
			assertThat(rozsah.getMaximum()).isEqualTo(podklad.getMaxMoumer());
			assertThat(rozsah.getValue()).isEqualTo(13);
		});
	}

	@Test
	public void jmenoSouboruSeVycistiOdZakazanychZnaku() throws Exception {
		naEdt(() -> {
			jmenoSouboru().setSelectedItem("mapa: a/b?");
			final String jmeno = model.getRenderSettings().getPureFileName().getText();
			assertThat(jmeno).startsWith("mapa");
			assertThat(jmeno).doesNotContainMatch("[:/?]");
			assertThat(jmenoSouboru().getSelectedItem()).isEqualTo(jmeno);
		});
	}

	@Test
	public void jmenoZeSouradnicSeMeniSMapou() throws Exception {
		naEdt(() -> {
			assertThat(jmenoSouboru().getItemAt(0)).isEqualTo("n49200000e16600000z13");
			assertThat(model.getRenderSettings().getPureFileName().getText()).isEqualTo("n49200000e16600000z13");
			posunMapu(new Wgs(-33.5, -70.25));
			assertThat(model.getRenderSettings().getPureFileName().getText()).isEqualTo("s33500000w70250000z13");
		});
	}

	/** Adresa se hledá až chvíli po posledním posunu mapy a její jména se nabídnou pro soubor i pro složku v KMZ. */
	@Test(timeout = 60_000)
	public void jmenaZAdresySeNabidnou() throws Exception {
		final Wgs posledni = new Wgs(49.4, 15.6);
		naEdt(() -> posunMapu(posledni));
		final boolean[] hleda = new boolean[1];
		while (!hleda[0]) {
			Thread.sleep(20);
			naEdt(() -> hleda[0] = prijemceAdres != null);
		}
		naEdt(() -> {
			assertThat(hledano).containsExactly(posledni);
			final Nalezenec misto = new Nalezenec();
			misto.administrativeArea = "Vysočina";
			misto.subAdministrativeArea = "Jihlava";
			misto.locality = "";
			misto.thoroughfare = "Hlavní 1/2";
			misto.adresa = "Hlavní 1/2, Jihlava";
			final VysledekHledani<Nalezenec> vysledek = new VysledekHledani<>();
			vysledek.nalezenci = List.of(misto);
			prijemceAdres.refreshVysledekHledani(vysledek);
			final JGeocodingComboBox slozka = prvekVRadku(JGeocodingComboBox.class, "Název:");
			assertThat(slozka.getItemAt(0)).isEqualTo("Vysočina, Jihlava, Hlavní 1/2");
			assertThat(jmenoSouboru().getItemAt(0)).startsWith("Vysočina, Jihlava, Hlavní 1");
			assertThat(jmenoSouboru().getItemAt(0)).doesNotContain("/");
			slozka.setSelectedIndex(0);
			assertThat(model.getRenderSettings().getKmzFolder().getText()).isEqualTo("Vysočina, Jihlava, Hlavní 1/2");
		});
	}

	@Test
	public void spusteniPredaPopisSlozky() throws Exception {
		naEdt(() -> {
			prvekVRadku(JTextField.class, "Popis:").setText("Popis výletu");
			tlacitko("Rendrovat").doClick(0);
			assertThat(spusteno).containsExactly("Popis výletu");
		});
	}

	@Test
	public void zavreniUkonciPripravu() throws Exception {
		naEdt(() -> {
			assertThat(model.getStavRendrovani()).isEqualTo(EStavRendrovani.PRIPRAVA);
			dialog.dispose();
		});
		naEdt(() -> assertThat(model.getStavRendrovani()).isEqualTo(EStavRendrovani.NIC));
	}
}
