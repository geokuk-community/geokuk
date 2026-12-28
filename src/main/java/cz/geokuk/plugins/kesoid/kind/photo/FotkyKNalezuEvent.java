package cz.geokuk.plugins.kesoid.kind.photo;

import cz.geokuk.framework.Event0;

/** Změnilo se nastavení fotek z nálezu nebo zapnutí odznaku fotek. */
public class FotkyKNalezuEvent extends Event0<FotkyKNalezuModel> {

	private final NastaveniFotekKNalezu nastaveni;
	private final boolean odznak;

	FotkyKNalezuEvent(final NastaveniFotekKNalezu nastaveni, final boolean odznak) {
		this.nastaveni = nastaveni;
		this.odznak = odznak;
	}

	public NastaveniFotekKNalezu getNastaveni() {
		return nastaveni;
	}

	/** Kreslit na mapě odznak fotek. */
	public boolean isOdznak() {
		return odznak;
	}
}
