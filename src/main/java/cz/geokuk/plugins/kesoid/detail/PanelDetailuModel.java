package cz.geokuk.plugins.kesoid.detail;

import cz.geokuk.framework.Model0;

/** Drží panel detailu kešoidu, který zaregistroval jiný modul; změnu oznámí událostí. Jen ve vlákně Swingu. */
public class PanelDetailuModel extends Model0 {

	private PanelDetailuKese panel;

	/** Zaregistruje panel, null ho odregistruje. */
	public void nastav(final PanelDetailuKese panel) {
		this.panel = panel;
		fire(new PanelDetailuEvent(panel));
	}

	public PanelDetailuKese getPanel() {
		return panel;
	}

	@Override
	protected void initAndFire() {
		fire(new PanelDetailuEvent(panel));
	}
}
