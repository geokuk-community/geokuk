package cz.geokuk.plugins.kesoid.mvc;

import static com.google.common.truth.Truth.assertThat;

import javax.swing.*;

import org.junit.Test;

import cz.geokuk.plugins.kesoid.importek.TypZdroje;

/** Podpanel pluginu je v popupu svého typu nad tabulkou zdrojů typu, jinde ne. */
public class PodpanelTypuTest {

	@Test
	public void podpanelJeNadZdrojiSvehoTypu() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			final JLabel obsah = new JLabel("podpanel");
			final JPrepinaceZdroju blok = new JPrepinaceZdroju();
			blok.getObsahDetailu(TypZdroje.FOTKY);
			blok.pridejPodpanel(new JPrepinaceZdroju.Podpanel() {
				@Override
				public TypZdroje typ() {
					return TypZdroje.FOTKY;
				}

				@Override
				public JComponent obsah() {
					return obsah;
				}
			});
			final JComponent detail = blok.getObsahDetailu(TypZdroje.FOTKY);
			assertThat(SwingUtilities.isDescendingFrom(obsah, detail)).isTrue();
			assertThat(SwingUtilities.isDescendingFrom(blok.getDetail(TypZdroje.FOTKY), detail)).isTrue();
			assertThat(obsah.getY()).isAtMost(blok.getDetail(TypZdroje.FOTKY).getY());
			assertThat(SwingUtilities.isDescendingFrom(obsah, blok.getObsahDetailu(TypZdroje.GPX))).isFalse();
		});
	}
}
