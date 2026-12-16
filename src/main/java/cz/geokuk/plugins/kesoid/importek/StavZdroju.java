package cz.geokuk.plugins.kesoid.importek;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/** Neměnný snímek stavu všech položek zdrojů, seřazený podle typu, názvu a cesty. */
public final class StavZdroju {
	public static final StavZdroju PRAZDNY = new StavZdroju(Collections.emptyList());

	private final List<StavPolozky> polozky;
	private final Map<TypZdroje, String> problemySlozek;

	StavZdroju(final List<StavPolozky> polozky) {
		this(polozky, Collections.<TypZdroje, String>emptyMap());
	}

	StavZdroju(final List<StavPolozky> polozky, final Map<TypZdroje, String> problemySlozek) {
		this.polozky = Collections.unmodifiableList(new ArrayList<>(polozky));
		this.problemySlozek = problemySlozek;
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
	 * Stav přepínače typu podle zapnutých položek: načítání (i čekání na řadu), pak chyba, pak čekání na zápis, jinak načteno; bez zapnuté položky vypnuto.
	 * Načítání má přednost, aby trvale vadný soubor nezakryl, že se ostatní soubory typu právě načítají.
	 */
	public StavZdroje getStavTypu(final TypZdroje typ) {
		boolean zapnuto = false;
		boolean cekaNaZapis = false;
		boolean nacita = false;
		boolean chyba = false;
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
		return nacita ? StavZdroje.NACITA_SE : chyba ? StavZdroje.CHYBA : cekaNaZapis ? StavZdroje.CEKA_NA_ZAPIS : StavZdroje.NACTENO;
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
