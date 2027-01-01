package cz.geokuk.plugins.kesoid;

import static com.google.common.truth.Truth.assertThat;

import java.awt.Dimension;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.InputEvent;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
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
		public Icon bublina(final Kesoid kesoid, final java.awt.Dimension mapa, final Runnable poNacteni) {
			zaznam.add("bublina " + kesoid.getIdentifier());
			return null;
		}

		@Override
		public void otevri(final Kesoid kesoid) {
			zaznam.add("otevri " + kesoid.getIdentifier());
		}

		@Override
		public ZvyrazneniNaMape zvyrazneni(final Kesoid kesoid) {
			return new ZvyrazneniNaMape(List.of(MISTO), List.of());
		}

		@Override
		public boolean kolecko(final Kesoid kesoid, final int zuby) {
			zaznam.add("kolecko " + kesoid.getIdentifier() + " " + zuby);
			return true;
		}
	};

	private static Kes nalezena() {
		return kes(EKesVztah.FOUND, null);
	}

	private static Kes kes(final EKesVztah vztah, final String nalez) {
		final Kes k = new Kes();
		k.setIdentifier("GC1");
		k.setVztahx(vztah);
		k.setFoundTime(nalez);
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
		return slide(zoom, nalezena());
	}

	private JKesoidySlide slide(final int zoom, final Kes kes) {
		final KesBag bag = new KesBag(new Genom());
		bag.add(kes.getMainWpt());
		bag.done();
		final JKesoidySlide slide = new JKesoidySlide(false) {
			private static final long serialVersionUID = 1L;

			@Override
			void computeSklivec(final Wpt wpt) {}
		};
		slide.inject(poziceModel);
		slide.setSoord(new Coord(zoom, MISTO, new Dimension(800, 600), 0));
		slide.onEvent(new KeskyVyfiltrovanyEvent(bag, bag));
		slide.onEvent(new OdznakKesoiduEvent(odznak, null));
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

	/** Odznak má i vlastní keš se zapsaným nálezem (adoptovaná po nálezu); vlastní bez nálezu ne. */
	@Test
	public void odznakVlastniKeseSNalezem() {
		assertThat(slide(15, kes(EKesVztah.OWN, "2015-03-01")).odznakVBode(naOdznaku())).isNotNull();
		assertThat(slide(15, kes(EKesVztah.OWN, null)).odznakVBode(naOdznaku())).isNull();
	}

	@Test
	public void najetiAKlikNaOdznak() {
		final JKesoidySlide slide = slide(15);
		assertThat(slide.odznakVBode(naOdznaku())).isNotNull();
		slide.mouseMoved(mys(slide, MouseEvent.MOUSE_MOVED, naOdznaku()), null);
		assertThat(slide.getWptPodMysi().getKesoid().getIdentifier()).isEqualTo("GC1");
		assertThat(slide.jeBublinaVidet()).isTrue();
		slide.mouseClicked(mys(slide, MouseEvent.MOUSE_CLICKED, naOdznaku()), null);
		assertThat(zaznam).containsExactly("bublina GC1", "otevri GC1").inOrder();
		// Bublina pod otevřeným okénkem nezůstane, ani zvýraznění od najetí.
		assertThat(slide.jeBublinaVidet()).isFalse();
		assertThat(slide.zvyrazneni()[0]).isNull();
		// Nové najetí na odznak bublinu zase ukáže.
		slide.mouseMoved(mys(slide, MouseEvent.MOUSE_MOVED, naOdznaku()), null);
		assertThat(slide.jeBublinaVidet()).isTrue();
		assertThat(poziceModel.getPoziceq().isNoPosition()).isTrue();
	}

	/** Najetí na odznak zvýrazní, co odznak určí; zvýraznění zmizí s odjetím. Trvalé zvýraznění přijde událostí a s myší se nemění. */
	@Test
	public void zvyrazneniOdznakuATrvale() {
		final JKesoidySlide slide = slide(15);
		final ZvyrazneniNaMape trvale = new ZvyrazneniNaMape(List.of(), List.of(MISTO));
		slide.onEvent(new OdznakKesoiduEvent(odznak, trvale));
		assertThat(slide.zvyrazneni()).asList().containsExactly(null, trvale).inOrder();
		slide.mouseMoved(mys(slide, MouseEvent.MOUSE_MOVED, naOdznaku()), null);
		assertThat(slide.zvyrazneni()).asList().containsExactly(new ZvyrazneniNaMape(List.of(MISTO), List.of()), trvale).inOrder();
		slide.mouseMoved(mys(slide, MouseEvent.MOUSE_MOVED, new Point(10, 10)), null);
		assertThat(slide.zvyrazneni()).asList().containsExactly(null, trvale).inOrder();
		// Zvětšení ikon zruší výběr pod myší i se zvýrazněním odznaku.
		slide.mouseMoved(mys(slide, MouseEvent.MOUSE_MOVED, naOdznaku()), null);
		assertThat(slide.zvyrazneni()[0]).isNotNull();
		slide.onEvent(new cz.geokuk.plugins.kesoid.mvc.ZvetseniIkonEvent(cz.geokuk.plugins.kesoid.mvc.ZvetseniIkonEvent.VYCHOZI));
		assertThat(slide.zvyrazneni()).asList().containsExactly(null, trvale).inOrder();
		slide.onEvent(new OdznakKesoiduEvent(odznak, null));
		assertThat(slide.zvyrazneni()).asList().containsExactly(null, null);
	}

	/** Změna jen zvýraznění (listování okénkem) překreslí jen jeho obdélník; změna odznaku celou vrstvu. Zvýraznění roste se zvětšením ikon. */
	@Test
	public void zmenaZvyrazneniPrekresliJenObdelnik() {
		final List<Rectangle> prekresleno = new ArrayList<>();
		final int[] celych = new int[1];
		final JKesoidySlide slide = new JKesoidySlide(false) {
			private static final long serialVersionUID = 1L;

			@Override
			void computeSklivec(final Wpt wpt) {}

			@Override
			public void repaint() {
				celych[0]++;
			}

			@Override
			public void repaint(final Rectangle r) {
				prekresleno.add(r);
			}
		};
		slide.inject(poziceModel);
		slide.setSoord(new Coord(15, MISTO, new Dimension(800, 600), 0));
		slide.onEvent(new OdznakKesoiduEvent(odznak, null));
		celych[0] = 0;
		slide.onEvent(new OdznakKesoiduEvent(odznak, new ZvyrazneniNaMape(List.of(MISTO), List.of())));
		slide.onEvent(new OdznakKesoiduEvent(odznak, new ZvyrazneniNaMape(List.of(), List.of(MISTO))));
		assertThat(celych[0]).isEqualTo(0);
		assertThat(prekresleno).hasSize(2);
		assertThat(prekresleno.get(0).contains(STRED)).isTrue();
		// Počty na odznaku se změnily (stejný odznak i zvýraznění): celá vrstva.
		slide.onEvent(new OdznakKesoiduEvent(odznak, new ZvyrazneniNaMape(List.of(), List.of(MISTO))));
		assertThat(celych[0]).isEqualTo(1);
		final int strana = slide.stranaTrvalehoZvyrazneni();
		slide.onEvent(new cz.geokuk.plugins.kesoid.mvc.ZvetseniIkonEvent(2 * cz.geokuk.plugins.kesoid.mvc.ZvetseniIkonEvent.VYCHOZI));
		assertThat(slide.stranaTrvalehoZvyrazneni()).isGreaterThan(strana);
	}

	private static MouseWheelEvent kolecko(final JKesoidySlide slide, final Point p, final int modifikatory) {
		return new MouseWheelEvent(slide, MouseEvent.MOUSE_WHEEL, 0, modifikatory, p.x, p.y, 0, false, MouseWheelEvent.WHEEL_UNIT_SCROLL, 3, -1);
	}

	/** Ctrl+kolečko nad odznakem si vezme odznak a bublina se obnoví; bez Ctrl a mimo odznak kolečko zůstane mapě. */
	@Test
	public void ctrlKoleckoNadOdznakem() {
		final JKesoidySlide slide = slide(15);
		final MouseWheelEvent sCtrl = kolecko(slide, naOdznaku(), InputEvent.CTRL_DOWN_MASK);
		slide.mouseWheelMoved(sCtrl, null);
		assertThat(sCtrl.isConsumed()).isTrue();
		assertThat(zaznam).containsExactly("kolecko GC1 -1", "bublina GC1").inOrder();

		zaznam.clear();
		final MouseWheelEvent bezCtrl = kolecko(slide, naOdznaku(), 0);
		slide.mouseWheelMoved(bezCtrl, null);
		final MouseWheelEvent mimo = kolecko(slide, new Point(STRED.x - 40, STRED.y - 40), InputEvent.CTRL_DOWN_MASK);
		slide.mouseWheelMoved(mimo, null);
		assertThat(bezCtrl.isConsumed()).isFalse();
		assertThat(mimo.isConsumed()).isFalse();
		assertThat(zaznam).isEmpty();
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
