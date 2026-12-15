package cz.geokuk.plugins.kesoid.importek;

import java.util.List;

import cz.geokuk.core.coordinates.Wgs;
import cz.geokuk.plugins.kesoid.sestaveni.BodZdroje;

/**
 * Turistická známka z veřejného feedu turisticke-znamky.cz, nativní záznam {@link NacitacFeeduZnamek}. Jméno bodu je {@code TZ} a identifikátor známky ve feedu.
 *
 * @param id
 *            {@code tourist_stamp@id}, jediný globálně jedinečný identifikátor známky
 * @param kodZeme
 *            {@code country/code} (CZ, SK, SLO…, není to ISO kód), null když chybí
 * @param nazevZeme
 *            {@code country/name} (anglicky), null když chybí
 * @param cislo
 *            číslo známky, 0 když chybí
 */
public record ZnamkaZFeedu(BodZdroje bod, long id, String kodZeme, String nazevZeme, int cislo, String popis, String odkazDetail, String odkazWeb,
		String odkazWikipedie, String odkazFacebook, String obrazek, List<MistoZFeedu> prodejniMista) implements Zaznam {

	/** Prefix jména bodu známky. */
	public static final String PREFIX_JMENA = "TZ";

	/**
	 * Místo z feedu: jeden výskyt prodejního místa u jedné známky. Stejné místo u více známek má stejné id; na mapě z výskytů vzniká kešoid prodejního místa.
	 *
	 * @param systemove
	 *            místo, které není místem (dnes jediné „Prodej dočasně pozastaven“)
	 * @param wgs
	 *            souřadnice, null když je feed neuvádí
	 */
	public record MistoZFeedu(long id, boolean systemove, String nazev, Wgs wgs, String web) {}

	/** Jméno známky se dvěma písmeny prefixu a číslem by mělo stejný klíč jako keš se stejným číslem; do skupiny ji spojí vazba. */
	@Override
	public boolean klicJmena() {
		return false;
	}
}
