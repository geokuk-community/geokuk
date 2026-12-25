/**
 *
 */
package cz.geokuk.plugins.kesoid.mapicon;

import java.awt.Color;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

import cz.geokuk.api.mapicon.Imagant;

/**
 * Sklivec obsahuje všechny obrázku pro definovaná sklad.
 *
 * @author Martin Veverka
 */
public class Sklivec {

	/**
	 * Obrázky pro jednotlivá skla, jak jsou definována ve sklo.txt
	 */
	public List<Imagant> imaganti = new ArrayList<>();

	private final Map<Color, Sklivec> obarvene = new ConcurrentHashMap<>();

	/**
	 *
	 */
	public Sklivec() {}

	/** Stejné ikony v dané barvě, viz {@link Imagant#obarveny(Color)}. */
	public Sklivec obarveny(final Color barva) {
		return obarvene.computeIfAbsent(barva, b -> {
			final Sklivec vysledek = new Sklivec();
			for (final Imagant imagant : imaganti) {
				vysledek.imaganti.add(imagant == null ? null : imagant.obarveny(b));
			}
			return vysledek;
		});
	}

}
