package cz.geokuk.plugins.kesoid;

import java.util.function.Predicate;

import cz.geokuk.plugins.kesoid.genetika.QualAlelaNames;
import cz.geokuk.plugins.vylety.VyletModel;

public class KesoidFilterModel {

	// Mění se z EDT, čte i vlákno filtrování; stačí viditelnost nových referencí.
	private volatile FilterDefinition filterDefinition;
	private volatile QualAlelaNames jmenaNechtenychAlel;

	/** Další podmínka přidaná ke všem ostatním; null = žádná. */
	private volatile Predicate<Kesoid> doplnkovyFiltr;

	/** Které fotky se zobrazí; null = všechny. */
	private volatile Predicate<Kesoid> filtrFotek;

	/** Časový filtr fotek a nálezů; null = bez něj. */
	private volatile Predicate<Kesoid> filtrCasu;

	private VyletModel vyletModel;

	public KesoidFilterModel() {}

	KesoidFilter createKesoidFilter() {
		return new KesoidFilter(filterDefinition, jmenaNechtenychAlel, vyletModel).doplnkovy(zaroven(zaroven(doplnkovyFiltr, filtrFotek), filtrCasu));
	}

	private static Predicate<Kesoid> zaroven(final Predicate<Kesoid> a, final Predicate<Kesoid> b) {
		return a == null ? b : b == null ? a : a.and(b);
	}

	public Predicate<Kesoid> getFiltrFotek() {
		return filtrFotek;
	}

	public void setFiltrFotek(final Predicate<Kesoid> filtrFotek) {
		this.filtrFotek = filtrFotek;
	}

	public Predicate<Kesoid> getFiltrCasu() {
		return filtrCasu;
	}

	public void setFiltrCasu(final Predicate<Kesoid> filtrCasu) {
		this.filtrCasu = filtrCasu;
	}

	public Predicate<Kesoid> getDoplnkovyFiltr() {
		return doplnkovyFiltr;
	}

	public void setDoplnkovyFiltr(final Predicate<Kesoid> doplnkovyFiltr) {
		this.doplnkovyFiltr = doplnkovyFiltr;
	}

	/**
	 * @return the filterDefinition
	 */
	public FilterDefinition getFilterDefinition() {
		return filterDefinition;
	}

	/**
	 * @return the jmenaNechtenychAlel
	 */
	public QualAlelaNames getJmenaNechtenychAlel() {
		return jmenaNechtenychAlel;
	}

	public void inject(final VyletModel vyletModel) {
		this.vyletModel = vyletModel;
	}



	/**
	 * @param filterDefinition
	 *            the filterDefinition to set
	 */
	public void setFilterDefinition(final FilterDefinition filterDefinition) {
		this.filterDefinition = filterDefinition;
	}

	/**
	 * @param jmenaNechtenychAlel
	 *            the jmenaNechtenychAlel to set
	 */
	public void setJmenaNechtenychAlel(final QualAlelaNames jmenaNechtenychAlel) {
		this.jmenaNechtenychAlel = jmenaNechtenychAlel;
	}

}
