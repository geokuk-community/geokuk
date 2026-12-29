package cz.geokuk.plugins.kesoid.importek;

/** Stav jedné položky (souboru nebo databáze) zdroje. */
public enum StavZdroje {
	/** Zapnuto, v právě běžícím načítání na ni ještě nepřišla řada. */
	CEKA_NA_RADU("Čeká na načtení"),
	NACITA_SE("Načítá se"),
	/** Databázi drží zamčenou jiný program, načte se po uvolnění zámku. */
	CEKA_NA_ZAPIS("Zamčeno"),
	/** Soubor je jen v cloudu, načte se po stažení. */
	STAHUJE_SE("Stahuje se z cloudu"),
	NACTENO("Načteno"),
	/** Zdroj fotek se načetl, ale část jeho fotek je jen v cloudu a nečte se. */
	CAST_JEN_V_CLOUDU("Část fotek jen v cloudu"),
	CHYBA("Chyba čtení"),
	VYPNUTO("Vypnuto");

	private final String text;

	StavZdroje(final String text) {
		this.text = text;
	}

	public String getText() {
		return text;
	}
}
