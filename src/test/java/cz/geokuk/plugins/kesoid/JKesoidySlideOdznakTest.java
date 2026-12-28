package cz.geokuk.plugins.kesoid;

import static com.google.common.truth.Truth.assertThat;

import java.awt.Dimension;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.InputEvent;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;

import javax.swing.Icon;

import org.junit.Test;

import cz.geokuk.core.coord.Coord;
import cz.geokuk.core.coord.PoziceModel;
import cz.geokuk.core.coordinates.Mou;
import cz.geokuk.core.coordinates.Wgs;
import cz.geokuk.framework.Event0;
import cz.geokuk.plugins.kesoid.genetika.Genom;
import cz.geokuk.plugins.kesoid.kind.kes.Kes;
import cz.geokuk.plugins.kesoid.mvc.KeskyVyfiltrovanyEvent;

/** Odznak u ikony nalezené keše: najetí na něj ukáže jeho bublinu, klik ho otevře; u teček a bez počtu se netrefí. */
public class JKesoidySlideOdznakTest {

	private static final Wgs WGS = new Wgs(50.0755, 14.4378);
	private static final Mou MISTO = WGS.toMou();
	private static final Point STRED = new Point(400, 300);

	private final List<String> zaznam = new ArrayList<>();
	private int pocet = 7;

	private final PoziceModel poziceModel = new PoziceModel() {
		@Override
		public void fire(final Event0<?> udalost) {}
	};

	private final OdznakKesoidu odznak = new OdznakKesoidu() {
		@Override
		public int pocet(final Kesoid kesoid) {
			return pocet;
		}

		@Override
		public String popis(final Kesoid kesoid) {
			return "Fotky z nálezu (" + pocet + ")";
		}

		@Override
		public Icon bublina(final Kesoid kesoid, final Runnable poNacteni) {
			zaznam.add("bublina " + kesoid.getIdentifier());
			return null;
		}

		@Override
		public void otevri(final Kesoid kesoid) {
			zaznam.add("otevri " + kesoid.getIdentifier());
		}
	};

	private static Kes nalezena() {
		final Kes k = new Kes();
		k.setIdentifier("GC1");
		k.setVztahx(EKesVztah.FOUND);
		k.setSize(cz.geokuk.plugins.kesoid.kind.kes.EKesSize.REGULAR);
		k.setDifficulty(cz.geokuk.plugins.kesoid.kind.kes.EKesDiffTerRating.ONE);
		k.setTerrain(cz.geokuk.plugins.kesoid.kind.kes.EKesDiffTerRating.ONE);
		final Wpt w = new Wpt();
		w.setName("GC1");
		w.setWgs(WGS);
		k.addWpt(w);
		return k;
	}

	private JKesoidySlide slide(final int zoom) {
		final KesBag bag = new KesBag(new Genom());
		bag.add(nalezena().getMainWpt());
		bag.done();
		final JKesoidySlide slide = new JKesoidySlide(false) {
			private static final long serialVersionUID = 1L;

			@Override
			void computeSklivec(final Wpt wpt) {}
		};
		slide.inject(poziceModel);
		slide.setSoord(new Coord(zoom, MISTO, new Dimension(800, 600), 0));
		slide.onEvent(new KeskyVyfiltrovanyEvent(bag, bag));
		slide.onEvent(new OdznakKesoiduEvent(odznak));
		return slide;
	}

	private static MouseEvent mys(final JKesoidySlide slide, final int id, final Point p) {
		return new MouseEvent(slide, id, 0, id == MouseEvent.MOUSE_CLICKED ? InputEvent.BUTTON1_DOWN_MASK : 0, p.x, p.y, 1, false,
				id == MouseEvent.MOUSE_CLICKED ? MouseEvent.BUTTON1 : MouseEvent.NOBUTTON);
	}

	private static Point naOdznaku() {
		final Rectangle r = KresleniOdznaku.obdelnik(STRED, 7, 1);
		return new Point(r.x + r.width - 2, r.y + r.height - 2);
	}

	@Test
	public void najetiAKlikNaOdznak() {
		final JKesoidySlide slide = slide(15);
		assertThat(slide.odznakVBode(naOdznaku())).isNotNull();
		slide.mouseMoved(mys(slide, MouseEvent.MOUSE_MOVED, naOdznaku()), null);
		assertThat(slide.getWptPodMysi().getKesoid().getIdentifier()).isEqualTo("GC1");
		slide.mouseClicked(mys(slide, MouseEvent.MOUSE_CLICKED, naOdznaku()), null);
		assertThat(zaznam).containsExactly("bublina GC1", "otevri GC1").inOrder();
		assertThat(poziceModel.getPoziceq().isNoPosition()).isTrue();
	}

	@Test
	public void mimoOdznakNic() {
		final JKesoidySlide slide = slide(15);
		final Rectangle r = KresleniOdznaku.obdelnik(STRED, 7, 1);
		assertThat(slide.odznakVBode(new Point(r.x - 1, r.y))).isNull();
		assertThat(slide.odznakVBode(new Point(r.x + r.width, r.y))).isNull();
		assertThat(slide.odznakVBode(STRED)).isNull();
	}

	@Test
	public void bezPoctuATeckyNic() {
		pocet = 0;
		assertThat(slide(15).odznakVBode(naOdznaku())).isNull();
		pocet = 7;
		assertThat(slide(10).odznakVBode(naOdznaku())).isNull();
	}
}
