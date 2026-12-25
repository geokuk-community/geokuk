package cz.geokuk.plugins.kesoid.kind.photo;

import cz.geokuk.framework.DialogOpeningAction0;
import cz.geokuk.framework.JMyDialog0;

public class FiltrFotekAction extends DialogOpeningAction0 {

	private static final long serialVersionUID = 1L;

	public FiltrFotekAction() {
		super("Filtr fotek...");
		putValue(SHORT_DESCRIPTION, "Výběr zobrazených fotek podle data pořízení a složek.");
	}

	@Override
	public JMyDialog0 createDialog() {
		return new JFiltrFotekDialog();
	}
}
