package cz.geokuk.plugins.cesty.akce.soubor;

import java.io.File;

import javax.swing.JFileChooser;
import javax.swing.filechooser.FileFilter;
import javax.swing.plaf.basic.BasicFileChooserUI;

/** Společné nastavení dialogů souborů cest. */
final class DialogCest {

	private DialogCest() {}

	/** Přidá filtr a vybere ho; samotné přidání nechá vybrané všechny soubory. */
	static void vyberFiltr(final JFileChooser fc, final FileFilter filtr) {
		fc.addChoosableFileFilter(filtr);
		fc.setFileFilter(filtr);
	}

	/** Otevření a import: složka naposledy otevřeného souboru a prázdný název, ne výchozí soubor, který nemusí existovat. */
	static void prazdnyNazevVeSlozce(final JFileChooser fc, final File slozka) {
		fc.setSelectedFile(null);
		fc.setCurrentDirectory(slozka);
		if (fc.getUI() instanceof final BasicFileChooserUI ui) {
			ui.setFileName("");
		}
	}
}
