package cz.geokuk.util.gui;

import java.awt.FontMetrics;
import java.util.ArrayList;
import java.util.List;

/**
 * Zalomení textu po slovech do nejvýš daného počtu řádků dané šířky v pixelech. Co se nevejde, nahradí výpustka na konci posledního řádku, slovo delší než řádek
 * se rozdělí. Umí prostý text i jednoduché HTML popisku (značky a entity se do šířky nepočítají).
 */
public final class ZalomeniTextu {

	private static final String VYPUSTKA = " …";
	private static final Znak MEZERA_VYPUSTKY = new Znak("", " ", ' ');
	private static final Znak VYPUSTKA_ZNAK = new Znak("", "…", '…');

	private ZalomeniTextu() {}

	/** Viditelný znak textu: značky HTML před ním, jeho zápis (u entity celá entita) a znak, jak se zobrazí. */
	private record Znak(String znacky, String zapis, char znak) {
		boolean mezera() {
			return Character.isWhitespace(znak);
		}
	}

	/** Prostý text zalomený do řádků širokých nejvýš {@code sirka}, nejvýš {@code maxRadku} řádků. */
	public static List<String> zalom(final String text, final FontMetrics fm, final int sirka, final int maxRadku) {
		final List<Znak> znaky = new ArrayList<>();
		for (int i = 0; i < text.length(); i++) {
			znaky.add(new Znak("", String.valueOf(text.charAt(i)), text.charAt(i)));
		}
		final List<String> radky = new ArrayList<>();
		for (final List<Znak> r : radky(znaky, fm, sirka, maxRadku)) {
			radky.add(viditelne(r));
		}
		return radky;
	}

	/**
	 * HTML popisku (začíná {@code <html>}) zalomené do řádků oddělených {@code <br>}; text, který se vejde na řádek, beze změny. Značky zůstanou na svých místech,
	 * takže barvy a přeškrtnutí platí i na dalších řádcích.
	 */
	public static String zalomHtml(final String html, final FontMetrics fm, final int sirka, final int maxRadku) {
		if (html == null || !html.regionMatches(true, 0, "<html>", 0, 6)) {
			return html;
		}
		final List<Znak> znaky = new ArrayList<>();
		final String zbyle = rozloz(html.substring(6), znaky);
		if (fm.stringWidth(viditelne(znaky)) <= sirka) {
			return html;
		}
		final List<List<Znak>> radky = radky(znaky, fm, sirka, maxRadku);
		final StringBuilder sb = new StringBuilder("<html>");
		int pouzito = 0;
		for (int i = 0; i < radky.size(); i++) {
			if (i > 0) {
				sb.append("<br>");
			}
			for (final Znak z : radky.get(i)) {
				if (z == MEZERA_VYPUSTKY || z == VYPUSTKA_ZNAK) {
					sb.append(z.zapis());
					continue;
				}
				// Značky vynechaných znaků (mezery na konci řádku, zkrácený konec) se zachovají, třeba konec přeškrtnutí.
				while (znaky.get(pouzito) != z) {
					sb.append(znaky.get(pouzito++).znacky());
				}
				sb.append(z.znacky()).append(z.zapis());
				pouzito++;
			}
		}
		// Značky nevešlých znaků a za koncem textu, aby se uzavřely.
		for (; pouzito < znaky.size(); pouzito++) {
			sb.append(znaky.get(pouzito).znacky());
		}
		return sb.append(zbyle).toString();
	}

	/** Rozloží HTML na viditelné znaky; vrátí značky za posledním znakem. */
	private static String rozloz(final String html, final List<Znak> znaky) {
		StringBuilder znacky = new StringBuilder();
		int i = 0;
		while (i < html.length()) {
			final char c = html.charAt(i);
			if (c == '<') {
				final int konec = html.indexOf('>', i);
				final int k = konec < 0 ? html.length() : konec + 1;
				znacky.append(html, i, k);
				i = k;
			} else if (c == '&') {
				final int konec = html.indexOf(';', i);
				final String entita = konec < 0 || konec - i > 10 ? "&" : html.substring(i, konec + 1);
				znaky.add(new Znak(znacky.toString(), entita, entita.length() == 1 ? '&' : dekoduj(entita)));
				znacky = new StringBuilder();
				i += entita.length();
			} else {
				znaky.add(new Znak(znacky.toString(), String.valueOf(c), c));
				znacky = new StringBuilder();
				i++;
			}
		}
		return znacky.toString();
	}

	private static char dekoduj(final String entita) {
		final String jmeno = entita.substring(1, entita.length() - 1);
		switch (jmeno) {
		case "amp":
			return '&';
		case "lt":
			return '<';
		case "gt":
			return '>';
		case "quot":
			return '"';
		case "apos":
			return '\'';
		case "nbsp":
			return '\u00a0';
		default:
			try {
				return (char) (jmeno.startsWith("#x") ? Integer.parseInt(jmeno.substring(2), 16) : Integer.parseInt(jmeno.substring(1)));
			} catch (final NumberFormatException | StringIndexOutOfBoundsException e) {
				// Neznámá entita: šířku odhadne obecný znak.
				return 'x';
			}
		}
	}

	private static String viditelne(final List<Znak> znaky) {
		final StringBuilder sb = new StringBuilder(znaky.size());
		for (final Znak z : znaky) {
			sb.append(z.znak());
		}
		return sb.toString();
	}

	/** Řádky jako seznamy znaků; mezery mezi slovy na stejném řádku jsou původní znaky, výpustka má prázdné značky. */
	private static List<List<Znak>> radky(final List<Znak> znaky, final FontMetrics fm, final int sirka, final int maxRadku) {
		final List<List<Znak>> slova = new ArrayList<>();
		final List<Znak> mezery = new ArrayList<>();
		List<Znak> slovo = new ArrayList<>();
		Znak mezera = null;
		for (final Znak z : znaky) {
			if (z.mezera()) {
				if (!slovo.isEmpty()) {
					slova.add(slovo);
					mezery.add(mezera);
					slovo = new ArrayList<>();
				}
				mezera = z;
			} else {
				slovo.add(z);
			}
		}
		if (!slovo.isEmpty()) {
			slova.add(slovo);
			mezery.add(mezera);
		}

		final List<List<Znak>> radky = new ArrayList<>();
		List<Znak> radek = new ArrayList<>();
		int i = 0;
		while (i < slova.size() && radky.size() < maxRadku) {
			final List<Znak> s = slova.get(i);
			final List<Znak> zkusmo = new ArrayList<>(radek);
			if (!radek.isEmpty()) {
				zkusmo.add(mezery.get(i));
			}
			zkusmo.addAll(s);
			if (fm.stringWidth(viditelne(zkusmo)) <= sirka) {
				radek = zkusmo;
				i++;
			} else if (radek.isEmpty()) {
				// Slovo samo je delší než řádek: na řádek se vejde jen jeho začátek.
				int n = s.size() - 1;
				while (n > 1 && fm.stringWidth(viditelne(s.subList(0, n))) > sirka) {
					n--;
				}
				radky.add(new ArrayList<>(s.subList(0, n)));
				slova.set(i, new ArrayList<>(s.subList(n, s.size())));
			} else {
				radky.add(radek);
				radek = new ArrayList<>();
			}
		}
		if (!radek.isEmpty()) {
			radky.add(radek);
		}
		if (i < slova.size()) {
			// Zbyl text: poslední řádek zkrátit tak, aby se za něj vešla výpustka.
			final List<Znak> posledni = radky.get(radky.size() - 1);
			while (!posledni.isEmpty() && fm.stringWidth(viditelne(posledni) + VYPUSTKA) > sirka) {
				posledni.remove(posledni.size() - 1);
			}
			while (!posledni.isEmpty() && posledni.get(posledni.size() - 1).mezera()) {
				posledni.remove(posledni.size() - 1);
			}
			posledni.add(MEZERA_VYPUSTKY);
			posledni.add(VYPUSTKA_ZNAK);
		}
		return radky;
	}
}
