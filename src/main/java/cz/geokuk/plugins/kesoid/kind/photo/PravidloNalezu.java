package cz.geokuk.plugins.kesoid.kind.photo;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Locale;

import cz.geokuk.plugins.kesoid.EKesVztah;
import cz.geokuk.plugins.kesoid.Wpt;
import cz.geokuk.plugins.kesoid.importek.KatalogFotek.CasoveOkno;
import cz.geokuk.plugins.kesoid.kind.kes.DatumyKese;
import cz.geokuk.plugins.kesoid.kind.kes.Kes;

/**
 * Které fotky patří k nálezu keše: s polohou pořízené v {@code okno} do {@code metru} od keše, bez polohy pořízené v {@code oknoBezPolohy}. Když zdroj zná čas nálezu
 * a nastavení to chce, jsou obě okna kolem času nálezu; jinak se počítá se dny kolem dne nálezu podle typu keše.
 */
record PravidloNalezu(CasoveOkno okno, double metru, CasoveOkno oknoBezPolohy) {

	/** Pravidlo pro nalezenou keš, null když keš nalezená není nebo datum chybí. */
	static PravidloNalezu pro(final Kes kes, final ZoneId pasmo, final NastaveniFotekKNalezu nastaveni) {
		if (kes.getVztah() != EKesVztah.FOUND) {
			return null;
		}
		final LocalDateTime cas = nastaveni.podleCasu() ? DatumyKese.casNalezu(kes.getFountTime()) : null;
		final String typ = typ(kes);
		final double metru = metru(typ);
		if (cas != null) {
			final CasoveOkno okno = CasoveOkno.kolemCasu(cas, nastaveni.okoli());
			return new PravidloNalezu(okno, metru, okno);
		}
		final LocalDate den = den(kes, pasmo, typ);
		// Velké eventy trvají i několik dní.
		final int dni = jeVelkyEvent(typ) ? 2 : jeEvent(typ) ? 0 : 1;
		return den == null ? null : new PravidloNalezu(CasoveOkno.kolemDne(den, dni), metru, CasoveOkno.kolemDne(den, 0));
	}

	/** Čas nálezu, nebo bez něj den, kolem kterého se fotky hledají; null u nenalezené keše bez data. */
	static CasVuciNalezu stred(final Kes kes, final ZoneId pasmo, final NastaveniFotekKNalezu nastaveni) {
		if (kes.getVztah() != EKesVztah.FOUND) {
			return null;
		}
		final LocalDateTime cas = nastaveni.podleCasu() ? DatumyKese.casNalezu(kes.getFountTime()) : null;
		if (cas != null) {
			return new CasVuciNalezu(cas, null);
		}
		final LocalDate den = den(kes, pasmo, typ(kes));
		return den == null ? null : new CasVuciNalezu(null, den);
	}

	/** Den nálezu, u eventu den konání. */
	private static LocalDate den(final Kes kes, final ZoneId pasmo, final String typ) {
		final LocalDate nalez = DatumyKese.datum(kes.getFountTime(), pasmo);
		final LocalDate konani = DatumyKese.datum(kes.getHidden(), null);
		if (jeVelkyEvent(typ)) {
			return nalez != null ? nalez : konani;
		}
		if (jeEvent(typ)) {
			return konani != null ? konani : nalez;
		}
		return nalez;
	}

	private static double metru(final String typ) {
		if (jeVelkyEvent(typ)) {
			return 5000;
		}
		if (jeEvent(typ)) {
			return 1000;
		}
		if (typ.contains("multi") || typ.contains("unknown") || typ.contains("mystery") || typ.contains("wherigo") || typ.contains("lab cache")) {
			// Finálka a stage bývají daleko od výchozích souřadnic.
			return 3000;
		}
		return 500;
	}

	/** Event, mega- i giga-event: trvá hodiny až dny, jeho fotky se neořezávají sousedními nálezy. */
	static boolean jeEvent(final Kes kes) {
		final String typ = typ(kes);
		return jeVelkyEvent(typ) || jeEvent(typ);
	}

	private static boolean jeVelkyEvent(final String typ) {
		return typ.contains("mega-event") || typ.contains("giga-event");
	}

	private static boolean jeEvent(final String typ) {
		return typ.contains("event") || typ.contains("celebration") || typ.contains("block party");
	}

	/** Typ keše podle gc.com, hlavní waypoint ho nese v symbolu. */
	private static String typ(final Kes kes) {
		final Wpt hlavni = kes.getFirstWpt();
		final String sym = hlavni == null ? null : hlavni.getSym();
		return sym == null ? "" : sym.trim().toLowerCase(Locale.ROOT);
	}
}
