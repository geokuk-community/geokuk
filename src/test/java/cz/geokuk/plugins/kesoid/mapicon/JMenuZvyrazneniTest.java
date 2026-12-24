package cz.geokuk.plugins.kesoid.mapicon;

import java.awt.Component;
import java.util.*;

import javax.swing.*;

import org.junit.*;

/** Nabídka Zvýraznění: vestavěné a vlastní předvolby, zvolená je zaškrtnutá. */
public class JMenuZvyrazneniTest {

	private static final Zvyrazneni MOJE = new Zvyrazneni("Moje", Zvyrazneni.OBTIZNOST.getPravidla());

	private final ModelZvyrazneni model = new ModelZvyrazneni();
	private final JMenuZvyrazneni menu = new JMenuZvyrazneni();

	@Before
	public void zapoj() {
		menu.inject(model);
	}

	@After
	public void uklid() throws Exception {
		model.uklid();
	}

	/** Položky po otevření nabídky, zvolená s hvězdičkou, oddělovač jako „-“. */
	private List<String> polozky() {
		menu.setSelected(true);
		menu.setSelected(false);
		final List<String> polozky = new ArrayList<>();
		for (final Component c : menu.getMenuComponents()) {
			polozky.add(c instanceof JMenuItem ? (((JMenuItem) c).isSelected() ? "*" : "") + ((JMenuItem) c).getText() : "-");
		}
		return polozky;
	}

	@Test
	public void vestavenePredvolby() {
		Assert.assertEquals(Arrays.asList("Bez zvýraznění", "*Terén 4,5 a 5", "Obtížnost 4,5 a 5", "-", "Upravit zvýraznění…"), polozky());
		Assert.assertEquals("další otevření položky nezdvojí", 5, polozky().size());
	}

	@Test
	public void vlastniPredvolbaJeZaOddelovacem() {
		model.setPredvolbyZvyrazneni(Collections.singletonList(MOJE));
		model.setZvyrazneni(MOJE);
		Assert.assertEquals(Arrays.asList("Bez zvýraznění", "Terén 4,5 a 5", "Obtížnost 4,5 a 5", "-", "*Moje", "-", "Upravit zvýraznění…"), polozky());
	}

	/** Zvýraznění použité z dialogu bez uložení není předvolba, ale v nabídce musí být vidět, co platí. */
	@Test
	public void neulozeneZvyrazneniJeVNabidce() {
		model.setPredvolbyZvyrazneni(Collections.singletonList(MOJE));
		model.setZvyrazneni(new Zvyrazneni(JZvyrazneniDialog.VLASTNI, Zvyrazneni.OBTIZNOST.getPravidla()));
		Assert.assertEquals(Arrays.asList("Moje", "*Vlastní"), polozky().subList(4, 6));
	}

	@Test
	public void klikZvyrazneniPrepne() {
		polozky();
		((JMenuItem) menu.getMenuComponent(2)).doClick();
		Assert.assertEquals(Zvyrazneni.OBTIZNOST, model.getZvyrazneni());
	}
}
