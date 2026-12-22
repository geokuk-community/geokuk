package cz.geokuk.plugins.kesoid.sestaveni;

import cz.geokuk.plugins.kesoid.Kepodr;
import cz.geokuk.plugins.kesoid.Kesoid;

/**
 * Sestavení kešoidů pro jeden plugin. Procák jím vytváří kešoidy svého druhu a jejich waypointy a hlásí vazby zdrojů. Duplicity, zdroje, počty ani bag procák neřeší.
 * Volá se jen z vlákna načítání.
 */
public interface KesoidyBuilder {

	/**
	 * Začne kešoid. Procák dá instanci svého druhu a první bod. Do bagu jde až po {@link KesoidBuilder#hotovo()}.
	 *
	 * @param kesoid
	 *            nová instance kešoidu, zatím bez waypointů
	 * @param kepodr
	 *            poddruh prvního waypointu
	 * @param prvni
	 *            bod prvního waypointu
	 */
	<K extends Kesoid> KesoidBuilder<K> kesoid(K kesoid, Kepodr kepodr, BodZdroje prvni);

	/**
	 * Zdroje se stejným klíčem se ovlivňují a čtou spolu, i pro záznam, ze kterého waypoint nevznikne. Volat při prvním {@code process} záznamu, ne až v dalším kole:
	 * klíče se čtou dřív, než se dokončí odložená kola.
	 */
	void vazba(Zdroj zdroj, String klic);
}
