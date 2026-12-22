package cz.geokuk.plugins.kesoid;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;

import javax.swing.JMenu;
import javax.swing.JMenuItem;

import cz.geokuk.plugins.kesoid.Souvislosti.Souvisejici;
import cz.geokuk.plugins.kesoid.mapicon.IkonBag;

/**
 * Podmenu „Přejít na“ v nabídce pravého tlačítka nad kešoidem: související kešoidy, výběr vystředí mapu na kešoid. Jedna skupina má položky přímo pod zakázaným
 * nadpisem, víc skupin má každá své podmenu s počtem. Dlouhou skupinu zkrátí, celý seznam je v oddílu Souvisí detailu keše.
 */
public final class MenuSouvisejicich {

	static final String NAZEV = "Přejít na";
	/** Nejvýš tolik položek na skupinu. */
	static final int MAX_POLOZEK = 25;

	private MenuSouvisejicich() {}

	/**
	 * Podmenu se souvisejícími kešoidy, null bez souvislostí.
	 *
	 * @param ikony
	 *            ikony kešoidů, null bez ikon
	 * @param viditelny
	 *            zda kešoid prošel filtrem
	 * @param prechod
	 *            co udělat po výběru kešoidu
	 */
	public static JMenu vytvor(final Kesoid k, final Souvislosti s, final IkonBag ikony, final Predicate<Kesoid> viditelny, final Consumer<Kesoid> prechod) {
		final List<Souvisejici> skupiny = k == null || s == null ? List.of() : s.souvisejici(k);
		if (skupiny.isEmpty()) {
			return null;
		}
		final JMenu menu = new JMenu(NAZEV);
		if (skupiny.size() == 1) {
			final Souvisejici g = skupiny.get(0);
			final JMenuItem nadpis = new JMenuItem(nadpis(g));
			nadpis.setEnabled(false);
			menu.add(nadpis);
			pridejPolozky(menu, g, ikony, viditelny, prechod);
		} else {
			for (final Souvisejici g : skupiny) {
				final JMenu podmenu = new JMenu(nadpis(g));
				pridejPolozky(podmenu, g, ikony, viditelny, prechod);
				menu.add(podmenu);
			}
		}
		return menu;
	}

	private static String nadpis(final Souvisejici g) {
		return g.nadpis() + " (" + g.souvislosti().size() + ")";
	}

	private static void pridejPolozky(final JMenu menu, final Souvisejici g, final IkonBag ikony, final Predicate<Kesoid> viditelny, final Consumer<Kesoid> prechod) {
		// Pořadí má seřazený typ u druhého konce, stejně jako řazení v Souvislosti.
		final boolean sPoradim = g.typ().serazena() && !g.prvniKonec();
		final List<Souvislost> souvislosti = g.souvislosti();
		for (int i = 0; i < Math.min(MAX_POLOZEK, souvislosti.size()); i++) {
			final Souvislost sv = souvislosti.get(i);
			final Kesoid p = g.prvniKonec() ? sv.druhy() : sv.prvni();
			final JMenuItem polozka = new JMenuItem(FormatKesoidu.souvisejici(p, sPoradim ? sv.poradi() : null, FormatKesoidu.popisStavu(p), viditelny.test(p)));
			if (ikony != null && p.getMainWpt() != null) {
				polozka.setIcon(ikony.seekIkon(p.getMainWpt().getGenotyp()));
			}
			polozka.addActionListener(e -> prechod.accept(p));
			menu.add(polozka);
		}
		if (souvislosti.size() > MAX_POLOZEK) {
			final JMenuItem dalsi = new JMenuItem("… a dalších " + (souvislosti.size() - MAX_POLOZEK) + " (seznam je v detailu)");
			dalsi.setEnabled(false);
			menu.add(dalsi);
		}
	}
}
