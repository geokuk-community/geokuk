package cz.geokuk.plugins.kesoid.importek;

import java.awt.Color;
import java.io.File;
import java.util.*;
import java.util.prefs.BackingStoreException;

import cz.geokuk.core.program.FPref;
import cz.geokuk.framework.MyPreferences;
import cz.geokuk.util.file.Filex;
import lombok.extern.slf4j.Slf4j;

/**
 * Zdroje fotek v nastavení: uzel {@value #UZEL} v umístění souborů, v něm pořadí id a pro každý zdroj vlastní uzel. Nastavení jedné složky fotek z verzí 6.6.0-beta.1 a
 * 6.6.0-beta.2 se při prvním čtení stane zdrojem f1; jeho klíče zůstávají, aby starší verze dál fungovala.
 */
@Slf4j
public final class ZdrojeFotekVNastaveni {

	static final String UZEL = FPref.ZDROJE_FOTEK_node;
	static final String PORADI = "poradi";
	static final String STARA_SLOZKA = FPref.FOTKY_DIR_value;
	static final String STARE_PRIPONY = FPref.PRIPONY_FOTEK_value;

	private ZdrojeFotekVNastaveni() {}

	/**
	 * @param umisteni
	 *            uzel umístění souborů
	 * @param vychoziSlozka
	 *            složka zdroje, když nastavení žádné zdroje fotek nemá
	 */
	public static List<ZdrojFotek> nacti(final MyPreferences umisteni, final Filex vychoziSlozka) {
		final MyPreferences uzel = umisteni.node(UZEL);
		final String poradi = uzel.get(PORADI, null);
		if (poradi == null) {
			return List.of(zeStareSlozky(umisteni, vychoziSlozka));
		}
		final List<ZdrojFotek> vysledek = new ArrayList<>();
		for (final String id : poradi.trim().split("\\s+")) {
			if (!id.isEmpty() && vysledek.size() < ZdrojFotek.NEJVIC && vysledek.stream().noneMatch(z -> z.id().equals(id))) {
				vysledek.add(nactiZdroj(uzel.node(id), id));
			}
		}
		return vysledek;
	}

	private static ZdrojFotek zeStareSlozky(final MyPreferences umisteni, final Filex vychoziSlozka) {
		final Set<String> pripony = PriponyFotek.rozeber(umisteni.get(STARE_PRIPONY, ""));
		pripony.retainAll(PriponyFotek.VYCHOZI);
		final Filex slozka = umisteni.getFilex(STARA_SLOZKA, vychoziSlozka);
		return new ZdrojFotek("f1", "Fotky", slozka, pripony, "", "", List.of(), true, null);
	}

	private static ZdrojFotek nactiZdroj(final MyPreferences u, final String id) {
		final Set<String> pripony = PriponyFotek.rozeber(u.get("pripony", ""));
		pripony.retainAll(PriponyFotek.VYCHOZI);
		final String barva = u.get("barva", null);
		Color c = null;
		if (barva != null) {
			try {
				c = new Color(Integer.parseInt(barva.replaceFirst("^#", ""), 16));
			} catch (final NumberFormatException e) {
				log.warn("Neplatná barva zdroje fotek {}: {}", id, barva);
			}
		}
		return new ZdrojFotek(id, u.get("nazev", ""), u.getFilex("slozka", new Filex(null, false, false)), pripony, u.get("zahrnout", ""), u.get("vyloucit", ""),
				new ArrayList<>(u.getFileCollection("vynechane", List.of())), u.getBoolean("nahledy", true), c);
	}

	public static void uloz(final MyPreferences umisteni, final List<ZdrojFotek> zdroje) {
		final MyPreferences uzel = umisteni.node(UZEL);
		final StringJoiner poradi = new StringJoiner(" ");
		final Set<String> ids = new HashSet<>();
		for (final ZdrojFotek z : zdroje) {
			poradi.add(z.id());
			ids.add(z.id());
			final MyPreferences u = uzel.node(z.id());
			u.put("nazev", z.nazev());
			if (z.slozka() == null || z.slozka().getFile() == null) {
				u.remove("slozka");
			} else {
				u.putFilex("slozka", z.slozka());
			}
			if (z.pripony().equals(PriponyFotek.VYCHOZI)) {
				u.remove("pripony");
			} else {
				u.put("pripony", PriponyFotek.text(new TreeSet<>(z.pripony())));
			}
			u.put("zahrnout", z.zahrnout());
			u.put("vyloucit", z.vyloucit());
			u.putFileCollection("vynechane", z.vynechaneSlozky());
			u.putBoolean("nahledy", z.vynechatNahledy());
			if (z.barva() == null) {
				u.remove("barva");
			} else {
				u.put("barva", String.format("%06X", z.barva().getRGB() & 0xFFFFFF));
			}
		}
		uzel.put(PORADI, poradi.toString());
		try {
			for (final String dite : uzel.childrenNames()) {
				if (!ids.contains(dite)) {
					uzel.node(dite).removeNode();
				}
			}
		} catch (final BackingStoreException e) {
			log.warn("Odebraný zdroj fotek zůstal v nastavení", e);
		}
	}

	/** Složky zapnutých zdrojů, každá jednou, v pořadí zdrojů. */
	public static List<File> zapnuteSlozky(final List<ZdrojFotek> zdroje) {
		final Set<File> slozky = new LinkedHashSet<>();
		for (final ZdrojFotek z : zdroje) {
			if (z.jeZapnuty()) {
				slozky.add(z.koren());
			}
		}
		return new ArrayList<>(slozky);
	}
}
