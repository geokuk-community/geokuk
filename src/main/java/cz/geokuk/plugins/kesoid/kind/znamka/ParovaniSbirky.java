package cz.geokuk.plugins.kesoid.kind.znamka;

import java.util.*;

import cz.geokuk.plugins.kesoid.importek.ZnamkaZFeedu;
import cz.geokuk.plugins.kesoid.importek.ZnamkaZeSbirky;

/**
 * Přiřadí řádky exportu sbírky známkám z feedu. Řádek nemá id známky: má-li zemi ze známé tabulky, páruje se podle (kód země, číslo), jinak podle (číslo,
 * název). Export bez sloupce „Typ“ může obsahovat výroční známky se stejným číslem, proto u něj musí souhlasit i název. Víc řádků k jedné známce (víc
 * souborů sbírky): maximum z počtu podob a „nebo“ z „byl jsem zde“.
 */
final class ParovaniSbirky {

	/** Stav sbírky jedné známky. */
	record Stav(int pocetPodob, boolean bylJsemZde) {
		Stav spoj(final Stav s) {
			return new Stav(Math.max(pocetPodob, s.pocetPodob), bylJsemZde || s.bylJsemZde);
		}
	}

	private static final String TYP_ZNAMKA = "turisticka znamka";

	private final Map<String, ZnamkaZFeedu> podleZemeACisla = new HashMap<>();
	private final Map<String, ZnamkaZFeedu> podleCislaANazvu = new HashMap<>();
	private final Map<Long, Stav> stavy = new HashMap<>();
	private int nesparovanych;

	ParovaniSbirky(final Collection<ZnamkaZFeedu> feed) {
		for (final ZnamkaZFeedu z : feed) {
			if (z.kodZeme() != null) {
				podleZemeACisla.putIfAbsent(z.kodZeme() + '/' + z.cislo(), z);
			}
			if (z.bod().nazev() != null) {
				podleCislaANazvu.putIfAbsent(z.cislo() + "/" + ZemeZnamek.normalizuj(z.bod().nazev()), z);
			}
		}
	}

	void pridej(final ZnamkaZeSbirky r) {
		final ZnamkaZFeedu z = najdi(r);
		if (z == null) {
			nesparovanych++;
			return;
		}
		stavy.merge(z.id(), new Stav(r.pocetPodob(), r.bylJsemZde()), Stav::spoj);
	}

	private ZnamkaZFeedu najdi(final ZnamkaZeSbirky r) {
		final String nazev = r.nazev() == null ? null : ZemeZnamek.normalizuj(r.nazev());
		if (r.typ() != null && !TYP_ZNAMKA.equals(ZemeZnamek.normalizuj(r.typ()))) {
			return null; // výroční a jiné, ve feedu nejsou
		}
		final String kod = ZemeZnamek.kod(r.zeme());
		if (kod != null) {
			final ZnamkaZFeedu z = podleZemeACisla.get(kod + '/' + r.cislo());
			if (z != null && (r.typ() != null || nazev != null && z.bod().nazev() != null && nazev.equals(ZemeZnamek.normalizuj(z.bod().nazev())))) {
				return z;
			}
			if (r.typ() != null) {
				return null;
			}
		}
		return nazev == null ? null : podleCislaANazvu.get(r.cislo() + "/" + nazev);
	}

	/** Stav sbírky známky; null = známka ve sbírce není. */
	Stav stav(final long id) {
		return stavy.get(id);
	}

	int nesparovanych() {
		return nesparovanych;
	}
}
