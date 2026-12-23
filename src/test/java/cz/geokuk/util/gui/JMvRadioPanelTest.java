package cz.geokuk.util.gui;

import static org.junit.Assert.*;

import java.util.*;

import javax.swing.*;

import org.junit.*;

/** Výběr jedné z možností přepínači, třeba typ obrázku v okně rendrování. */
public class JMvRadioPanelTest {

	private final SelectionModel<String> model = new SelectionModel<>();
	private final JMvRadioPanel<String> panel = new JMvRadioPanel<>("Typ obrázku");
	private final List<String> zmeny = new ArrayList<>();

	@Before
	public void setUp() {
		model.add("bmp", "BMP – bez komprese");
		model.add("jpg", "JPG – pro fotky");
		model.add(null, "Žádný");
		panel.setSelectionModel(model);
		model.addListener(udalost -> {
			assertSame(model, udalost.getModel());
			zmeny.add(udalost.getSelected());
		});
	}

	private JRadioButton prepinac(final int index) {
		return (JRadioButton) panel.getComponent(index);
	}

	private String vybrane() {
		final StringBuilder sb = new StringBuilder();
		for (int i = 0; i < panel.getComponentCount(); i++) {
			sb.append(prepinac(i).isSelected() ? '1' : '0');
		}
		return sb.toString();
	}

	@Test
	public void prepinaceMajiTextyMoznostiANicNeniVybrano() {
		assertSame(model, panel.getSelectionModel());
		assertEquals(3, panel.getComponentCount());
		assertEquals("BMP – bez komprese", prepinac(0).getText());
		assertEquals("JPG – pro fotky", prepinac(1).getText());
		assertEquals("000", vybrane());
		assertTrue(zmeny.isEmpty());
	}

	@Test
	public void hodnotaZModeluPrepnePrepinac() {
		model.setSelected("jpg");
		assertEquals("010", vybrane());
		model.setSelected(null);
		assertEquals("001", vybrane());
		assertEquals(Arrays.asList("jpg", null), zmeny);
	}

	@Test
	public void klikOznamiZmenuJednou() {
		prepinac(1).doClick(0);
		prepinac(1).doClick(0);
		prepinac(0).doClick(0);
		assertEquals("100", vybrane());
		assertEquals(Arrays.asList("jpg", "bmp"), zmeny);
	}

	@Test
	public void neznamaHodnotaVybereJenPrvniMoznost() {
		model.setSelected("jpg");
		model.setSelected("tiff");
		assertEquals("100", vybrane());
		assertEquals(Arrays.asList("jpg", "bmp"), zmeny);
	}

	@Test
	public void stejnaHodnotaZmenuNeoznami() {
		model.setSelected("jpg");
		model.setSelected("jpg");
		assertEquals(Collections.singletonList("jpg"), zmeny);
	}

	@Test
	public void prazdnyModelNicNevybere() {
		final SelectionModel<String> prazdny = new SelectionModel<>();
		prazdny.addListener(udalost -> fail("není co vybrat"));
		prazdny.setSelected("jpg");
	}
}
