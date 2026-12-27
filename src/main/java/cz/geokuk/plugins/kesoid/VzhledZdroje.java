package cz.geokuk.plugins.kesoid;

import java.awt.Color;
import java.util.List;
import java.util.Objects;

/**
 * Jak se na mapě v režimu teček kreslí kešoidy jednoho zdroje (skupiny): plná barva, nebo vlajka ze dvou barev. Barvy fotek nejsou v paletě keší.
 *
 * @param barva
 *            první barva; jediná u plného vzoru a u malého čtverečku
 * @param barva2
 *            druhá barva vlajky, null u plného vzoru
 */
public record VzhledZdroje(Color barva, Color barva2, Vzor vzor) {

	/** Rozdělení čtverečku mezi dvě barvy. Název konstanty se může ukládat do nastavení. */
	public enum Vzor {
		/** Jen první barva. */
		PLNY,
		/** Pravý dolní trojúhelník (od pravého horního rohu k levému dolnímu) druhou barvou. */
		UHLOPRICKA,
		/** Pravá polovina druhou barvou. */
		SVISLE
	}

	/** Od tohoto průměru se kreslí i druhá barva; menší čtvereček má jen první. */
	public static final int VZOR_OD_PRUMERU = 6;

	public static final Color ORANZOVA = new Color(0xF07800);
	public static final Color PURPUROVA = new Color(0xD0249C);
	public static final Color FIALOVA = new Color(0x7A2FBF);
	public static final Color HNEDA = new Color(0x8B4A1C);
	public static final Color RUZOVA = new Color(0xFF9ACB);
	public static final Color CERNA = new Color(0x1A1A1A);

	/** Vzhled zdrojů 1 až 10: šest plných barev a čtyři vlajky z nich. */
	public static final List<VzhledZdroje> PALETA = List.of(plny(ORANZOVA), plny(PURPUROVA), plny(FIALOVA), plny(HNEDA), plny(RUZOVA), plny(CERNA),
			new VzhledZdroje(ORANZOVA, CERNA, Vzor.UHLOPRICKA), new VzhledZdroje(PURPUROVA, ORANZOVA, Vzor.SVISLE), new VzhledZdroje(FIALOVA, RUZOVA, Vzor.UHLOPRICKA),
			new VzhledZdroje(HNEDA, ORANZOVA, Vzor.SVISLE));

	public VzhledZdroje {
		Objects.requireNonNull(barva);
		Objects.requireNonNull(vzor);
		if (vzor == Vzor.PLNY) {
			barva2 = null;
		} else {
			Objects.requireNonNull(barva2);
		}
	}

	public static VzhledZdroje plny(final Color barva) {
		return new VzhledZdroje(barva, null, Vzor.PLNY);
	}
}
