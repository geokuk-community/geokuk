package cz.geokuk.plugins.kesoid.mapicon;

import java.util.*;

import cz.geokuk.plugins.kesoid.genetika.Alela;
import cz.geokuk.plugins.kesoid.genetika.Gen;
import lombok.Getter;

/**
 * Definice ikony.
 *
 * @author Martin Veverka
 *
 */
public class IconDef {
	static final int VYCHOZI_PRIORITA = 5;

	/** URL s definičním souborem, může to být obrázek, ale i properties s definicí */
	IkonDrawingProperties idp;
	public int priorita;

	// Jen jedna je nastavena. Před rozbalením je to alelyx, po rozbalení subdefs
	private Set<Alela> alelyx;
	private Set<IconSubDef> subdefs;

	// Alela symbolu. Je to redundantní informace, pomůže však pro zkrácení vykreslovací fronty.
	// Selektivní Alela musí být obsažena v alelách.
	@Getter
	private Alela selektivniAlela;



	@Override
	public String toString() {
		return String.valueOf(idp.url);
	}

	Set<Alela> getAlelyx() {
		return alelyx;
	}

	synchronized Set<IconSubDef> getSubdefs() {
		if (subdefs == null) {
			subdefs = rozmnoz(alelyx);
			alelyx = null;
		}
		return subdefs;
	}

	void setAlelyx(final Set<Alela> alelyx) {
		this.alelyx = alelyx;
	}

	/**
	 * Rozmnoží alely tak, aby ve výsledných množinách byla pro každý gen jedna alela. Každá kombinace vznikne jednou, {@link Vrstva} s tím při výběru ikony počítá.
	 */
	private static Set<IconSubDef> rozmnoz(final Set<Alela> alely) {
		final Map<Gen, Set<Alela>> podleGenu = new HashMap<>();
		for (final Alela alela : alely) {
			podleGenu.computeIfAbsent(alela.getGen(), gen -> new HashSet<>()).add(alela);
		}
		List<Set<Alela>> kombinace = Collections.singletonList(Collections.emptySet());
		for (final Set<Alela> alelyGenu : podleGenu.values()) {
			final List<Set<Alela>> dalsi = new ArrayList<>();
			for (final Set<Alela> zaklad : kombinace) {
				for (final Alela alela : alelyGenu) {
					final Set<Alela> s = new HashSet<>(zaklad);
					s.add(alela);
					dalsi.add(s);
				}
			}
			kombinace = dalsi;
		}
		final Set<IconSubDef> vysledek = new HashSet<>();
		for (final Set<Alela> s : kombinace) {
			vysledek.add(new IconSubDef(s));
		}
		return vysledek;
	}

	void setSelektivniAlela(final Alela selektivniAlela) {
		assert selektivniAlela == null || alelyx.contains(selektivniAlela) : "Alela neni mezi ostatnimi: " +selektivniAlela + alelyx;
		this.selektivniAlela = selektivniAlela;
	}
}
