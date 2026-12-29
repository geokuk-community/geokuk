package cz.geokuk.core.program;

import java.util.List;

import javax.swing.JComponent;

/**
 * Záložka okna Umístění souborů, kterou dodá modul. Okno nezná její obsah: předá jí umístění souborů k zobrazení, k zápisu a k prověření.
 *
 * @param <U>
 *            umístění souborů, které záložka upravuje
 */
public interface ZalozkaUmisteniSouboru<U> {

	/** Vytvoří každému oknu Umístění souborů vlastní záložku; modul ho registruje jako singleton. */
	interface Tvurce<U> {
		ZalozkaUmisteniSouboru<U> vytvor();
	}

	Class<U> typUmisteni();

	String nazev();

	String popis();

	/** Obsah záložky; okno ho dá do posouvatelné plochy. */
	JComponent obsah();

	/** Na EDT: zobrazí uložené umístění. */
	void nastav(U umisteni);

	/** Na EDT: zapíše hodnoty z okna do umístění, které se bude ukládat. */
	void zapis(U umisteni);

	/** Mimo EDT: chyby, kvůli kterým nejde uložit. Smí sahat na disk. */
	List<String> chyby(U umisteni) throws JPrehledSouboru.YNejdeTo;

	/** Na EDT: upozornění, na která se okno před uložením zeptá; uložit jde i přes ně. Nesahá na disk. */
	default List<String> upozorneni(final U umisteni) {
		return List.of();
	}
}
