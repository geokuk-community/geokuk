package cz.geokuk.core.render;

import static com.google.common.truth.Truth.assertThat;
import static org.junit.Assert.*;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.Files;
import java.util.List;
import java.util.zip.ZipFile;

import javax.imageio.ImageIO;
import javax.xml.parsers.DocumentBuilderFactory;

import org.junit.*;
import org.junit.rules.TemporaryFolder;
import org.w3c.dom.*;

import cz.geokuk.core.coord.*;
import cz.geokuk.core.coordinates.Mou;
import cz.geokuk.core.coordinates.Wgs;
import cz.geokuk.framework.*;
import cz.geokuk.util.file.Filex;

/** Export mapy do KMZ, pro OziExplorer a do obrázku: soubory na disku, jejich obsah a poloha mapy v nich. */
public class ExportDoSouboruTest {

	private static final Mou STRED = new Wgs(50.0875, 14.4214).toMou();
	/** O kolik pixelů od hranice barev se už barva porovnává. */
	private static final int OKRAJ = 3;

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private final MyPreferences pref = MyPreferences.current().node("test-export-do-souboru");
	private RuntimeException chybaVrstvy;
	private RenderModel model;

	/** Každá čtvrtina světa kolem středu výřezu má jinou barvu, takže z barvy jde poznat poloha. */
	private static Color barva(final boolean sever, final boolean vychod) {
		return sever ? vychod ? Color.RED : Color.GREEN : vychod ? Color.BLUE : Color.YELLOW;
	}

	private class CtyrbarevnaVrstva extends JSingleSlide0 {
		private static final long serialVersionUID = 1L;

		@Override
		public JSingleSlide0 createRenderableSlide() {
			return new CtyrbarevnaVrstva();
		}

		@Override
		public void render(final Graphics g) {
			if (chybaVrstvy != null) {
				throw chybaVrstvy;
			}
			final Point stred = getSoord().transform(STRED);
			final int velikost = 10_000;
			for (final boolean sever : new boolean[] { true, false }) {
				for (final boolean vychod : new boolean[] { true, false }) {
					g.setColor(barva(sever, vychod));
					g.fillRect(vychod ? stred.x : stred.x - velikost, sever ? stred.y - velikost : stred.y, velikost, velikost);
				}
			}
		}
	}

	private class TovarnaSVrstvou implements Factory {
		@Override
		public <T> T init(final T obj) {
			if (obj instanceof Rendrovadlo rendrovadlo) {
				rendrovadlo.inject(this);
				rendrovadlo.inject((SlideListProvider) () -> List.of(new CtyrbarevnaVrstva()));
			}
			return obj;
		}

		@Override
		public <T> T initNow(final T obj) {
			return init(obj);
		}
	}

	@Before
	public void setUp() {
		model = new RenderModel() {
			@Override
			protected MyPreferences currPrefe() {
				return pref;
			}
		};
		model.inject(event -> {});
		model.initAndFire();
		model.onEvent(new VyrezChangedEvent(new Coord(14, STRED, new Dimension(700, 500), 0)));
		model.uschovejAktualniMeritko();
		final RenderUmisteniSouboru umisteni = new RenderUmisteniSouboru();
		umisteni.setKmzDir(slozka("kmz"));
		umisteni.setOziDir(slozka("ozi"));
		umisteni.setPictureDir(slozka("obrazky"));
		model.setUmisteniSouboru(umisteni);
	}

	@After
	public void uklid() throws Exception {
		pref.removeNode();
	}

	private Filex slozka(final String jmeno) {
		return new Filex(new File(tmp.getRoot(), jmeno), false, true);
	}

	private void nastav(final EWhatRender co, final EImageType typ) {
		final RenderSettings nastaveni = model.getRenderSettings();
		nastaveni.setWhatRender(co);
		nastaveni.setImageType(typ);
		nastaveni.setPureFileName(vzor("výřez"));
		nastaveni.setKmzFolder(vzor("Výlet"));
		nastaveni.setKmzFolderDescription("Popis výletu");
		nastaveni.setKmzMaxDlazdiceX(300);
		nastaveni.setKmzMaxDlazdiceY(200);
		nastaveni.setKmzDrawOrder(7);
		nastaveni.setKalibrBodu(4);
		model.setRenderSettings(nastaveni);
	}

	private static RenderSettings.Patterned vzor(final String text) {
		final RenderSettings.Patterned vzor = new RenderSettings.Patterned();
		vzor.setText(text);
		return vzor;
	}

	private <T extends RendererSwingWorker0> T priprav(final T export) {
		final ProgressModel prubeh = new ProgressModel();
		prubeh.inject(event -> {});
		export.inject(new TovarnaSVrstvou());
		export.inject(prubeh);
		export.inject(model);
		export.initAfterInject();
		return export;
	}

	private static double cislo(final Element prvek, final String jmeno) {
		final String cislo = text(prvek, jmeno);
		try {
			return Double.parseDouble(cislo);
		} catch (final NumberFormatException e) {
			throw new AssertionError(jmeno + " není číslo: " + cislo, e);
		}
	}

	private static String text(final Element prvek, final String jmeno) {
		return prvek.getElementsByTagName(jmeno).item(0).getTextContent();
	}

	private static void zkontrolujBarvu(final String kde, final BufferedImage obrazek, final int x, final int y, final Color cekana) {
		final Color barva = new Color(obrazek.getRGB(x, y));
		final int rozdil = Math.abs(barva.getRed() - cekana.getRed()) + Math.abs(barva.getGreen() - cekana.getGreen()) + Math.abs(barva.getBlue() - cekana.getBlue());
		assertTrue(kde + " [" + x + "," + y + "] " + barva + " místo " + cekana, rozdil < 30);
	}

	/** Obrázek je celý výřez se středem uprostřed. */
	private void zkontrolujObrazek(final File soubor, final Dimension rozmer) throws IOException {
		final BufferedImage obrazek = ImageIO.read(soubor);
		assertThat(new Dimension(obrazek.getWidth(), obrazek.getHeight())).isEqualTo(rozmer);
		for (final int y : new int[] { 0, rozmer.height / 2 - 10, rozmer.height / 2 + 10, rozmer.height - 1 }) {
			for (final int x : new int[] { 0, rozmer.width / 2 - 10, rozmer.width / 2 + 10, rozmer.width - 1 }) {
				zkontrolujBarvu(soubor.getName(), obrazek, x, y, barva(y < rozmer.height / 2, x > rozmer.width / 2));
			}
		}
	}

	/** Mapa v každé dlaždici leží tam, kam ji umístí její LatLonBox, a dlaždice dohromady pokryjí celý výřez. */
	@Test
	public void dlazdiceKmzLeziNaSvemMiste() throws Exception {
		nastav(EWhatRender.GOOGLE_EARTH, EImageType.png);
		final RenderResult vysledek = priprav(new GoogleEarthRenderSwingWorker()).doInBackground();
		assertThat(vysledek.file).isEqualTo(new File(tmp.getRoot(), "kmz/výřez.kmz").getCanonicalFile());

		final Wgs stred = STRED.toWgs();
		final DlazdicovaMetrikaXY metrika = model.spoctiDlazdicovouMetriku();
		assertThat(metrika.xx.dlaPocet).isEqualTo(3);
		assertThat(metrika.yy.dlaPocet).isEqualTo(3);
		double sever = -90;
		double jih = 90;
		double zapad = 180;
		double vychod = -180;
		try (ZipFile kmz = new ZipFile(vysledek.file)) {
			final Document kml;
			try (InputStream vstup = kmz.getInputStream(kmz.getEntry("doc.kml"))) {
				kml = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(vstup);
			}
			assertThat(text(kml.getDocumentElement(), "name")).isEqualTo("Výlet");
			assertThat(text(kml.getDocumentElement(), "description")).isEqualTo("Popis výletu");
			final NodeList dlazdice = kml.getElementsByTagName("GroundOverlay");
			assertThat(dlazdice.getLength()).isEqualTo(9);
			for (int i = 0; i < dlazdice.getLength(); i++) {
				final Element dlazdicka = (Element) dlazdice.item(i);
				final String jmeno = text(dlazdicka, "name");
				assertThat(text(dlazdicka, "drawOrder")).isEqualTo("7");
				final double s = cislo(dlazdicka, "north");
				final double j = cislo(dlazdicka, "south");
				final double z = cislo(dlazdicka, "west");
				final double v = cislo(dlazdicka, "east");
				sever = Math.max(sever, s);
				jih = Math.min(jih, j);
				zapad = Math.min(zapad, z);
				vychod = Math.max(vychod, v);
				final BufferedImage obrazek;
				try (InputStream vstup = kmz.getInputStream(kmz.getEntry(text(dlazdicka, "href")))) {
					obrazek = ImageIO.read(vstup);
				}
				assertThat(new Dimension(obrazek.getWidth(), obrazek.getHeight())).isEqualTo(new Dimension(metrika.xx.dlaSize, metrika.yy.dlaSize));
				final double stredX = (stred.lon - z) / (v - z) * obrazek.getWidth();
				final double stredY = (s - stred.lat) / (s - j) * obrazek.getHeight();
				for (int y = 0; y < obrazek.getHeight(); y += 5) {
					for (int x = 0; x < obrazek.getWidth(); x += 5) {
						if (Math.abs(x - stredX) > OKRAJ && Math.abs(y - stredY) > OKRAJ) {
							zkontrolujBarvu(jmeno, obrazek, x, y, barva(y < stredY, x > stredX));
						}
					}
				}
			}
		}
		final Coord vyrez = model.createRenderedCoord();
		final Wgs sz = vyrez.transform(new Point(0, 0)).toWgs();
		final Wgs jv = vyrez.transform(new Point(vyrez.getWidth(), vyrez.getHeight())).toWgs();
		final double pixel = (jv.lon - sz.lon) / vyrez.getWidth();
		assertEquals(sz.lat, sever, 2 * pixel);
		assertEquals(sz.lon, zapad, 2 * pixel);
		assertEquals(jv.lat, jih, 2 * pixel);
		assertEquals(jv.lon, vychod, 2 * pixel);
	}

	@Test
	public void chybaPriExportuKmzNenechaSoubor() {
		nastav(EWhatRender.GOOGLE_EARTH, EImageType.png);
		chybaVrstvy = new IllegalStateException("vrstva spadla");
		final GoogleEarthRenderSwingWorker export = priprav(new GoogleEarthRenderSwingWorker());
		assertThat(assertThrows(IllegalStateException.class, export::doInBackground)).isSameAs(chybaVrstvy);
		Assume.assumeFalse("otevřený soubor jde ve Windows smazat až po zavření", System.getProperty("os.name", "").startsWith("Windows"));
		assertThat(new File(tmp.getRoot(), "kmz").list()).isEmpty();
	}

	@Test
	public void proOziExplorerVzniknouObrazekAKalibrace() throws Exception {
		nastav(EWhatRender.OZI_EXPLORER, EImageType.png);
		final Coord vyrez = model.getRoord();
		final RenderResult vysledek = priprav(new OziExplorerRenderSwingWorker(EWhatRender.OZI_EXPLORER)).doInBackground();
		final File slozka = new File(tmp.getRoot(), "ozi");
		assertThat(vysledek.file).isEqualTo(new File(slozka, "výřez.map"));
		zkontrolujObrazek(new File(slozka, "výřez.png"), vyrez.getDim());

		final List<String> mapa = Files.readAllLines(vysledek.file.toPath(), OziExplorerRenderSwingWorker.kodovaniMapy());
		assertThat(mapa.get(0)).isEqualTo("OziExplorer Map Data File Version 2.2");
		assertThat(mapa.get(2)).endsWith(".png");
		final int sirka = vyrez.getWidth();
		final int vyska = vyrez.getHeight();
		assertThat(mapa).containsAllOf("MMPXY,1,0,0", "MMPXY,2," + sirka + ",0", "MMPXY,3," + sirka + "," + vyska, "MMPXY,4,0," + vyska).inOrder();
		final Point[] rohy = { new Point(0, 0), new Point(sirka, 0), new Point(sirka, vyska), new Point(0, vyska) };
		for (int i = 0; i < rohy.length; i++) {
			final String zacatek = "MMPLL," + (i + 1) + ",";
			final String[] lonLat = mapa.stream().filter(r -> r.startsWith(zacatek)).findFirst().orElseThrow().substring(zacatek.length()).trim().split(",");
			final Wgs roh = vyrez.transform(rohy[i]).toWgs();
			assertEquals(roh.lon, Double.parseDouble(lonLat[0]), 1e-6);
			assertEquals(roh.lat, Double.parseDouble(lonLat[1]), 1e-6);
		}
		final List<String> body = mapa.stream().filter(r -> r.startsWith("Point")).toList();
		assertThat(body).hasSize(4);
		assertThat(body.get(0)).isEqualTo(OziExplorerRenderSwingWorker.oziKalibracniBod(1, 0, 0, vyrez.transform(new Point(0, 0)).toWgs()));
		assertThat(body.get(3)).isEqualTo(OziExplorerRenderSwingWorker.oziKalibracniBod(4, sirka, vyska, vyrez.transform(new Point(sirka, vyska)).toWgs()));
	}

	@Test
	public void obrazekVeVsechFormatech() throws Exception {
		for (final EImageType typ : EImageType.values()) {
			nastav(EWhatRender.JEN_OBRAZEK, typ);
			final RenderResult vysledek = priprav(new OziExplorerRenderSwingWorker(EWhatRender.JEN_OBRAZEK)).doInBackground();
			assertThat(vysledek.file).isEqualTo(new File(tmp.getRoot(), "obrazky/výřez." + typ));
			zkontrolujObrazek(vysledek.file, model.getDim());
		}
		assertThat(new File(tmp.getRoot(), "obrazky").list()).asList().containsExactly("výřez.bmp", "výřez.png", "výřez.jpg");
	}
}
