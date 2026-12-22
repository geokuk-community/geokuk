package cz.geokuk.plugins.kesoid;

import static com.google.common.truth.Truth.assertThat;

import java.util.ArrayList;
import java.util.List;

import javax.swing.JMenu;
import javax.swing.JMenuItem;

import org.junit.Test;

import cz.geokuk.plugins.kesoid.kind.znamka.ProdejniMisto;
import cz.geokuk.plugins.kesoid.kind.znamka.Znamka;

/** Podmenu „Přejít na“: skupiny, strop položek, skryté filtrem a přechod. Bez zobrazení okna. */
public class MenuSouvisejicichTest {

	private final Znamka z1 = SouvislostiProTesty.znamka("TZ301", "No. 301 Rozhledna", 1, 50, 15);
	private final Znamka z2 = SouvislostiProTesty.znamka("TZ302", "No. 302 Hrad", 0, 50.1, 15.1);
	private final ProdejniMisto m = SouvislostiProTesty.misto("TZP31", "Chata", 50.2, 15.2);
	private final List<Kesoid> prechody = new ArrayList<>();

	@Test
	public void bezSouvislostiNic() {
		assertThat(MenuSouvisejicich.vytvor(z1, Souvislosti.ZADNE, null, k -> true, prechody::add)).isNull();
		assertThat(MenuSouvisejicich.vytvor(null, Souvislosti.ZADNE, null, k -> true, prechody::add)).isNull();
	}

	@Test
	public void jednaSkupinaPrimoSNadpisem() {
		final Souvislosti s = Souvislosti.z(List.of(SouvislostiProTesty.prodej(m, z1), SouvislostiProTesty.prodej(m, z2)));
		final JMenu menu = MenuSouvisejicich.vytvor(m, s, null, k -> k != z2, prechody::add);
		assertThat(menu.getText()).isEqualTo(MenuSouvisejicich.NAZEV);
		assertThat(menu.getItemCount()).isEqualTo(3);
		assertThat(menu.getItem(0).getText()).isEqualTo("Prodává (2)");
		assertThat(menu.getItem(0).isEnabled()).isFalse();
		assertThat(menu.getItem(1).getText()).isEqualTo("<html>TZ301 No. 301 Rozhledna – Mám");
		assertThat(menu.getItem(2).getText()).endsWith(FormatKesoidu.PRIPONA_SKRYTEHO + "</font>");
		menu.getItem(2).doClick(0);
		assertThat(prechody).containsExactly(z2);
	}

	@Test
	public void viceSkupinPodmenuSPocty() {
		final ProdejniMisto m2 = SouvislostiProTesty.misto("TZP32", "Kiosek", 50.3, 15.3);
		final Znamka z3 = SouvislostiProTesty.znamka("TZ303", "No. 303 Mlýn", 0, 50.3, 15.3);
		// Seřazený typ: zastávky z2 a z3 ohlašují dobrodružství z1 (druhý konec), pořadí opačné než názvy.
		final Souvislosti s = Souvislosti.z(List.of(SouvislostiProTesty.prodej(m, z1), SouvislostiProTesty.prodej(m2, z1),
				new Souvislost(SouvislostiProTesty.SERAZENY, z2, z1, 2), new Souvislost(SouvislostiProTesty.SERAZENY, z3, z1, 1)));
		final JMenu menu = MenuSouvisejicich.vytvor(z1, s, null, k -> true, prechody::add);
		final List<String> nadpisy = new ArrayList<>();
		for (int i = 0; i < menu.getItemCount(); i++) {
			assertThat(menu.getItem(i)).isInstanceOf(JMenu.class);
			nadpisy.add(menu.getItem(i).getText());
		}
		assertThat(nadpisy).containsExactly("Prodává se v (2)", "Zastávky (2)");
		final JMenu prodava = (JMenu) menu.getItem(nadpisy.indexOf("Prodává se v (2)"));
		assertThat(prodava.getItemCount()).isEqualTo(2);
		prodava.getItem(1).doClick(0);
		assertThat(prechody).containsExactly(m2);
		final JMenu zastavky = (JMenu) menu.getItem(nadpisy.indexOf("Zastávky (2)"));
		assertThat(zastavky.getItem(0).getText()).startsWith("<html>1. TZ303");
		assertThat(zastavky.getItem(1).getText()).startsWith("<html>2. TZ302");
		// Od zastávky dobrodružství bez pořadí.
		final JMenu odZastavky = MenuSouvisejicich.vytvor(z2, s, null, k -> true, prechody::add);
		assertThat(odZastavky.getItem(0).getText()).isEqualTo("Dobrodružství (1)");
		assertThat(odZastavky.getItem(1).getText()).isEqualTo("<html>TZ301 No. 301 Rozhledna – Mám");
	}

	@Test
	public void nadStropemZkraceni() {
		final List<Souvislost> mnoho = new ArrayList<>();
		for (int i = 0; i < 30; i++) {
			mnoho.add(SouvislostiProTesty.prodej(m, SouvislostiProTesty.znamka("TZ" + (400 + i), "No. " + (400 + i), 0, 50, 15)));
		}
		final JMenu menu = MenuSouvisejicich.vytvor(m, Souvislosti.z(mnoho), null, k -> true, prechody::add);
		assertThat(menu.getItemCount()).isEqualTo(1 + MenuSouvisejicich.MAX_POLOZEK + 1);
		final JMenuItem posledni = menu.getItem(menu.getItemCount() - 1);
		assertThat(posledni.getText()).isEqualTo("… a dalších 5 (seznam je v detailu)");
		assertThat(posledni.isEnabled()).isFalse();
	}
}
