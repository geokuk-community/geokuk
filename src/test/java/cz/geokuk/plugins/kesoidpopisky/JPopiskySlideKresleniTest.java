package cz.geokuk.plugins.kesoidpopisky;

import static org.junit.Assert.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.Arrays;

import org.junit.Test;

import cz.geokuk.core.coord.Coord;
import cz.geokuk.core.coordinates.Mou;
import cz.geokuk.core.coordinates.Wgs;
import cz.geokuk.plugins.kesoid.KesBag;
import cz.geokuk.plugins.kesoid.Wpt;
import cz.geokuk.plugins.kesoid.kind.simplewaypoint.SimpleWaypointPlugin;
import cz.geokuk.plugins.kesoid.mvc.KeskyVyfiltrovanyEvent;
import cz.geokuk.util.index2d.BoundingRect;
import cz.geokuk.util.index2d.Indexator;

/** Podklad popisku na mapě: poloha u waypointu, velikost podle textu a případy, kdy se nekreslí. */
public class JPopiskySlideKresleniTest {

	private static final Mou MISTO = new Wgs(50.0755, 14.4378).toMou();
	private static final Color PODKLAD = new Color(0, 200, 0);
	private static final Font PISMO = new Font(Font.SANS_SERIF, Font.PLAIN, 12);

	private final PopiskySettings nastaveni = new PopiskySettings();
	private final JPopiskySlide slide = new JPopiskySlide();
	private final BufferedImage obraz = new BufferedImage(800, 600, BufferedImage.TYPE_INT_ARGB);
	private final FontMetrics fm = obraz.createGraphics().getFontMetrics(PISMO);

	public JPopiskySlideKresleniTest() {
		nastaveni.setFont(PISMO);
		nastaveni.setBackground(PODKLAD);
		// Text není vidět, ať jde měřit jen podklad.
		nastaveni.setForeground(new Color(0, 0, 0, 0));
		nastaveni.getPatterns().put(SimpleWaypointPlugin.SIMPLEWAYPOINT, "{nazev}{br}{wpt}");
		slide.setSoord(new Coord(12, MISTO, new Dimension(800, 600), 0));
		final PopiskyModel model = mock(PopiskyModel.class);
		when(model.getData()).thenReturn(nastaveni);
		slide.inject(model);
	}

	private void waypointy(final Wpt... wpts) {
		final Indexator<Wpt> indexator = Indexator.postav(BoundingRect.ALL, Arrays.asList(wpts), w -> w.getMou().xx, w -> w.getMou().yy);
		final KesBag bag = mock(KesBag.class);
		when(bag.getIndexator()).thenReturn(indexator);
		slide.onEvent(new KeskyVyfiltrovanyEvent(bag, bag));
	}

	/** Obdélník nakreslených bodů, null bez kresby. */
	private Rectangle nakresli() {
		final Graphics2D g = obraz.createGraphics();
		g.setClip(0, 0, 800, 600);
		slide.paintComponent(g);
		g.dispose();
		Rectangle r = null;
		for (int y = 0; y < 600; y++) {
			for (int x = 0; x < 800; x++) {
				if (obraz.getRGB(x, y) >>> 24 == 0xFF) {
					final Rectangle bod = new Rectangle(x, y, 1, 1);
					r = r == null ? bod : r.union(bod);
				}
			}
		}
		return r;
	}

	@Test
	public void podkladPodleNejdelsihoRadkuAPosunu() {
		nastaveni.setPosuX(30);
		nastaveni.setPosuY(-40);
		slide.onEvent(new PopiskyPreferencesChangeEvent(nastaveni));
		waypointy(SestavovacPopiskuTest.wpt("WP1", "Studánka u lesa"));
		final int radek = fm.getHeight();
		assertEquals(new Rectangle(400 - 10 + 30, 300 + 25 - 40 + fm.getDescent() - radek, fm.stringWidth("Studánka u lesa"), 2 * radek), nakresli());
	}

	@Test
	public void textMaNastavenouBarvu() {
		nastaveni.setForeground(Color.RED);
		slide.onEvent(new PopiskyPreferencesChangeEvent(nastaveni));
		waypointy(SestavovacPopiskuTest.wpt("WP1", "HHHH"));
		assertNotNull(nakresli());
		boolean cervena = false;
		for (final int rgb : obraz.getRGB(0, 0, 800, 600, null, 0, 800)) {
			cervena |= rgb >>> 24 == 0xFF && (rgb >> 16 & 0xFF) > 150 && (rgb >> 8 & 0xFF) < 100;
		}
		assertTrue(cervena);
	}

	@Test
	public void bezNastaveniSeNekresli() {
		waypointy(SestavovacPopiskuTest.wpt("WP1", "Studánka"));
		assertNull(nakresli());
		slide.onEvent(new PopiskyPreferencesChangeEvent(nastaveni));
		assertNotNull(nakresli());
	}

	@Test
	public void vedlejsiWaypointPopisekNema() {
		slide.onEvent(new PopiskyPreferencesChangeEvent(nastaveni));
		final Wpt hlavni = SestavovacPopiskuTest.wpt("WP1", "Studánka");
		final Wpt vedlejsi = new Wpt();
		vedlejsi.setName("WP2");
		vedlejsi.setNazev("Parkoviště");
		vedlejsi.setWgs(new Wgs(50.0755, 14.4378));
		vedlejsi.setKesoidPlugin(hlavni.getKesoidPlugin());
		vedlejsi.setKepodr(hlavni.getKepodr());
		hlavni.getKesoid().addWpt(vedlejsi);
		assertFalse(vedlejsi.isMainWpt());
		waypointy(vedlejsi);
		assertNull(nakresli());
	}

	/** Popisky by se slily do jedné plochy; o kus méně waypointů se ještě popíše. */
	@Test
	public void prilisHusteSeNekresli() {
		slide.onEvent(new PopiskyPreferencesChangeEvent(nastaveni));
		final int nejvic = 2 * 800 * 600 / (2 * fm.getHeight() * 8 * fm.getHeight());
		final Wpt[] wpts = new Wpt[nejvic + 1];
		Arrays.setAll(wpts, i -> SestavovacPopiskuTest.wpt("W" + i, "x"));
		waypointy(wpts);
		assertNull(nakresli());
		waypointy(Arrays.copyOf(wpts, nejvic));
		assertNotNull(nakresli());
	}
}
