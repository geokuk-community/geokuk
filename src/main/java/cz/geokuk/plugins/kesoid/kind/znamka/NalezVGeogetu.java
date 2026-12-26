package cz.geokuk.plugins.kesoid.kind.znamka;

/**
 * Nález české turistické známky v databázi GeoGetu: jeden řádek {@code TA<číslo><podoba>} s vyplněným {@code dtfound}.
 *
 * @param podoba
 *            podoba podle k8 ({@code ac}); s podobami oficiálních stránek se nepáruje, dělí se jinak
 * @param nalezeno
 *            {@code dtfound}, RRRRMMDD; {@value #DATUM_NEZNAME} = datum nálezu neznámé
 */
public record NalezVGeogetu(String podoba, long nalezeno) {

	static final long DATUM_NEZNAME = 19000101;

	public boolean datumZname() {
		return nalezeno != DATUM_NEZNAME;
	}
}
