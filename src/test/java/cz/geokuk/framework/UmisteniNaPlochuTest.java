package cz.geokuk.framework;

import static org.junit.Assert.*;

import java.awt.Rectangle;
import java.util.List;

import org.junit.Test;

/** Uložené umístění okna se posune a zmenší na monitor, kterého se nejvíc dotýká. Bez displeje. */
public class UmisteniNaPlochuTest {

	private static final Rectangle LEVY = new Rectangle(0, 0, 1920, 1040);
	private static final Rectangle PRAVY = new Rectangle(1920, 0, 1280, 984);

	@Test
	public void celeNaPloseZustane() {
		assertEquals(new Rectangle(100, 50, 1100, 800), JMyDialog0.naPlochu(new Rectangle(100, 50, 1100, 800), List.of(LEVY, PRAVY)));
	}

	@Test
	public void presahujiciSePosuneNaMonitorSVetsiCasti() {
		assertEquals(new Rectangle(1920, 100, 1100, 800), JMyDialog0.naPlochu(new Rectangle(1800, 100, 1100, 800), List.of(LEVY, PRAVY)));
		assertEquals("větší než plocha se zmenší", new Rectangle(1920, 0, 1280, 984), JMyDialog0.naPlochu(new Rectangle(2000, 0, 1600, 1200), List.of(LEVY, PRAVY)));
	}

	@Test
	public void zOdpojenehoMonitoruNebaMaleNic() {
		assertNull(JMyDialog0.naPlochu(new Rectangle(2200, 100, 1100, 800), List.of(LEVY)));
		assertNull(JMyDialog0.naPlochu(new Rectangle(100, 100, 150, 800), List.of(LEVY)));
	}
}
