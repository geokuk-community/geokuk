package cz.geokuk.plugins.kesoid.kind.photo;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Locale;

import cz.geokuk.plugins.kesoid.EKesVztah;
import cz.geokuk.plugins.kesoid.Wpt;
import cz.geokuk.plugins.kesoid.kind.kes.DatumyKese;
import cz.geokuk.plugins.kesoid.kind.kes.Kes;

/**
 * Které fotky patří k nálezu keše: pořízené {@code dni} dní kolem dne {@code den} do {@code metru} od keše, a fotky bez polohy pořízené {@code dniBezPolohy} dní kolem něj.
 * Čas nálezu zdroje většinou neznají, proto dny.
 */
record PravidloNalezu(LocalDate den, int dni, double metru, int dniBezPolohy) {

	/** Pravidlo pro nalezenou keš podle jejího typu, null když keš nalezená není nebo datum chybí. */
	static PravidloNalezu pro(final Kes kes, final ZoneId pasmo) {
		if (kes.getVztah() != EKesVztah.FOUND) {
			return null;
		}
		final String typ = typ(kes);
		final LocalDate nalez = DatumyKese.datum(kes.getFountTime(), pasmo);
		final LocalDate konani = DatumyKese.datum(kes.getHidden(), null);
		if (typ.contains("mega-event") || typ.contains("giga-event")) {
			// Velké eventy trvají i několik dní.
			return nebo(nalez, konani, 2, 5000);
		}
		if (typ.contains("event") || typ.contains("celebration") || typ.contains("block party")) {
			return nebo(konani, nalez, 0, 1000);
		}
		if (nalez == null) {
			return null;
		}
		if (typ.contains("multi") || typ.contains("unknown") || typ.contains("mystery") || typ.contains("wherigo") || typ.contains("lab cache")) {
			// Finálka a stage bývají daleko od výchozích souřadnic.
			return new PravidloNalezu(nalez, 1, 3000, 0);
		}
		return new PravidloNalezu(nalez, 1, 500, 0);
	}

	private static PravidloNalezu nebo(final LocalDate den, final LocalDate jinak, final int dni, final double metru) {
		final LocalDate d = den != null ? den : jinak;
		return d == null ? null : new PravidloNalezu(d, dni, metru, 0);
	}

	/** Typ keše podle gc.com, hlavní waypoint ho nese v symbolu. */
	private static String typ(final Kes kes) {
		final Wpt hlavni = kes.getFirstWpt();
		final String sym = hlavni == null ? null : hlavni.getSym();
		return sym == null ? "" : sym.trim().toLowerCase(Locale.ROOT);
	}
}
