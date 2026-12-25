package org.mapsforge.map.awt.graphics;

import java.awt.*;
import java.awt.font.FontRenderContext;
import java.awt.geom.Path2D;

import org.mapsforge.core.graphics.Paint;
import org.mapsforge.core.graphics.Path;
import org.mapsforge.core.graphics.Style;

/**
 * Plátno mapsforge, které tvar názvu podél čáry (ulice, potoka) složí jen jednou. Mapsforge kreslí takový název dvakrát, nejdřív obrys a pak výplň, a tvar ze
 * všech písmen skládá pokaždé znovu; na podrobné mapě to je velká část vykreslení dlaždice. Výsledek je na pixel stejný. Je v balíčku knihovny, protože
 * {@link AwtCanvas} jinde dostupný není. Jako každé plátno ho používá jen jedno vlákno.
 */
public final class AwtPlatnoSNazvy extends AwtCanvas {

	/** Naposledy složený tvar a z čeho vznikl. */
	private String text;
	private Path2D cara;
	private Font pismo;
	private FontRenderContext vykresleni;
	private Shape tvar;

	@Override
	public void drawPathText(final String nazev, final Path path, final Paint paint) {
		if (nazev == null || nazev.trim().isEmpty() || paint.isTransparent()) {
			return;
		}
		final AwtPaint barva = AwtGraphicFactory.getPaint(paint);
		final Graphics2D g = getGraphicObject();
		// Písmo jen bez obrysu, aby plátno zůstalo ve stejném stavu jako po kreslení v mapsforge.
		if (barva.stroke == null) {
			g.setFont(barva.font);
		}
		setColorAndStroke(barva);
		final Shape nakresli = tvar(nazev, AwtGraphicFactory.getPath(path).path2D, barva.font, g.getFontRenderContext());
		if (barva.style == Style.STROKE) {
			g.draw(nakresli);
		} else {
			g.fill(nakresli);
		}
	}

	private Shape tvar(final String nazev, final Path2D podle, final Font font, final FontRenderContext frc) {
		if (tvar == null || cara != podle || !nazev.equals(text) || !font.equals(pismo) || !frc.equals(vykresleni)) {
			tvar = new TextStroke(nazev, font, frc, false, false).createStrokedShape(podle);
			text = nazev;
			cara = podle;
			pismo = font;
			vykresleni = frc;
		}
		return tvar;
	}
}
