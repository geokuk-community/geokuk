package cz.geokuk.plugins.kesoid;

import static com.google.common.truth.Truth.assertThat;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.List;

import org.junit.Test;

import cz.geokuk.core.coord.Coord;
import cz.geokuk.core.coordinates.Mou;
import cz.geokuk.core.coordinates.Wgs;

public class KresleniZvyrazneniTest {

	private static final Mou STRED = new Wgs(50.0755, 14.4378).toMou();
	private final Coord soord = new Coord(15, STRED, new Dimension(400, 300), 0);

	/** Obdélník k překreslení pokryje staré i nové zvýraznění; stejné zvýraznění nic nepřekreslí. */
	@Test
	public void obdelnikKPrekresleni() {
		final KresleniZvyrazneni k = new KresleniZvyrazneni();
		final Point p = soord.transform(STRED);
		final Rectangle bod = k.nastav(new ZvyrazneniNaMape(List.of(STRED), List.of()), soord, 1);
		assertThat(bod.contains(p)).isTrue();
		assertThat(bod.width).isAtLeast(KresleniZvyrazneni.STRANA);
		assertThat(k.nastav(new ZvyrazneniNaMape(List.of(STRED), List.of()), soord, 1)).isNull();
		final Rectangle kes = k.nastav(new ZvyrazneniNaMape(List.of(), List.of(STRED)), soord, 1);
		assertThat(kes.width).isAtLeast(2 * KresleniZvyrazneni.POLOMER);
		assertThat(kes.contains(bod)).isTrue();
		assertThat(k.nastav(null, soord, 1)).isEqualTo(kes);
		assertThat(k.nastav(new ZvyrazneniNaMape(List.of(), List.of()), soord, 1)).isNull();
		assertThat(k.nastav(new ZvyrazneniNaMape(List.of(STRED), List.of()), soord, 2).width).isAtLeast(2 * KresleniZvyrazneni.STRANA);
	}

	/** Čtvereček je červený uprostřed, kroužek kolem kešoidu nechá střed volný. */
	@Test
	public void kresliCtverecekAKrouzek() {
		final Point p = soord.transform(STRED);
		final KresleniZvyrazneni k = new KresleniZvyrazneni();
		k.nastav(new ZvyrazneniNaMape(List.of(STRED), List.of()), soord, 1);
		assertThat(barva(k, p.x, p.y)).isEqualTo(0xE51C23);
		k.nastav(new ZvyrazneniNaMape(List.of(), List.of(STRED)), soord, 1);
		assertThat(barva(k, p.x, p.y)).isEqualTo(0);
		assertThat(barva(k, p.x + KresleniZvyrazneni.POLOMER, p.y)).isEqualTo(0xE51C23);
	}

	private int barva(final KresleniZvyrazneni k, final int x, final int y) {
		final BufferedImage img = new BufferedImage(400, 300, BufferedImage.TYPE_INT_RGB);
		final Graphics2D g = img.createGraphics();
		k.kresli(g, soord);
		g.dispose();
		return img.getRGB(x, y) & 0xFFFFFF;
	}
}
