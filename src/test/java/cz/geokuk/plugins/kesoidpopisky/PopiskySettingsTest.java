package cz.geokuk.plugins.kesoidpopisky;

import static org.junit.Assert.*;

import java.awt.Color;
import java.awt.Font;
import java.util.*;
import java.util.function.Consumer;

import org.junit.After;
import org.junit.Test;

import cz.geokuk.framework.MyPreferences;
import cz.geokuk.plugins.kesoid.Kepodr;

/** Nastavení popisků se drží zvlášť pro každý podklad a ukládá se do nastavení programu. */
public class PopiskySettingsTest {

	private final MyPreferences koren = MyPreferences.current().node("test-popisky-settings");

	@After
	public void uklid() throws Exception {
		koren.removeNode();
	}

	private static List<Consumer<PopiskySettings>> zmeny() {
		return Arrays.asList(
				s -> s.setFont(new Font(Font.SERIF, Font.BOLD | Font.ITALIC, 17)),
				s -> s.setForeground(new Color(10, 20, 30)),
				s -> s.setBackground(new Color(255, 255, 255, 71)),
				s -> s.setPosuX(-4),
				s -> s.setPosuY(9),
				s -> s.getPatterns().setKesPattern("{wpt}{br}příliš \"žluťoučký\" & <kůň>"));
	}

	@Test
	public void kazdaZmenaJePoznat() {
		final PopiskySettings vychozi = new PopiskySettings();
		assertEquals(vychozi, new PopiskySettings());
		assertEquals(vychozi.hashCode(), new PopiskySettings().hashCode());
		for (final Consumer<PopiskySettings> zmena : zmeny()) {
			final PopiskySettings s = new PopiskySettings();
			zmena.accept(s);
			assertNotEquals(vychozi, s);
			assertNotEquals(s, vychozi);
		}
		assertNotEquals(vychozi, null);
	}

	/** Úprava kopie v dialogu nesmí změnit platné nastavení. */
	@Test
	public void kopieJeNezavisla() {
		for (final Consumer<PopiskySettings> zmena : zmeny()) {
			final PopiskySettings puvodni = new PopiskySettings();
			final PopiskySettings kopie = puvodni.copy();
			assertEquals(puvodni, kopie);
			zmena.accept(kopie);
			assertEquals(new PopiskySettings(), puvodni);
		}
	}

	@Test
	public void ulozeniZachovaVse() {
		final PopiskySettings s = new PopiskySettings();
		zmeny().forEach(zmena -> zmena.accept(s));
		koren.putStructure("popisky", s);
		assertEquals(s, koren.getStructure("popisky", new PopiskySettings()));
	}

	@Test
	public void bezUlozenehoNastaveniPlatiVychozi() {
		assertEquals(new PopiskySettings(), koren.getStructure("popisky", new PopiskySettings()));
	}

	/** Vzor zapsaný v dialogu u jednoho druhu kešoidu nesmí přepsat vzor jiného a musí se uložit. */
	@Test
	public void vzorSeZapiseJenKeSvemuDruhu() {
		final Map<Kepodr, String> vychozi = new PopiskyPatterns().asMap();
		for (final Kepodr kepodr : vychozi.keySet()) {
			final PopiskySettings s = new PopiskySettings();
			s.getPatterns().put(kepodr, "vlastní");
			final Map<Kepodr, String> ocekavane = new HashMap<>(vychozi);
			ocekavane.put(kepodr, "vlastní");
			assertEquals(ocekavane, s.getPatterns().asMap());
			koren.putStructure("popisky", s);
			assertEquals(ocekavane, koren.getStructure("popisky", new PopiskySettings()).getPatterns().asMap());
		}
	}
}
