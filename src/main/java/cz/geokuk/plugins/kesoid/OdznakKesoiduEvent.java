package cz.geokuk.plugins.kesoid;

import cz.geokuk.framework.Event0;

/** Změnil se odznak kešoidů nebo jeho počty. */
public class OdznakKesoiduEvent extends Event0<OdznakKesoiduModel> {

	private final OdznakKesoidu odznak;
	private final ZvyrazneniNaMape zvyrazneni;

	OdznakKesoiduEvent(final OdznakKesoidu odznak, final ZvyrazneniNaMape zvyrazneni) {
		this.odznak = odznak;
		this.zvyrazneni = zvyrazneni;
	}

	/** Odznak, nebo null, když žádný není. */
	public OdznakKesoidu getOdznak() {
		return odznak;
	}

	/** Trvalé zvýraznění na mapě, null = žádné. */
	public ZvyrazneniNaMape getZvyrazneni() {
		return zvyrazneni;
	}
}
