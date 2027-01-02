package cz.geokuk.plugins.kesoid.kind.photo;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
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
 * Jednorázové zúžení fotek v okénku: volby od výchozího intervalu ořezaného sousedními nálezy po celý interval z nastavení a celý den a časová osa nálezu. Eventy zúžení
 * nemají.
 *
 * @param volby
 *            první je výchozí („Do sousedních“), u nálezu s časem předposlední celý interval a poslední celý den; prázdné bez zúžení
 * @param osa
 *            časová osa, null u nálezu bez času
 * @param osaDne
 *            časová osa volby „Celý den“ se všemi nálezy dne, null bez ní
 */
record ZuzeniFotek(List<Volba> volby, Osa osa, Osa osaDne) {

	static final ZuzeniFotek ZADNE = new ZuzeniFotek(List.of(), null, null);

	private static final int[] UZSI_MINUT = { 30, 60 };
	private static final DateTimeFormatter HODINY = DateTimeFormatter.ofPattern("H:mm");

	ZuzeniFotek {
		volby = List.copyOf(volby);
	}

	/**
	 * Volba zúžení: interval pro fotky s polohou a pro fotky bez polohy.
	 *
	 * @param celyDen
	 *            vybírá ze všech fotek dne, nejen z fotek u keše
	 */
	record Volba(String nazev, CasoveOkno okno, CasoveOkno oknoBezPolohy, boolean celyDen) {

		Volba(final String nazev, final CasoveOkno okno, final CasoveOkno oknoBezPolohy) {
			this(nazev, okno, oknoBezPolohy, false);
		}

		/** Volba z tažení konců pruhu na ose; platí do nového výběru. */
		static Volba vlastni(final CasoveOkno okno, final boolean celyDen) {
			return new Volba("Vlastní " + HODINY.format(okno.od()) + "–" + HODINY.format(okno.doCasu()), okno, okno, celyDen);
		}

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
	 * @param kese
	 *            keše nalezené v tomto čase, pro kartu keše
	 */
	record Znacka(LocalDateTime cas, String kod, String popis, List<Kes> kese) {

		Znacka {
			kese = List.copyOf(kese);
		}

		Znacka(final LocalDateTime cas, final String kod, final String popis) {
			this(cas, kod, popis, List.of());
		}
	}

	/**
	 * @param rozsah
	 *            celý interval kolem času nálezu nebo fotky z mapy
	 * @param nalez
	 *            nález okénka, null u fotky z mapy
	 * @param sousede
	 *            ostatní nálezy v rozsahu podle času; nálezy ve stejném čase mají jednu značku
	 * @param fotka
	 *            čas fotky z mapy, null u nálezu
	 */
	record Osa(CasoveOkno rozsah, Znacka nalez, List<Znacka> sousede, LocalDateTime fotka) {

		Osa {
			sousede = List.copyOf(sousede);
			if (nalez == null && fotka == null) {
				throw new IllegalArgumentException("Osa potřebuje nález nebo fotku");
			}
		}

		Osa(final CasoveOkno rozsah, final Znacka nalez, final List<Znacka> sousede) {
			this(rozsah, nalez, sousede, null);
		}

		/** Čas, kolem kterého osa je: nález, jinak fotka z mapy. */
		LocalDateTime stred() {
			return nalez != null ? nalez.cas() : fotka;
		}

		/** Rozsah zúžený na celé hodiny od prvního do posledního nálezu nebo fotky v něm. */
		Osa zuzenaNa(final List<FotkaVKatalogu> fotky) {
			LocalDateTime prvni = stred();
			LocalDateTime posledni = stred();
			final List<LocalDateTime> casy = new ArrayList<>();
			sousede.forEach(z -> casy.add(z.cas()));
			fotky.forEach(f -> casy.add(f.porizeno()));
			for (final LocalDateTime t : casy) {
				if (t != null && !t.isBefore(rozsah.od()) && t.isBefore(rozsah.doCasu())) {
					prvni = t.isBefore(prvni) ? t : prvni;
					posledni = t.isAfter(posledni) ? t : posledni;
				}
			}
			final LocalDateTime od = prvni.truncatedTo(ChronoUnit.HOURS);
			final LocalDateTime doCasu = posledni.truncatedTo(ChronoUnit.HOURS).plusHours(1).plusSeconds(1);
			return new Osa(new CasoveOkno(od.isBefore(rozsah.od()) ? rozsah.od() : od, doCasu.isAfter(rozsah.doCasu()) ? rozsah.doCasu() : doCasu), nalez, sousede, fotka);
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
			return new ZuzeniFotek(volby, null, null);
		}
		for (final int minut : UZSI_MINUT) {
			if (minut < nastaveni.hodin() * 60) {
				final CasoveOkno o = CasoveOkno.kolemCasu(stred.cas(), Duration.ofMinutes(minut));
				volby.add(new Volba(minut < 60 ? "±" + minut + " min" : "±" + minut / 60 + " h", o, o));
			}
		}
		volby.add(new Volba("Celé ±" + nastaveni.hodin() + " h", cele.okno(), cele.oknoBezPolohy()));
		final CasoveOkno den = new CasoveOkno(stred.cas().toLocalDate().atStartOfDay(), stred.cas().toLocalDate().plusDays(1).atStartOfDay());
		volby.add(new Volba("Celý den", den, den, true));
		final Znacka nalez = znacka(stred.cas(), kes);
		return new ZuzeniFotek(volby, new Osa(cele.okno(), nalez, ostatni(poradi, cele.okno(), stred.cas())), new Osa(den, nalez, ostatni(poradi, den, stred.cas())));
	}

	/**
	 * Zúžení kolem fotky z mapy: do sousedních nálezů, užší intervaly, interval z nastavení a celý den; na ose všechny nálezy v rozsahu. {@link #ZADNE} u fotky bez času.
	 */
	static ZuzeniFotek kolemFotky(final LocalDateTime cas, final PoradiNalezu poradi, final NastaveniFotekKNalezu nastaveni) {
		if (cas == null) {
			return ZADNE;
		}
		final CasoveOkno okoli = CasoveOkno.kolemCasu(cas, Duration.ofHours(nastaveni.hodin()));
		final List<Znacka> nalezy = ostatni(poradi, okoli, null);
		LocalDateTime od = okoli.od();
		LocalDateTime doCasu = okoli.doCasu();
		for (final Znacka z : nalezy) {
			if (!z.cas().isAfter(cas)) {
				od = z.cas();
			} else if (doCasu.equals(okoli.doCasu())) {
				doCasu = z.cas();
			}
		}
		final List<Volba> volby = new ArrayList<>();
		final CasoveOkno sousedni = new CasoveOkno(od, doCasu);
		volby.add(new Volba("Do sousedních nálezů", sousedni, sousedni));
		for (final int minut : UZSI_MINUT) {
			if (minut < nastaveni.hodin() * 60) {
				final CasoveOkno o = CasoveOkno.kolemCasu(cas, Duration.ofMinutes(minut));
				volby.add(new Volba(minut < 60 ? "±" + minut + " min" : "±" + minut / 60 + " h", o, o));
			}
		}
		volby.add(new Volba("±" + nastaveni.hodin() + " h", okoli, okoli));
		final CasoveOkno den = new CasoveOkno(cas.toLocalDate().atStartOfDay(), cas.toLocalDate().plusDays(1).atStartOfDay());
		volby.add(new Volba("Celý den", den, den, true));
		return new ZuzeniFotek(volby, new Osa(okoli, null, nalezy, cas), new Osa(den, null, ostatni(poradi, den, null), cas));
	}

	/** Značky nálezů v okně kromě času {@code nalezu} (null = všech); nálezy ve stejném čase mají jednu. */
	private static List<Znacka> ostatni(final PoradiNalezu poradi, final CasoveOkno okno, final LocalDateTime nalezu) {
		final Map<LocalDateTime, Znacka> podleCasu = new TreeMap<>();
		for (final Kes soused : poradi.nalezyV(okno)) {
			final LocalDateTime cas = DatumyKese.casNalezu(soused.getFountTime());
			if (cas != null && !cas.equals(nalezu)) {
				podleCasu.merge(cas, znacka(cas, soused), (a, b) -> new Znacka(cas, a.kod() + ", " + b.kod(), a.popis() + ", " + b.popis(), spolu(a.kese(), b.kese())));
			}
		}
		return List.copyOf(podleCasu.values());
	}

	private static Znacka znacka(final LocalDateTime cas, final Kes kes) {
		final String nazev = kes.getMainWpt() == null ? null : kes.getNazev();
		return new Znacka(cas, kes.getIdentifier(), nazev == null || nazev.isBlank() ? kes.getIdentifier() : kes.getIdentifier() + " " + nazev, List.of(kes));
	}

	private static List<Kes> spolu(final List<Kes> a, final List<Kes> b) {
		final List<Kes> vysledek = new ArrayList<>(a);
		vysledek.addAll(b);
		return vysledek;
	}
}
