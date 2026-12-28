package cz.geokuk.plugins.kesoid;

import cz.geokuk.framework.Model0;

/** Odznak u ikon kešoidů na mapě, který registruje jiný modul; mapa se nemusí o ten modul starat. Volat z vlákna Swingu. */
public class OdznakKesoiduModel extends Model0 {

	private OdznakKesoidu odznak;

	public void nastav(final OdznakKesoidu novy) {
		odznak = novy;
		fire(new OdznakKesoiduEvent(odznak));
	}

	/** Počty na odznaku se změnily, mapa se má překreslit. */
	public void zmena() {
		fire(new OdznakKesoiduEvent(odznak));
	}

	@Override
	protected void initAndFire() {
		fire(new OdznakKesoiduEvent(odznak));
	}
}
