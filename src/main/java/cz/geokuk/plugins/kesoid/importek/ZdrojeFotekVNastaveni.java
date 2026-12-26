package cz.geokuk.plugins.kesoid.importek;

import java.io.File;
import java.util.*;
import java.util.prefs.BackingStoreException;

import cz.geokuk.core.program.FPref;
import cz.geokuk.framework.MyPreferences;
import cz.geokuk.plugins.kesoid.VzhledZdroje;
import cz.geokuk.util.file.Filex;
import lombok.extern.slf4j.Slf4j;

/**
 * Zdroje fotek v nastavení: uzel {@value #UZEL} v umístění souborů, v něm pořadí id a pro každý zdroj vlastní uzel. Nastavení jedné složky fotek z verzí 6.6.0-beta.1 a
 * 6.6.0-beta.2 se při prvním čtení stane zdrojem f1; jeho klíče zůstávají, aby starší verze dál fungovala.
 */
@Slf4j
public final class ZdrojeFotekVNastaveni {

	static final String UZEL = FPref.ZDROJE_FOTEK_node;
	static final String PORADI = FPref.ZDROJE_FOTEK_PORADI_value;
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
		final Set<String> pripony = PriponyFotek.rozeber(u.get(FPref.ZDROJ_FOTEK_PRIPONY_value, ""));
		pripony.retainAll(PriponyFotek.VYCHOZI);
		return new ZdrojFotek(id, u.get(FPref.ZDROJ_FOTEK_NAZEV_value, ""), u.getFilex(FPref.ZDROJ_FOTEK_SLOZKA_value, new Filex(null, false, false)), pripony,
				u.get(FPref.ZDROJ_FOTEK_ZAHRNOUT_value, ""), u.get(FPref.ZDROJ_FOTEK_VYLOUCIT_value, ""),
				new ArrayList<>(u.getFileCollection(FPref.ZDROJ_FOTEK_VYNECHANE_value, List.of())), u.getBoolean(FPref.ZDROJ_FOTEK_NAHLEDY_value, true), nactiVzhled(u, id));
	}

	/** Vzhled zdroje; bez vzoru je to plná barva, neplatný vzhled se nepoužije a zdroj má vzhled podle pořadí. */
	static VzhledZdroje nactiVzhled(final MyPreferences u, final String id) {
		final String barva = u.get(FPref.ZDROJ_FOTEK_BARVA_value, null);
		if (barva == null) {
			return null;
		}
		try {
			final VzhledZdroje.Vzor vzor = VzhledZdroje.Vzor.valueOf(u.get(FPref.ZDROJ_FOTEK_VZOR_value, VzhledZdroje.Vzor.PLNY.name()));
			final int prvni = rgb(barva);
			return new VzhledZdroje(prvni, vzor == VzhledZdroje.Vzor.PLNY ? prvni : rgb(u.get(FPref.ZDROJ_FOTEK_BARVA2_value, "")), vzor);
		} catch (final IllegalArgumentException e) {
			log.warn("Neplatný vzhled zdroje fotek {}: {}", id, e.getMessage());
			return null;
		}
	}

	private static int rgb(final String hex) {
		return Integer.parseInt(hex.trim().replaceFirst("^#", ""), 16);
	}

	private static String hex(final int rgb) {
		return String.format("%06X", rgb & 0xFFFFFF);
	}

	/** Zapnutí Fotek; bez uložené hodnoty (starší verze) jsou Fotky zapnuté, když je zapnutý některý ze zdrojů. */
	public static ZapnutiOddilu nactiZapnuti(final MyPreferences umisteni, final List<ZdrojFotek> zdroje) {
		return ZapnutiOddilu.z(umisteni.node(UZEL).get(FPref.ZDROJE_FOTEK_ZAPNUTI_value, null), zdroje.stream().anyMatch(ZdrojFotek::jeZapnuty));
	}

	public static void ulozZapnuti(final MyPreferences umisteni, final ZapnutiOddilu zapnuti) {
		umisteni.node(UZEL).put(FPref.ZDROJE_FOTEK_ZAPNUTI_value, zapnuti.name());
	}

	public static void uloz(final MyPreferences umisteni, final List<ZdrojFotek> zdroje) {
		final MyPreferences uzel = umisteni.node(UZEL);
		final StringJoiner poradi = new StringJoiner(" ");
		final Set<String> ids = new HashSet<>();
		for (final ZdrojFotek z : zdroje) {
			poradi.add(z.id());
			ids.add(z.id());
			final MyPreferences u = uzel.node(z.id());
			u.put(FPref.ZDROJ_FOTEK_NAZEV_value, z.nazev());
			if (z.slozka() == null || z.slozka().getFile() == null) {
				u.remove(FPref.ZDROJ_FOTEK_SLOZKA_value);
			} else {
				u.putFilex(FPref.ZDROJ_FOTEK_SLOZKA_value, z.slozka());
			}
			if (z.pripony().equals(PriponyFotek.VYCHOZI)) {
				u.remove(FPref.ZDROJ_FOTEK_PRIPONY_value);
			} else {
				u.put(FPref.ZDROJ_FOTEK_PRIPONY_value, PriponyFotek.text(new TreeSet<>(z.pripony())));
			}
			u.put(FPref.ZDROJ_FOTEK_ZAHRNOUT_value, z.zahrnout());
			u.put(FPref.ZDROJ_FOTEK_VYLOUCIT_value, z.vyloucit());
			u.putFileCollection(FPref.ZDROJ_FOTEK_VYNECHANE_value, z.vynechaneSlozky());
			u.putBoolean(FPref.ZDROJ_FOTEK_NAHLEDY_value, z.vynechatNahledy());
			ulozVzhled(u, z.vzhled());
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

	private static void ulozVzhled(final MyPreferences u, final VzhledZdroje vzhled) {
		if (vzhled == null) {
			u.remove(FPref.ZDROJ_FOTEK_BARVA_value);
		} else {
			u.put(FPref.ZDROJ_FOTEK_BARVA_value, hex(vzhled.barva()));
		}
		if (vzhled == null || !vzhled.jeVlajka()) {
			u.remove(FPref.ZDROJ_FOTEK_BARVA2_value);
			u.remove(FPref.ZDROJ_FOTEK_VZOR_value);
		} else {
			u.put(FPref.ZDROJ_FOTEK_BARVA2_value, hex(vzhled.barva2()));
			u.put(FPref.ZDROJ_FOTEK_VZOR_value, vzhled.vzor().name());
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
