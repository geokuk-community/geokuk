package cz.geokuk.plugins.kesoid.importek;

/** Druh zdroje keší podle toho, ze které datové složky soubor pochází. */
public enum TypZdroje {
	GPX("GPX"), GEOGET("GeoGet"), GSAK("GSAK"), OPENSAK("OpenSAK"), FOTKY("Fotky");

	private final String nazev;

	TypZdroje(final String nazev) {
		this.nazev = nazev;
	}

	public String getNazev() {
		return nazev;
	}

	/** Zdroje typu jsou databáze jiného programu, který do nich může zrovna zapisovat. */
	boolean jeDatabaze() {
		return this == GEOGET || this == GSAK || this == OPENSAK;
	}
}
