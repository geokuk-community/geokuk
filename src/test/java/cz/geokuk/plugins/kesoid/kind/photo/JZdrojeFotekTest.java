package cz.geokuk.plugins.kesoid.kind.photo;

import static com.google.common.truth.Truth.assertThat;
import static org.mockito.Mockito.mock;

import java.io.File;
import java.util.List;
import java.util.Set;

import javax.swing.SwingUtilities;

import org.junit.*;

import cz.geokuk.core.program.FPref;
import cz.geokuk.core.program.ZalozkaUmisteniSouboru;
import cz.geokuk.framework.*;
import cz.geokuk.plugins.kesoid.VzhledZdroje;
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

	/** Neplatná cesta zdroje (ručně upravené nastavení) se ohlásí jako chyba, i když má zdroj vynechané složky. */
	@Test
	public void neplatnaCestaJeChyba() throws Exception {
		final File neplatna = new File("a\0b").getAbsoluteFile();
		final ZdrojFotek koren = new ZdrojFotek("f1", "A", new Filex(neplatna, false, false), null, "", "", List.of(new File(neplatna, "x")), true, null);
		final File platna = new File("c").getAbsoluteFile();
		final ZdrojFotek vynechana = new ZdrojFotek("f2", "B", new Filex(platna, false, false), null, "", "", List.of(new File(platna, "x\0y")), true, null);

		assertThat(JZdrojeFotek.chyby(List.of(koren, vynechana))).containsExactly("Zdroj fotek „A“: cesta ke složce nebo k vynechané složce není platná. Opravte ji.",
				"Zdroj fotek „B“: cesta ke složce nebo k vynechané složce není platná. Opravte ji.");
	}

	/** Zúžené přípony jsou ve sloupci Jména souborů vidět, výchozí ne. */
	@Test
	public void zuzenePriponyJsouVTabulce() {
		final Filex slozka = new Filex(new File("a").getAbsoluteFile(), false, true);
		panel.setZdroje(List.of(new ZdrojFotek("f1", "Jpeg", slozka, Set.of("jpeg"), "", "", List.of(), true, null),
				new ZdrojFotek("f2", "Mobil", slozka, Set.of("heic"), "PXL_*", "*.tmp.heic", List.of(), true, null), ZdrojFotek.novy("f3", "Vše", slozka)));

		assertThat(panel.model.getValueAt(0, JZdrojeFotek.SL_JMENA)).isEqualTo("přípony jpeg");
		assertThat(panel.model.getValueAt(1, JZdrojeFotek.SL_JMENA)).isEqualTo("přípony heic, jen PXL_*, kromě *.tmp.heic");
		assertThat(panel.model.getValueAt(2, JZdrojeFotek.SL_JMENA)).isEqualTo("všechny");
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

	/** Maska s mezerou, ze které vznikne maska bez fotek, vede před uložením k upozornění; masky oddělené mezerou schválně ne. */
	@Test
	public void maskaSMezerouBezFotekVaruje() {
		final Filex slozka = new Filex(new File("a").getAbsoluteFile(), false, true);
		final ZdrojFotek whatsapp = new ZdrojFotek("f1", "WhatsApp", slozka, null, "WhatsApp Image*", "", List.of(), true, null);
		final ZdrojFotek fotak = new ZdrojFotek("f2", "Foťák", slozka, null, "IMG_* DSC*", "Screenshot 2026*", List.of(), true, null);
		final ZdrojFotek jmena = new ZdrojFotek("f3", "Jména", slozka, null, "a.jpg b.HEIC", "", List.of(), true, null);
		final ZdrojFotek bezMezery = new ZdrojFotek("f4", "Bez mezery", slozka, null, "WhatsApp", "", List.of(), true, null);
		final KesoidUmisteniSouboru u = new KesoidUmisteniSouboru();
		u.setZdrojeFotek(List.of(whatsapp, fotak, jmena, bezMezery));

		assertThat(panel.upozorneni(u)).containsExactly(
				"Zdroj fotek „WhatsApp“, Jen soubory „WhatsApp Image*“: mezera odděluje masky, maska „WhatsApp“ nevyhoví žádné fotce."
						+ " Mezeru ve jménu souboru nahraďte otazníkem: WhatsApp?Image*.",
				"Zdroj fotek „Foťák“, Kromě souborů „Screenshot 2026*“: mezera odděluje masky, maska „Screenshot“ nevyhoví žádné fotce."
						+ " Mezeru ve jménu souboru nahraďte otazníkem: Screenshot?2026*.");
		assertThat(ZdrojFotek.zdrojFotky(List.of(whatsapp), new File(slozka.getFile(), "WhatsApp Image 2026.jpg"))).isNull();
		assertThat(new ZdrojFotek("f6", "", slozka, null, "WhatsApp?Image*", "", List.of(), true, null).prijimaJmeno("WhatsApp Image 2026.jpg")).isTrue();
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

	@Test
	public void zalozkaZPluginuUkazePanelFotekKNalezuAPredaHoModelu() throws Exception {
		MyPreferences.current().node(FPref.FOTKY_K_NALEZU_node).removeNode();
		try {
			final PhotoPlugin plugin = new PhotoPlugin();
			final FotkyKNalezuModel model = (FotkyKNalezuModel) plugin.singletony().stream().filter(FotkyKNalezuModel.class::isInstance).findFirst().orElseThrow();
			model.inject(new Prefe());
			model.inject(mock(EventFirer.class));
			final ZalozkaUmisteniSouboru.Tvurce<?> tvurce = (ZalozkaUmisteniSouboru.Tvurce<?>) plugin.singletony().stream()
					.filter(ZalozkaUmisteniSouboru.Tvurce.class::isInstance).findFirst().orElseThrow();
			final JZdrojeFotek zalozka = (JZdrojeFotek) tvurce.vytvor();
			assertThat(SwingUtilities.isDescendingFrom(zalozka.jFotkyKNalezu, zalozka.obsah())).isTrue();

			SwingUtilities.invokeAndWait(() -> {
				model.setNastaveni(new NastaveniFotekKNalezu(false, 2));
				zalozka.nastav(new KesoidUmisteniSouboru());
				assertThat(zalozka.jFotkyKNalezu.hodnota()).isEqualTo(new NastaveniFotekKNalezu(false, 2));

				zalozka.jFotkyKNalezu.nastav(new NastaveniFotekKNalezu(true, 8));
				zalozka.zapis(new KesoidUmisteniSouboru());
				assertThat(model.getNastaveni()).isEqualTo(new NastaveniFotekKNalezu(true, 8));
			});
		} finally {
			MyPreferences.current().node(FPref.FOTKY_K_NALEZU_node).removeNode();
		}
	}
}
