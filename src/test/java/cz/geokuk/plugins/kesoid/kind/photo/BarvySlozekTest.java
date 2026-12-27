package cz.geokuk.plugins.kesoid.kind.photo;

import static com.google.common.truth.Truth.assertThat;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.util.*;

import org.junit.Assert;
import org.junit.Test;

import cz.geokuk.plugins.kesoid.VzhledZdroje;
import cz.geokuk.api.mapicon.Imagant;
import cz.geokuk.core.coordinates.Wgs;
import cz.geokuk.plugins.kesoid.KesBag;
import cz.geokuk.plugins.kesoid.Wpt;
import cz.geokuk.plugins.kesoid.genetika.Genom;
import cz.geokuk.plugins.kesoid.mapicon.Sklivec;
import cz.geokuk.plugins.kesoid.mvc.KeskyNactenyEvent;

/** Barva ikony podle složky fotky. */
public class BarvySlozekTest {

	private static Photo fotka(final String cesta) {
		final Photo fotka = FiltrFotekTest.fotka(cesta, null);
		final Wpt wpt = new Wpt();
		wpt.setWgs(new Wgs(50, 15));
		fotka.addWpt(wpt);
		return fotka;
	}

	private static void nacteno(final Photo... fotky) {
		final KesBag bag = new KesBag(new Genom(), fotky.length);
		for (final Photo f : fotky) {
			bag.add(f.getMainWpt());
		}
		bag.done();
		new BarvySlozek().onEvent(new KeskyNactenyEvent(bag));
	}

	@Test
	public void slozkyMajiRuzneBarvyJedinaZadnou() {
		final Photo a = fotka("/f/a/1.jpg");
		final Photo a2 = fotka("/f/a/2.jpg");
		final Photo b = fotka("/f/b/1.jpg");
		nacteno(a, a2);
		assertThat(a.getBarvaSkupiny()).isNull();

		nacteno(a, a2, b);
		assertThat(a.getBarvaSkupiny()).isNotNull();
		assertThat(a2.getBarvaSkupiny()).isEqualTo(a.getBarvaSkupiny());
		assertThat(b.getBarvaSkupiny()).isNotEqualTo(a.getBarvaSkupiny());
	}

	@Test
	public void barvySePoVycerpaniPaletyOpakuji() {
		final List<Photo> fotky = new ArrayList<>();
		for (char c = 'a'; c <= 'k'; c++) {
			fotky.add(FiltrFotekTest.fotka("/f/" + c + "/1.jpg", null));
		}
		final Map<String, VzhledZdroje> barvy = BarvySlozek.prirad(fotky);
		assertThat((Iterable<VzhledZdroje>) new HashSet<>(barvy.values())).hasSize(10);
		assertThat(barvy.get("/f/k")).isEqualTo(barvy.get("/f/a"));
	}

	/** Fotka převzatá z minulého načtení má připravenou ikonu v předchozí barvě. */
	@Test
	public void pripravenaIkonaSeZahodiJenPriZmeneBarvy() {
		final Photo a = fotka("/f/a/1.jpg");
		final Photo b = fotka("/f/b/1.jpg");
		nacteno(a, b);
		final Sklivec pripraveny = new Sklivec();
		a.getMainWpt().setSklivec(pripraveny);
		nacteno(a, b);
		Assert.assertSame(pripraveny, a.getMainWpt().getSklivec());
		nacteno(a);
		assertThat(a.getMainWpt().getSklivec()).isNull();
	}

	@Test
	public void obarviSeJenSedaATvarZustane() {
		final BufferedImage bi = new BufferedImage(5, 1, BufferedImage.TYPE_INT_ARGB);
		final int zluta = 0xffffe000;
		final int[] body = { 0xff808080, 0xff000000, zluta, 0x00ffffff, 0x80808080 };
		bi.setRGB(0, 0, 5, 1, body, 0, 5);
		final Imagant puvodni = new Imagant(bi, 3, -2);
		final Imagant modry = puvodni.obarveny(new Color(0x0072B2));

		assertThat(modry.getImage().getRGB(0, 0)).isEqualTo(0xff0072B2);
		assertThat(modry.getImage().getRGB(1, 0)).isEqualTo(0xff000000);
		assertThat(modry.getImage().getRGB(2, 0)).isEqualTo(zluta);
		assertThat(modry.getImage().getRGB(3, 0) >>> 24).isEqualTo(0);
		assertThat(modry.getImage().getRGB(4, 0) >>> 24).isEqualTo(0x80);
		assertThat(modry.getXpos()).isEqualTo(puvodni.getXpos());
		assertThat(modry.getYpos()).isEqualTo(puvodni.getYpos());
	}

	@Test
	public void obarvenyLzePouzitOpakovaneIBezNektereVrstvy() {
		final Sklivec s = new Sklivec();
		s.imaganti.add(null);
		s.imaganti.add(new Imagant(new BufferedImage(2, 2, BufferedImage.TYPE_INT_ARGB), 0, 0));
		final Sklivec obarveny = s.obarveny(Color.RED);
		assertThat(obarveny.imaganti).hasSize(2);
		assertThat(obarveny.imaganti.get(0)).isNull();
		Assert.assertSame(obarveny, s.obarveny(new Color(255, 0, 0)));
	}
}
