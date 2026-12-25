package cz.geokuk.core.coord;

import java.awt.*;
import java.awt.event.InputEvent;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

import org.junit.*;
import org.mockito.Mockito;

import cz.geokuk.core.coordinates.*;
import cz.geokuk.framework.MySlideListener;

/** Tažení myší se Shiftem vybere obdélník, na který se po puštění mapa přiblíží. */
public class JZoomovaciObdelnikTest {

	private final List<MouRect> zoomy = new ArrayList<>();
	private final Coord soord = new Coord(12, new Wgs(50.08, 14.42).toMou(), new Dimension(400, 300), 0);
	/** Vrstvy pod obdélníkem; dostanou každou událost myši. */
	private final MySlideListener podnim = Mockito.mock(MySlideListener.class);
	private final JZoomovaciObdelnik slide = new JZoomovaciObdelnik() {
		private static final long serialVersionUID = 1L;

		@Override
		protected MySlideListener chain() {
			return podnim;
		}
	};

	@Before
	public void setUp() {
		slide.inject(new VyrezModel() {
			@Override
			public void zoomTo(final MouRect mourect) {
				zoomy.add(mourect);
			}
		});
		slide.setSize(400, 300);
		slide.setSoord(soord);
	}

	private MouseEvent mys(final int id, final int x, final int y, final boolean shift) {
		return new MouseEvent(slide, id, 0, shift ? InputEvent.SHIFT_DOWN_MASK : 0, x, y, 1, false, MouseEvent.BUTTON1);
	}

	private void stiskni(final int x, final int y, final boolean shift) {
		slide.mousePressed(mys(MouseEvent.MOUSE_PRESSED, x, y, shift), null);
	}

	private void tahni(final int x, final int y, final boolean shift) {
		slide.mouseDragged(mys(MouseEvent.MOUSE_DRAGGED, x, y, shift), null);
	}

	private void pust(final int x, final int y, final boolean shift) {
		slide.mouseReleased(mys(MouseEvent.MOUSE_RELEASED, x, y, shift), null);
	}

	/** Na směru tažení nezáleží. */
	@Test
	public void obdelnikMeziStiskemAPustenim() {
		stiskni(50, 40, true);
		tahni(200, 140, true);
		pust(200, 140, true);
		stiskni(200, 140, true);
		tahni(50, 40, true);
		pust(50, 40, true);
		final MouRect cekany = soord.transform(new Rectangle(50, 40, 150, 100));
		Assert.assertEquals(List.of(cekany, cekany), zoomy);
		Mockito.verify(podnim, Mockito.times(2)).mousePressed(Mockito.any(), Mockito.any());
		Mockito.verify(podnim, Mockito.times(2)).mouseDragged(Mockito.any(), Mockito.any());
		Mockito.verify(podnim, Mockito.times(2)).mouseReleased(Mockito.any(), Mockito.any());
	}

	@Test
	public void bezShiftuANaKliknutiSeNezoomuje() {
		stiskni(50, 40, false);
		tahni(200, 140, false);
		pust(200, 140, false);
		stiskni(50, 40, true);
		pust(50, 40, true);
		Assert.assertEquals(List.of(), zoomy);
	}

	@Test
	public void pusteniShiftuVyberZrusi() {
		stiskni(50, 40, true);
		tahni(200, 140, true);
		tahni(210, 150, false);
		tahni(220, 160, true);
		pust(220, 160, true);
		Assert.assertEquals(List.of(), zoomy);
	}

	@Test
	public void obdelnikSeKresliJenPriTazeni() {
		Assert.assertFalse(jeNakresleno());
		stiskni(50, 40, true);
		tahni(200, 140, true);
		Assert.assertTrue(jeNakresleno());
		pust(200, 140, true);
		Assert.assertFalse(jeNakresleno());
	}

	private boolean jeNakresleno() {
		final BufferedImage obraz = new BufferedImage(400, 300, BufferedImage.TYPE_INT_ARGB);
		final Graphics2D g = obraz.createGraphics();
		slide.paintComponent(g);
		g.dispose();
		return obraz.getRGB(125, 90) != 0; // střed obdélníku
	}
}
