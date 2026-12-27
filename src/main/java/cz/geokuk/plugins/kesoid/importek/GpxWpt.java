/**
 *
 */
package cz.geokuk.plugins.kesoid.importek;

import java.util.regex.Pattern;

import cz.geokuk.core.coordinates.Wgs;
import cz.geokuk.plugins.kesoid.sestaveni.*;

/** Nativní záznam GPX: waypoint, jak ho přečte parser, postupně po elementech. */
public final class GpxWpt implements Zaznam {
	/** Symbol nalezené keše v GPX, podle něj se pozná nález. */
	static final String GEOCACHE_FOUND = "Geocache Found";

	public String desc;
	public String cmt;
	public String sym;
	public String time;
	public String name;
	public Wgs wgs;

	public Groundspeak groundspeak = null;
	public String type;

	public final GpxLink link = new GpxLink();
	public final Gpxg gpxg = new Gpxg();
	public double ele;

	/** Jméno vydal vstup načítání, zdroj žádné neměl. */
	public boolean jmenoVygenerovane;

	/** Zdroj, ze kterého waypoint je; záznam se může zpracovat až po přečtení dalších zdrojů. */
	public Zdroj zdroj;

	private BodZdroje bod;

	/*
	 * (non-Javadoc)
	 *
	 * @see java.lang.Object#toString()
	 */
	@Override
	public String toString() {
		return "GpxWpt [name=" + name + ", sym=" + sym + ", type=" + type + ", wgs=" + wgs + ", cmt=" + cmt + ", desc=" + desc + ", time=" + time + ", link=" + link + ", groundspeak=" + groundspeak
				+ "]";
	}

	/**
	 * Údaje bodu společné všem formátům. Spočítají se jednou, poprvé se smí zavolat až po doplnění jména a zdroje.
	 */
	@Override
	public BodZdroje bod() {
		if (bod == null) {
			final Nalez nalez = GEOCACHE_FOUND.equals(sym) ? new Nalez(datumNalezu() == null ? "" : datumNalezu()) : null;
			bod = new BodZdroje(name, jmenoVygenerovane, wgs, urciNazev(), urciVysku(), nalez, zdroj);
		}
		return bod;
	}

	private static final Pattern BEZ_ZONY = Pattern.compile("\\d{4}-\\d{2}-\\d{2}T[\\d:.]+");

	/** Datum nálezu z rozšíření GeoGetu, a když tam není, den z uživatelova logu; null, když není ani jeden. */
	public String datumNalezu() {
		if (gpxg.found != null && !gpxg.found.isBlank() || groundspeak == null || groundspeak.denNalezuZLogu == null) {
			return gpxg.found;
		}
		// Čas logu není čas nálezu, bez zóny se proto nechá jen den; se zónou je potřeba celý, aby šel den převést do místního času.
		final String log = groundspeak.denNalezuZLogu;
		return BEZ_ZONY.matcher(log).matches() ? log.substring(0, 10) : log;
	}

	private Vyska urciVysku() {
		if (ele != 0) {
			return new Vyska.Znama((int) ele);
		} else {
			return gpxg.elevation == 0 ? Vyska.NEUVEDENA : new Vyska.Znama(gpxg.elevation);
		}
	}

	private String urciNazev() {
		String s;
		if (desc == null) {
			if (cmt == null) {
				s = "?";
			} else {
				s = cmt;
			}
		} else {
			if (cmt == null) {
				s = desc;
			} else {
				if (cmt.toLowerCase().contains(desc.toLowerCase())) {
					s = desc;
				} else {
					s = desc + ", " + cmt;
				}
			}
		}
		return s;
	}
}
