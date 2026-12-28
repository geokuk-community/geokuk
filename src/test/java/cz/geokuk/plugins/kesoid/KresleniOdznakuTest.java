package cz.geokuk.plugins.kesoid;

import static com.google.common.truth.Truth.assertThat;

import java.awt.*;
import java.awt.image.BufferedImage;

import org.junit.Test;

/** Odznak vpravo dole od ikony: text počtu se stropem 99+, poloha podle měřítka ikon, kreslí jen do svého obdélníku. */
public class KresleniOdznakuTest {

	@Test
	public void textSeStropem() {
		assertThat(KresleniOdznaku.text(1)).isEqualTo("1");
		assertThat(KresleniOdznaku.text(99)).isEqualTo("99");
		assertThat(KresleniOdznaku.text(100)).isEqualTo("99+");
	}

	@Test
	public void obdelnikVpravoDole() {
		final Rectangle r = KresleniOdznaku.obdelnik(new Point(100, 50), 5, 1);
		assertThat(r.x).isEqualTo(105);
		assertThat(r.y).isEqualTo(54);
		assertThat(r.height).isEqualTo(13);
		final Rectangle vetsi = KresleniOdznaku.obdelnik(new Point(100, 50), 5, 2);
		assertThat(vetsi.x).isEqualTo(110);
		assertThat(vetsi.y).isEqualTo(58);
		assertThat(vetsi.height).isEqualTo(26);
		assertThat(vetsi.width / 2).isEqualTo(r.width);
		assertThat(KresleniOdznaku.obdelnik(new Point(0, 0), 100, 1).width).isGreaterThan(r.width);
		assertThat(KresleniOdznaku.obdelnik(new Point(0, 0), 100, 1).width).isEqualTo(KresleniOdznaku.obdelnik(new Point(0, 0), 5000, 1).width);
	}

	@Test
	public void kresliJenDoObdelniku() {
		kresliJenDoObdelniku(1);
		kresliJenDoObdelniku(2);
		kresliJenDoObdelniku(1.5);
	}

	private static void kresliJenDoObdelniku(final double meritko) {
		final BufferedImage obr = new BufferedImage(80, 60, BufferedImage.TYPE_INT_ARGB);
		final Graphics2D g = obr.createGraphics();
		KresleniOdznaku.kresli(g, new Point(20, 20), 12, meritko);
		g.dispose();
		final Rectangle r = KresleniOdznaku.obdelnik(new Point(20, 20), 12, meritko);
		int uvnitr = 0;
		for (int x = 0; x < obr.getWidth(); x++) {
			for (int y = 0; y < obr.getHeight(); y++) {
				final boolean kresleno = (obr.getRGB(x, y) >>> 24) != 0;
				if (kresleno) {
					assertThat(r.contains(x, y)).isTrue();
					uvnitr++;
				}
			}
		}
		assertThat(uvnitr).isGreaterThan(r.width * r.height / 2);
	}
}
