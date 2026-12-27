package cz.geokuk.plugins.kesoid.detail;

import static com.google.common.truth.Truth.assertThat;
import static cz.geokuk.plugins.kesoid.detail.JSouvisiTest.naEdt;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

import java.util.List;
import java.util.Map;

import javax.swing.JLabel;

import org.junit.Test;

import cz.geokuk.core.coordinates.Wgs;
import cz.geokuk.core.program.Akce;
import cz.geokuk.plugins.kesoid.KesBag;
import cz.geokuk.plugins.kesoid.SouvislostiProTesty;
import cz.geokuk.plugins.kesoid.Wpt;
import cz.geokuk.plugins.kesoid.kind.KesoidPluginManager;
import cz.geokuk.plugins.kesoid.kind.znamka.JDetailZnamek;
import cz.geokuk.plugins.kesoid.kind.znamka.Znamka;
import cz.geokuk.plugins.kesoid.mvc.KeskyVyfiltrovanyEvent;
import cz.geokuk.plugins.refbody.RefbodyModel;

/** Panel jiného modulu na konci karty detailu: je v kartě a naplní se waypointem, který karta ukazuje. */
public class JKesoidDetailContainerPanelTest {

	private final SouvislostiProTesty t = new SouvislostiProTesty();

	@Test
	public void zobrazenyWaypointNaplniPanel() throws Exception {
		naEdt(() -> {
			final RefbodyModel refbody = mock(RefbodyModel.class);
			when(refbody.getHc()).thenReturn(new Wgs(49.8, 15.5));
			final KesoidPluginManager pluginy = mock(KesoidPluginManager.class);
			when(pluginy.createKesoidDetails()).thenReturn(Map.of(SouvislostiProTesty.PLUGIN, new JDetailZnamek()));
			final JKesoidDetailContainer karta = new JKesoidDetailContainer();
			karta.inject(new Akce());
			karta.inject(refbody);
			karta.inject(pluginy);
			karta.initAfterInject();
			final Znamka prvni = SouvislostiProTesty.znamka("TZ001", "První", 0, 49.7, 17.0);
			final Znamka druha = SouvislostiProTesty.znamka("TZ002", "Druhá", 0, 49.6, 17.1);
			final KesBag bag = t.bag(List.of(prvni, druha), List.of());
			karta.onEvent(new KeskyVyfiltrovanyEvent(bag, bag));

			final PanelDetailuKese panel = mock(PanelDetailuKese.class);
			final JLabel komponenta = new JLabel();
			when(panel.komponenta()).thenReturn(komponenta);
			karta.onEvent(new PanelDetailuEvent(panel));
			verify(panel, never()).napln(any(Wpt.class), anyInt());
			assertThat(komponenta.getParent()).isNotNull();

			karta.ukaz(prvni.getMainWpt());
			verify(panel).napln(eq(prvni.getMainWpt()), anyInt());
			karta.ukaz(druha.getMainWpt());
			verify(panel).napln(eq(druha.getMainWpt()), anyInt());

			karta.onEvent(new PanelDetailuEvent(null));
			assertThat(komponenta.getParent()).isNull();

			// Panel registrovaný, když už karta waypoint ukazuje, se naplní hned.
			final PanelDetailuKese pozdni = mock(PanelDetailuKese.class);
			when(pozdni.komponenta()).thenReturn(new JLabel());
			karta.onEvent(new PanelDetailuEvent(pozdni));
			verify(pozdni).napln(eq(druha.getMainWpt()), anyInt());
		});
	}
}
