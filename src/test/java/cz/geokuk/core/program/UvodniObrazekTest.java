package cz.geokuk.core.program;

import static com.google.common.truth.Truth.assertThat;

import java.awt.*;
import java.util.List;

import javax.swing.SwingUtilities;

import org.junit.Assume;
import org.junit.Test;

import cz.geokuk.framework.Dlg;
import cz.geokuk.framework.MyPreferences;
import cz.geokuk.framework.Prefe;
import cz.geokuk.start.Start;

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

	@Test
	public void vadnaPolohaDaObrazekNaHlavni() {
		for (final String vadna : new String[] { "", "640", "a,b", "99999999999,1" }) {
			assertThat(UvodniObrazek.umisteni(vadna, List.of(HLAVNI, VLEVO), OBRAZEK)).isEqualTo(new Rectangle(760, 340, 400, 400));
		}
	}

	/** Bez zápisu monitoru při uložení polohy okna by obrázek zůstal vždy na hlavním monitoru. */
	@Test
	public void hlavniOknoZapiseMonitor() throws Exception {
		Assume.assumeFalse("bez displeje", GraphicsEnvironment.isHeadless());
		final MyPreferences nastaveni = MyPreferences.current().node(FPref.VSEOBECNE_node);
		SwingUtilities.invokeAndWait(() -> {
			final JMainFrame okno = new JMainFrame();
			try {
				final OknoModel model = new OknoModel();
				model.inject(new Prefe());
				okno.inject(model);
				okno.setSize(300, 200);
				okno.setVisible(true);
				UvodniObrazek.ulozeno = null;
				nastaveni.put(Start.UVOD_KLIC, "-640,500");
				okno.ulozeStav();
				assertThat(nastaveni.get(Start.UVOD_KLIC, null)).isEqualTo(
						UvodniObrazek.hodnota(okno.getGraphicsConfiguration().getBounds(), GraphicsEnvironment.getLocalGraphicsEnvironment().getDefaultScreenDevice().getDefaultConfiguration().getBounds()));
			} finally {
				okno.dispose();
				Dlg.natavMainFrameProMaleDialogy(null);
				nastaveni.remove(Start.UVOD_KLIC);
				UvodniObrazek.ulozeno = null;
			}
		});
	}
}
