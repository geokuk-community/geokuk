package cz.geokuk.core.program;

import static com.google.common.truth.Truth.assertThat;

import java.io.File;
import java.util.List;

import org.junit.Test;

import cz.geokuk.plugins.kesoid.importek.ZdrojFotek;
import cz.geokuk.util.file.Filex;

/** Tabulka zdrojů fotek: nejvýš deset zdrojů, pořadí a úpravy v buňkách. */
public class JZdrojeFotekTest {

	private final JZdrojeFotek panel = new JZdrojeFotek();

	@Test
	public void pridaNejvysDesetZdrojuSVolnymId() {
		for (int i = 0; i < ZdrojFotek.NEJVIC; i++) {
			assertThat(panel.model.pridej(new File("s" + i).getAbsoluteFile())).isEqualTo(i);
		}
		assertThat(panel.model.pridej(new File("navic").getAbsoluteFile())).isEqualTo(-1);
		panel.model.odeber(2);
		assertThat(panel.model.pridej(new File("znovu").getAbsoluteFile())).isEqualTo(ZdrojFotek.NEJVIC - 1);
		assertThat(panel.getZdroje().get(ZdrojFotek.NEJVIC - 1).id()).isEqualTo("f3");
	}

	@Test
	public void posunAUpravaBunek() {
		final ZdrojFotek a = ZdrojFotek.novy("f1", "A", new Filex(new File("a").getAbsoluteFile(), false, true));
		final ZdrojFotek b = ZdrojFotek.novy("f2", "B", new Filex(new File("b").getAbsoluteFile(), false, true));
		panel.setZdroje(List.of(a, b));
		assertThat(panel.model.posun(1, -1)).isTrue();
		assertThat(panel.model.posun(0, -1)).isFalse();
		assertThat(panel.getZdroje().stream().map(ZdrojFotek::id).toList()).containsExactly("f2", "f1").inOrder();

		panel.model.setValueAt(Boolean.FALSE, 0, JZdrojeFotek.SL_ZAPNUTO);
		panel.tabulka.getSelectionModel().setSelectionInterval(0, 0);
		panel.jNazev.setText("Mobil");
		panel.jZahrnout.setText("PXL_*");
		panel.jVyloucit.setText("*.tmp.jpg");
		panel.jBarvy.get(3).doClick();
		final ZdrojFotek z = panel.getZdroje().get(0);
		assertThat(z.jeZapnuty()).isFalse();
		assertThat(z.koren()).isEqualTo(new File("b").getAbsoluteFile());
		assertThat(z.zahrnout()).isEqualTo("PXL_*");
		assertThat(z.vyloucit()).isEqualTo("*.tmp.jpg");
		assertThat(z.nazev()).isEqualTo("Mobil");
		assertThat(z.barva()).isEqualTo(ZdrojFotek.PALETA.get(3));
		assertThat(panel.model.getValueAt(0, JZdrojeFotek.SL_JMENA)).isEqualTo("jen PXL_*, kromě *.tmp.jpg");
		assertThat(panel.model.getValueAt(1, JZdrojeFotek.SL_JMENA)).isEqualTo("všechny");
		// Zdroj bez zvolené barvy má barvu podle pořadí a v paletě je stisknutá.
		assertThat(panel.model.getValueAt(1, JZdrojeFotek.SL_BARVA)).isEqualTo(ZdrojFotek.PALETA.get(1));
		panel.tabulka.getSelectionModel().setSelectionInterval(1, 1);
		assertThat(panel.jBarvy.get(1).isSelected()).isTrue();
		assertThat(panel.jNazev.getText()).isEqualTo("A");
	}
}
