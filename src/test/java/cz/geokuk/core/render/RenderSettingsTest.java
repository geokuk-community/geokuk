package cz.geokuk.core.render;

import static org.junit.Assert.*;

import java.util.*;
import java.util.function.Consumer;

import org.junit.After;
import org.junit.Test;

import cz.geokuk.core.render.RenderSettings.Patterned;
import cz.geokuk.framework.MyPreferences;

/** Nastavení exportu: každá volba se pozná jako změna, přežije uložení a kopie je nezávislá. */
public class RenderSettingsTest {

	private final MyPreferences pref = MyPreferences.current().node("test-render-settings");

	@After
	public void uklid() throws Exception {
		pref.removeNode();
	}

	private static Patterned vzor(final String cilovy, final String predbezny, final String text) {
		final Patterned p = new Patterned();
		p.setPatternNumberCilovy(cilovy);
		p.setPatternNumberPredbezny(predbezny);
		p.setText(text);
		return p;
	}

	private static RenderSettings vychozi() {
		final RenderSettings s = new RenderSettings();
		s.setPureFileName(vzor("1", "2", "soubor"));
		s.setKmzFolder(vzor("3", "4", "složka"));
		s.setKmzFolderDescription("popis");
		return s;
	}

	/** Každá změna je jiná volba dialogu exportu. */
	private static Map<String, Consumer<RenderSettings>> zmeny() {
		final Map<String, Consumer<RenderSettings>> z = new LinkedHashMap<>();
		z.put("měřítko mapy", s -> s.setRenderedMoumer(15));
		z.put("typ obrázku", s -> s.setImageType(EImageType.jpg));
		z.put("co exportovat", s -> s.setWhatRender(EWhatRender.TISK));
		z.put("jméno souboru", s -> s.setPureFileName(vzor("1", "2", "jiný")));
		z.put("bez jména souboru", s -> s.setPureFileName(null));
		z.put("složka KMZ", s -> s.setKmzFolder(vzor("3", "9", "složka")));
		z.put("bez složky KMZ", s -> s.setKmzFolder(null));
		z.put("popis složky", s -> s.setKmzFolderDescription("jiný"));
		z.put("bez popisu složky", s -> s.setKmzFolderDescription(null));
		z.put("šířka dlaždice", s -> s.setKmzMaxDlazdiceX(801));
		z.put("výška dlaždice", s -> s.setKmzMaxDlazdiceY(801));
		z.put("pořadí v KMZ", s -> s.setKmzDrawOrder(7));
		z.put("kalibrační body", s -> s.setKalibrBodu(4));
		z.put("srovnat do severu", s -> s.setSrovnatDoSeveru(false));
		z.put("papírové měřítko", s -> s.setPapiroveMeritko(25000));
		z.put("kalibrační značky", s -> s.setKalibracniZnackyProTisk(true));
		return z;
	}

	/** Model shodné nastavení zahodí, nepoznaná změna by se neprojevila ani neuložila. */
	@Test
	public void kazdaVolbaJeZmena() {
		assertEquals(vychozi(), vychozi());
		assertEquals(vychozi().hashCode(), vychozi().hashCode());
		zmeny().forEach((nazev, zmena) -> {
			final RenderSettings jine = vychozi();
			zmena.accept(jine);
			assertNotEquals(nazev, vychozi(), jine);
			assertNotEquals(nazev, jine, vychozi());
			final RenderSettings stejne = vychozi();
			zmena.accept(stejne);
			assertEquals(nazev, jine, stejne);
			assertEquals(nazev, jine.hashCode(), stejne.hashCode());
		});
		assertNotEquals(vychozi(), null);
		assertNotEquals(vychozi(), "text");
	}

	@Test
	public void vzorSePoznaPodleVsechCasti() {
		final Patterned p = vzor("1", "2", "a");
		assertEquals(p, vzor("1", "2", "a"));
		assertEquals(p.hashCode(), vzor("1", "2", "a").hashCode());
		for (final Patterned jiny : new Patterned[] { vzor("9", "2", "a"), vzor("1", "9", "a"), vzor("1", "2", "b"), vzor(null, "2", "a"), vzor("1", null, "a"), vzor("1", "2", null) }) {
			assertNotEquals(p, jiny);
			assertNotEquals(jiny, p);
		}
		assertEquals(vzor(null, null, null), vzor(null, null, null));
	}

	@Test
	public void kopieJeNezavisla() {
		final RenderSettings puvodni = vychozi();
		final RenderSettings kopie = puvodni.copy();
		assertEquals(puvodni, kopie);
		kopie.getPureFileName().setText("přepsaný");
		kopie.getKmzFolder().setText("přepsaná");
		kopie.setKalibrBodu(9);
		assertEquals(vychozi(), puvodni);
	}

	@Test
	public void volbyPrezijiUlozeni() {
		zmeny().forEach((nazev, zmena) -> {
			if (nazev.startsWith("bez ")) {
				return;
			}
			final RenderSettings s = vychozi();
			zmena.accept(s);
			pref.putStructure("render", s);
			final RenderSettings nactene = pref.getStructure("render", new RenderSettings());
			assertEquals(nazev, s, nactene);
		});
	}
}
