package cz.geokuk.plugins.kesoid.kind.znamka;

import java.util.*;
import java.util.function.Consumer;

import cz.geokuk.plugins.kesoid.EKesVztah;
import cz.geokuk.plugins.kesoid.importek.*;
import cz.geokuk.plugins.kesoid.kind.ZaznamProcak;
import cz.geokuk.plugins.kesoid.sestaveni.BodZdroje;
import cz.geokuk.plugins.kesoid.sestaveni.KesoidBuilder;
import cz.geokuk.plugins.kesoid.sestaveni.KesoidyBuilder;
import cz.geokuk.plugins.kesoid.sestaveni.Vyska;
import cz.geokuk.plugins.kesoid.sestaveni.Zdroj;
import cz.geokuk.util.procak.EProcakResult;
import lombok.extern.slf4j.Slf4j;

/**
 * Sbírá známky z feedu, řádky sbírky a řádky známek z GeoGetu, kešoidy známek a prodejních míst vytvoří až na konci načtení, když je feed i sbírka (aspoň jeden soubor
 * sbírky nebo známka v GeoGetu). Řádky známek z GeoGetu se nezobrazí jako keše; z českých se vezme nález. Feed, soubory sbírky a databáze GeoGetu se známkami jsou jedna
 * skupina zdrojů (vazba {@value #VAZBA}): změna kteréhokoli přečte znovu všechny.
 */
@Slf4j
class ZnamkaProcak implements ZaznamProcak {

	static final String VAZBA = "turisticke-znamky";
	static final String SYM = "Turistická známka";
	static final String SYM_MISTA = "Prodejní místo";

	/** Co načtení zjistilo o známkách. */
	record Vysledek(boolean sbirka, boolean feed, int znamek, int nesparovanych) {}

	private final KesoidyBuilder builder;
	/** Kam ohlásit výsledek načtení, null bez hlášení. Volá se z vlákna načítání. */
	private final Consumer<Vysledek> hlaseni;

	private final Set<Zdroj> ohlaseneZdroje = Collections.newSetFromMap(new IdentityHashMap<>());
	private final List<ZnamkaZFeedu> feed = new ArrayList<>();
	private final List<ZnamkaZeSbirky> sbirka = new ArrayList<>();
	private final List<GeogetKes> nalezyVGeogetu = new ArrayList<>();
	/** Řádky známek z GeoGetu, které nejsou nalezené české známky (nenalezené, putovní, výroční…); jen skryté. */
	private int skrytychVGeogetu;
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
		case GeogetKes k when k.jeZnamka() -> {
			bylaSbirka = true;
			if (k.nalezeno() != 0 && KodZnamkyGeogetu.cisloCeske(k.bod().jmeno()) > 0) {
				nalezyVGeogetu.add(k);
			} else {
				skrytychVGeogetu++;
			}
		}
		case GeogetWpt w when KodZnamkyGeogetu.je(w.kodKese()) -> {
			// waypoint řádku známky se jen skryje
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
			nalezyVGeogetu.forEach(parovani::pridej);
			final ProdejniMistaZnamek mista = new ProdejniMistaZnamek();
			for (final ZnamkaZFeedu z : feed) {
				mista.pridej(z, vytvor(z, parovani.stav(z.id()), parovani.nalezyVGeogetu(z.id())));
			}
			// Místa až po všech známkách: ve stejném bodě se známka kreslí nad místem a myš ji vybere. Vztah místa potřebuje stav sbírky všech jeho známek.
			final List<ProdejniMistaZnamek.SebraneMisto> naMapu = mista.mista();
			naMapu.forEach(this::vytvorMisto);
			for (final ProdejniMistaZnamek.SebraneMisto m : naMapu) {
				for (final Znamka z : m.znamky()) {
					z.oznacMistoNaMape(m.id());
				}
			}
			log.info("Turistické známky: {} známek, {} prodejních míst na mapě, {} míst bez souřadnic, vynecháno {} výskytů systémových míst a {} bez id.",
					feed.size(), naMapu.size(), mista.bezSouradnic(), mista.systemovych(), mista.bezId());
			if (parovani.nesparovanych() > 0) {
				log.info("Turistické známky: {} řádků sbírky nemá známku ve feedu (výroční, zrušené, jiný název).", parovani.nesparovanych());
			}
			if (!nalezyVGeogetu.isEmpty() || skrytychVGeogetu > 0) {
				log.info("Turistické známky z GeoGetu: {} nálezů, z nich {} bez známky ve feedu, {} dalších řádků známek skryto.", nalezyVGeogetu.size(),
						parovani.nesparovanychVGeogetu(), skrytychVGeogetu);
			}
			vysledek = new Vysledek(true, true, feed.size(), parovani.nesparovanych());
		}
		if (hlaseni != null) {
			hlaseni.accept(vysledek);
		}
	}

	/** Vytvoří kešoid známky a vrátí ho; zorder zůstává výchozí (OTHER). */
	private Znamka vytvor(final ZnamkaZFeedu z, final ParovaniSbirky.Stav stav, final List<NalezVGeogetu> nalezy) {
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
		znamka.setNalezyVGeogetu(nalezy);
		znamka.setVztahx(znamka.mam() ? EKesVztah.FOUND : EKesVztah.NORMAL);
		builder.kesoid(znamka, ZnamkaPlugin.ZNAMKA, z.bod())
				.nazev(nazev(z))
				.sym(SYM)
				.hotovo();
		return znamka;
	}

	/**
	 * Kešoid prodejního místa a jeho souvislosti se známkami, které prodává. Bod i ohlášení mají zdroj feedu, aby se místo převzalo z minula spolu se známkami; vazba
	 * zdrojů proto není potřeba a ohlášení v allDone je v pořádku. Kód známky je identifikátor jejího kešoidu (jméno bodu z feedu).
	 */
	private void vytvorMisto(final ProdejniMistaZnamek.SebraneMisto m) {
		final ProdejniMisto misto = new ProdejniMisto();
		misto.setIdentifier(ProdejniMisto.PREFIX_JMENA + m.id());
		misto.setId(m.id());
		misto.setWeb(m.web());
		misto.spocitejZ(m.znamky());
		misto.setVztahx(misto.getPocetNemam() == 0 ? EKesVztah.FOUND : EKesVztah.NORMAL);
		final BodZdroje bod = new BodZdroje(misto.getIdentifier(), false, m.wgs(), m.nazev(), Vyska.NEUVEDENA, null, m.zdroj());
		final KesoidBuilder<ProdejniMisto> kb = builder.kesoid(misto, ZnamkaPlugin.PRODEJNI_MISTO, bod).sym(SYM_MISTA);
		kb.hotovo();
		for (final Znamka z : m.znamky()) {
			kb.souvisi(ZnamkaPlugin.PRODEJ, z.getIdentifier(), m.zdroj());
		}
	}

	/** „No. 1 Praděd“, jak známky číslují oficiální stránky. */
	static String nazev(final ZnamkaZFeedu z) {
		final String nazev = z.bod().nazev() == null ? "" : z.bod().nazev();
		return z.cislo() > 0 ? "No. " + z.cislo() + " " + nazev : nazev;
	}
}
