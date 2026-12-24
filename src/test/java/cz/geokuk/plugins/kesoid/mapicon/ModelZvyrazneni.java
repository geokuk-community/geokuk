package cz.geokuk.plugins.kesoid.mapicon;

import java.util.function.Consumer;

import cz.geokuk.framework.Event0;
import cz.geokuk.framework.MyPreferences;
import cz.geokuk.plugins.kesoid.mvc.*;

/** Skutečný model zvýraznění nad vlastním uzlem nastavení, bez načítání ikon. */
class ModelZvyrazneni extends KesoidModel {

	private final MyPreferences koren = MyPreferences.current().node("test-zvyrazneni");
	private Consumer<ZvyrazneniEvent> odberatel = e -> {};

	void setOdberatel(final Consumer<ZvyrazneniEvent> odberatel) {
		this.odberatel = odberatel;
	}

	void uklid() throws Exception {
		koren.removeNode();
	}

	@Override
	protected MyPreferences currPrefe() {
		return koren;
	}

	@Override
	public void fire(final Event0<?> event) {
		if (event instanceof ZvyrazneniEvent) {
			odberatel.accept((ZvyrazneniEvent) event);
		}
	}

	@Override
	public void startIkonLoad(final boolean prenacti) {}

	/** Časovač ikon v modelu by po nastavení umístění začal načítat ikony. */
	@Override
	public KesoidUmisteniSouboru getUmisteniSouboru() {
		return null;
	}
}
