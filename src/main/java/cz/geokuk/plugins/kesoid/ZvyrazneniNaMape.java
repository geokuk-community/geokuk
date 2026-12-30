package cz.geokuk.plugins.kesoid;

import java.util.List;

import cz.geokuk.core.coordinates.Mou;

/**
 * Místa, která jiný modul zvýrazní na mapě (fotky nálezu z odznaku nebo z okénka fotek).
 *
 * @param body
 *            zvýrazněné body (fotky s polohou), kreslí se čtverečkem
 * @param kesoidy
 *            hlavní waypointy kešoidů, kreslí se kroužkem kolem ikony (keš u fotky bez polohy)
 */
public record ZvyrazneniNaMape(List<Mou> body, List<Mou> kesoidy) {

	public ZvyrazneniNaMape {
		body = List.copyOf(body);
		kesoidy = List.copyOf(kesoidy);
	}

	public boolean jePrazdne() {
		return body.isEmpty() && kesoidy.isEmpty();
	}
}
