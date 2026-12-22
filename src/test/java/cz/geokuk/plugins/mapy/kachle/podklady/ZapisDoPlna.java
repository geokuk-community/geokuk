package cz.geokuk.plugins.mapy.kachle.podklady;

import java.awt.Image;
import java.io.File;
import java.io.FileDescriptor;
import java.io.FileOutputStream;
import java.io.PrintStream;
import java.util.ArrayList;
import java.util.List;

import cz.geokuk.plugins.mapy.kachle.podklady.KachleManager.ItemToSave;
import cz.geokuk.util.file.Filex;

/**
 * Program, kterému uprostřed zápisu do cache dojde místo: běží ve vlastní JVM s omezenou velikostí souboru. Ukládá dávky, dokud se zápis daří, pak
 * dlaždice přečte a vypíše, kolik jich je jiných, než se uložily.
 */
public final class ZapisDoPlna {

	static final int DAVKA = 20;

	public static void main(final String[] args) throws Exception {
		final KachleCacheFolderHolder holder = new KachleCacheFolderHolder();
		holder.setKachleCacheDir(new Filex(new File(args[0]), false, true));
		final KachleDBManager manager = new TichyKachleDBManager(holder);
		int davek = 0;
		while (davek < 100 && manager.save(davka(davek))) {
			davek++;
		}
		int spatnych = 0;
		for (int i = 0; i < (davek + 1) * DAVKA; i++) {
			final Image img = manager.load(KachleCacheOdolnostTest.online(i));
			if (img != null && !KachleCacheOdolnostTest.je(img, i)) {
				spatnych++;
			}
		}
		System.setOut(new PrintStream(new FileOutputStream(FileDescriptor.out), true, "UTF-8"));
		System.out.println(davek < 100 ? "zápis selhal, špatných dlaždic " + spatnych : "zápis neselhal");
		System.exit(0);
	}

	static List<ItemToSave> davka(final int cislo) throws Exception {
		final List<ItemToSave> davka = new ArrayList<>();
		for (int i = cislo * DAVKA; i < (cislo + 1) * DAVKA; i++) {
			davka.add(new ItemToSave(KachleCacheOdolnostTest.online(i), KachleCacheOdolnostTest.png(i)));
		}
		return davka;
	}

	private ZapisDoPlna() {}
}
