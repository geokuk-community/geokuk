package cz.geokuk.plugins.kesoid;

import cz.geokuk.framework.Event0;

/** Změnil se odznak kešoidů nebo jeho počty. */
public class OdznakKesoiduEvent extends Event0<OdznakKesoiduModel> {

	private final OdznakKesoidu odznak;

	OdznakKesoiduEvent(final OdznakKesoidu odznak) {
		this.odznak = odznak;
	}

	/** Odznak, nebo null, když žádný není. */
	public OdznakKesoidu getOdznak() {
		return odznak;
	}
}
