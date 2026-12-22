package cz.geokuk.plugins.kesoid.importek;

import java.util.*;

import com.google.common.collect.ImmutableSet;

/** Přípony souborů, které se načítají ze složky zdroje Fotky, a jejich zápis v nastavení: malými písmeny bez tečky, oddělené mezerou. */
public final class PriponyFotek {

	/** Všechny přípony, ze kterých program umí přečíst polohu. */
	public static final ImmutableSet<String> VYCHOZI = NacitacImageMetadata.PRIPONY;

	private PriponyFotek() {}

	/** Přípony z textu uživatele; oddělovač je i čárka a středník, snese i tvar {@code *.jpg}. */
	public static Set<String> rozeber(final String text) {
		final Set<String> vysledek = new LinkedHashSet<>();
		for (final String cast : text.toLowerCase(Locale.ROOT).split("[\\s,;]+")) {
			final String pripona = cast.replaceFirst("^\\*?\\.", "");
			if (!pripona.isEmpty()) {
				vysledek.add(pripona);
			}
		}
		return vysledek;
	}

	public static String text(final Set<String> pripony) {
		return String.join(" ", pripony);
	}

	/** Přípony, ze kterých program polohu přečíst neumí. */
	public static Set<String> nezname(final Set<String> pripony) {
		final Set<String> vysledek = new LinkedHashSet<>(pripony);
		vysledek.removeAll(VYCHOZI);
		return vysledek;
	}
}
