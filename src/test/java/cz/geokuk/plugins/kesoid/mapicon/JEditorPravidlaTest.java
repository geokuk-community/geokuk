package cz.geokuk.plugins.kesoid.mapicon;

import java.awt.Color;
import java.awt.Component;
import java.util.*;

import javax.swing.*;

import org.junit.Assert;
import org.junit.Test;

import cz.geokuk.plugins.kesoid.genetika.Alela;
import cz.geokuk.plugins.kesoid.genetika.Genom;

/** Editor jednoho pravidla zvýraznění: co se v něm vybere, to pravidlo obsahuje. */
public class JEditorPravidlaTest {

	private final Genom genom = new Genom();

	/** Výběr hodnoty podle popisu vlastnosti, bez dvojtečky. */
	static Map<String, JComboBox<?>> vybery(final JEditorPravidla editor) {
		final Map<String, JComboBox<?>> vybery = new LinkedHashMap<>();
		for (final Component c : editor.getComponents()) {
			if (c instanceof JLabel && ((JLabel) c).getLabelFor() instanceof JComboBox) {
				vybery.put(((JLabel) c).getText().replace(":", ""), (JComboBox<?>) ((JLabel) c).getLabelFor());
			}
		}
		return vybery;
	}

	@Test
	public void novePravidloJeZluteAProVsechny() {
		Assert.assertEquals(new Zvyrazneni.Pravidlo(Color.YELLOW), new JEditorPravidla(genom, null).getPravidlo());
	}

	@Test
	public void upravaBezZmenyPravidloZachova() {
		for (final Zvyrazneni zvyrazneni : Zvyrazneni.VESTAVENA) {
			for (final Zvyrazneni.Pravidlo pravidlo : zvyrazneni.getPravidla()) {
				Assert.assertEquals(pravidlo, new JEditorPravidla(genom, pravidlo).getPravidlo());
			}
		}
	}

	@Test
	public void vybranaHodnotaSePridaALibovolnaOdebere() {
		final JEditorPravidla editor = new JEditorPravidla(genom, new Zvyrazneni.Pravidlo(Color.RED, genom.ALELA_gc.qualName(), genom.ALELA_ter50.qualName()));
		final Map<String, JComboBox<?>> vybery = vybery(editor);
		Assert.assertEquals(genom.ALELA_ter50, vybery.get("Terén").getSelectedItem());
		vybery.get("Terén").setSelectedItem(JEditorPravidla.LIBOVOLNE);
		vybery.get("Obtížnost").setSelectedItem(genom.ALELA_dif15);
		Assert.assertEquals(new Zvyrazneni.Pravidlo(Color.RED, genom.ALELA_gc.qualName(), genom.ALELA_dif15.qualName()), editor.getPravidlo());
	}

	/** Myš a vybranost se mění pohybem myši, pravidlo na ně nedává smysl; gen bez názvu si zakládají sady ikon. */
	@Test
	public void nabizejiSeJenVlastnostiSeSmyslem() {
		genom.gen("pomucka").alela("neco");
		final Set<String> vlastnosti = vybery(new JEditorPravidla(genom, null)).keySet();
		Assert.assertTrue(vlastnosti.toString(), vlastnosti.containsAll(Arrays.asList("Terén", "Obtížnost", genom.GEN_druhKesoidu.getDisplayName(), genom.GEN_stav.getDisplayName())));
		for (final String vynechana : new String[] { "pomucka", genom.GEN_postavenikMysi.getDisplayName(), genom.GEN_Vybranost.getDisplayName() }) {
			Assert.assertFalse(vynechana, vlastnosti.contains(vynechana));
		}
	}

	@Test
	public void hodnotaSeUkazujeCesky() {
		final JComboBox<?> teren = vybery(new JEditorPravidla(genom, null)).get("Terén");
		Assert.assertEquals("4,5", text(teren, genom.ALELA_ter45));
		Assert.assertEquals(JEditorPravidla.LIBOVOLNE, text(teren, JEditorPravidla.LIBOVOLNE));
	}

	@SuppressWarnings("unchecked")
	private static String text(final JComboBox<?> vyber, final Object hodnota) {
		Assert.assertTrue(hodnota instanceof Alela || hodnota instanceof String);
		return ((JLabel) ((ListCellRenderer<Object>) vyber.getRenderer()).getListCellRendererComponent(new JList<>(), hodnota, 0, false, false)).getText();
	}
}
