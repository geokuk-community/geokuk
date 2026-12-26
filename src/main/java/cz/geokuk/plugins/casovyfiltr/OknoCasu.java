package cz.geokuk.plugins.casovyfiltr;

import java.time.Duration;

/** Šířka okna časového filtru na každou stranu od středu. Název konstanty se ukládá do nastavení. */
public enum OknoCasu {
	MIN15("15 min", Duration.ofMinutes(15)),
	HODINA("1 h", Duration.ofHours(1)),
	HODINY3("3 h", Duration.ofHours(3)),
	HODIN12("12 h", Duration.ofHours(12)),
	DEN("1 den", Duration.ofDays(1)),
	DNY2("2 dny", Duration.ofDays(2)),
	TYDEN("týden", Duration.ofDays(7)),
	MESIC("měsíc", Duration.ofDays(30)),
	ROK("rok", Duration.ofDays(365)),
	LET5("5 let", Duration.ofDays(5 * 365)),
	VSE("vše", null);

	private final String popis;
	private final Duration okoli;

	OknoCasu(final String popis, final Duration okoli) {
		this.popis = popis;
		this.okoli = okoli;
	}

	public String popis() {
		return popis;
	}

	/** Okolí středu na každou stranu, null u {@link #VSE}. */
	public Duration okoli() {
		return okoli;
	}

	/** Posun šipkou: šířka celého okna, u {@link #VSE} rok. */
	public Duration krok() {
		return okoli == null ? Duration.ofDays(365) : okoli.multipliedBy(2);
	}

	public OknoCasu sirsi() {
		return values()[Math.min(ordinal() + 1, values().length - 1)];
	}

	public OknoCasu uzsi() {
		return values()[Math.max(ordinal() - 1, 0)];
	}
}
