package cz.geokuk.plugins.kesoid.kind.photo;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import cz.geokuk.plugins.kesoid.importek.KatalogFotek.CasoveOkno;
import cz.geokuk.plugins.kesoid.importek.KatalogFotek.FotkaVKatalogu;
import cz.geokuk.plugins.kesoid.kind.kes.DatumyKese;
import cz.geokuk.plugins.kesoid.kind.kes.Kes;

/**
 * Jednorázové zúžení fotek v okénku: volby od výchozího intervalu ořezaného sousedními nálezy po celý interval z nastavení a časová osa nálezu. Eventy zúžení
 * nemají.
 *
 * @param volby
 *            první je výchozí („Do sousedních“), poslední celý interval; prázdné bez zúžení
 * @param osa
 *            časová osa, null u nálezu bez času
 */
record ZuzeniFotek(List<Volba> volby, Osa osa) {

	static final ZuzeniFotek ZADNE = new ZuzeniFotek(List.of(), null);

	private static final int[] UZSI_MINUT = { 30, 60 };

	ZuzeniFotek {
		volby = List.copyOf(volby);
	}

	/** Volba zúžení: interval pro fotky s polohou a pro fotky bez polohy. */
	record Volba(String nazev, CasoveOkno okno, CasoveOkno oknoBezPolohy) {

		boolean obsahuje(final FotkaVKatalogu fotka) {
			final CasoveOkno o = fotka.poloha() == null ? oknoBezPolohy : okno;
			final LocalDateTime t = fotka.porizeno();
			return o != null && t != null && !t.isBefore(o.od()) && t.isBefore(o.doCasu());
		}

		List<FotkaVKatalogu> vyber(final List<FotkaVKatalogu> fotky) {
			return fotky.stream().filter(this::obsahuje).toList();
		}
	}

	/**
	 * Značka na ose: nález nebo sousední nález.
	 *
	 * @param kod
	 *            kódy keší nalezených v tomto čase, například „GC1A, GC2A“
	 * @param popis
	 *            kódy s názvy, například „GC1A Vyhlídka, GC2A Mlýn“
	 */
	record Znacka(LocalDateTime cas, String kod, String popis) {}

	/**
	 * @param rozsah
	 *            celý interval kolem času nálezu
	 * @param sousede
	 *            ostatní nálezy v rozsahu podle času; nálezy ve stejném čase mají jednu značku
	 */
	record Osa(CasoveOkno rozsah, Znacka nalez, List<Znacka> sousede) {

		Osa {
			sousede = List.copyOf(sousede);
		}
	}

	/** Zúžení pro nalezenou keš; {@link #ZADNE} pro event a keš, ke které se fotky nehledají. */
	static ZuzeniFotek pro(final Kes kes, final PoradiNalezu poradi, final ZoneId pasmo, final NastaveniFotekKNalezu nastaveni) {
		final PravidloNalezu cele = PravidloNalezu.pro(kes, pasmo, nastaveni);
		final CasVuciNalezu stred = PravidloNalezu.stred(kes, pasmo, nastaveni);
		if (cele == null || stred == null || PravidloNalezu.jeEvent(kes)) {
			return ZADNE;
		}
		final PravidloNalezu vychozi = poradi.pravidlo(kes);
		final List<Volba> volby = new ArrayList<>();
		volby.add(new Volba("Do sousedních", vychozi.okno(), vychozi.oknoBezPolohy()));
		if (stred.cas() == null) {
			final CasoveOkno den = CasoveOkno.kolemDne(stred.den(), 0);
			volby.add(new Volba("Den nálezu", den, den));
			final long dni = ChronoUnit.DAYS.between(cele.okno().od().toLocalDate(), stred.den());
			volby.add(new Volba("Celé ±" + dni + (dni == 1 ? " den" : dni < 5 ? " dny" : " dní"), cele.okno(), cele.oknoBezPolohy()));
			return new ZuzeniFotek(volby, null);
		}
		for (final int minut : UZSI_MINUT) {
			if (minut < nastaveni.hodin() * 60) {
				final CasoveOkno o = CasoveOkno.kolemCasu(stred.cas(), Duration.ofMinutes(minut));
				volby.add(new Volba(minut < 60 ? "±" + minut + " min" : "±" + minut / 60 + " h", o, o));
			}
		}
		volby.add(new Volba("Celé ±" + nastaveni.hodin() + " h", cele.okno(), cele.oknoBezPolohy()));
		final Map<LocalDateTime, Znacka> podleCasu = new TreeMap<>();
		for (final Kes soused : poradi.nalezyV(cele.okno())) {
			final LocalDateTime cas = DatumyKese.casNalezu(soused.getFountTime());
			if (cas != null && !cas.equals(stred.cas())) {
				podleCasu.merge(cas, znacka(cas, soused), (a, b) -> new Znacka(cas, a.kod() + ", " + b.kod(), a.popis() + ", " + b.popis()));
			}
		}
		return new ZuzeniFotek(volby, new Osa(cele.okno(), znacka(stred.cas(), kes), List.copyOf(podleCasu.values())));
	}

	private static Znacka znacka(final LocalDateTime cas, final Kes kes) {
		final String nazev = kes.getMainWpt() == null ? null : kes.getNazev();
		return new Znacka(cas, kes.getIdentifier(), nazev == null || nazev.isBlank() ? kes.getIdentifier() : kes.getIdentifier() + " " + nazev);
	}
}
