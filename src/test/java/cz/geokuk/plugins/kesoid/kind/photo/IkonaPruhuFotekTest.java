package cz.geokuk.plugins.kesoid.kind.photo;

import static com.google.common.truth.Truth.assertThat;

import java.awt.Dimension;

import org.junit.Test;

import cz.geokuk.plugins.kesoid.kind.photo.IkonaPruhuFotek.Rozlozeni;

/** Bublina odznaku fotek: náhledy v řádcích podle šířky mapy, řádky přibývají jen do poloviny výšky mapy. */
public class IkonaPruhuFotekTest {

	@org.junit.Rule
	public org.junit.rules.TemporaryFolder tmp = new org.junit.rules.TemporaryFolder();

	@Test
	public void maloFotekJedenRadek() {
		assertThat(IkonaPruhuFotek.rozloz(4, 112, new Dimension(1280, 800))).isEqualTo(new Rozlozeni(4, 1, 4));
	}

	@Test
	public void coSeNevejdeDoRadkuJdeNaDalsi() {
		// 1280 b. šířky dá 10 náhledů po 112 b. v řádku, polovina výšky 800 b. dva řádky.
		assertThat(IkonaPruhuFotek.rozloz(14, 112, new Dimension(1280, 800))).isEqualTo(new Rozlozeni(10, 2, 14));
		assertThat(IkonaPruhuFotek.rozloz(30, 112, new Dimension(1280, 800))).isEqualTo(new Rozlozeni(10, 2, 20));
	}

	@Test
	public void mensiNahledyDajiViceRadku() {
		assertThat(IkonaPruhuFotek.rozloz(40, 64, new Dimension(1280, 800))).isEqualTo(new Rozlozeni(18, 3, 40));
		assertThat(IkonaPruhuFotek.rozloz(100, 200, new Dimension(1280, 800))).isEqualTo(new Rozlozeni(6, 1, 6));
	}

	@Test
	public void bublinaSeVejdeDoSirkyAPolovinyVysky() {
		// Fotka bez polohy dá popisky na dva řádky.
		final java.util.List<cz.geokuk.plugins.kesoid.importek.KatalogFotek.FotkaVKatalogu> sBezPolohy = new java.util.ArrayList<>(java.util.Collections.nCopies(149, FotkyUNalezuTest.seznam(1).get(0)));
		sBezPolohy.add(new cz.geokuk.plugins.kesoid.importek.KatalogFotek.FotkaVKatalogu("/f/a.jpg", null, null, null, 0, null));
		for (final Dimension mapa : new Dimension[] { new Dimension(1280, 800), new Dimension(640, 640), new Dimension(1920, 1080), new Dimension(500, 400) }) {
			for (int strana = IkonaPruhuFotek.NEJMENSI_STRANA; strana <= IkonaPruhuFotek.NEJVETSI_STRANA; strana += IkonaPruhuFotek.KROK_STRANY) {
				final IkonaPruhuFotek ikona = new IkonaPruhuFotek(null, sBezPolohy, () -> {}, strana, mapa);
				assertThat(ikona.getIconWidth()).isAtMost(mapa.width);
				if (ikona.rozlozeni().radku() > 1) {
					assertThat(ikona.getIconHeight()).isAtMost(mapa.height / 2);
				}
				assertThat(ikona.ukazanych() + ikona.dalsich()).isEqualTo(150);
			}
		}
	}

	@Test
	public void bezVelikostiMapyVychozi() {
		assertThat(IkonaPruhuFotek.rozloz(14, 112, new Dimension(0, 0))).isEqualTo(IkonaPruhuFotek.rozloz(14, 112, new Dimension(800, 600)));
	}

	@Test
	public void stranaSeOmezi() {
		assertThat(IkonaPruhuFotek.omezStranu(10)).isEqualTo(IkonaPruhuFotek.NEJMENSI_STRANA);
		assertThat(IkonaPruhuFotek.omezStranu(1000)).isEqualTo(IkonaPruhuFotek.NEJVETSI_STRANA);
		assertThat(IkonaPruhuFotek.omezStranu(120)).isEqualTo(120);
	}

	/** Bublina neukáže víc náhledů, než jich drží paměť náhledů; zbytek je „+N další“. */
	@Test
	public void nejvicTolikNahleduKolikDrziPamet() {
		assertThat(IkonaPruhuFotek.rozloz(100, 64, new Dimension(1280, 800))).isEqualTo(new Rozlozeni(18, 3, NahledyFotek.V_PAMETI));
		assertThat(IkonaPruhuFotek.rozloz(1000, 64, new Dimension(3840, 2160)).ukazanych()).isEqualTo(NahledyFotek.V_PAMETI);
	}

	/** Bublina si fotky zkopíruje, pozdější změna seznamu ji nezmění. */
	@Test
	public void pozdejsiZmenaSeznamuBublinuNezmeni() {
		final java.util.List<cz.geokuk.plugins.kesoid.importek.KatalogFotek.FotkaVKatalogu> fotky = FotkyUNalezuTest.seznam(30);
		final IkonaPruhuFotek ikona = new IkonaPruhuFotek(null, fotky, () -> {}, IkonaPruhuFotek.NEJMENSI_STRANA, new Dimension(1280, 800));
		final int dalsich = ikona.dalsich();
		fotky.addAll(FotkyUNalezuTest.seznam(5));
		assertThat(ikona.dalsich()).isEqualTo(dalsich);
	}

	/** Úzká bublina s jednou fotkou má místo i na radu pod náhledem. */
	@Test
	public void radaSeVejde() {
		final IkonaPruhuFotek ikona = new IkonaPruhuFotek(null, FotkyUNalezuTest.seznam(1), () -> {}, IkonaPruhuFotek.NEJMENSI_STRANA, new Dimension(1280, 800));
		final java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(10, 10, java.awt.image.BufferedImage.TYPE_INT_RGB);
		final java.awt.Graphics2D g = img.createGraphics();
		g.setFont(new java.awt.Font(java.awt.Font.SANS_SERIF, java.awt.Font.PLAIN, 10));
		assertThat(ikona.getIconWidth()).isAtLeast(g.getFontMetrics().stringWidth(IkonaPruhuFotek.RADA));
		// Bublina kreslí radu s vyhlazením.
		g.setRenderingHint(java.awt.RenderingHints.KEY_TEXT_ANTIALIASING, java.awt.RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
		assertThat(ikona.getIconWidth()).isAtLeast(g.getFontMetrics().stringWidth(IkonaPruhuFotek.RADA));
		g.dispose();
	}

	/** Bublina s víc fotkami, než drží paměť náhledů, se po načtení ustálí: náhledy se nečtou dokola. */
	@Test
	public void bublinaSMnohaFotkamiSeUstali() throws Exception {
		final java.io.File slozka = tmp.newFolder("fotky");
		final java.util.List<cz.geokuk.plugins.kesoid.importek.KatalogFotek.FotkaVKatalogu> fotky = new java.util.ArrayList<>();
		final byte[] jpg = ObrazkyProTesty.obrazek(300, 200, "jpg");
		for (final cz.geokuk.plugins.kesoid.importek.KatalogFotek.FotkaVKatalogu f : FotkyUNalezuTest.seznam(60)) {
			final java.io.File soubor = new java.io.File(slozka, new java.io.File(f.cesta()).getName());
			java.nio.file.Files.write(soubor.toPath(), jpg);
			fotky.add(new cz.geokuk.plugins.kesoid.importek.KatalogFotek.FotkaVKatalogu(soubor.getPath(), f.poloha(), f.porizeno(), f.posun(), f.orientace(), f.nahled()));
		}
		final NahledyFotek nahledy = new NahledyFotek();
		final java.util.concurrent.atomic.AtomicInteger obnov = new java.util.concurrent.atomic.AtomicInteger();
		final java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(1280, 400, java.awt.image.BufferedImage.TYPE_INT_RGB);
		final Runnable[] kresli = new Runnable[1];
		// Jako obnova bubliny na mapě: po každém dočteném náhledu nová ikona a překreslení.
		kresli[0] = () -> {
			obnov.incrementAndGet();
			final java.awt.Graphics2D g = img.createGraphics();
			new IkonaPruhuFotek(nahledy, fotky, kresli[0], IkonaPruhuFotek.NEJMENSI_STRANA, new Dimension(1280, 800)).paintIcon(null, g, 0, 0);
			g.dispose();
		};
		FotkyUNalezuTest.naEdt(kresli[0]);
		final long konec = System.currentTimeMillis() + 30_000;
		int pred = -1;
		while (obnov.get() != pred) {
			pred = obnov.get();
			Thread.sleep(1500);
			if (System.currentTimeMillis() > konec) {
				break;
			}
		}
		assertThat(obnov.get()).isAtMost(NahledyFotek.V_PAMETI + 1);
	}
}
