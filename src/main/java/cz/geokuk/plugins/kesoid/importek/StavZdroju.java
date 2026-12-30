package cz.geokuk.plugins.kesoid.importek;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/** Neměnný snímek stavu všech položek zdrojů, seřazený podle typu, názvu a cesty. */
public final class StavZdroju {
	public static final StavZdroju PRAZDNY = new StavZdroju(Collections.emptyList());

	private final List<StavPolozky> polozky;
	private final Map<TypZdroje, String> problemySlozek;
	private final Map<File, Long> zmeny;

	StavZdroju(final List<StavPolozky> polozky) {
		this(polozky, Collections.<TypZdroje, String>emptyMap(), Collections.<File, Long>emptyMap());
	}

	StavZdroju(final List<StavPolozky> polozky, final Map<TypZdroje, String> problemySlozek, final Map<File, Long> zmeny) {
		this.polozky = Collections.unmodifiableList(new ArrayList<>(polozky));
		this.problemySlozek = problemySlozek;
		this.zmeny = zmeny;
	}

	/** Hodnota {@link #getZmena}: jiný program do databáze právě zapisuje, odpočet stojí. */
	public static final long ZMENA_ZAPIS = Long.MAX_VALUE;
	/** Hodnota {@link #getZmena}: čte se jen tato databáze a porovnává se s minulým načtením. */
	public static final long ZMENA_KONTROLA = Long.MIN_VALUE;

	/**
	 * Změna databáze, do které zapisoval jiný program: kdy se zkontroluje (čas v ms), {@link #ZMENA_ZAPIS}, {@link #ZMENA_KONTROLA}; null, když žádná změna nečeká.
	 */
	public Long getZmena(final File soubor) {
		return zmeny.get(soubor);
	}

	/**
	 * Kdy se změněné databáze opravdu zkontrolují a načtou: až uplyne okno poslední z nich. {@link #ZMENA_ZAPIS}, dokud do některé zapisuje jiný program;
	 * {@link #ZMENA_KONTROLA}, když žádná nečeká.
	 */
	public long kontrolaZmenenych() {
		long posledni = ZMENA_KONTROLA;
		for (final long kdy : zmeny.values()) {
			posledni = Math.max(posledni, kdy);
		}
		return posledni;
	}

	/** Některá změna čeká na načtení. */
	public boolean maZmeny() {
		return !zmeny.isEmpty();
	}

	/** Proč aktivní datová složka typu nedává žádné položky (neexistuje, není čitelná, je prázdná); null, když je v pořádku. */
	public String getProblemSlozky(final TypZdroje typ) {
		return problemySlozek.get(typ);
	}

	public List<StavPolozky> getPolozky() {
		return polozky;
	}

	public List<StavPolozky> getPolozky(final TypZdroje typ) {
		final List<StavPolozky> vysledek = new ArrayList<>();
		for (final StavPolozky p : polozky) {
			if (p.getTyp() == typ) {
				vysledek.add(p);
			}
		}
		return vysledek;
	}

	/** Je zapnutá aspoň jedna položka typu. */
	public boolean isTypZapnut(final TypZdroje typ) {
		return polozky.stream().anyMatch(p -> p.getTyp() == typ && p.isNacitat());
	}

	/** Je zapnutá každá položka typu (typ aspoň jednu má). */
	public boolean isCelyTypZapnut(final TypZdroje typ) {
		final List<StavPolozky> typove = getPolozky(typ);
		return !typove.isEmpty() && typove.stream().allMatch(StavPolozky::isNacitat);
	}

	/**
	 * Postup načítání typu v procentech: postup načítaných položek vážený velikostí na disku, aby malá čekající položka nestáhla velkou rozečtenou na polovinu. Bez
	 * známé velikosti prostý průměr.
	 */
	public int getPostupTypu(final TypZdroje typ) {
		int soucet = 0;
		int pocet = 0;
		double vazeny = 0;
		long velikost = 0;
		for (final StavPolozky p : getPolozky(typ)) {
			if (p.isNacitat()) {
				final int postup = p.getStav() == StavZdroje.NACITA_SE ? p.getPostup() : p.getStav() == StavZdroje.CEKA_NA_RADU ? 0 : 100;
				soucet += postup;
				pocet++;
				final long v = Math.max(0, p.getVelikostNaDisku());
				vazeny += (double) v * postup;
				velikost += v;
			}
		}
		if (pocet == 0) {
			return 0;
		}
		if (velikost == 0) {
			return soucet / pocet;
		}
		// Zaokrouhlené 100 % by ukazovalo hotovo, i když se malá položka ještě čte.
		return (int) Math.min(Math.round(vazeny / velikost), soucet == 100 * pocet ? 100 : 99);
	}

	/**
	 * Stav přepínače typu podle zapnutých položek: načítání (i čekání na řadu), pak chyba, pak čekání na zápis, pak stahování z cloudu, jinak načteno; bez zapnuté položky vypnuto.
	 * Načítání má přednost, aby trvale vadný soubor nezakryl, že se ostatní soubory typu právě načítají.
	 */
	public StavZdroje getStavTypu(final TypZdroje typ) {
		boolean zapnuto = false;
		boolean cekaNaZapis = false;
		boolean stahuje = false;
		boolean nacita = false;
		boolean chyba = false;
		boolean castVCloudu = false;
		for (final StavPolozky p : polozky) {
			if (p.getTyp() != typ || !p.isNacitat()) {
				continue;
			}
			zapnuto = true;
			switch (p.getStav()) {
			case CHYBA:
				chyba = true;
				break;
			case CEKA_NA_ZAPIS:
				cekaNaZapis = true;
				break;
			case STAHUJE_SE:
				stahuje = true;
				break;
			case CAST_JEN_V_CLOUDU:
				castVCloudu = true;
				break;
			case NACITA_SE:
			case CEKA_NA_RADU:
				nacita = true;
				break;
			default:
				break;
			}
		}
		if (!zapnuto) {
			return StavZdroje.VYPNUTO;
		}
		return nacita ? StavZdroje.NACITA_SE : chyba ? StavZdroje.CHYBA : cekaNaZapis ? StavZdroje.CEKA_NA_ZAPIS : stahuje ? StavZdroje.STAHUJE_SE : castVCloudu ? StavZdroje.CAST_JEN_V_CLOUDU : StavZdroje.NACTENO;
	}

	/** Stav zaškrtávátka typu: zapnuto, vypnuto (typ vypnutý nebo žádná zapnutá položka), částečně (některé položky mají vlastní volbu vypnuto). */
	public enum StavVyberu {
		ZAPNUTO, CASTECNE, VYPNUTO
	}

	public StavVyberu getStavVyberuTypu(final TypZdroje typ) {
		final List<StavPolozky> typove = getPolozky(typ);
		if (typove.isEmpty() || typove.get(0).isTypVypnut()) {
			return StavVyberu.VYPNUTO;
		}
		final long zapnutych = typove.stream().filter(StavPolozky::isZapnuto).count();
		return zapnutych == 0 ? StavVyberu.VYPNUTO : zapnutych == typove.size() ? StavVyberu.ZAPNUTO : StavVyberu.CASTECNE;
	}

	/** Některá zapnutá položka se načítá nebo čeká na řadu. */
	public boolean isNacitaSe() {
		return polozky.stream().anyMatch(p -> p.isNacitat() && (p.getStav() == StavZdroje.NACITA_SE || p.getStav() == StavZdroje.CEKA_NA_RADU));
	}
}
