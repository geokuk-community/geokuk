package cz.geokuk.plugins.kesoid.kind;

import cz.geokuk.plugins.kesoid.mvc.GccomNick;

/** Údaje načtení, které procák potřebuje k určení údajů kešoidu. */
public interface GpxToWptContext {

	/** Nick uživatele, podle kterého procák určí vlastní kešoidy. */
	GccomNick getGccomNick();
}
