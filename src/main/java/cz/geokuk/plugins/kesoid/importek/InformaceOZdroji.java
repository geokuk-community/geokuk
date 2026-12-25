package cz.geokuk.plugins.kesoid.importek;

import java.io.File;
import java.util.*;

import cz.geokuk.util.file.KeFile;

public class InformaceOZdroji {
	/** Složky před soubory, pak podle jména. Složka se pozná podle potomků, aby se řazení neptalo disku. */
	private static final Comparator<InformaceOZdroji> PORADI = Comparator.<InformaceOZdroji, Boolean> comparing(i -> i.children.isEmpty())
			.thenComparing(i -> i.jmenoZdroje.getFile().getName(), String.CASE_INSENSITIVE_ORDER);

	public final KeFile jmenoZdroje;
	public int pocetWaypointuCelkem;
	public int pocetWaypointuBranych;
	public int pocetWaypointuCelkemChildren;
	public int pocetWaypointuBranychChildren;
	public final boolean nacteno;

	private final List<InformaceOZdroji> children = new ArrayList<>();

	public InformaceOZdroji parent;

	public InformaceOZdroji(final KeFile jmenoZdroje, final boolean nacteno) {
		this.jmenoZdroje = jmenoZdroje;
		this.nacteno = nacteno;
	}

	public void addChild(final InformaceOZdroji child) {
		children.add(child);
	}

	/** Seřadí potomky ve všech úrovních; volá se až po přidání všech, řazení po každém přidání by u tisíců souborů trvalo sekundy. */
	void serad() {
		children.sort(PORADI);
		children.forEach(InformaceOZdroji::serad);
	}

	public String getDisplayName() {
		if (parent.parent != null) {
			return parent.jmenoZdroje.getFile().toPath().relativize(jmenoZdroje.getFile().toPath()).toString();
		} else {
			return jmenoZdroje.getFile().getAbsolutePath();
		}
	}

	public List<InformaceOZdroji> getChildren() {
		return Collections.unmodifiableList(children);
	}

	public long getLastModified() {
		return jmenoZdroje.getLastModified();
	}

	public int getPocetWaypointuBranychSDetmi() {
		return pocetWaypointuBranych + pocetWaypointuBranychChildren;
	}

	public int getPocetWaypointuCelkemSDetmi() {
		return pocetWaypointuCelkem + pocetWaypointuCelkemChildren;
	}

	/**
	 * Rekuzivně vypíše intormace
	 *
	 * @param maToBytParent
	 */
	public void print(final String odsazovac, final InformaceOZdroji maToBytParent) {
		final String parentProblem = parent == maToBytParent ? "" : "!!!  NESEDI PARENT: " + parent + " <> " + maToBytParent;
		System.out.println(odsazovac + jmenoZdroje.getFile() + parentProblem);
		for (final InformaceOZdroji info : getChildren()) {
			info.print(odsazovac + "  ", this);
		}
	}

	public InformaceOZdroji removeChild(final int index) {
		final InformaceOZdroji odebranec = children.remove(index);
		odebranec.parent = null;
		return odebranec;
	}

	public int remplaceChild(final InformaceOZdroji iozOld, final InformaceOZdroji iozNew) {
		final int index = children.indexOf(iozOld);
		children.set(index, iozNew);
		return index;
	}

	@Override
	public String toString() {
		return jmenoZdroje.toString();
	}

	void spocitejSiPocetWaipointuChildren() {
		pocetWaypointuBranychChildren = 0;
		pocetWaypointuCelkemChildren = 0;
		for (final InformaceOZdroji ioz : children) {
			ioz.spocitejSiPocetWaipointuChildren();
			pocetWaypointuBranychChildren += ioz.getPocetWaypointuBranychSDetmi();
			pocetWaypointuCelkemChildren += ioz.getPocetWaypointuCelkemSDetmi();
		}

	}
}