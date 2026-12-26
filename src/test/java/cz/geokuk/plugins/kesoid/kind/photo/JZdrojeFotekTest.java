package cz.geokuk.plugins.kesoid.kind.photo;

import static com.google.common.truth.Truth.assertThat;

import java.io.File;
import java.util.List;

import org.junit.Test;

import cz.geokuk.plugins.kesoid.VzhledZdroje;
import cz.geokuk.plugins.kesoid.importek.ZapnutiOddilu;
import cz.geokuk.plugins.kesoid.importek.ZdrojFotek;
import cz.geokuk.plugins.kesoid.mvc.KesoidUmisteniSouboru;
import cz.geokuk.util.file.Filex;

/** Tabulka zdrojů fotek: nejvýš deset zdrojů, pořadí, úpravy v podrobnostech a vzhled. */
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
		assertThat(panel.jBarvy2.get(0).isEnabled()).isFalse();
		panel.jVzory.get(VzhledZdroje.Vzor.SVISLE.ordinal()).doClick();
		assertThat(panel.jBarvy2.get(0).isEnabled()).isTrue();
		assertThat(panel.jBarvy2.get(5).isSelected()).isTrue();
		panel.jBarvy2.get(4).doClick();
		final ZdrojFotek z = panel.getZdroje().get(0);
		assertThat(z.jeZapnuty()).isFalse();
		assertThat(z.koren()).isEqualTo(new File("b").getAbsoluteFile());
		assertThat(z.zahrnout()).isEqualTo("PXL_*");
		assertThat(z.vyloucit()).isEqualTo("*.tmp.jpg");
		assertThat(z.nazev()).isEqualTo("Mobil");
		assertThat(z.vzhled()).isEqualTo(new VzhledZdroje(VzhledZdroje.HNEDA, VzhledZdroje.RUZOVA, VzhledZdroje.Vzor.SVISLE));
		assertThat(panel.model.getValueAt(0, JZdrojeFotek.SL_JMENA)).isEqualTo("jen PXL_*, kromě *.tmp.jpg");
		assertThat(panel.model.getValueAt(1, JZdrojeFotek.SL_JMENA)).isEqualTo("všechny");
		// Zdroj bez zvoleného vzhledu má vzhled podle pořadí a jeho barva a vzor jsou stisknuté.
		assertThat(panel.model.getValueAt(1, JZdrojeFotek.SL_BARVA)).isEqualTo(VzhledZdroje.PALETA.get(1));
		panel.tabulka.getSelectionModel().setSelectionInterval(1, 1);
		assertThat(panel.jBarvy.get(1).isSelected()).isTrue();
		assertThat(panel.jVzory.get(VzhledZdroje.Vzor.PLNY.ordinal()).isSelected()).isTrue();
		assertThat(panel.jBarvy2.get(1).isEnabled()).isFalse();
		assertThat(panel.jNazev.getText()).isEqualTo("A");
	}

	@Test
	public void vlajkaZPaletyAZpetNaPlnouBarvu() {
		final ZdrojFotek a = ZdrojFotek.novy("f1", "A", new Filex(new File("a").getAbsoluteFile(), false, true));
		panel.setZdroje(List.of(a, a.sId("f2"), a.sId("f3"), a.sId("f4"), a.sId("f5"), a.sId("f6"), a.sId("f7")));
		panel.tabulka.getSelectionModel().setSelectionInterval(6, 6);
		assertThat(panel.model.getValueAt(6, JZdrojeFotek.SL_BARVA)).isEqualTo(new VzhledZdroje(VzhledZdroje.ORANZOVA, VzhledZdroje.CERNA, VzhledZdroje.Vzor.UHLOPRICKA));
		assertThat(panel.jVzory.get(VzhledZdroje.Vzor.UHLOPRICKA.ordinal()).isSelected()).isTrue();
		assertThat(panel.jBarvy2.get(5).isSelected()).isTrue();
		panel.jVzory.get(VzhledZdroje.Vzor.PLNY.ordinal()).doClick();
		assertThat(panel.getZdroje().get(6).vzhled()).isEqualTo(VzhledZdroje.plny(VzhledZdroje.ORANZOVA));
		assertThat(panel.jBarvy2.get(5).isEnabled()).isFalse();
	}

	@Test
	public void zalozkaZapiseZdrojeDoUmisteni() {
		final cz.geokuk.plugins.kesoid.mvc.KesoidUmisteniSouboru u = new cz.geokuk.plugins.kesoid.mvc.KesoidUmisteniSouboru();
		final ZdrojFotek a = ZdrojFotek.novy("f1", "A", new Filex(new File("a").getAbsoluteFile(), false, true));
		u.setZdrojeFotek(List.of(a));
		panel.nastav(u);
		panel.jNazev.setText("B");
		final cz.geokuk.plugins.kesoid.mvc.KesoidUmisteniSouboru ulozit = new cz.geokuk.plugins.kesoid.mvc.KesoidUmisteniSouboru();
		panel.zapis(ulozit);
		assertThat(ulozit.getZdrojeFotek()).containsExactly(a.sNazvem("B"));
		assertThat(panel.nazev()).isEqualTo("Fotky");
	}

	/** Zapnutí Fotek jde v záložce zvolit vždy; zapnutý nebo přidaný zdroj zapne i Fotky. */
	@Test
	public void zapnutiFotekVZalozce() {
		final KesoidUmisteniSouboru u = new KesoidUmisteniSouboru();
		u.setZdrojeFotek(List.of(ZdrojFotek.novy("f1", "", new Filex(new File("a").getAbsoluteFile(), false, false))));
		u.setZapnutiFotek(ZapnutiOddilu.SKRYTO);
		panel.nastav(u);
		assertThat(panel.getZapnuti()).isEqualTo(ZapnutiOddilu.SKRYTO);

		panel.jZapnuti.get(ZapnutiOddilu.NEZVOLENO.ordinal()).doClick();
		panel.zapis(u);
		assertThat(u.getZapnutiFotek()).isEqualTo(ZapnutiOddilu.NEZVOLENO);

		panel.model.setValueAt(Boolean.TRUE, 0, JZdrojeFotek.SL_ZAPNUTO);
		assertThat(panel.getZapnuti()).isEqualTo(ZapnutiOddilu.ZAPNUTO);

		panel.setZapnuti(ZapnutiOddilu.SKRYTO);
		panel.model.pridej(new File("b").getAbsoluteFile());
		assertThat(panel.getZapnuti()).isEqualTo(ZapnutiOddilu.ZAPNUTO);
		panel.zapis(u);
		assertThat(u.getZapnutiFotek()).isEqualTo(ZapnutiOddilu.ZAPNUTO);
	}
}
