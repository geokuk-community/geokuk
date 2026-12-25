package cz.geokuk.core.program;

import java.awt.Color;
import java.util.concurrent.atomic.AtomicInteger;

import javax.swing.*;
import javax.swing.plaf.metal.*;

import org.junit.*;

import cz.geokuk.core.lookandfeel.*;
import cz.geokuk.core.napoveda.Diagnostika;
import cz.geokuk.plugins.kesoid.detail.JCitelnyPopisek;

public class StitekVerzeTest {

	private boolean betaKanal;

	@Before
	public void setUp() {
		betaKanal = Diagnostika.betaKanal();
	}

	@After
	public void tearDown() {
		Diagnostika.setBetaKanal(betaKanal);
	}

	@Test
	public void poVypnutiBetaKanaluStitekBetuNeukazuje() {
		final JButton verze = new JButton();
		Diagnostika.setBetaKanal(true);
		Menu.nastavStitekVerze(verze);
		Assert.assertTrue(verze.getText(), verze.getText().endsWith("· beta kanál"));
		Assert.assertTrue(verze.isVisible());
		Diagnostika.setBetaKanal(false);
		Menu.nastavStitekVerze(verze);
		Assert.assertFalse(verze.getText(), verze.getText().contains("beta kanál"));
		Assert.assertEquals(FConst.VERSION.contains("-"), verze.isVisible());
	}

	/** Oranžová verze musí být v každém vzhledu čitelná na pozadí lišty menu, i po přepnutí za běhu. */
	@Test
	public void verzeJeCitelnaVKazdemVzhledu() throws Exception {
		final LookAndFeel puvodni = UIManager.getLookAndFeel();
		final MetalTheme puvodniTema = MetalLookAndFeel.getCurrentTheme();
		try {
			final JButton verze = new Menu.StitekVerze(null);
			for (final MetalTheme tema : new MetalTheme[] { new OceanTheme(), new DefaultMetalTheme(), new AquaTheme(), new CharcoalTheme(), new ContrastTheme(), new EmeraldTheme(), new RubyTheme() }) {
				MetalLookAndFeel.setCurrentTheme(tema);
				UIManager.setLookAndFeel(new MetalLookAndFeel());
				verze.updateUI();
				final Color pozadi = UIManager.getColor("MenuBar.background");
				Assert.assertEquals(tema.getName(), JCitelnyPopisek.citelna(verze.getForeground(), pozadi), verze.getForeground());
			}
		} finally {
			MetalLookAndFeel.setCurrentTheme(puvodniTema);
			UIManager.setLookAndFeel(puvodni);
		}
	}

	@Test
	public void zmenaBetaKanaluSeOhlasi() {
		final AtomicInteger zmen = new AtomicInteger();
		Diagnostika.poZmeneBetaKanalu(zmen::incrementAndGet);
		Diagnostika.setBetaKanal(true);
		Diagnostika.setBetaKanal(false);
		Assert.assertEquals(2, zmen.get());
	}
}
