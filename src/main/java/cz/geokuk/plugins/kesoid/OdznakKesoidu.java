package cz.geokuk.plugins.kesoid;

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
	 * @param poNacteni
	 *            zavolá se na vlákně Swingu, až se obrázek změní
	 * @return null = zatím jen text
	 */
	Icon bublina(Kesoid kesoid, Runnable poNacteni);

	/** Klik na odznak. */
	void otevri(Kesoid kesoid);
}
