package cz.geokuk.plugins.kesoid.detail;

import cz.geokuk.framework.Event0;

/** Změnil se panel detailu kešoidu. */
public class PanelDetailuEvent extends Event0<PanelDetailuModel> {

	private final PanelDetailuKese panel;

	PanelDetailuEvent(final PanelDetailuKese panel) {
		this.panel = panel;
	}

	/** Panel, nebo null, když žádný není. */
	public PanelDetailuKese getPanel() {
		return panel;
	}
}
