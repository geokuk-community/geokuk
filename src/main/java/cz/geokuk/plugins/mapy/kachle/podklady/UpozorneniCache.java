package cz.geokuk.plugins.mapy.kachle.podklady;

import java.awt.GraphicsEnvironment;
import java.util.concurrent.atomic.AtomicBoolean;

import javax.swing.SwingUtilities;

import cz.geokuk.framework.Dlg;

/** Upozornění uživateli na potíže s cache dlaždic. Sdílejí ho správci všech souborů cache, aby se každé ukázalo jen jednou. */
class UpozorneniCache {

	private final AtomicBoolean nepouzitelna = new AtomicBoolean();
	private final AtomicBoolean maloMista = new AtomicBoolean();

	/** Vrátí true jen poprvé. */
	boolean poprveNepouzitelna() {
		return nepouzitelna.compareAndSet(false, true);
	}

	/** Vrátí true jen poprvé. */
	boolean poprveMaloMista() {
		return maloMista.compareAndSet(false, true);
	}

	void ukaz(final String text) {
		if (!GraphicsEnvironment.isHeadless()) {
			SwingUtilities.invokeLater(() -> Dlg.upozorneni(text));
		}
	}
}
