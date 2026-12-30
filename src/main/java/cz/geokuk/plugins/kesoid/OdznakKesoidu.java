package cz.geokuk.plugins.kesoid;

import java.awt.Dimension;

import javax.swing.Icon;

/** Odznak s počtem u ikony kešoidu na mapě, který dodává jiný modul (odznak fotek). Volá se z vlákna Swingu. */
public interface OdznakKesoidu {

	/** Počet na odznaku; 0 = kešoid odznak nemá. Volá se při každém kreslení, musí být rychlý. */
	int pocet(Kesoid kesoid);

	/** Text bubliny při najetí na odznak. */
	String popis(Kesoid kesoid);

	/**
	 * Obrázek do bubliny při najetí na odznak.
	 *
	 * @param mapa
	 *            velikost mapy, bublina se do ní má vejít
	 * @param poNacteni
	 *            zavolá se na vlákně Swingu, až se obrázek změní
	 * @return null = zatím jen text
	 */
	Icon bublina(Kesoid kesoid, Dimension mapa, Runnable poNacteni);

	/**
	 * Ctrl+kolečko nad odznakem.
	 *
	 * @param zuby
	 *            otočení kolečka, záporné od uživatele
	 * @return true, když kolečko odznak použil a mapa se nemá zoomovat
	 */
	default boolean kolecko(final Kesoid kesoid, final int zuby) {
		return false;
	}

	/** Co se má na mapě zvýraznit při najetí na odznak; null = nic. */
	default ZvyrazneniNaMape zvyrazneni(final Kesoid kesoid) {
		return null;
	}

	/** Klik na odznak. */
	void otevri(Kesoid kesoid);
}
