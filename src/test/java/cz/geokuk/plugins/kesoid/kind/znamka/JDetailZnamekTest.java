package cz.geokuk.plugins.kesoid.kind.znamka;

import static com.google.common.truth.Truth.assertThat;

import java.util.List;

import javax.swing.SwingUtilities;

import org.junit.Test;

import cz.geokuk.plugins.kesoid.Wpt;

/** Detail pluginu známek přepíná kartu známky a kartu prodejního místa. */
public class JDetailZnamekTest {

	@Test
	public void prepinaKarty() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			final Znamka znamka = new Znamka();
			final Wpt wptZnamky = new Wpt();
			wptZnamky.setNazev("No. 1 Rozhledna Vymyšlená");
			znamka.addWpt(wptZnamky);
			final ProdejniMisto misto = new ProdejniMisto();
			misto.setZnamky(List.of(znamka));
			misto.spocitejZ(List.of(znamka));
			final Wpt wptMista = new Wpt();
			wptMista.setNazev("Chata pod rozhlednou");
			misto.addWpt(wptMista);

			final JDetailZnamek detail = new JDetailZnamek();
			detail.napln(wptZnamky);
			assertThat(detail.getJZnamka().isVisible()).isTrue();
			assertThat(detail.getJMisto().isVisible()).isFalse();
			detail.napln(wptMista);
			assertThat(detail.getJZnamka().isVisible()).isFalse();
			assertThat(detail.getJMisto().isVisible()).isTrue();
			detail.napln(wptZnamky);
			assertThat(detail.getJZnamka().isVisible()).isTrue();
			assertThat(detail.getJMisto().isVisible()).isFalse();
		});
	}
}
