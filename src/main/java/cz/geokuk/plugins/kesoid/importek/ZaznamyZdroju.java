package cz.geokuk.plugins.kesoid.importek;

import java.io.File;
import java.lang.ref.SoftReference;
import java.util.*;
import java.util.function.Predicate;

/**
 * Nativní záznamy přečtených zdrojů v paměti. Když se změní jedna databáze ze skupiny, záznamy ostatních členů se přehrají odsud a čte se jen ona. Záznamy platí pro otisk
 * souboru a kontext načítání, se kterými se přečetly. Paměť hlídá limit; co se do něj nevejde, se při změně skupiny přečte ze souboru. Když paměť
 * dochází kdekoli v programu, JVM záznamy uvolní. Jen z vlákna načítání.
 */
final class ZaznamyZdroju {

	/** Kolik z největší haldy smějí záznamy zabrat. */
	private static final int DIL_HALDY = 5;

	final Map<File, Zdroj> zdroje = new HashMap<>();
	private final long limit;
	private long obsazeno;
	private Object kontext;
	private boolean vypnuto;

	static final class Zdroj {
		final String otisk;
		final SoftReference<ZabaleneZaznamy> zaznamy;
		final long bajtu;

		Zdroj(final String otisk, final ZabaleneZaznamy zaznamy, final long bajtu) {
			this.otisk = otisk;
			this.zaznamy = new SoftReference<>(zaznamy);
			this.bajtu = bajtu;
		}
	}

	ZaznamyZdroju() {
		this(Runtime.getRuntime().maxMemory() / DIL_HALDY);
	}

	ZaznamyZdroju(final long limitBajtu) {
		limit = limitBajtu;
	}

	/** Odebere záznamy uvolněné JVM a ostatní označí za používané: nepoužívané měkké odkazy JVM uvolňuje po čase, i když je paměti dost. */
	void obnov() {
		ponech(f -> zdroje.get(f).zaznamy.get() != null);
	}

	/** Začátek načítání; záznamy z jiného kontextu neplatí. */
	void zacni(final Object novyKontext) {
		if (!novyKontext.equals(kontext)) {
			zahod();
			kontext = novyKontext;
		}
	}

	/** Záznamy zdroje v pořadí čtení, nebo null, když nejsou, JVM je uvolnila nebo se soubor od přečtení změnil. */
	ZabaleneZaznamy get(final File soubor, final String otisk) {
		final Zdroj z = zdroje.get(soubor);
		if (z == null) {
			return null;
		}
		final ZabaleneZaznamy zaznamy = z.otisk.equals(otisk) ? z.zaznamy.get() : null;
		if (zaznamy == null) {
			odeber(soubor);
		}
		return zaznamy;
	}

	/** Sběr záznamů zdroje, který se právě čte; null, když se záznamy nepamatují. */
	Sber sbirej(final File soubor, final String otisk) {
		odeber(soubor);
		return vypnuto ? null : new Sber(soubor, otisk);
	}

	private void odeber(final File soubor) {
		final Zdroj z = zdroje.remove(soubor);
		if (z != null) {
			obsazeno -= z.bajtu;
		}
	}

	/** Nechá jen záznamy zdrojů, které se při změně jiného zdroje opravdu přehrají. */
	void ponech(final Predicate<File> potrebny) {
		for (final File f : new ArrayList<>(zdroje.keySet())) {
			if (!potrebny.test(f)) {
				odeber(f);
			}
		}
	}

	private void zahod() {
		zdroje.clear();
		obsazeno = 0;
	}

	/**
	 * Došla paměť: záznamy se uvolní a do konce běhu programu se už nepamatují.
	 *
	 * @return false, když už se nepamatovaly a není co uvolnit
	 */
	boolean vypni() {
		final boolean pomuze = !vypnuto;
		vypnuto = true;
		zahod();
		return pomuze;
	}

	Set<File> soubory() {
		return Collections.unmodifiableSet(zdroje.keySet());
	}

	final class Sber {
		private final File soubor;
		private final String otisk;
		private ZabaleneZaznamy.Zapis zapis = new ZabaleneZaznamy.Zapis();

		private Sber(final File soubor, final String otisk) {
			this.soubor = soubor;
			this.otisk = otisk;
		}

		void pridej(final Zaznam zaznam) {
			if (zapis == null) {
				return;
			}
			zapis.pridej(zaznam);
			if (obsazeno + zapis.bajtu() > limit) {
				zapis = null;
			}
		}

		/** Zdroj se přečetl celý a bez chyby. */
		void hotovo() {
			if (zapis != null) {
				zdroje.put(soubor, new Zdroj(otisk, zapis.hotovo(), zapis.bajtu()));
				obsazeno += zapis.bajtu();
			}
		}
	}
}
