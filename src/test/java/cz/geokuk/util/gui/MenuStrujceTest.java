package cz.geokuk.util.gui;

import static org.junit.Assert.*;

import java.awt.event.ActionEvent;

import javax.swing.*;

import org.junit.*;

import cz.geokuk.framework.ToggleAction0;

/** Položky menu: obyčejná, zaškrtávací a skupina, ze které platí jedna. */
public class MenuStrujceTest {

	private static class Prepinac extends ToggleAction0 {
		private static final long serialVersionUID = 1L;
		private int zmen;

		Prepinac(final String nazev) {
			super(nazev);
		}

		@Override
		protected void onSlectedChange(final boolean nastaveno) {
			zmen++;
		}
	}

	private static class Menu extends MenuStrujce {
		Menu() {
			super(new JMenuBar(), null);
		}

		@Override
		protected void makeMenu() {
			menu("Mapy", "Volba mapy");
		}
	}

	private final Menu menu = new Menu();

	@Before
	public void setUp() {
		menu.makeMenu();
	}

	@After
	public void uklid() {
		MenuSelectionManager.defaultManager().clearSelectedPath();
	}

	@Test
	public void menuJeVListe() {
		assertEquals(1, menu.getMenuBar().getMenuCount());
		assertEquals("Mapy", menu.getMenuBar().getMenu(0).getText());
		assertEquals("Volba mapy", menu.getMenuBar().getMenu(0).getToolTipText());
	}

	@Test
	public void obycejnaPolozkaSpustiAkci() {
		final int[] spusteno = new int[1];
		menu.item(new AbstractAction("Najít") {
			private static final long serialVersionUID = 1L;

			@Override
			public void actionPerformed(final ActionEvent e) {
				spusteno[0]++;
			}
		});
		menu.separator();
		assertEquals(2, menu.menu.getItemCount());
		assertNull("oddělovač", menu.menu.getItem(1));
		assertEquals("Najít", menu.menu.getItem(0).getText());
		menu.menu.getItem(0).doClick(0);
		assertEquals(1, spusteno[0]);
	}

	@Test
	public void prepinaciAkceJeZaskrtavaciPolozka() {
		final Prepinac akce = new Prepinac("Popisky");
		akce.setSelected(true);
		menu.item(akce);
		final JMenuItem polozka = menu.menu.getItem(0);
		assertTrue(polozka instanceof JCheckBoxMenuItem);
		assertTrue(polozka.isSelected());
		polozka.doClick(0);
		assertFalse(akce.isSelected());
		assertEquals(1, akce.zmen);
	}

	@Test
	public void zeSkupinyPlatiJedna() {
		final Prepinac turisticka = new Prepinac("Turistická");
		final Prepinac letecka = new Prepinac("Letecká");
		final ButtonGroup skupina = new ButtonGroup();
		turisticka.setSelected(true);
		menu.item(turisticka, skupina);
		menu.item(letecka, skupina);
		assertTrue(menu.menu.getItem(1) instanceof JRadioButtonMenuItem);
		menu.menu.getItem(1).doClick(0);
		assertTrue(letecka.isSelected());
		assertFalse(turisticka.isSelected());
		assertFalse(menu.menu.getItem(0).isSelected());
	}

	@Test
	public void vOtevrenemMenuSePisePismeno() {
		assertFalse(MenuStrujce.pisePismeno());
		MenuSelectionManager.defaultManager().setSelectedPath(new MenuElement[] { menu.getMenuBar() });
		assertTrue(MenuStrujce.pisePismeno());
	}
}
