package cz.geokuk.plugins.mrizky;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;

import java.awt.*;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.ToDoubleFunction;

import org.junit.Test;

import cz.geokuk.core.coord.Coord;
import cz.geokuk.core.coordinates.*;

/** Popisek čáry mřížky je souřadnice, na které čára na mapě opravdu leží. */
public class MrizkaPopiskyTest {

	private static final int SIRKA = 800;
	private static final int VYSKA = 600;

	/** Popisek je 3 body vpravo od svislé čáry a 5 bodů nad vodorovnou. */
	private static void over(final JMrizka0 mrizka, final int moumer, final int krok, final ToDoubleFunction<Mou> naX, final ToDoubleFunction<Mou> naY) {
		final Coord coord = new Coord(moumer, new Wgs(49.8, 15.3).toMou(), new Dimension(SIRKA, VYSKA), 0);
		mrizka.setSoord(coord);
		mrizka.setSize(coord.getDim());
		final Map<Integer, String> nahore = new TreeMap<>();
		final Map<Integer, String> dole = new TreeMap<>();
		final Map<Integer, String> vlevo = new TreeMap<>();
		final Graphics2D g = mock(Graphics2D.class);
		doAnswer(v -> {
			final int x = v.getArgument(1);
			final int y = v.getArgument(2);
			return y == 35 ? nahore.put(x - 3, v.getArgument(0)) : y == VYSKA - 10 ? dole.put(x - 3, v.getArgument(0)) : x == 7 ? vlevo.put(y + 5, v.getArgument(0)) : null;
		}).when(g).drawString(anyString(), anyInt(), anyInt());
		mrizka.paintComponent(g);

		assertTrue(nahore + " " + dole + " " + vlevo, nahore.size() > 3 && dole.size() > 3 && vlevo.size() > 3);
		nahore.forEach((x, text) -> assertEquals("nahoře", nasobek(naX.applyAsDouble(coord.transform(new Point(x, 0))), krok), text));
		dole.forEach((x, text) -> assertEquals("dole", nasobek(naX.applyAsDouble(coord.transform(new Point(x, VYSKA))), krok), text));
		vlevo.forEach((y, text) -> assertEquals("vlevo", nasobek(naY.applyAsDouble(coord.transform(new Point(0, y))), krok), text));
	}

	/** Čára je zaokrouhlená na celé body a u UTM se v okně mírně stáčí, proto nejbližší násobek kroku. */
	private static String nasobek(final double souradnice, final int krok) {
		return String.valueOf(Math.round(souradnice / krok) * krok);
	}

	@Test
	public void stupne() {
		over(new JMrizkaDd(), 7, 1, mou -> mou.toWgs().lon, mou -> mou.toWgs().lat);
	}

	@Test
	public void utm() {
		over(new JMrizkaUtm(), 13, 1000, mou -> mou.toUtm().ux, mou -> mou.toUtm().uy);
	}
}
