package cz.geokuk.plugins.kesoid.importek;

import cz.geokuk.core.coordinates.Wgs;

/**
 * Dostává trasy přečtené z GPX ({@link NacitacGpx#nactiTrasy}). Volání jdou v pořadí souboru: {@link #zacniTrasu()}, segmenty s body, {@link #konecTrasy()}; název kdykoli mezi nimi. Plán trasy
 * ({@code rte}) přijde jako trasa s jedním segmentem, jeho název až po {@link #zacniSegment()}.
 */
public interface PrijemceTras {

	void zacniTrasu();

	void nazevTrasy(String nazev);

	void zacniSegment();

	/**
	 * Bod trasy s přečtenými souřadnicemi; bod s nečitelnými souřadnicemi nepřijde.
	 *
	 * @param ridici
	 *            řídicí bod cesty GeoKuku (rozšíření {@code gk:bod})
	 */
	void bod(Wgs wgs, boolean ridici);

	void konecSegmentu();

	void konecTrasy();
}
