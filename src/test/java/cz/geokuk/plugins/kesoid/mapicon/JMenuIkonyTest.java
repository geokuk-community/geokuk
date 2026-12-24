package cz.geokuk.plugins.kesoid.mapicon;

import static org.mockito.Mockito.*;

import java.util.*;

import javax.swing.*;

import org.junit.*;

import cz.geokuk.framework.*;
import cz.geokuk.plugins.kesoid.genetika.Genom;
import cz.geokuk.plugins.kesoid.mvc.IkonyNactenyEvent;
import cz.geokuk.plugins.kesoid.mvc.KesoidModel;

/** Nabídka Ikony: sady jsou před pevnými položkami a po novém načtení ikon se nahradí. */
public class JMenuIkonyTest {

	private static final ASada JINA = Atom.valueOf(ASada.class, "Jiná");

	private final KesoidModel model = mock(KesoidModel.class);
	private final JMenuIkony menu = new JMenuIkony();

	@Before
	public void zapoj() {
		menu.inject(new Factory() {
			@Override
			public <T> T init(final T obj) {
				((SwitchSadaAction) obj).inject(model);
				return obj;
			}

			@Override
			public <T> T initNow(final T obj) {
				return init(obj);
			}
		});
		menu.add(new JMenuItem("Pevná položka"));
	}

	private void nacteno(final ASada aktualni, final ASada... sady) {
		final Map<ASada, Icon> ikony = new LinkedHashMap<>();
		for (final ASada sada : sady) {
			ikony.put(sada, null);
		}
		final IkonBag bag = new IkonBag(new Genom());
		bag.setJmenaAIkonySad(ikony);
		menu.onEvent(new IkonyNactenyEvent(bag, aktualni));
	}

	private List<String> polozky() {
		final List<String> polozky = new ArrayList<>();
		for (int i = 0; i < menu.getItemCount(); i++) {
			polozky.add((menu.getItem(i).isSelected() ? "*" : "") + menu.getItem(i).getText());
		}
		return polozky;
	}

	@Test
	public void sadySeNahradiAPevnaPolozkaZustane() {
		nacteno(JINA, JINA, ASada.STANDARD);
		Assert.assertEquals(Arrays.asList("*Jiná", "Standard", "Pevná položka"), polozky());
		nacteno(ASada.STANDARD, ASada.STANDARD);
		Assert.assertEquals(Arrays.asList("*Standard", "Pevná položka"), polozky());
		verify(model, never()).setJmenoAktualniSadyIkon(any());
	}

	@Test
	public void klikSaduPrepne() {
		nacteno(ASada.STANDARD, JINA, ASada.STANDARD);
		menu.getItem(0).doClick();
		verify(model).setJmenoAktualniSadyIkon(JINA);
		Assert.assertEquals("vybraná je jen jedna", Arrays.asList("*Jiná", "Standard", "Pevná položka"), polozky());
	}
}
