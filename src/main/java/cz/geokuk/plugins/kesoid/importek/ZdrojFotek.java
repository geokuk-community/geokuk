package cz.geokuk.plugins.kesoid.importek;

import java.io.File;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.*;
import java.util.regex.Pattern;

import cz.geokuk.plugins.kesoid.VzhledZdroje;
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
 * @param vzhled
 *            vzhled fotek zdroje na mapě, null = podle pořadí zdroje
 */
public record ZdrojFotek(String id, String nazev, Filex slozka, Set<String> pripony, String zahrnout, String vyloucit, List<File> vynechaneSlozky, boolean vynechatNahledy,
		VzhledZdroje vzhled) {

	/** Nejvíc zdrojů fotek; na víc rozdělených fotek stačí vyloučit podsložky nebo maska. */
	public static final int NEJVIC = 10;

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

	/** Složka zdroje i vynechané podsložky jsou cesty, se kterými jde pracovat; neplatná bývá jen po ruční úpravě nastavení. */
	public boolean maPlatnouCestu() {
		try {
			if (koren() != null) {
				koren().toPath();
			}
			vynechaneSlozky.forEach(File::toPath);
			return true;
		} catch (final InvalidPathException e) {
			return false;
		}
	}

	/** Složka zdroje, jak se skenuje. */
	public File koren() {
		return slozka == null ? null : slozka.getEffectiveFile();
	}

	/** Vzhled zdroje na mapě: zvolený, jinak podle pořadí zdroje. */
	public static VzhledZdroje vzhled(final List<ZdrojFotek> zdroje, final int poradi) {
		final VzhledZdroje zvoleny = zdroje.get(poradi).vzhled();
		return zvoleny != null ? zvoleny : VzhledZdroje.PALETA.get(poradi % VzhledZdroje.PALETA.size());
	}

	/** Zdroj bez vzhledu; vzhled nemění, které fotky zdroj načte. */
	public ZdrojFotek bezVzhledu() {
		return vzhled == null ? this : new ZdrojFotek(id, nazev, slozka, pripony, zahrnout, vyloucit, vynechaneSlozky, vynechatNahledy, null);
	}

	public ZdrojFotek sVzhledem(final VzhledZdroje novyVzhled) {
		return new ZdrojFotek(id, nazev, slozka, pripony, zahrnout, vyloucit, vynechaneSlozky, vynechatNahledy, novyVzhled);
	}

	public ZdrojFotek sNazvem(final String novyNazev) {
		return new ZdrojFotek(id, novyNazev, slozka, pripony, zahrnout, vyloucit, vynechaneSlozky, vynechatNahledy, vzhled);
	}

	public ZdrojFotek sId(final String noveId) {
		return new ZdrojFotek(noveId, nazev, slozka, pripony, zahrnout, vyloucit, vynechaneSlozky, vynechatNahledy, vzhled);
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
		if (jmeno == null || !prijimaJmeno(jmeno.toString()) || jePopisKose(fotka)) {
			return false;
		}
		return !vynechanaSlozka(koren, fotka.getParent());
	}

	/** Popisný soubor koše Windows ({@code $I…} v {@code $RECYCLE.BIN}): má příponu fotky, ale fotka to není. */
	static boolean jePopisKose(final Path fotka) {
		final Path jmeno = fotka.getFileName();
		if (jmeno == null || !jmeno.toString().regionMatches(true, 0, "$I", 0, 2)) {
			return false;
		}
		for (Path slozka = fotka.getParent(); slozka != null; slozka = slozka.getParent()) {
			final Path cast = slozka.getFileName();
			if (cast != null && cast.toString().equalsIgnoreCase("$RECYCLE.BIN")) {
				return true;
			}
		}
		return false;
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

	/**
	 * Masky, které nevyhoví žádné fotce zdroje: jméno bez {@code *} a {@code ?} s příponou, kterou zdroj nenačítá. Vzniknou hlavně z masky s mezerou, „WhatsApp
	 * Image*“ jsou masky „WhatsApp“ a „Image*“.
	 */
	public List<String> maskyBezFotek(final String masky) {
		final List<String> vysledek = new ArrayList<>();
		for (final String maska : masky.split(ODDELOVAC_MASEK)) {
			if (!maska.isEmpty() && maska.indexOf('*') < 0 && maska.indexOf('?') < 0 && !pripony.contains(NacitacImageMetadata.pripona(maska))) {
				vysledek.add(maska);
			}
		}
		return vysledek;
	}

	private static final String ODDELOVAC_MASEK = "[\\s,;]+";

	/** Jméno vyhoví aspoň jedné masce; maska zná {@code *} a {@code ?}, velikost písmen nerozhoduje. */
	static boolean vyhovuje(final String masky, final String jmeno) {
		for (final String maska : masky.split(ODDELOVAC_MASEK)) {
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
			if (z.jeZapnuty() && z.maPlatnouCestu() && z.prijima(z.koren().toPath().toAbsolutePath().normalize(), cesta)) {
				return z;
			}
		}
		return null;
	}

	/** Soubor zdroje v přehledu zdrojů: složka zdroje, a když je stejná složka ve víc zapnutých zdrojích, podsložka s id zdroje, která na disku není. */
	public static File identita(final ZdrojFotek zdroj, final List<ZdrojFotek> zdroje) {
		final File koren = zdroj.koren();
		final long stejnych = zdroje.stream().filter(z -> z.jeZapnuty() && z.koren().equals(koren)).count();
		return stejnych > 1 ? new File(koren, "#" + zdroj.id()) : koren;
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
