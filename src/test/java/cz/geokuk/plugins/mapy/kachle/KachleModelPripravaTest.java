package cz.geokuk.plugins.mapy.kachle;

import static org.junit.Assert.assertEquals;

import java.util.ArrayList;
import java.util.List;

import javax.swing.SwingUtilities;

import org.junit.Test;

import cz.geokuk.framework.EventManager;
import cz.geokuk.framework.Prefe;
import cz.geokuk.plugins.mapy.ZmenaMapNastalaEvent;
import cz.geokuk.plugins.mapy.kachle.data.EKaType;
import cz.geokuk.plugins.mapy.kachle.podklady.KachleZiskavac;

/** Offline mapa a téma se při startu nenačítají, dokud není zobrazené okno. */
public class KachleModelPripravaTest {

	private final List<Runnable> pripravy = new ArrayList<>();

	private KachleModel model() {
		final KachleModel model = new KachleModel();
		model.inject(new Prefe());
		model.inject(new EventManager());
		model.setPriprava(pripravy::add);
		model.inject(new KachleZiskavac());
		return model;
	}

	@Test
	public void pripravaPockaNaZobrazeneOkno() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			final KachleModel model = model();
			model.odlozPripravuDoStartu();
			model.onEvent(new ZmenaMapNastalaEvent(EKaType.OFFLINE_MF));
			assertEquals("před zobrazením okna", 0, pripravy.size());
			model.poStartu();
			assertEquals("po zobrazení okna", 1, pripravy.size());
		});
	}

	@Test
	public void poStartuSePripravujeHned() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			final KachleModel model = model();
			model.odlozPripravuDoStartu();
			model.poStartu();
			assertEquals("online podklad nic nepřipravuje", 0, pripravy.size());
			model.onEvent(new ZmenaMapNastalaEvent(EKaType.OFFLINE_MF));
			assertEquals(1, pripravy.size());
		});
	}
}
