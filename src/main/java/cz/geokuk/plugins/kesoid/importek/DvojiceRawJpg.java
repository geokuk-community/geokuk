package cz.geokuk.plugins.kesoid.importek;

import java.util.Locale;
import java.util.Set;

/** RAW a JPG téhož snímku: stejná cesta bez přípony; na mapě i u nálezů jsou jedna fotka, zobrazí se JPG. */
public final class DvojiceRawJpg {

	public static final Set<String> JPG = Set.of("jpg", "jpeg");
	public static final Set<String> RAW = Set.of("raw", "cr2", "cr3", "nef", "nrw", "arw", "dng", "orf", "rw2", "raf", "pef", "srw");

	private DvojiceRawJpg() {}

	/** Přípona malými písmeny, bez tečky. */
	public static String pripona(final String jmeno) {
		return jmeno.substring(jmeno.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
	}

	public static boolean jeJpg(final String jmeno) {
		return JPG.contains(pripona(jmeno));
	}

	public static boolean jeRaw(final String jmeno) {
		return RAW.contains(pripona(jmeno));
	}
}
