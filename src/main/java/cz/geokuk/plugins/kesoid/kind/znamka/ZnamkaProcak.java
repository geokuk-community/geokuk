package cz.geokuk.plugins.kesoid.kind.znamka;

import java.util.*;
import java.util.function.Consumer;

import cz.geokuk.plugins.kesoid.EKesVztah;
import cz.geokuk.plugins.kesoid.importek.*;
import cz.geokuk.plugins.kesoid.kind.ZaznamProcak;
import cz.geokuk.plugins.kesoid.sestaveni.KesoidyBuilder;
import cz.geokuk.plugins.kesoid.sestaveni.Zdroj;
import cz.geokuk.util.procak.EProcakResult;
import lombok.extern.slf4j.Slf4j;

/**
 * Sbírá známky z feedu a řádky sbírky, kešoidy vytvoří až na konci načtení, když je feed i aspoň jeden soubor sbírky. Feed a soubory sbírky jsou jedna
 * skupina zdrojů (vazba {@value #VAZBA}): změna kteréhokoli přečte znovu všechny.
 */
@Slf4j
class ZnamkaProcak implements ZaznamProcak {

	static final String VAZBA = "turisticke-znamky";
	static final String SYM = "Turistická známka";

	/** Co načtení zjistilo o známkách. */
	record Vysledek(boolean sbirka, boolean feed, int znamek, int nesparovanych) {}

	private final KesoidyBuilder builder;
	/** Kam ohlásit výsledek načtení, null bez hlášení. Volá se z vlákna načítání. */
	private final Consumer<Vysledek> hlaseni;

	private final Set<Zdroj> ohlaseneZdroje = Collections.newSetFromMap(new IdentityHashMap<>());
	private final List<ZnamkaZFeedu> feed = new ArrayList<>();
	private final List<ZnamkaZeSbirky> sbirka = new ArrayList<>();
	private boolean bylFeed;
	private boolean bylaSbirka;

	ZnamkaProcak(final KesoidyBuilder builder, final Consumer<Vysledek> hlaseni) {
		this.builder = builder;
		this.hlaseni = hlaseni;
	}

	@Override
	public EProcakResult process(final Zaznam zaznam) {
		switch (zaznam) {
		case ZnamkaZFeedu z -> {
			bylFeed = true;
			feed.add(z);
		}
		case SouborSbirkyZnamek s -> bylaSbirka = true;
		case ZnamkaZeSbirky r -> {
			bylaSbirka = true;
			sbirka.add(r);
		}
		default -> {
			return EProcakResult.NEVER;
		}
		}
		vazba(zaznam.bod().zdroj());
		return EProcakResult.DONE;
	}

	/** Každý zdroj známek ohlásí vazbu jednou. */
	private void vazba(final Zdroj zdroj) {
		if (zdroj != null && ohlaseneZdroje.add(zdroj)) {
			builder.vazba(zdroj, VAZBA);
		}
	}

	@Override
	public void roundDone() {}

	@Override
	public void allDone() {
		if (!bylFeed && !bylaSbirka) {
			return; // známky nikdo nemá, nebo se skupina převzala z minula
		}
		Vysledek vysledek;
		if (!bylaSbirka || !bylFeed) {
			vysledek = new Vysledek(bylaSbirka, bylFeed, 0, 0);
		} else {
			final ParovaniSbirky parovani = new ParovaniSbirky(feed);
			sbirka.forEach(parovani::pridej);
			for (final ZnamkaZFeedu z : feed) {
				vytvor(z, parovani.stav(z.id()));
			}
			if (parovani.nesparovanych() > 0) {
				log.info("Turistické známky: {} řádků sbírky nemá známku ve feedu (výroční, zrušené, jiný název).", parovani.nesparovanych());
			}
			vysledek = new Vysledek(true, true, feed.size(), parovani.nesparovanych());
		}
		if (hlaseni != null) {
			hlaseni.accept(vysledek);
		}
	}

	private void vytvor(final ZnamkaZFeedu z, final ParovaniSbirky.Stav stav) {
		final Znamka znamka = new Znamka();
		znamka.setIdentifier(z.bod().jmeno());
		znamka.setUrl(z.odkazDetail());
		znamka.setId(z.id());
		znamka.setKodZeme(z.kodZeme());
		znamka.setNazevZeme(z.nazevZeme());
		znamka.setCislo(z.cislo());
		znamka.setPopis(z.popis());
		znamka.setOdkazWeb(z.odkazWeb());
		znamka.setOdkazWikipedie(z.odkazWikipedie());
		znamka.setOdkazFacebook(z.odkazFacebook());
		znamka.setObrazek(z.obrazek());
		znamka.setProdejniMista(z.prodejniMista());
		if (stav != null) {
			znamka.setPocetPodob(stav.pocetPodob());
			znamka.setBylJsemZde(stav.bylJsemZde());
		}
		znamka.setVztahx(znamka.getPocetPodob() > 0 ? EKesVztah.FOUND : EKesVztah.NORMAL);
		builder.kesoid(znamka, ZnamkaPlugin.ZNAMKA, z.bod())
				.nazev(nazev(z))
				.sym(SYM)
				.hotovo();
	}

	/** „No. 1 Praděd“, jak známky číslují oficiální stránky. */
	static String nazev(final ZnamkaZFeedu z) {
		final String nazev = z.bod().nazev() == null ? "" : z.bod().nazev();
		return z.cislo() > 0 ? "No. " + z.cislo() + " " + nazev : nazev;
	}
}
