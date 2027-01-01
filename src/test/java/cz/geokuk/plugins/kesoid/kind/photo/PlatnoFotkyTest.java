package cz.geokuk.plugins.kesoid.kind.photo;

import static com.google.common.truth.Truth.assertThat;
import static cz.geokuk.plugins.kesoid.kind.photo.FotkyUNalezuTest.naEdt;
import static cz.geokuk.plugins.kesoid.kind.photo.FotkyUNalezuTest.seznam;

import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BooleanSupplier;

import javax.swing.JComponent;
import javax.swing.KeyStroke;

import org.junit.Test;

/** Dočasné otočení a zvětšení fotky v okénku fotek z nálezu. Bez displeje. */
public class PlatnoFotkyTest {

	/** Fotka 2000×1000 načtená z fotky 4000×2000 na plátně 800×600. */
	private static PlatnoFotky platno() {
		final PlatnoFotky p = new PlatnoFotky();
		p.setSize(800, 600);
		p.setObrazek(new BufferedImage(2000, 1000, BufferedImage.TYPE_INT_RGB), false, 4000);
		return p;
	}

	/** Bod fotky v souboru pod bodem plátna; obrácený výpočet ke kreslení. */
	private static Point2D.Double bodFotky(final PlatnoFotky p, final Point2D bod, final double posunX, final double posunY) {
		final double z = p.getZoom();
		return new Point2D.Double((bod.getX() - 400 - posunX) / z, (bod.getY() - 300 - posunY) / z);
	}

	/** Plátno bez obrázku nakreslí zprávu, s obrázkem ji nekreslí. */
	@Test
	public void zpravaJenBezObrazku() {
		final PlatnoFotky p = new PlatnoFotky();
		p.setSize(300, 200);
		p.setForeground(Color.BLACK);
		p.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 14));
		assertThat(cernychBodu(p)).isEqualTo(0);
		p.setZprava("Náhled fotky HEIC není k dispozici. Fotku zobrazí tlačítko Otevřít.");
		assertThat(cernychBodu(p)).isGreaterThan(0);
		final BufferedImage bila = new BufferedImage(10, 10, BufferedImage.TYPE_INT_RGB);
		final Graphics2D g = bila.createGraphics();
		g.setColor(Color.WHITE);
		g.fillRect(0, 0, 10, 10);
		g.dispose();
		p.setObrazek(bila, true);
		assertThat(cernychBodu(p)).isEqualTo(0);
	}

	private static int cernychBodu(final PlatnoFotky p) {
		final BufferedImage img = new BufferedImage(p.getWidth(), p.getHeight(), BufferedImage.TYPE_INT_RGB);
		final Graphics2D g = img.createGraphics();
		g.setColor(Color.WHITE);
		g.fillRect(0, 0, img.getWidth(), img.getHeight());
		p.paint(g);
		g.dispose();
		int n = 0;
		for (int x = 0; x < img.getWidth(); x++) {
			for (int y = 0; y < img.getHeight(); y++) {
				if ((img.getRGB(x, y) & 0xffffff) == 0) {
					n++;
				}
			}
		}
		return n;
	}

	@Test
	public void prizpusobeniPocitaSFotkouVSouboru() {
		final PlatnoFotky p = platno();
		assertThat(p.jePrizpusobena()).isTrue();
		// 2000 b. načtené fotky na 800 b. plátna je 0,4, fotka v souboru je dvakrát větší.
		org.junit.Assert.assertEquals(0.2, p.getZoom(), 1e-9);
		p.otoc(1);
		org.junit.Assert.assertEquals(0.15, p.getZoom(), 1e-9);
	}

	/** Zvětšení kolečkem drží bod fotky pod kurzorem na místě. */
	@Test
	public void zoomDrziBodPodKurzorem() {
		final PlatnoFotky p = platno();
		final Point kurzor = new Point(650, 120);
		final Point2D.Double pred = bodFotky(p, kurzor, 0, 0);
		p.zoomKolem(3, kurzor);
		assertThat(p.jePrizpusobena()).isFalse();
		org.junit.Assert.assertEquals(0.6, p.getZoom(), 1e-9);
		final Point2D.Double po = bodFotky(p, kurzor, p.getPosun().x, p.getPosun().y);
		org.junit.Assert.assertEquals(pred.x, po.x, 1e-6);
		org.junit.Assert.assertEquals(pred.y, po.y, 1e-6);
		p.zoomKolem(1.5, new Point(100, 500));
		final Point2D.Double dalsi = bodFotky(p, new Point(100, 500), p.getPosun().x, p.getPosun().y);
		p.zoomKolem(1.2, new Point(100, 500));
		org.junit.Assert.assertEquals(dalsi.x, bodFotky(p, new Point(100, 500), p.getPosun().x, p.getPosun().y).x, 1e-6);
		assertThat(p.potrebnaDelsi()).isEqualTo((int) Math.ceil(0.6 * 1.5 * 1.2 * 4000 - 1e-6));
	}

	/** Zvětšení nad zástupným náhledem nezmění nakreslenou velikost, když dorazí velká fotka. */
	@Test
	public void zoomNadNahledemPrezijePrichodVelkeFotky() {
		final PlatnoFotky p = new PlatnoFotky();
		p.setSize(800, 600);
		p.setObrazek(new BufferedImage(256, 192, BufferedImage.TYPE_INT_RGB), true);
		p.zoomKolem(PlatnoFotky.KROK_ZOOMU, new Point(400, 300));
		final double celaPred = 800.0 / 256;
		final double nakreslenaPred = p.getZoom() / celaPred;
		final java.util.List<Object> zmeny = new java.util.ArrayList<>();
		p.addPropertyChangeListener(PlatnoFotky.ZOBRAZENI, e -> zmeny.add(e.getNewValue()));
		p.setObrazek(new BufferedImage(1024, 768, BufferedImage.TYPE_INT_RGB), false, 6000);
		// Vůči celé fotce je zvětšení pořád 1,25×, ne skok o desítky.
		final double celaPo = 800.0 / 1024 * 1024 / 6000;
		org.junit.Assert.assertEquals(nakreslenaPred, p.getZoom() / celaPo, 1e-9);
		org.junit.Assert.assertEquals(PlatnoFotky.KROK_ZOOMU, p.getZoom() / celaPo, 1e-9);
		assertThat(p.potrebnaDelsi()).isEqualTo((int) Math.ceil(PlatnoFotky.KROK_ZOOMU * celaPo * 6000 - 1e-6));
		// Popis pod fotkou se obnoví s přepočteným zvětšením.
		assertThat(zmeny).hasSize(1);
	}

	@Test
	public void zmenseniPodCelouFotkuJiPrizpusobiAZoomMaStrop() {
		final PlatnoFotky p = platno();
		p.zoomKolem(2, new Point(100, 100));
		p.zoomKolem(0.1, new Point(100, 100));
		assertThat(p.jePrizpusobena()).isTrue();
		assertThat(p.potrebnaDelsi()).isEqualTo(0);
		p.zoomKolem(1000, new Point(400, 300));
		org.junit.Assert.assertEquals(PlatnoFotky.NEJVETSI_ZOOM, p.getZoom(), 1e-9);
	}

	@Test
	public void dvojklikPrepinaStoProcentACelouFotku() {
		final PlatnoFotky p = platno();
		p.dispatchEvent(new MouseEvent(p, MouseEvent.MOUSE_CLICKED, 0, InputEvent.BUTTON1_DOWN_MASK, 200, 200, 2, false, MouseEvent.BUTTON1));
		org.junit.Assert.assertEquals(1, p.getZoom(), 1e-9);
		p.dispatchEvent(new MouseEvent(p, MouseEvent.MOUSE_CLICKED, 0, InputEvent.BUTTON1_DOWN_MASK, 200, 200, 2, false, MouseEvent.BUTTON1));
		assertThat(p.jePrizpusobena()).isTrue();
	}

	/** Tažením se posouvá jen zvětšená fotka. */
	@Test
	public void tazeniPosouvaJenZvetsenou() {
		final PlatnoFotky p = platno();
		final List<Object> zmeny = new ArrayList<>();
		p.addPropertyChangeListener(PlatnoFotky.ZOBRAZENI, e -> zmeny.add(e.getNewValue()));
		tahni(p, 100, 100, 160, 130);
		assertThat(zmeny).isEmpty();
		assertThat(p.getPosun()).isEqualTo(new Point2D.Double(0, 0));
		p.zoomKolem(2, new Point(400, 300));
		final Point2D.Double pod = bodFotky(p, new Point(100, 100), p.getPosun().x, p.getPosun().y);
		tahni(p, 100, 100, 160, 130);
		// Po tažení je pod 160, 130 bod, který byl pod 100, 100.
		final Point2D.Double po = bodFotky(p, new Point(160, 130), p.getPosun().x, p.getPosun().y);
		org.junit.Assert.assertEquals(pod.x, po.x, 1e-6);
		org.junit.Assert.assertEquals(pod.y, po.y, 1e-6);
		assertThat(zmeny).hasSize(2);
	}

	private static void tahni(final PlatnoFotky p, final int x0, final int y0, final int x1, final int y1) {
		p.dispatchEvent(new MouseEvent(p, MouseEvent.MOUSE_PRESSED, 0, InputEvent.BUTTON1_DOWN_MASK, x0, y0, 1, false, MouseEvent.BUTTON1));
		p.dispatchEvent(new MouseEvent(p, MouseEvent.MOUSE_DRAGGED, 0, InputEvent.BUTTON1_DOWN_MASK, x1, y1, 1, false, MouseEvent.BUTTON1));
		p.dispatchEvent(new MouseEvent(p, MouseEvent.MOUSE_RELEASED, 0, 0, x1, y1, 1, false, MouseEvent.BUTTON1));
	}

	/** Otočení vpravo dá levou polovinu fotky nahoru; soubor se nemění, jen kreslení. */
	@Test
	public void otoceniVpravoKresliLevouPolovinuNahore() {
		final BufferedImage fotka = new BufferedImage(200, 100, BufferedImage.TYPE_INT_RGB);
		final Graphics2D g = fotka.createGraphics();
		g.setColor(Color.RED);
		g.fillRect(0, 0, 100, 100);
		g.setColor(Color.BLUE);
		g.fillRect(100, 0, 100, 100);
		g.dispose();
		final PlatnoFotky p = new PlatnoFotky();
		p.setSize(300, 300);
		p.setObrazek(fotka, false);
		p.otoc(1);
		final BufferedImage platno = new BufferedImage(300, 300, BufferedImage.TYPE_INT_RGB);
		final Graphics2D gp = platno.createGraphics();
		p.paint(gp);
		gp.dispose();
		assertThat(new Color(platno.getRGB(150, 110))).isEqualTo(Color.RED);
		assertThat(new Color(platno.getRGB(150, 190))).isEqualTo(Color.BLUE);
		assertThat(fotka.getRGB(10, 50)).isEqualTo(Color.RED.getRGB());
		p.otoc(-2);
		assertThat(p.getOtoceni()).isEqualTo(3);
	}

	@Test
	public void popisOtoceniAZoomu() {
		assertThat(JProhlizecFotekNalezu.popisZobrazeni(0, null)).isEmpty();
		assertThat(JProhlizecFotekNalezu.popisZobrazeni(1, null)).isEqualTo(" · otočeno o 90° vpravo");
		assertThat(JProhlizecFotekNalezu.popisZobrazeni(2, 1.5)).isEqualTo(" · 150 % · otočeno o 180°");
		assertThat(JProhlizecFotekNalezu.popisZobrazeni(3, 0.333)).isEqualTo(" · 33 % · otočeno o 90° vlevo");
	}

	/** Klávesy otočí a zvětší, jiná fotka otočení a zvětšení zruší, zvětšená fotka se čte větší. */
	@Test
	public void klavesyAJinaFotka() throws Exception {
		final List<Integer> cteni = new CopyOnWriteArrayList<>();
		final VelkeFotky velke = new VelkeFotky() {
			@Override
			ObrazekFotky.Nacteny nacti(final File soubor, final int orientace, final int strana) {
				cteni.add(strana);
				return new ObrazekFotky.Nacteny(new BufferedImage(strana, strana * 3 / 4, BufferedImage.TYPE_INT_RGB), 4000);
			}
		};
		final JProhlizecFotekNalezu[] p = new JProhlizecFotekNalezu[1];
		naEdt(() -> {
			p[0] = new JProhlizecFotekNalezu(new NahledyFotek(), velke);
			p[0].ukaz(seznam(3), 0);
			p[0].platno().setSize(900, 600);
		});
		pockej(() -> naEdtVrat(() -> p[0].platno().maVelkou()));
		naEdt(() -> {
			stiskni(p[0], KeyStroke.getKeyStroke(KeyEvent.VK_R, 0));
			stiskni(p[0], KeyStroke.getKeyStroke('+'));
			assertThat(p[0].platno().getOtoceni()).isEqualTo(1);
			assertThat(p[0].platno().jePrizpusobena()).isFalse();
			assertThat(p[0].popis()).contains("otočeno o 90° vpravo");
			stiskni(p[0], KeyStroke.getKeyStroke('1'));
			org.junit.Assert.assertEquals(1, p[0].platno().getZoom(), 1e-9);
			assertThat(p[0].popis()).endsWith(" · 100 % · otočeno o 90° vpravo");
		});
		pockej(() -> cteni.contains(VelkeFotky.NEJVIC));
		naEdt(() -> {
			stiskni(p[0], KeyStroke.getKeyStroke(KeyEvent.VK_R, InputEvent.SHIFT_DOWN_MASK));
			assertThat(p[0].platno().getOtoceni()).isEqualTo(0);
			stiskni(p[0], KeyStroke.getKeyStroke('0'));
			assertThat(p[0].platno().jePrizpusobena()).isTrue();
			stiskni(p[0], KeyStroke.getKeyStroke('+'));
			stiskni(p[0], KeyStroke.getKeyStroke(KeyEvent.VK_R, 0));
			p[0].posun(1);
			assertThat(p[0].platno().jePrizpusobena()).isTrue();
			assertThat(p[0].platno().getOtoceni()).isEqualTo(0);
			assertThat(p[0].popis()).isEqualTo("2 / 3: f1.jpg, 1. 6. 2026 10:01");
		});
	}

	/** Zúžení přijde během čtení velké fotky se stejnými fotkami v nových instancích; po dočtení se velká fotka ukáže. */
	@Test
	public void velkaFotkaPoZuzeniBehemCteni() throws Exception {
		final java.util.concurrent.CountDownLatch pust = new java.util.concurrent.CountDownLatch(1);
		final java.util.concurrent.CountDownLatch cte = new java.util.concurrent.CountDownLatch(1);
		final VelkeFotky velke = new VelkeFotky() {
			@Override
			ObrazekFotky.Nacteny nacti(final File soubor, final int orientace, final int strana) throws java.io.IOException {
				cte.countDown();
				try {
					pust.await();
				} catch (final InterruptedException e) {
					Thread.currentThread().interrupt();
				}
				return new ObrazekFotky.Nacteny(new BufferedImage(strana, strana * 3 / 4, BufferedImage.TYPE_INT_RGB), 4000);
			}
		};
		final JProhlizecFotekNalezu[] p = new JProhlizecFotekNalezu[1];
		naEdt(() -> {
			p[0] = new JProhlizecFotekNalezu(new NahledyFotek(), velke);
			p[0].platno().setSize(900, 600);
			p[0].ukaz(seznam(3), 0);
		});
		cte.await();
		naEdt(() -> p[0].zmenVyber(seznam(3)));
		pust.countDown();
		pockej(() -> !velke.cteSe());
		naEdt(() -> {});
		assertThat(naEdtVrat(() -> p[0].platno().maVelkou())).isTrue();
	}

	private static void stiskni(final JComponent c, final KeyStroke klavesa) {
		final Object jmeno = c.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).get(klavesa);
		assertThat(jmeno).isNotNull();
		c.getActionMap().get(jmeno).actionPerformed(new ActionEvent(c, ActionEvent.ACTION_PERFORMED, ""));
	}

	private static boolean naEdtVrat(final BooleanSupplier podminka) {
		final boolean[] v = new boolean[1];
		try {
			naEdt(() -> v[0] = podminka.getAsBoolean());
		} catch (final Exception e) {
			throw new AssertionError(e);
		}
		return v[0];
	}

	private static void pockej(final BooleanSupplier podminka) throws InterruptedException {
		final long konec = System.currentTimeMillis() + 20_000;
		while (!podminka.getAsBoolean()) {
			if (System.currentTimeMillis() > konec) {
				throw new AssertionError("nedočkal jsem se");
			}
			Thread.sleep(10);
		}
	}
}
