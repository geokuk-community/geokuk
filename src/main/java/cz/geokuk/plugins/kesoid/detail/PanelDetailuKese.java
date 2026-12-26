package cz.geokuk.plugins.kesoid.detail;

import javax.swing.JComponent;

import cz.geokuk.plugins.kesoid.Wpt;

/** Panel, který jiný modul přidá na konec detailu kešoidu; volá se ve vlákně Swingu. */
public interface PanelDetailuKese {

	/** Komponenta panelu, pořád stejná; skrývá se sama, když k waypointu nic nemá. */
	JComponent komponenta();

	/**
	 * Naplní panel k waypointu zobrazenému v detailu.
	 *
	 * @param nejvetsiSirka
	 *            šířka obsahu karty, {@link Integer#MAX_VALUE} = neomezená
	 */
	void napln(Wpt wpt, int nejvetsiSirka);
}
