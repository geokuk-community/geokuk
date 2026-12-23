package org.mapsforge.map.awt.graphics;

import java.awt.Font;
import java.awt.font.FontRenderContext;
import java.awt.font.GlyphVector;
import java.awt.image.BufferedImage;
import java.util.Arrays;

import org.junit.Assert;
import org.junit.Test;
import org.mapsforge.core.graphics.*;

/** Název podél čáry vypadá na pixel stejně, ať ho kreslí plátno mapsforge, nebo to, které si tvar pamatuje. */
public class AwtPlatnoSNazvyTest {

	private static final int ROZMER = 256;

	private final AwtBitmap ocekavany = new AwtBitmap(ROZMER, ROZMER);
	private final AwtBitmap skutecny = new AwtBitmap(ROZMER, ROZMER);
	private final AwtCanvas knihovna = platno(new AwtCanvas(), ocekavany);
	private final AwtCanvas nase = platno(new AwtPlatnoSNazvy(), skutecny);

	private final Paint obrys = pismo(Style.STROKE, Color.WHITE, 14);
	private final Paint vypln = pismo(Style.FILL, Color.BLACK, 14);

	private static AwtCanvas platno(final AwtCanvas platno, final Bitmap obrazek) {
		platno.setBitmap(obrazek);
		platno.fillColor(Color.GREEN);
		return platno;
	}

	private static Paint pismo(final Style styl, final Color barva, final float velikost) {
		final Paint p = new AwtPaintSPameti();
		p.setTypeface(FontFamily.SANS_SERIF, FontStyle.BOLD);
		p.setTextSize(velikost);
		p.setStyle(styl);
		if (styl == Style.STROKE) {
			p.setStrokeWidth(3);
		}
		p.setColor(barva);
		return p;
	}

	private static Path cara(final float y) {
		final Path p = new AwtPath();
		p.moveTo(-20, y);
		p.lineTo(80, y + 25);
		p.lineTo(230, y - 10);
		return p;
	}

	/** Nakreslí totéž oběma plátny. */
	private void nakresli(final String nazev, final Path cara, final Paint paint) {
		knihovna.drawPathText(nazev, cara, paint);
		nase.drawPathText(nazev, cara, paint);
	}

	private static int[] pixely(final AwtBitmap obrazek) {
		final BufferedImage i = AwtGraphicFactory.getBitmap(obrazek);
		return i.getRGB(0, 0, ROZMER, ROZMER, null, 0, ROZMER);
	}

	private void zkontroluj() {
		final int[] pixely = pixely(ocekavany);
		Assert.assertTrue("nic se nenakreslilo", Arrays.stream(pixely).distinct().count() > 2);
		Assert.assertArrayEquals(pixely, pixely(skutecny));
	}

	@Test
	public void obrysAVypln() {
		final Path cara = cara(60);
		nakresli("Příčná ulice", cara, obrys);
		nakresli("Příčná ulice", cara, vypln);
		zkontroluj();
	}

	@Test
	public void jinyNazevCaraIPismoMajiSvujTvar() {
		final Path cara = cara(60);
		nakresli("Příčná", cara, obrys);
		nakresli("Dlouhá", cara, vypln);
		nakresli("Dlouhá", cara(120), vypln);
		nakresli("Dlouhá", cara(120), pismo(Style.FILL, Color.RED, 22));
		zkontroluj();
	}

	/** Písmo, tloušťka čáry a barva zůstanou na plátně stejné, takže se nezmění ani to, co se kreslí potom. */
	@Test
	public void nechavaPlatnoVeStejnemStavu() {
		final Path cara = cara(60);
		for (final Paint paint : Arrays.asList(obrys, vypln, pismo(Style.STROKE, Color.RED, 22))) {
			nakresli("Příčná", cara, paint);
			Assert.assertEquals(knihovna.getGraphicObject().getFont(), nase.getGraphicObject().getFont());
			Assert.assertEquals(knihovna.getGraphicObject().getStroke(), nase.getGraphicObject().getStroke());
			Assert.assertEquals(knihovna.getGraphicObject().getColor(), nase.getGraphicObject().getColor());
		}
		zkontroluj();
	}

	@Test
	public void prazdnyNazevAPruhlednaBarvaNicNenakresli() {
		final int[] pred = pixely(skutecny);
		nase.drawPathText("  ", cara(60), vypln);
		nase.drawPathText(null, cara(60), vypln);
		nase.drawPathText("Příčná", cara(60), pismo(Style.FILL, Color.TRANSPARENT, 14));
		Assert.assertArrayEquals(pred, pixely(skutecny));
	}

	@Test
	public void tvarProObrysIVyplnSeSkladaJednou() {
		final int[] slozeno = { 0 };
		final Font pocitane = new Font(Font.SANS_SERIF, Font.BOLD, 14) {
			@Override
			public GlyphVector createGlyphVector(final FontRenderContext frc, final String text) {
				slozeno[0]++;
				return super.createGlyphVector(frc, text);
			}
		};
		((AwtPaint) obrys).font = pocitane;
		((AwtPaint) vypln).font = pocitane;
		final Path cara = cara(60);
		nase.drawPathText("Příčná", cara, obrys);
		nase.drawPathText("Příčná", cara, vypln);
		Assert.assertEquals(1, slozeno[0]);
	}
}
