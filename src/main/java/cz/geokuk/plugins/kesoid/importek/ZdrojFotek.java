package cz.geokuk.plugins.kesoid.importek;

import java.awt.Color;
import java.io.File;
import java.nio.file.Path;
import java.util.*;
import java.util.regex.Pattern;

import cz.geokuk.util.file.Filex;

/**
 * Zdroj fotek: složka s podsložkami, ze které se načítají fotky s polohou. Zdrojů může být víc i nad stejnou složkou, fotky v ní pak rozdělí maska jmen souborů.
 *
 * @param id
 *            stálý klíč zdroje v nastavení, „f1“ až „f10“
 * @param slozka
 *            složka a to, zda je zdroj zapnutý
 * @param zahrnout
 *            masky jmen souborů oddělené mezerou ({@code PXL_*}); prázdné = všechny soubory
 * @param vyloucit
 *            masky jmen souborů, které se nenačtou, ani když vyhoví {@code zahrnout}
 * @param vynechaneSlozky
 *            podsložky, které se neprocházejí, ani jejich podsložky
 * @param vynechatNahledy
 *            vynechat skryté složky a složky náhledů jiných programů
 * @param barva
 *            barva fotek zdroje na mapě, null = podle pořadí zdroje
 */
public record ZdrojFotek(String id, String nazev, Filex slozka, Set<String> pripony, String zahrnout, String vyloucit, List<File> vynechaneSlozky, boolean vynechatNahledy,
		Color barva) {

	/** Nejvíc zdrojů fotek; na víc rozdělených fotek stačí vyloučit podsložky nebo maska. */
	public static final int NEJVIC = 10;

	/** Barvy zdrojů podle pořadí, rozlišitelné i při poruše barvocitu. */
	public static final List<Color> PALETA = List.of(new Color(0xE69F00), new Color(0x56B4E9), new Color(0x009E73), new Color(0xF0E442), new Color(0x0072B2),
			new Color(0xD55E00), new Color(0xCC79A7), new Color(0x7B3FA0), new Color(0x882255), new Color(0x999933));

	public ZdrojFotek {
		Objects.requireNonNull(id);
		nazev = nazev == null ? "" : nazev;
		pripony = Set.copyOf(pripony == null || pripony.isEmpty() ? PriponyFotek.VYCHOZI : pripony);
		zahrnout = zahrnout == null ? "" : zahrnout.trim();
		vyloucit = vyloucit == null ? "" : vyloucit.trim();
		vynechaneSlozky = List.copyOf(vynechaneSlozky == null ? List.of() : vynechaneSlozky);
	}

	/** Nový zdroj nad složkou se všemi fotkami a vynechanými náhledy. */
	public static ZdrojFotek novy(final String id, final String nazev, final Filex slozka) {
		return new ZdrojFotek(id, nazev, slozka, PriponyFotek.VYCHOZI, "", "", List.of(), true, null);
	}

	/** Zdroj se skenuje: je zapnutý a má složku. */
	public boolean jeZapnuty() {
		return slozka != null && slozka.isActive() && slozka.getFile() != null;
	}

	/** Složka zdroje, jak se skenuje. */
	public File koren() {
		return slozka == null ? null : slozka.getEffectiveFile();
	}

	/** Barva zdroje na mapě: zvolená, jinak podle pořadí zdroje. */
	public static Color barva(final List<ZdrojFotek> zdroje, final int poradi) {
		final Color zvolena = zdroje.get(poradi).barva();
		return zvolena != null ? zvolena : PALETA.get(poradi % PALETA.size());
	}

	/** Zdroj bez barvy; barva nemění, které fotky zdroj načte. */
	public ZdrojFotek bezBarvy() {
		return barva == null ? this : new ZdrojFotek(id, nazev, slozka, pripony, zahrnout, vyloucit, vynechaneSlozky, vynechatNahledy, null);
	}

	public ZdrojFotek sNazvem(final String novyNazev) {
		return new ZdrojFotek(id, novyNazev, slozka, pripony, zahrnout, vyloucit, vynechaneSlozky, vynechatNahledy, barva);
	}

	public ZdrojFotek sId(final String noveId) {
		return new ZdrojFotek(noveId, nazev, slozka, pripony, zahrnout, vyloucit, vynechaneSlozky, vynechatNahledy, barva);
	}

	/** Název pro uživatele; bez vlastního názvu jméno složky. */
	public String popis() {
		if (!nazev.isBlank()) {
			return nazev;
		}
		final File koren = koren();
		return koren == null ? id : koren.getName().isEmpty() ? koren.getPath() : koren.getName();
	}

	/** Soubor s tímto jménem patří do zdroje podle přípony a masek. */
	public boolean prijimaJmeno(final String jmeno) {
		if (!pripony.contains(NacitacImageMetadata.pripona(jmeno))) {
			return false;
		}
		if (!zahrnout.isEmpty() && !vyhovuje(zahrnout, jmeno)) {
			return false;
		}
		return vyloucit.isEmpty() || !vyhovuje(vyloucit, jmeno);
	}

	/**
	 * Fotka patří do zdroje: leží ve složce zdroje, ne ve vynechané podsložce, a vyhoví přípona i masky.
	 *
	 * @param koren
	 *            složka zdroje jako absolutní normalizovaná cesta
	 * @param fotka
	 *            absolutní normalizovaná cesta fotky
	 */
	public boolean prijima(final Path koren, final Path fotka) {
		if (!fotka.startsWith(koren) || fotka.equals(koren)) {
			return false;
		}
		final Path jmeno = fotka.getFileName();
		if (jmeno == null || !prijimaJmeno(jmeno.toString())) {
			return false;
		}
		return !vynechanaSlozka(koren, fotka.getParent());
	}

	/** Podsložka zdroje, která se neprochází: je mezi vynechanými, leží v nich, nebo je to složka náhledů. */
	public boolean vynechanaSlozka(final Path koren, final Path slozka) {
		if (slozka == null || !slozka.startsWith(koren)) {
			return false;
		}
		for (final File v : vynechaneSlozky) {
			if (slozka.startsWith(v.toPath().toAbsolutePath().normalize())) {
				return true;
			}
		}
		if (vynechatNahledy) {
			final Path relativni = koren.relativize(slozka);
			for (int i = 0; i < relativni.getNameCount(); i++) {
				final String cast = relativni.getName(i).toString();
				if (!cast.isEmpty() && SlozkaFotek.jeSlozkaNahledu(cast)) {
					return true;
				}
			}
		}
		return false;
	}

	/** Jméno vyhoví aspoň jedné masce; maska zná {@code *} a {@code ?}, velikost písmen nerozhoduje. */
	static boolean vyhovuje(final String masky, final String jmeno) {
		for (final String maska : masky.split("[\\s,;]+")) {
			if (!maska.isEmpty() && vzor(maska).matcher(jmeno).matches()) {
				return true;
			}
		}
		return false;
	}

	private static Pattern vzor(final String maska) {
		final StringBuilder sb = new StringBuilder();
		for (final char c : maska.toCharArray()) {
			switch (c) {
				case '*' -> sb.append(".*");
				case '?' -> sb.append('.');
				default -> sb.append(Pattern.quote(String.valueOf(c)));
			}
		}
		return Pattern.compile(sb.toString(), Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
	}

	/**
	 * Zdroj, do kterého fotka patří: první zapnutý v pořadí, který ji přijme. Fotka, kterou přijme víc zdrojů, je tak jen v jednom a na mapě se neukáže dvakrát.
	 *
	 * @return null, když fotku nepřijme žádný zapnutý zdroj
	 */
	public static ZdrojFotek zdrojFotky(final List<ZdrojFotek> zdroje, final File fotka) {
		final Path cesta = fotka.toPath().toAbsolutePath().normalize();
		for (final ZdrojFotek z : zdroje) {
			if (z.jeZapnuty() && z.prijima(z.koren().toPath().toAbsolutePath().normalize(), cesta)) {
				return z;
			}
		}
		return null;
	}

	/** Nejmenší volné id „f1“ až „f10“, null, když je zdrojů nejvíc. */
	public static String volneId(final Collection<ZdrojFotek> zdroje) {
		final Set<String> obsazena = new HashSet<>();
		zdroje.forEach(z -> obsazena.add(z.id()));
		for (int i = 1; i <= NEJVIC; i++) {
			if (!obsazena.contains("f" + i)) {
				return "f" + i;
			}
		}
		return null;
	}
}
