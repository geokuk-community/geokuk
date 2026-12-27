package cz.geokuk.plugins.kesoid;

import java.util.List;
import java.util.Objects;

/**
 * Jak se na mapě v režimu teček kreslí kešoidy jednoho zdroje (skupiny): plná barva, nebo vlajka ze dvou barev. Barvy fotek nejsou v paletě keší. Barvy jsou RGB
 * ({@code 0xRRGGBB}), barvu pro kreslení vytváří až UI.
 *
 * @param barva
 *            první barva; jediná u plného vzoru a u malého čtverečku
 * @param barva2
 *            druhá barva vlajky, u plného vzoru stejná jako první
 */
public record VzhledZdroje(int barva, int barva2, Vzor vzor) {

	/** Rozdělení čtverečku mezi dvě barvy. Název konstanty se ukládá do nastavení. */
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

	public static final int ORANZOVA = 0xF07800;
	public static final int PURPUROVA = 0xD0249C;
	public static final int FIALOVA = 0x7A2FBF;
	public static final int HNEDA = 0x8B4A1C;
	public static final int RUZOVA = 0xFF9ACB;
	public static final int CERNA = 0x1A1A1A;

	/** Vzhled zdrojů 1 až 10: šest plných barev a čtyři vlajky z nich. */
	public static final List<VzhledZdroje> PALETA = List.of(plny(ORANZOVA), plny(PURPUROVA), plny(FIALOVA), plny(HNEDA), plny(RUZOVA), plny(CERNA),
			new VzhledZdroje(ORANZOVA, CERNA, Vzor.UHLOPRICKA), new VzhledZdroje(PURPUROVA, ORANZOVA, Vzor.SVISLE), new VzhledZdroje(FIALOVA, RUZOVA, Vzor.UHLOPRICKA),
			new VzhledZdroje(HNEDA, ORANZOVA, Vzor.SVISLE));

	public VzhledZdroje {
		Objects.requireNonNull(vzor);
		barva &= 0xFFFFFF;
		barva2 = vzor == Vzor.PLNY ? barva : barva2 & 0xFFFFFF;
	}

	public static VzhledZdroje plny(final int barva) {
		return new VzhledZdroje(barva, barva, Vzor.PLNY);
	}

	/** Vlajka, tedy vzor se dvěma barvami. */
	public boolean jeVlajka() {
		return vzor != Vzor.PLNY;
	}
}
