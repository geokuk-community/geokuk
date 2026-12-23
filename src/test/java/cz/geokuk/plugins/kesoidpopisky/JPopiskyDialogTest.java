package cz.geokuk.plugins.kesoidpopisky;

import static org.junit.Assert.*;

import java.awt.*;
import java.util.ArrayList;
import java.util.List;

import javax.swing.*;

import org.junit.*;

import cz.geokuk.framework.MyPreferences;
import cz.geokuk.plugins.kesoid.Kepodr;
import cz.geokuk.plugins.kesoid.kind.KesoidPluginManager;
import cz.geokuk.plugins.kesoid.kind.simplewaypoint.SimpleWaypointPlugin;
import cz.geokuk.plugins.mapy.kachle.data.EKaType;

/** Okno Nastavení popisků: změny jdou hned do modelu, přepnutí podkladu mapy při otevřeném okně nastavení nemíchá. */
public class JPopiskyDialogTest {

	private final MyPreferences pref = MyPreferences.current().node("test-popisky-dialog");
	private final PopiskyModel model = new PopiskyModel() {
		@Override
		protected MyPreferences currPrefe() {
			return pref;
		}
	};
	private JPopiskyDialog dialog;

	@Before
	public void pred() throws Exception {
		Assume.assumeFalse("bez displeje", GraphicsEnvironment.isHeadless());
		model.inject(udalost -> {
			if (dialog != null && udalost instanceof PopiskyPreferencesChangeEvent) {
				dialog.onEvent((PopiskyPreferencesChangeEvent) udalost);
			}
		});
		model.initAfterInject();
		model.setPodkladMap(EKaType.OFFLINE_MF);
		SwingUtilities.invokeAndWait(() -> {
			dialog = new JPopiskyDialog(new KesoidPluginManager());
			dialog.inject(model);
			dialog.onEvent(new PopiskyPreferencesChangeEvent(model.getData()));
			dialog.initAfterEventReceiverRegistration();
		});
	}

	@After
	public void po() throws Exception {
		if (dialog != null) {
			SwingUtilities.invokeAndWait(dialog::dispose);
		}
		pref.removeNode();
	}

	private static <T> List<T> najdi(final Container kde, final Class<T> co) {
		final List<T> nalezene = new ArrayList<>();
		for (final Component c : kde.getComponents()) {
			if (co.isInstance(c)) {
				nalezene.add(co.cast(c));
			} else if (c instanceof Container) {
				nalezene.addAll(najdi((Container) c, co));
			}
		}
		return nalezene;
	}

	private VlastnostiPismaModel pismo() {
		return najdi(dialog.getContentPane(), JVlastnostiPisma.class).get(0).getVlastnostiPismaModel();
	}

	/** Pole vzoru stojí za popiskem svého druhu. */
	private JTextField pole(final Kepodr kepodr) {
		final String popisek = new KesoidPluginManager().getPopisekDefMap().get(kepodr).getLabel();
		final JLabel label = najdi(dialog.getContentPane(), JLabel.class).stream().filter(l -> popisek.equals(l.getText())).findFirst().get();
		return najdi(label.getParent(), JTextField.class).stream().filter(t -> t.getY() < label.getY() + label.getHeight() && t.getY() + t.getHeight() > label.getY()).findFirst().get();
	}

	@Test
	public void poleUkazujiVzoryModelu() throws Exception {
		SwingUtilities.invokeAndWait(() -> model.getData().getPatterns().asMap().forEach((kepodr, vzor) -> assertEquals(vzor, pole(kepodr).getText())));
	}

	@Test
	public void psaniVzoruSeHnedUlozi() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			pole(SimpleWaypointPlugin.SIMPLEWAYPOINT).setText("{wpt}!");
			final PopiskySettings ocekavane = new PopiskySettings();
			ocekavane.getPatterns().put(SimpleWaypointPlugin.SIMPLEWAYPOINT, "{wpt}!");
			assertEquals("změnil se jen jeden vzor", ocekavane, model.getData());
		});
	}

	@Test
	public void vlastnostiPismaSeHnedUlozi() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			final PopiskySettings ocekavane = jine();
			ocekavane.setPatterns(new PopiskyPatterns());
			pismo().setFont(ocekavane.getFont());
			pismo().setForeground(ocekavane.getForeground());
			pismo().setBackground(ocekavane.getBackground());
			pismo().setPosuX(ocekavane.getPosuX());
			pismo().setPosuY(ocekavane.getPosuY());
			assertEquals(ocekavane, model.getData());
		});
	}

	@Test
	public void prepnutiPodkladuNastaveniNesmicha() throws Exception {
		final PopiskySettings jine = jine();
		SwingUtilities.invokeAndWait(() -> {
			model.setData(jine);
			model.setPodkladMap(EKaType.OPEN_STREET);
			assertEquals("podklad bez uloženého nastavení má výchozí", new PopiskySettings(), model.getData());
			assertEquals("{nazev} ({wpt})", pole(SimpleWaypointPlugin.SIMPLEWAYPOINT).getText());
			assertEquals(0, pismo().getPosuX());
			model.setPodkladMap(EKaType.OFFLINE_MF);
			assertEquals(jine, model.getData());
			assertEquals("jiný {wpt}", pole(SimpleWaypointPlugin.SIMPLEWAYPOINT).getText());
			assertEquals(jine.getForeground(), pismo().getForeground());
		});
	}

	private static PopiskySettings jine() {
		final PopiskySettings s = new PopiskySettings();
		s.setFont(new Font(Font.SERIF, Font.BOLD, 20));
		s.setForeground(new Color(10, 20, 30));
		s.setBackground(new Color(50, 60, 70, 80));
		s.setPosuX(-7);
		s.setPosuY(9);
		s.getPatterns().put(SimpleWaypointPlugin.SIMPLEWAYPOINT, "jiný {wpt}");
		return s;
	}
}
