package cz.geokuk.core.render;

import static com.google.common.truth.Truth.assertThat;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import java.awt.*;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.awt.print.*;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import javax.swing.SwingUtilities;

import org.junit.*;

import cz.geokuk.core.coord.*;
import cz.geokuk.core.coordinates.Wgs;
import cz.geokuk.framework.*;

/** Tisk mapy na náhradní tiskárnu, která stránku nakreslí do obrázku: papírové měřítko, umístění na stránce, obsah, zrušení a chyba. */
public class TiskMapyTest {

	private static final int BODU_NA_PALEC = 72;
	private static final double MM_NA_PALEC = 25.4;
	private static final int PIXELU_NA_BOD = 4;
	/** Rámeček je čára silná 4 pixely mapy, na papíře nejvýš asi 3 body. */
	private static final double TOLERANCE_BODU = 3;

	private static final Color VLEVO = Color.GREEN;
	private static final Color VPRAVO = Color.BLUE;

	private final MyPreferences pref = MyPreferences.current().node("test-tisk-mapy");
	private final List<RenderResult> vysledky = new ArrayList<>();
	private final CountDownLatch skonceno = new CountDownLatch(1);
	private final NahradniTiskarna tiskarna = new NahradniTiskarna();
	private RenderModel model;

	/** Stránka A4 s nesouměrnými okraji. Jako skutečná tiskárna si o každou stránku řekne víckrát a skončí na první, která není. */
	private static class NahradniTiskarna extends PrinterJob {
		private final PageFormat stranka = new PageFormat();
		private final List<BufferedImage> vytisteno = new ArrayList<>();
		private Printable obsah;
		private String jmeno;
		private boolean potvrdit = true;
		private boolean dialogNaEdt;
		private PrinterException chyba;

		NahradniTiskarna() {
			final Paper a4 = new Paper();
			a4.setSize(595, 842);
			a4.setImageableArea(30, 60, 520, 700);
			stranka.setPaper(a4);
		}

		@Override
		public void print() throws PrinterException {
			if (chyba != null) {
				throw chyba;
			}
			BufferedImage strana = strana(vytisteno.size());
			while (strana != null) {
				vytisteno.add(strana);
				strana = strana(vytisteno.size());
			}
		}

		private BufferedImage strana(final int index) throws PrinterException {
			BufferedImage papir = null;
			for (int pruchod = 0; pruchod < 2; pruchod++) {
				papir = new BufferedImage((int) stranka.getWidth() * PIXELU_NA_BOD, (int) stranka.getHeight() * PIXELU_NA_BOD, BufferedImage.TYPE_INT_RGB);
				final Graphics2D g = papir.createGraphics();
				try {
					g.setColor(Color.WHITE);
					g.fillRect(0, 0, papir.getWidth(), papir.getHeight());
					g.scale(PIXELU_NA_BOD, PIXELU_NA_BOD);
					g.clip(new Rectangle2D.Double(stranka.getImageableX(), stranka.getImageableY(), stranka.getImageableWidth(), stranka.getImageableHeight()));
					if (obsah.print(g, stranka, index) == Printable.NO_SUCH_PAGE) {
						return null;
					}
				} finally {
					g.dispose();
				}
			}
			return papir;
		}

		@Override
		public boolean printDialog() {
			dialogNaEdt = SwingUtilities.isEventDispatchThread();
			return potvrdit;
		}

		@Override
		public void setPrintable(final Printable painter) {
			obsah = painter;
		}

		@Override
		public void setPrintable(final Printable painter, final PageFormat format) {
			throw new UnsupportedOperationException();
		}

		@Override
		public void setPageable(final Pageable document) {
			throw new UnsupportedOperationException();
		}

		@Override
		public PageFormat pageDialog(final PageFormat page) {
			throw new UnsupportedOperationException();
		}

		@Override
		public PageFormat defaultPage(final PageFormat page) {
			return stranka;
		}

		@Override
		public PageFormat validatePage(final PageFormat page) {
			return page;
		}

		@Override
		public void setCopies(final int copies) {
			throw new UnsupportedOperationException();
		}

		@Override
		public int getCopies() {
			return 1;
		}

		@Override
		public String getUserName() {
			return "test";
		}

		@Override
		public void setJobName(final String jobName) {
			jmeno = jobName;
		}

		@Override
		public String getJobName() {
			return jmeno;
		}

		@Override
		public void cancel() {
			throw new UnsupportedOperationException();
		}

		@Override
		public boolean isCancelled() {
			return false;
		}
	}

	/** Mapa ze dvou barev, aby šlo na papíře poznat, že je celá a není zrcadlově obrácená. */
	private static class DvoubarevnaVrstva extends JSingleSlide0 {
		private static final long serialVersionUID = 1L;

		@Override
		public JSingleSlide0 createRenderableSlide() {
			return new DvoubarevnaVrstva();
		}

		@Override
		public void render(final Graphics g) {
			final int sirka = getSoord().getWidth();
			g.setColor(VLEVO);
			g.fillRect(0, 0, sirka / 2, getSoord().getHeight());
			g.setColor(VPRAVO);
			g.fillRect(sirka / 2, 0, sirka - sirka / 2, getSoord().getHeight());
		}
	}

	private static class TovarnaSVrstvou implements Factory {
		@Override
		public <T> T init(final T obj) {
			if (obj instanceof Rendrovadlo rendrovadlo) {
				rendrovadlo.inject(this);
				rendrovadlo.inject((SlideListProvider) () -> List.of(new DvoubarevnaVrstva()));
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

			@Override
			public void rendrovaniSkoncilo(final RenderResult vysledek) {
				vysledky.add(vysledek);
				skonceno.countDown();
			}
		};
		model.inject(event -> {});
		model.initAndFire();
		model.onEvent(new VyrezChangedEvent(new Coord(14, new Wgs(50.0875, 14.4214).toMou(), new Dimension(600, 400), 0)));
		model.uschovejAktualniMeritko();
	}

	@After
	public void uklid() throws Exception {
		pref.removeNode();
	}

	private PrintingSwingWorker tisk(final int papiroveMeritko) {
		final RenderSettings nastaveni = model.getRenderSettings();
		nastaveni.setPapiroveMeritko(papiroveMeritko);
		model.setRenderSettings(nastaveni);
		final ProgressModel prubeh = new ProgressModel();
		prubeh.inject(event -> {});
		final PrintingSwingWorker tisk = new PrintingSwingWorker(() -> tiskarna);
		tisk.inject(new TovarnaSVrstvou());
		tisk.inject(prubeh);
		tisk.inject(model);
		tisk.initAfterInject();
		return tisk;
	}

	/** Obdélník potištěné části papíru v typografických bodech. */
	private static Rectangle2D potisteno(final BufferedImage papir) {
		final Rectangle potisteno = new Rectangle(-1, -1);
		for (int y = 0; y < papir.getHeight(); y++) {
			for (int x = 0; x < papir.getWidth(); x++) {
				if (papir.getRGB(x, y) != Color.WHITE.getRGB()) {
					potisteno.add(new Rectangle(x, y, 1, 1));
				}
			}
		}
		return new Rectangle2D.Double((double) potisteno.x / PIXELU_NA_BOD, (double) potisteno.y / PIXELU_NA_BOD, (double) potisteno.width / PIXELU_NA_BOD,
				(double) potisteno.height / PIXELU_NA_BOD);
	}

	private static double metryNaPapire(final double metru, final int papiroveMeritko) {
		return metru * 1000 / papiroveMeritko / MM_NA_PALEC * BODU_NA_PALEC;
	}

	@Test
	public void mapaMaPapiroveMeritkoAJeUprostredPotiskovatelnePlochy() throws Exception {
		for (final int meritko : new int[] { 50_000, 25_000 }) {
			tiskarna.vytisteno.clear();
			assertThat(tisk(meritko).doInBackground()).isNotNull();
			assertThat(tiskarna.vytisteno).hasSize(1);
			final Rectangle2D mapa = potisteno(tiskarna.vytisteno.get(0));
			final Coord roord = model.getRoord();
			assertEquals(metryNaPapire(roord.getWidthMetru(), meritko), mapa.getWidth(), TOLERANCE_BODU);
			assertEquals(metryNaPapire(roord.getHeightMetru(), meritko), mapa.getHeight(), TOLERANCE_BODU);
			assertEquals(30 + 520 / 2.0, mapa.getCenterX(), 1);
			assertEquals(60 + 700 / 2.0, mapa.getCenterY(), 1);
		}
	}

	@Test
	public void naPapireJeMapaVRamecku() throws Exception {
		tisk(50_000).doInBackground();
		final BufferedImage papir = tiskarna.vytisteno.get(0);
		final Rectangle2D mapa = potisteno(papir);
		final int y = (int) (mapa.getCenterY() * PIXELU_NA_BOD);
		assertThat(new Color(papir.getRGB((int) ((mapa.getX() + mapa.getWidth() / 4) * PIXELU_NA_BOD), y))).isEqualTo(VLEVO);
		assertThat(new Color(papir.getRGB((int) ((mapa.getX() + mapa.getWidth() * 3 / 4) * PIXELU_NA_BOD), y))).isEqualTo(VPRAVO);
		assertThat(new Color(papir.getRGB((int) (mapa.getX() * PIXELU_NA_BOD) + 2, y))).isEqualTo(Color.MAGENTA);
	}

	@Test
	public void zrusenyDialogNicNevytiskne() throws Exception {
		tiskarna.potvrdit = false;
		assertThat(tisk(50_000).doInBackground()).isNull();
		assertThat(tiskarna.dialogNaEdt).isTrue();
		assertThat(tiskarna.vytisteno).isEmpty();
	}

	@Test
	public void chybaTiskarnySeNeztrati() {
		tiskarna.chyba = new PrinterException("došel papír");
		final PrintingSwingWorker tisk = tisk(50_000);
		assertThat(assertThrows(PrinterException.class, tisk::doInBackground)).isSameAs(tiskarna.chyba);
	}

	/** Po tisku model dostane výsledek bez souboru, takže se neukáže hláška o vytvořeném souboru. */
	@Test(timeout = 60_000)
	public void poTiskuSeModelDozviVysledekBezSouboru() throws Exception {
		tisk(50_000).execute();
		assertThat(skonceno.await(30, TimeUnit.SECONDS)).isTrue();
		assertThat(vysledky).hasSize(1);
		assertThat(vysledky.get(0).file).isNull();
		assertThat(tiskarna.vytisteno).hasSize(1);
		assertThat(tiskarna.getJobName()).isEqualTo("GeoKuk tisk");
	}
}
