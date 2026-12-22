package cz.geokuk.core.program;

import static com.google.common.truth.Truth.assertThat;

import java.awt.*;
import java.util.List;

import org.junit.Test;

public class UvodniObrazekTest {

	private static final Rectangle HLAVNI = new Rectangle(0, 0, 1920, 1080);
	private static final Rectangle VLEVO = new Rectangle(-1280, 100, 1280, 800);
	private static final Dimension OBRAZEK = new Dimension(400, 400);

	@Test
	public void naHlavnimMonitoruSeNicNepredava() {
		assertThat(UvodniObrazek.hodnota(HLAVNI, HLAVNI)).isEmpty();
	}

	@Test
	public void obrazekJeUprostredMonitoruOkna() {
		final String stred = UvodniObrazek.hodnota(VLEVO, HLAVNI);
		assertThat(stred).isEqualTo("-640,500");
		assertThat(UvodniObrazek.umisteni(stred, List.of(HLAVNI, VLEVO), OBRAZEK)).isEqualTo(new Rectangle(-840, 300, 400, 400));
	}

	@Test
	public void odpojenyMonitorDaObrazekNaHlavni() {
		assertThat(UvodniObrazek.umisteni("-640,500", List.of(HLAVNI), OBRAZEK)).isEqualTo(new Rectangle(760, 340, 400, 400));
	}
}
