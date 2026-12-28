package cz.geokuk.plugins.kesoid.kind.photo;

import cz.geokuk.framework.ToggleAction0;

/** Zapne nebo vypne odznak fotek na mapě. */
public class OdznakFotekAction extends ToggleAction0 {

	private static final long serialVersionUID = 1L;
	private FotkyKNalezuModel model;

	public OdznakFotekAction() {
		super("Odznak fotek z nálezu");
		putValue(SHORT_DESCRIPTION, "U nalezené keše na mapě ukáže počet fotek pořízených kolem nálezu.");
	}

	public void inject(final FotkyKNalezuModel model) {
		this.model = model;
	}

	public void onEvent(final FotkyKNalezuEvent event) {
		setSelected(event.isOdznak());
	}

	@Override
	protected void onSlectedChange(final boolean nastaveno) {
		model.setOdznak(nastaveno);
	}
}
