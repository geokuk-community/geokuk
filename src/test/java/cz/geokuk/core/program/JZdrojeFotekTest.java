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
		panel.model.setValueAt("PXL_*", 0, JZdrojeFotek.SL_ZAHRNOUT);
		panel.model.setValueAt("*.tmp.jpg", 0, JZdrojeFotek.SL_VYLOUCIT);
		panel.model.setValueAt("Mobil", 0, JZdrojeFotek.SL_NAZEV);
		final ZdrojFotek z = panel.getZdroje().get(0);
		assertThat(z.jeZapnuty()).isFalse();
		assertThat(z.koren()).isEqualTo(new File("b").getAbsoluteFile());
		assertThat(z.zahrnout()).isEqualTo("PXL_*");
		assertThat(z.vyloucit()).isEqualTo("*.tmp.jpg");
		assertThat(z.nazev()).isEqualTo("Mobil");
	}
}
