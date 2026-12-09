package cz.geokuk.plugins.kesoid.importek;

import java.io.File;

import cz.geokuk.plugins.kesoid.sestaveni.BodZdroje;

/**
 * Fotka se souřadnicemi v EXIF, nativní záznam {@link NacitacImageMetadata}.
 *
 * @param bod
 *            údaje bodu; jméno bodu je cesta k fotce, aby se fotky se stejným jménem souboru v různých složkách a zipech nebraly jako duplicity
 * @param cesta
 *            cesta k fotce: u souboru jeho cesta, u fotky v zipu cesta k zipu, „/“ a cesta uvnitř zipu
 */
public record Fotka(BodZdroje bod, String cesta) implements Zaznam {

	/** Název waypointu fotky. */
	public static final String NAZEV = "EXIF coordinates";

	/** Jméno souboru fotky bez cesty, jméno jejího waypointu. */
	public String jmenoSouboru() {
		return jmenoSouboru(cesta, File.separatorChar);
	}

	/**
	 * Jméno souboru bez cesty: část za posledním oddělovačem {@code oddelovac} nebo „/“. Fotka v zipu má cestu jako
	 * {@code C:\data\fotky.zip/DSC05432.jpg}, jméno pak vyjde stejně na všech systémech.
	 */
	static String jmenoSouboru(final String cesta, final char oddelovac) {
		return cesta.substring(Math.max(cesta.lastIndexOf('/'), cesta.lastIndexOf(oddelovac)) + 1);
	}
}
