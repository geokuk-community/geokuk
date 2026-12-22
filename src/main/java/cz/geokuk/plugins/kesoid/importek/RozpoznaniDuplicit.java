package cz.geokuk.plugins.kesoid.importek;

import java.io.File;
import java.util.*;

import cz.geokuk.plugins.kesoid.sestaveni.BodZdroje;
import cz.geokuk.plugins.kesoid.sestaveni.Nalez;

/**
 * Rozpoznání duplicit mezi záznamy jednoho načtení. Identitou je jméno bodu, vyhrává první přečtený záznam (zdroje se čtou od nejnovějšího). Prohraná kopie se dál
 * nezpracovává, zapamatuje se jen její nález. Jen z vlákna načítání.
 */
class RozpoznaniDuplicit {

	/** Jen jména, celé waypointy by při načítání zdvojnásobily potřebnou paměť. */
	private final Set<String> jmenaWaypointu = new HashSet<>(1023);
	/** Jména převzatá ze zobrazeného bagu (zamčená databáze); ty kešoidy patří i zobrazenému bagu a nemění se. */
	private final Set<String> prevzataJmena = new HashSet<>();
	/** Nálezy prohraných kopií: jméno → nejstarší nález. */
	private final Map<String, Nalez> nalezyDuplicit = new HashMap<>();
	/** Totéž po zdrojích, aby se nálezy daly příště vrátit, když zdroj s nimi nepůjde přečíst. */
	private final Map<File, Map<String, Nalez>> nalezyPodleZdroje = new HashMap<>();

	/**
	 * Rozhodne o bodu záznamu s platnými souřadnicemi.
	 *
	 * @return true, když jméno ještě nezná a záznam jde dál procákům; false u duplicity, jejíž nález si zapamatuje
	 */
	boolean pust(final BodZdroje bod) {
		if (jmenaWaypointu.add(bod.jmeno())) {
			return true;
		}
		final Nalez nalez = bod.nalez();
		if (nalez != null) {
			nalezyDuplicit.merge(bod.jmeno(), nalez, Nalez::starsi);
			if (bod.zdroj() != null) {
				nalezyPodleZdroje.computeIfAbsent(bod.zdroj().soubor(), f -> new HashMap<>()).merge(bod.jmeno(), nalez, Nalez::starsi);
			}
		}
		return false;
	}

	/** Jméno už je načtené nebo převzaté. */
	boolean zna(final String jmeno) {
		return jmenaWaypointu.contains(jmeno);
	}

	/**
	 * Převezme jméno waypointu ze zobrazeného bagu.
	 *
	 * @return true, když ho ještě nezná
	 */
	boolean prevezmiJmeno(final String jmeno) {
		if (jmenaWaypointu.add(jmeno)) {
			prevzataJmena.add(jmeno);
			return true;
		}
		return false;
	}

	/**
	 * Nálezy prohraných kopií zdroje z minulého načtení: u zamčeného zdroje se znovu sloučí, u zdroje z převzaté skupiny se jen předají dalšímu načtení (keše skupiny je už
	 * mají).
	 */
	void prevezmiNalezy(final File zdroj, final Map<String, Nalez> nalezy, final boolean sloucit) {
		if (nalezy == null || nalezy.isEmpty()) {
			return;
		}
		nalezyPodleZdroje.put(zdroj, new HashMap<>(nalezy));
		if (sloucit) {
			for (final Map.Entry<String, Nalez> e : nalezy.entrySet()) {
				nalezyDuplicit.merge(e.getKey(), e.getValue(), Nalez::starsi);
			}
		}
	}

	Map<String, Nalez> getNalezyDuplicit() {
		return nalezyDuplicit;
	}

	Set<String> getPrevzataJmena() {
		return prevzataJmena;
	}

	Map<File, Map<String, Nalez>> getNalezyPodleZdroje() {
		return nalezyPodleZdroje;
	}
}
