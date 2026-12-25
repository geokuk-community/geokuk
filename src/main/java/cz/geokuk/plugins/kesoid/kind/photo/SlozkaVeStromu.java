package cz.geokuk.plugins.kesoid.kind.photo;

import java.io.File;
import java.util.*;

/**
 * Složka s fotkami a její podsložky pro výběr ve filtru. Složky bez vlastních fotek s jedinou podsložkou jsou s ní spojené do jedné položky.
 *
 * @param nazev
 *            název pro uživatele, u složky nejvýš ve stromu celá cesta
 * @param cesta
 *            cesta složky; fotky v zipu ji mají i s cestou k zipu
 * @param pocet
 *            počet fotek i s podsložkami
 */
record SlozkaVeStromu(String nazev, String cesta, int pocet, List<SlozkaVeStromu> podslozky) {

	private static final class Uzel {
		final String cesta;
		final Map<String, Uzel> deti = new TreeMap<>(String.CASE_INSENSITIVE_ORDER.thenComparing(Comparator.naturalOrder()));
		int vlastnich;

		Uzel(final String cesta) {
			this.cesta = cesta;
		}
	}

	/** Složky nejvýš ve stromu; víc jich je, když fotky nemají společnou složku. */
	static List<SlozkaVeStromu> strom(final Collection<Photo> fotky) {
		final Uzel koren = new Uzel(null);
		for (final Photo fotka : fotky) {
			final String slozka = fotka.slozka();
			Uzel uzel = koren;
			int zacatek = 0;
			while (zacatek <= slozka.length()) {
				int konec = zacatek;
				while (konec < slozka.length() && !jeOddelovac(slozka.charAt(konec))) {
					konec++;
				}
				final String cesta = slozka.substring(0, konec);
				uzel = uzel.deti.computeIfAbsent(slozka.substring(zacatek, konec), n -> new Uzel(cesta));
				zacatek = konec + 1;
			}
			uzel.vlastnich++;
		}
		return podslozky(koren);
	}

	private static List<SlozkaVeStromu> podslozky(final Uzel rodic) {
		final List<SlozkaVeStromu> vysledek = new ArrayList<>();
		for (final Uzel dite : rodic.deti.values()) {
			Uzel u = dite;
			while (u.vlastnich == 0 && u.deti.size() == 1) {
				u = u.deti.values().iterator().next();
			}
			final List<SlozkaVeStromu> podslozky = podslozky(u);
			final int pocet = u.vlastnich + podslozky.stream().mapToInt(SlozkaVeStromu::pocet).sum();
			vysledek.add(new SlozkaVeStromu(rodic.cesta == null ? u.cesta : u.cesta.substring(rodic.cesta.length() + 1), u.cesta, pocet, podslozky));
		}
		return vysledek;
	}

	static boolean jeUvnitr(final String slozka, final String nadrazena) {
		return slozka.startsWith(nadrazena) && (slozka.length() == nadrazena.length() || jeOddelovac(slozka.charAt(nadrazena.length())));
	}

	/** Uvnitř zipu odděluje „/“ na všech systémech. */
	static boolean jeOddelovac(final char znak) {
		return znak == '/' || znak == File.separatorChar;
	}

	@Override
	public String toString() {
		return nazev + " (" + pocet + ")";
	}
}
