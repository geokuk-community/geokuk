package cz.geokuk.plugins.kesoid.mvc;

import static com.google.common.truth.Truth.assertThat;

import java.awt.Component;
import java.awt.Container;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import javax.swing.*;

import org.junit.Test;

import cz.geokuk.plugins.kesoid.PodpanelOddilu;
import cz.geokuk.plugins.kesoid.importek.OddilZdroju;
import cz.geokuk.plugins.kesoid.importek.TypZdroje;

/** Zástupný symbol nezvoleného oddílu v bloku Zdroje a podpanel oddílu nad zdroji typu. */
public class ZastupnySymbolTest {

	private final List<String> volani = new ArrayList<>();
	private final JLabel obsahPodpanelu = new JLabel("podpanel");
	private final PodpanelOddilu podpanel = new PodpanelOddilu() {
		@Override
		public OddilZdroju oddil() {
			return new OddilZdroju("Fotky", TypZdroje.FOTKY, "Fotky s polohou na mapě.", "Fotky");
		}

		@Override
		public JComponent obsah() {
			return obsahPodpanelu;
		}

		@Override
		public void otevriNastaveni() {
			volani.add("nastaveni");
		}

		@Override
		public void neukazovat() {
			volani.add("neukazovat");
		}
	};

	@Test
	public void symbolJeVidetJenUNezvolenehoOddilu() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			final JPrepinaceZdroju blok = new JPrepinaceZdroju();
			blok.setZastupne(Set.of(TypZdroje.FOTKY));
			blok.pridejPodpanel(podpanel);
			assertThat(blok.getZastupnySymbol(TypZdroje.FOTKY).isVisible()).isTrue();
			assertThat(blok.getZastupnySymbol(TypZdroje.FOTKY).getText()).isEqualTo("Fotky");
			blok.setZastupne(Set.of());
			assertThat(blok.getZastupnySymbol(TypZdroje.FOTKY).isVisible()).isFalse();
			assertThat(blok.getZastupnySymbol(TypZdroje.GPX)).isNull();
		});
	}

	@Test
	public void nabidkaZapneNeboSymbolSkryje() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			final JPrepinaceZdroju blok = new JPrepinaceZdroju();
			blok.pridejPodpanel(podpanel);
			final JComponent nabidka = blok.getNabidka(TypZdroje.FOTKY);
			assertThat(texty(nabidka)).contains("Soubor › Umístění souborů › Fotky");
			tlacitko(nabidka, "Zapnout…").doClick();
			tlacitko(nabidka, "Neukazovat").doClick();
			assertThat(volani).containsExactly("nastaveni", "neukazovat").inOrder();
		});
	}

	@Test
	public void podpanelJeNadZdrojiTypu() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			final JPrepinaceZdroju blok = new JPrepinaceZdroju();
			blok.pridejPodpanel(podpanel);
			final JComponent detail = blok.getObsahDetailu(TypZdroje.FOTKY);
			assertThat(SwingUtilities.isDescendingFrom(obsahPodpanelu, detail)).isTrue();
			assertThat(SwingUtilities.isDescendingFrom(blok.getDetail(TypZdroje.FOTKY), detail)).isTrue();
			assertThat(SwingUtilities.isDescendingFrom(obsahPodpanelu, blok.getObsahDetailu(TypZdroje.GPX))).isFalse();
		});
	}

	private static String texty(final Container c) {
		final StringBuilder sb = new StringBuilder();
		for (final Component k : c.getComponents()) {
			if (k instanceof JLabel l) {
				sb.append(l.getText());
			} else if (k instanceof Container ck) {
				sb.append(texty(ck));
			}
		}
		return sb.toString();
	}

	private static AbstractButton tlacitko(final Container c, final String text) {
		for (final Component k : c.getComponents()) {
			if (k instanceof AbstractButton b && text.equals(b.getText())) {
				return b;
			}
			if (k instanceof Container ck) {
				final AbstractButton b = tlacitko(ck, text);
				if (b != null) {
					return b;
				}
			}
		}
		return null;
	}
}
