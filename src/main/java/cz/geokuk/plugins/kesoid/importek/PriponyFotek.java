package cz.geokuk.plugins.kesoid.importek;

import java.util.*;

import com.google.common.collect.ImmutableSet;

/** Přípony souborů, které se načítají ze složek zdrojů fotek, a jejich zápis v nastavení: malými písmeny bez tečky, oddělené mezerou. */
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

	/** Přípony v pořadí výchozích přípon (jpg první), neznámé za nimi podle abecedy; množina přípon zdroje pořadí nedrží. */
	public static String text(final Set<String> pripony) {
		final List<String> vychozi = VYCHOZI.asList();
		final List<String> serazene = new ArrayList<>(pripony);
		serazene.sort(Comparator.comparingInt((final String p) -> vychozi.contains(p) ? vychozi.indexOf(p) : vychozi.size()).thenComparing(Comparator.naturalOrder()));
		return String.join(" ", serazene);
	}

	/** Přípony, ze kterých program polohu přečíst neumí. */
	public static Set<String> nezname(final Set<String> pripony) {
		final Set<String> vysledek = new LinkedHashSet<>(pripony);
		vysledek.removeAll(VYCHOZI);
		return vysledek;
	}
}
