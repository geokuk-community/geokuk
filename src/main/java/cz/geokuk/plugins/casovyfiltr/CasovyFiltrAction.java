package cz.geokuk.plugins.casovyfiltr;

import cz.geokuk.framework.ToggleAction0;

/** Zapne časový filtr fotek a nálezů a ukáže jeho řádek pod lištou nástrojů. */
public class CasovyFiltrAction extends ToggleAction0 {

	private static final long serialVersionUID = 1L;
	/** Začátek tooltipu položky menu i zaškrtávátka Čas. */
	static final String CO_DELA = "Fotky a nálezy podle času";
	private transient CasovyFiltrModel model;

	public CasovyFiltrAction() {
		super("Časový filtr");
		putValue(SHORT_DESCRIPTION, CO_DELA + ": na mapě nechá jen fotky pořízené a keše nalezené v okně kolem zvoleného času; nenalezené keše zůstanou.");
	}

	public void inject(final CasovyFiltrModel model) {
		this.model = model;
	}

	public void onEvent(final CasovyFiltrZmenenEvent event) {
		setSelected(event.getModel().isZapnuto());
	}

	@Override
	protected void onSlectedChange(final boolean nastaveno) {
		model.setZapnuto(nastaveno);
	}
}
