package cz.geokuk.plugins.kesoid;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

import org.junit.Assert;
import org.junit.BeforeClass;
import org.junit.Test;

import cz.geokuk.core.coord.Coord;
import cz.geokuk.core.coordinates.Mouable;
import cz.geokuk.core.coordinates.Wgs;
import cz.geokuk.plugins.cesty.CestyModel;
import cz.geokuk.plugins.kesoid.genetika.QualAlelaNames;
import cz.geokuk.plugins.kesoid.importek.ImportKesiTestPristup;
import cz.geokuk.plugins.kesoid.kind.photo.BarvySlozek;
import cz.geokuk.plugins.kesoid.kind.photo.Photo;
import cz.geokuk.plugins.kesoid.mapicon.*;
import cz.geokuk.plugins.kesoid.mvc.*;
import cz.geokuk.plugins.vylety.*;

/** Charakterizační snímky teček kešoidů z pevných dat; bez dlaždic a textu, aby byly stejné na všech systémech. */
public class JKesoidySlideGoldenTest {

	private static final String[] TYPY = { "Traditional Cache", "Multi-cache", "Unknown Cache", "Letterbox Hybrid", "Wherigo Cache", "Virtual Cache", "Earthcache", "Webcam Cache",
			"Event Cache", "Cache In Trash Out Event" };
	private static final Wgs STRED = new Wgs(50.10, 14.42);
	private static final Dimension OKNO = new Dimension(320, 240);

	private static KesBag kese;
	private static KesBag keseZblizka;
	private static IkonBag ikony;

	@BeforeClass
	public static void data() throws Exception {
		ikony = new IkonNacitacLoader().nacti(true, ASada.STANDARD, Zvyrazneni.VYCHOZI);
		kese = mrizka(0.02, 0.02);
		keseZblizka = mrizka(0.003, 0.0015);
	}

	/** Řádky: obyčejné, nalezené, vlastní, neaktivní (sudé sloupce archivované); sloupce podle typu. */
	private static KesBag mrizka(final double krokLon, final double krokLat) throws Exception {
		final List<String> wpt = new ArrayList<>();
		int n = 0;
		for (int radek = 0; radek < 4; radek++) {
			for (int sloupec = 0; sloupec < TYPY.length; sloupec++) {
				final String kod = String.format("GC%04d", ++n);
				final double lat = STRED.lat + 1.5 * krokLat - radek * krokLat;
				final double lon = STRED.lon - 4.5 * krokLon + sloupec * krokLon;
				final String typ = TYPY[sloupec];
				switch (radek) {
				case 0:
					wpt.add(ImportKesiTestPristup.kesNa(kod, "Geocache", typ, "Cizí", 1, true, false, lat, lon));
					break;
				case 1:
					wpt.add(ImportKesiTestPristup.kesNa(kod, "Geocache Found", typ, "Cizí", 1, true, false, lat, lon));
					break;
				case 2:
					wpt.add(ImportKesiTestPristup.kesNa(kod, "Geocache", typ, "Ja", 42, true, false, lat, lon));
					break;
				default:
					wpt.add(ImportKesiTestPristup.kesNa(kod, "Geocache", typ, "Cizí", 1, false, sloupec % 2 == 0, lat, lon));
				}
			}
		}
		return ImportKesiTestPristup.importuj(ikony.getGenom(), wpt.toArray(new String[0]));
	}

	@Test
	public void teckyZoom11() throws Exception {
		GoldenSnimek.porovnej("tecky-z11", vykresli(11));
	}

	@Test
	public void teckyZoom10() throws Exception {
		GoldenSnimek.porovnej("tecky-z10", vykresli(10));
	}

	/** Tečky se překrývají: nalezené dospod, neaktivní pod aktivní. */
	@Test
	public void teckyZoom9() throws Exception {
		GoldenSnimek.porovnej("tecky-z9", vykresli(9));
	}

	/** Ikony podle typu a stavu, každá keš zvlášť. */
	@Test
	public void ikonyZoom14() throws Exception {
		GoldenSnimek.porovnej("ikony-z14", vykresli(14, keseZblizka, new Dimension(400, 200)));
	}

	/** Barva složky se dostane do ikony i do tečky, ostatní kešoidy ji nemají. */
	@Test
	public void fotkaMaIkonuITeckuVBarveSlozky() {
		final KesBag data = new KesBag(ikony.getGenom());
		data.add(fotka("/f/a/1.jpg", 0));
		data.add(fotka("/f/b/1.jpg", 0.003));
		data.done();
		final Dimension okno = new Dimension(400, 100);
		final BufferedImage bezBarev = vykresli(16, data, okno);
		Wpt.invalidateAllSklivec();
		new BarvySlozek().onEvent(new KeskyNactenyEvent(data));
		final BufferedImage barevne = vykresli(16, data, okno);
		Assert.assertEquals(neprusvitnych(bezBarev), neprusvitnych(barevne));
		for (final Kesoid fotka : data.getKesoidy()) {
			final Color barva = fotka.getBarvaSkupiny();
			Assert.assertEquals(barva, new Tecky().barva(fotka.getMainWpt()));
			final float odstin = odstin(barva.getRGB());
			Assert.assertTrue(bodu(barevne, odstin) > 20);
			Assert.assertEquals(0, bodu(bezBarev, odstin));
		}
	}

	/** V tečkách je fotka čtvereček ve vzhledu složky a kreslí se nad keší na stejném místě, ať je keš přidaná před fotkou, nebo po ní. */
	@Test
	public void fotkaJeVTeckachCtverecekNavrchu() throws Exception {
		for (final boolean kesPrvni : new boolean[] { true, false }) {
			final KesBag kes = ImportKesiTestPristup.importuj(ikony.getGenom(), ImportKesiTestPristup.kesNa("GC0001", "Geocache", "Traditional Cache", "Cizí", 1, true, false, STRED.lat, STRED.lon));
			final KesBag data = new KesBag(ikony.getGenom());
			final Wpt fotka = fotka("/f/a/1.jpg", 0);
			if (!kesPrvni) {
				data.add(fotka);
			}
			kes.getWpts().forEach(data::add);
			if (kesPrvni) {
				data.add(fotka);
			}
			data.done();
			new BarvySlozek().onEvent(new KeskyNactenyEvent(data));
			final Color barva = new Tecky().barva(fotka);
			final Dimension okno = new Dimension(100, 100);
			final BufferedImage img = vykresli(10, data, okno);
			final Point stred = new Coord(10, STRED.toMou(), okno, 0).transform(STRED.toMou());
			Assert.assertEquals("keš první: " + kesPrvni, barva.getRGB(), img.getRGB(stred.x, stred.y));
			final int roh = Tecky.MAX_PRUMER / 2 - 1;
			Assert.assertEquals("roh čtverečku", barva.getRGB(), img.getRGB(stred.x - roh + 1, stred.y - roh + 1));
		}
	}

	private static Wpt fotka(final String cesta, final double posun) {
		final Photo fotka = new Photo();
		fotka.setIdentifier(cesta);
		final Wpt wpt = new Wpt();
		wpt.setName(cesta);
		wpt.setSym("Photo");
		wpt.setWgs(new Wgs(STRED.lat, STRED.lon + posun));
		fotka.addWpt(wpt);
		wpt.computeGenotypIfNotExistsForAllRing(ikony.getGenom());
		return wpt;
	}

	private static float odstin(final int rgb) {
		return Color.RGBtoHSB(rgb >> 16 & 0xff, rgb >> 8 & 0xff, rgb & 0xff, null)[0];
	}

	/** Syté neprůsvitné body daného odstínu. */
	private static int bodu(final BufferedImage img, final float odstin) {
		int n = 0;
		for (int y = 0; y < img.getHeight(); y++) {
			for (int x = 0; x < img.getWidth(); x++) {
				final int p = img.getRGB(x, y);
				final float[] hsb = Color.RGBtoHSB(p >> 16 & 0xff, p >> 8 & 0xff, p & 0xff, null);
				if (p >>> 24 > 128 && hsb[1] > 0.4 && hsb[2] > 0.3 && Math.abs(hsb[0] - odstin) < 0.03) {
					n++;
				}
			}
		}
		return n;
	}

	/** Zvětšené ikony zaberou zhruba čtyřikrát víc plochy a myš je zasáhne z dvojnásobné vzdálenosti. */
	@Test
	public void zvetseneIkony() {
		final Dimension okno = new Dimension(800, 400);
		final int puvodni = neprusvitnych(vykresli(16, keseZblizka, okno, 100));
		final int dvojnasobne = neprusvitnych(vykresli(16, keseZblizka, okno, 200));
		Assert.assertTrue(puvodni + " → " + dvojnasobne, dvojnasobne > 3 * puvodni && dvojnasobne < 5 * puvodni);
		final JKesoidySlide slide = new JKesoidySlide(true);
		final int polomer = slide.polomerCitlivosti();
		slide.onEvent(new ZvetseniIkonEvent(200));
		Assert.assertEquals(2L * polomer, slide.polomerCitlivosti());
		Assert.assertEquals(new Insets(20, 6, 4, 22), JKesoidySlide.zvetsi(new Insets(10, 3, 2, 11), 2));
		// překresluje se i okolí zvětšené ikony, jinak by u okraje zůstaly zbytky
		slide.onEvent(new IkonyNactenyEvent(ikony, ASada.STANDARD));
		final Insets puvodniInsety = ikony.getSada().getBigiestIconInsets();
		Assert.assertEquals(JKesoidySlide.zvetsi(puvodniInsety, 2), slide.insetyIkon());
		Assert.assertNotEquals(puvodniInsety, slide.insetyIkon());
	}

	/** Kroužky souvisejících pod myší jsou na obrazovce, do exportu (render) se nekreslí, i když je vrstva má nastavené. */
	@Test
	public void krouzkySouvisejicichJenNaObrazovce() throws Exception {
		final KesBag data = mrizka(0.003, 0.0015);
		final Kesoid podMysi = data.getKesoidy().stream().filter(k -> "GC0012".equals(k.getIdentifier())).findFirst().get();
		final Kesoid souvisejici = data.getKesoidy().stream().filter(k -> "GC0025".equals(k.getIdentifier())).findFirst().get();
		data.setSouvislosti(Souvislosti.z(List.of(new Souvislost(new TypSouvislosti("test.golden", "A", "B", false), podMysi, souvisejici, 0))));
		final Dimension okno = new Dimension(400, 200);
		final BufferedImage exportBez = vykresliSMysi(true, data, okno, null);
		final BufferedImage exportSMysi = vykresliSMysi(true, data, okno, podMysi);
		final BufferedImage obrazovkaBez = vykresliSMysi(false, data, okno, null);
		final BufferedImage obrazovkaSMysi = vykresliSMysi(false, data, okno, podMysi);
		final Point p = new Coord(16, STRED.toMou(), okno, 0).transform(souvisejici.getMainWpt().getMou());
		final int x = p.x + SouvisejiciPodMysi.POLOMER;
		Assert.assertTrue("na obrazovce kroužek je", obrazovkaSMysi.getRGB(x, p.y) != obrazovkaBez.getRGB(x, p.y));
		Assert.assertEquals("do exportu ne", exportBez.getRGB(x, p.y), exportSMysi.getRGB(x, p.y));
		Assert.assertEquals(neprusvitnych(exportBez), neprusvitnych(exportSMysi));
	}

	/** Odznak se stejným počtem u každého kešoidu, kterému ho mapa nabídne. */
	private static final OdznakKesoidu ODZNAK = new OdznakKesoidu() {
		@Override
		public int pocet(final Kesoid kesoid) {
			return 5;
		}

		@Override
		public String popis(final Kesoid kesoid) {
			return "";
		}

		@Override
		public javax.swing.Icon bublina(final Kesoid kesoid, final java.awt.Dimension mapa, final Runnable poNacteni) {
			return null;
		}

		@Override
		public void otevri(final Kesoid kesoid) {}
	};

	/** Odznaky fotek jsou na obrazovce u nalezených keší, do exportu se nekreslí. */
	@Test
	public void odznakJenNaObrazovce() {
		final Dimension okno = new Dimension(400, 200);
		Assert.assertTrue(rozdilnych(vykresliSOdznakem(false, keseZblizka, okno, 16, null), vykresliSOdznakem(false, keseZblizka, okno, 16, ODZNAK)) > 100);
		Assert.assertEquals("do exportu ne", 0, rozdilnych(vykresliSOdznakem(true, keseZblizka, okno, 16, null), vykresliSOdznakem(true, keseZblizka, okno, 16, ODZNAK)));
	}

	/** Zvýraznění z okénka fotek je jen na obrazovce, do exportu se nekreslí. */
	@Test
	public void zvyrazneniJenNaObrazovce() {
		final Dimension okno = new Dimension(400, 200);
		final ZvyrazneniNaMape z = new ZvyrazneniNaMape(List.of(STRED.toMou()), List.of(STRED.toMou()));
		Assert.assertTrue(rozdilnych(vykresliSOdznakem(false, keseZblizka, okno, 16, ODZNAK), vykresliSOdznakem(false, keseZblizka, okno, 16, ODZNAK, z)) > 100);
		Assert.assertEquals("do exportu ne", 0, rozdilnych(vykresliSOdznakem(true, keseZblizka, okno, 16, ODZNAK), vykresliSOdznakem(true, keseZblizka, okno, 16, ODZNAK, z)));
	}

	/** Export nakreslí spočítaný sklivec, i když ho ve waypointu hned zneplatní výpočet na jiném vlákně (jiný slide zneplatní všechny sklivce). */
	@Test
	public void exportKresliISklivecZneplatnenyJinymVlaknem() {
		final KesBag data = new KesBag(ikony.getGenom());
		final Photo fotka = new Photo();
		fotka.setIdentifier("/f/a/1.jpg");
		final Wpt wpt = new Wpt() {
			@Override
			public void setSklivec(final cz.geokuk.plugins.kesoid.mapicon.Sklivec sklivec) {
				super.setSklivec(sklivec);
				if (sklivec != null) {
					Wpt.invalidateAllSklivec();
				}
			}
		};
		wpt.setName("/f/a/1.jpg");
		wpt.setSym("Photo");
		wpt.setWgs(STRED);
		fotka.addWpt(wpt);
		wpt.computeGenotypIfNotExistsForAllRing(ikony.getGenom());
		data.add(wpt);
		data.done();
		Assert.assertTrue(neprusvitnych(vykresli(16, data, new Dimension(100, 100))) > 20);
	}

	/** Ikona kešoidu těsně za okrajem výřezu, která do něj zasahuje, se nakreslí hned při prvním kreslení s nově načtenou sadou ikon. */
	@Test
	public void prvniExportKresliIkonyZasahujiciZaOkraj() throws Exception {
		final IkonBag puvodni = ikony;
		try {
			ikony = new IkonNacitacLoader().nacti(true, ASada.STANDARD, Zvyrazneni.VYCHOZI);
			final KesBag data = mrizka(0.003, 0.0015);
			final Dimension okno = new Dimension(400, 200);
			final BufferedImage prvni = vykresli(16, data, okno);
			final BufferedImage druhy = vykresli(16, data, okno);
			Assert.assertEquals(0, rozdilnych(prvni, druhy));
		} finally {
			ikony = puvodni;
		}
	}

	/** Prstýnek kolem tečky je až od průměru 8 px; menší tečky by zakryl. */
	@Test
	public void prstynekJenUVetsichTecek() throws Exception {
		Assert.assertTrue("řídké tečky mají prstýnek", rozdilnych(vykresliSOdznakem(false, nalezene(30), OKNO, 12, null), vykresliSOdznakem(false, nalezene(30), OKNO, 12, ODZNAK)) > 100);
		final KesBag huste = nalezene(60);
		Assert.assertEquals(7, Tecky.prumer(huste.getKesoidy().size(), OKNO));
		Assert.assertTrue("husté tečky se kreslí", neprusvitnych(vykresliSOdznakem(false, huste, OKNO, 12, null)) > 1000);
		Assert.assertEquals("husté tečky ne", 0, rozdilnych(vykresliSOdznakem(false, huste, OKNO, 12, null), vykresliSOdznakem(false, huste, OKNO, 12, ODZNAK)));
	}

	/** Mřížka n × n nalezených tradičních keší ve výřezu {@link #OKNO} při zoomu 12. */
	private static KesBag nalezene(final int n) throws Exception {
		final List<String> wpt = new ArrayList<>();
		for (int i = 0; i < n * n; i++) {
			final double lat = STRED.lat - 0.024 + 0.048 * (i / n) / n;
			final double lon = STRED.lon - 0.05 + 0.1 * (i % n) / n;
			wpt.add(ImportKesiTestPristup.kesNa(String.format("GC%05d", i), "Geocache Found", "Traditional Cache", "Cizí", 1, true, false, lat, lon));
		}
		return ImportKesiTestPristup.importuj(ikony.getGenom(), wpt.toArray(new String[0]));
	}

	private static BufferedImage vykresliSOdznakem(final boolean export, final KesBag data, final Dimension okno, final int zoom, final OdznakKesoidu odznak) {
		return vykresliSOdznakem(export, data, okno, zoom, odznak, null);
	}

	private static BufferedImage vykresliSOdznakem(final boolean export, final KesBag data, final Dimension okno, final int zoom, final OdznakKesoidu odznak,
			final ZvyrazneniNaMape zvyrazneni) {
		final JKesoidySlide slide = new JKesoidySlide(export);
		pripravVrstvu(slide, zoom, data, okno);
		if (odznak != null || zvyrazneni != null) {
			slide.onEvent(new OdznakKesoiduEvent(odznak, zvyrazneni));
		}
		final BufferedImage img = new BufferedImage(okno.width, okno.height, BufferedImage.TYPE_INT_ARGB);
		final Graphics2D g = img.createGraphics();
		try {
			slide.render(g);
		} finally {
			g.dispose();
		}
		return img;
	}

	private static int rozdilnych(final BufferedImage a, final BufferedImage b) {
		int n = 0;
		for (int y = 0; y < a.getHeight(); y++) {
			for (int x = 0; x < a.getWidth(); x++) {
				if (a.getRGB(x, y) != b.getRGB(x, y)) {
					n++;
				}
			}
		}
		return n;
	}

	/** Vrstva s kešoidem pod myší (null bez myši) vykreslená přes render. */
	private static BufferedImage vykresliSMysi(final boolean export, final KesBag data, final Dimension okno, final Kesoid podMysi) {
		final JKesoidySlide slide = new JKesoidySlide(export);
		pripravVrstvu(slide, 16, data, okno);
		if (podMysi != null) {
			final Point bod = slide.getSoord().transform(podMysi.getMainWpt().getMou());
			slide.mouseMoved(new java.awt.event.MouseEvent(slide, java.awt.event.MouseEvent.MOUSE_MOVED, 0, 0, bod.x, bod.y, 0, false), null);
			Assert.assertSame(podMysi, slide.getSouvisejiciPodMysi());
		}
		final BufferedImage img = new BufferedImage(okno.width, okno.height, BufferedImage.TYPE_INT_ARGB);
		final Graphics2D g = img.createGraphics();
		try {
			slide.render(g);
		} finally {
			g.dispose();
		}
		return img;
	}

	private static int neprusvitnych(final BufferedImage img) {
		int n = 0;
		for (int y = 0; y < img.getHeight(); y++) {
			for (int x = 0; x < img.getWidth(); x++) {
				if (img.getRGB(x, y) >>> 24 > 128) {
					n++;
				}
			}
		}
		return n;
	}

	private static BufferedImage vykresli(final int zoom) {
		return vykresli(zoom, kese, OKNO);
	}

	private static BufferedImage vykresli(final int zoom, final KesBag data, final Dimension okno) {
		return vykresli(zoom, data, okno, ZvetseniIkonEvent.VYCHOZI);
	}

	private static BufferedImage vykresli(final int zoom, final KesBag data, final Dimension okno, final int zvetseniIkon) {
		final JKesoidySlide slide = new JKesoidySlide(true);
		slide.onEvent(new ZvetseniIkonEvent(zvetseniIkon));
		pripravVrstvu(slide, zoom, data, okno);
		final BufferedImage img = new BufferedImage(okno.width, okno.height, BufferedImage.TYPE_INT_ARGB);
		final Graphics2D g = img.createGraphics();
		try {
			slide.render(g);
		} finally {
			g.dispose();
		}
		return img;
	}

	private static void pripravVrstvu(final JKesoidySlide slide, final int zoom, final KesBag data, final Dimension okno) {
		slide.inject(new VyletModel() {
			@Override
			public EVylet get(final Kesoid kes) {
				return EVylet.NEVIM;
			}
		});
		slide.inject(new CestyModel() {
			@Override
			public boolean isOnVylet(final Mouable mouable) {
				return false;
			}
		});
		slide.inject(new KesoidModel() {
			@Override
			public void setPrekrocenLimitWaypointuVeVyrezu(final boolean prekrocenLimit, final boolean tecky, final int limit) {}
		});
		slide.setSoord(new Coord(zoom, STRED.toMou(), okno, 0));
		slide.setSize(okno);
		slide.onEvent(new IkonyNactenyEvent(ikony, ASada.STANDARD));
		slide.onEvent(new FenotypPreferencesChangedEvent(new QualAlelaNames()));
		slide.onEvent(new KeskyVyfiltrovanyEvent(data, data));
	}
}
