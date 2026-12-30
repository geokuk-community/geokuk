package cz.geokuk.plugins.kesoid;

import cz.geokuk.framework.Model0;

/** Odznak u ikon kešoidů na mapě, který registruje jiný modul; mapa se nemusí o ten modul starat. Volat z vlákna Swingu. */
public class OdznakKesoiduModel extends Model0 {

	private OdznakKesoidu odznak;
	private ZvyrazneniNaMape zvyrazneni;

	public void nastav(final OdznakKesoidu novy) {
		odznak = novy;
		fire(new OdznakKesoiduEvent(odznak, zvyrazneni));
	}

	/** Zvýraznění na mapě, které trvá bez myši nad odznakem (vybraná fotka v okénku); null zvýraznění zruší. */
	public void zvyrazni(final ZvyrazneniNaMape nove) {
		if (!java.util.Objects.equals(nove, zvyrazneni)) {
			zvyrazneni = nove;
			fire(new OdznakKesoiduEvent(odznak, zvyrazneni));
		}
	}

	/** Počty na odznaku se změnily, mapa se má překreslit. */
	public void zmena() {
		fire(new OdznakKesoiduEvent(odznak, zvyrazneni));
	}

	@Override
	protected void initAndFire() {
		fire(new OdznakKesoiduEvent(odznak, zvyrazneni));
	}
}
