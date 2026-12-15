package cz.geokuk.plugins.kesoid.importek;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.Normalizer;
import java.util.*;

import org.junit.Assert;

import cz.geokuk.plugins.kesoid.KesBag;
import cz.geokuk.plugins.kesoid.Kesoid;
import cz.geokuk.plugins.kesoid.Souvislost;
import cz.geokuk.plugins.kesoid.Wpt;
import cz.geokuk.plugins.kesoid.genetika.Alela;
import cz.geokuk.plugins.kesoid.kind.kes.Kes;

/**
 * Otisk výsledku načtení: text, který popisuje kešoidy, waypointy, pořadí v bagu, počty po zdrojích a co se při načtení četlo. Čte jen to, co dnes vydávají
 * {@link MultiNacitac} a {@link KesBag}, takže se při přestavbě načítání (#932) nemění test, jen vzory. Vzory jsou v {@code src/test/resources/nacteni}, přepíše je
 * {@code -Dnacteni.prepsat=true}.
 *
 * <p>
 * Otisk nezávisí na stroji: cesty jsou relativní ke kořeni dat testu s oddělovačem „/“ (i uvnitř hodnot, například identifikátor fotky), množiny jsou seřazené, čísla
 * se formátují bez locale, diakritika v cestách je složená (NFC). Nezapisují se otisk obsahu zdrojů, časy dat ani hashe klíčů.
 */
final class OtiskNacteni {

	private static final File VZORY = new File("src/test/resources/nacteni");
	private static final File VYSTUPY = new File("target/nacteni");

	/** Kolik znaků hintu se zapíše. */
	private static final int DELKA_ZACATKU = 40;

	private final File koren;
	/** Podoby cesty ke kořeni, jak se mohou objevit v hodnotách (s oddělovačem na konci). */
	private final List<String> predponyKorene = new ArrayList<>();
	private final StringBuilder sb = new StringBuilder();
	private int nacteni;

	OtiskNacteni(final File koren) {
		this.koren = koren;
		for (final String k : new String[] { koren.getPath(), koren.getAbsolutePath() }) {
			for (final String s : new String[] { k + File.separator, k.replace('\\', '/') + "/" }) {
				if (!predponyKorene.contains(s)) {
					predponyKorene.add(s);
				}
			}
		}
		// delší dřív, ať se nenahradí jen část cesty
		predponyKorene.sort(Comparator.comparingInt(String::length).reversed());
	}

	/**
	 * Zapíše výsledek jednoho načtení.
	 *
	 * @param vraceny
	 *            co vrátilo {@link MultiNacitac#nacti}, null znamená, že zobrazené zůstává
	 * @param zobrazeny
	 *            bag, který je po načtení zobrazený
	 */
	void zapis(final String popis, final MultiNacitac nacitac, final KesBag vraceny, final KesBag zobrazeny) {
		nacteni++;
		radek("=== Načtení " + nacteni + ": " + popis);
		radek("výsledek: " + (vraceny == null ? "null, zobrazené zůstává" : "nový bag"));
		final List<String> prectene = new ArrayList<>();
		for (final File f : nacitac.getPosledniPrectene()) {
			prectene.add(relativne(f));
		}
		Collections.sort(prectene);
		radek("přečtené zdroje: " + prectene);
		radek("počet čtení: " + nacitac.getPosledniPocetCteni());
		final List<String> rozpusteni = new ArrayList<>();
		for (final String r : nacitac.getPosledniRozpusteni()) {
			rozpusteni.add(rozpusteni(r));
		}
		Collections.sort(rozpusteni);
		radek("rozpuštěné skupiny: " + rozpusteni.size());
		for (final String r : rozpusteni) {
			radek("  " + r);
		}
		if (zobrazeny == null) {
			radek("(nic zobrazeno)");
			radek("");
			return;
		}
		zdroje(zobrazeny);
		kesoidy(zobrazeny);
		final List<String> souvislosti = souvislosti(zobrazeny);
		if (!souvislosti.isEmpty()) {
			radek("--- souvislosti (" + souvislosti.size() + ")");
			souvislosti.forEach(this::radek);
		}
		radek("--- pořadí waypointů v bagu");
		for (final Wpt w : zobrazeny.getWpts()) {
			radek(text(w.getName()));
		}
		radek("");
	}

	/** Načtení, jehož výsledek se nezapisuje (líné údaje kešoidů se tak nepřečtou). */
	void preskoc(final String popis, final KesBag vraceny) {
		nacteni++;
		radek("=== Načtení " + nacteni + ": " + popis);
		radek("výsledek: " + (vraceny == null ? "null, zobrazené zůstává" : "nový bag") + ", otisk se nezapisuje");
		radek("");
	}

	String text() {
		return sb.toString();
	}

	/** Porovná otisk se vzorem případu, nebo vzor přepíše. */
	static void porovnej(final String pripad, final String otisk) throws IOException {
		final File vzor = new File(VZORY, pripad + ".txt");
		if (Boolean.getBoolean("nacteni.prepsat")) {
			Files.createDirectories(VZORY.toPath());
			Files.write(vzor.toPath(), otisk.getBytes(StandardCharsets.UTF_8));
			return;
		}
		Assert.assertTrue("chybí vzor " + vzor + ", vytvoří ho -Dnacteni.prepsat=true", vzor.isFile());
		// Vzor může mít po checkoutu ve Windows konce řádků CRLF.
		final String ocekavany = new String(Files.readAllBytes(vzor.toPath()), StandardCharsets.UTF_8).replace("\r\n", "\n");
		if (!ocekavany.equals(otisk)) {
			Files.createDirectories(VYSTUPY.toPath());
			final File skutecny = new File(VYSTUPY, pripad + ".txt");
			Files.write(skutecny.toPath(), otisk.getBytes(StandardCharsets.UTF_8));
			Assert.assertEquals("otisk načtení " + pripad + " se liší od vzoru " + vzor + " (skutečný v " + skutecny + "; záměrnou změnu zapíše -Dnacteni.prepsat=true)",
					ocekavany, otisk);
		}
	}

	// ---------- části otisku ----------

	private void zdroje(final KesBag bag) {
		radek("--- zdroje (celkem/braných)");
		final List<String> radky = new ArrayList<>();
		final InformaceOZdrojich informace = bag.getInformaceOZdrojich();
		if (informace != null) {
			for (final InformaceOZdroji info : informace.getSetInformaciOZdrojich()) {
				if (info.getChildren().isEmpty() && info.jmenoZdroje != null && info.jmenoZdroje.getFile() != null) {
					radky.add(relativne(info.jmenoZdroje.getFile()) + " " + info.pocetWaypointuCelkem + "/" + info.pocetWaypointuBranych + (info.nacteno ? "" : " nenačtený"));
				}
			}
		}
		Collections.sort(radky);
		radky.forEach(this::radek);
	}

	private void kesoidy(final KesBag bag) {
		// Identifikátor sám jednoznačný není (bod v ETRS i bez něj), proto i třída a jméno prvního waypointu; úplnou shodu rozhodne celý zápis kešoidu.
		final SortedMap<String, List<String>> zapisy = new TreeMap<>();
		for (final Kesoid k : bag.getKesoidy()) {
			final String zapis = kesoid(k);
			final String klic = cesta(k.getIdentifier()) + '\u0000' + k.getClass().getSimpleName() + '\u0000' + (k.getFirstWpt() == null ? "" : k.getFirstWpt().getName());
			zapisy.computeIfAbsent(klic, x -> new ArrayList<>()).add(zapis);
		}
		radek("--- kešoidy (" + bag.getKesoidy().size() + ")");
		for (final List<String> stejne : zapisy.values()) {
			Collections.sort(stejne);
			stejne.forEach(sb::append);
		}
	}

	/** Souvislosti bagu jako „typ.id kódPrvního -> kódDruhého [pořadí]“, seřazené; prázdné bez souvislostí (vzory bez nich se nemění). */
	static List<String> souvislosti(final KesBag bag) {
		final List<String> radky = new ArrayList<>();
		for (final Souvislost s : bag.getSouvislosti().vsechny()) {
			radky.add(s.typ().id() + " " + s.prvni().getIdentifier() + " -> " + s.druhy().getIdentifier() + " [" + s.poradi() + "]");
		}
		Collections.sort(radky);
		return radky;
	}

	/** Kešoid a pod ním jeho waypointy v pořadí kruhu, každý na řádku. */
	private String kesoid(final Kesoid k) {
		final StringBuilder r = new StringBuilder();
		r.append(k.getClass().getSimpleName()).append(' ').append(text(k.getIdentifier()));
		r.append(" | název=").append(text(k.getFirstWpt() == null ? null : k.getNazev()));
		r.append(" | vztah=").append(k.getVztah());
		r.append(" | stav=").append(k.getStatus()).append(" autor=").append(text(k.getAuthor())).append(" založeno=").append(text(k.getHidden()));
		if (k instanceof Kes) {
			final Kes kes = (Kes) k;
			r.append(" | nalezeno=").append(text(kes.getFountTime()));
			r.append(" | obtížnost=").append(kes.getDifficulty()).append(" terén=").append(kes.getTerrain()).append(" velikost=").append(kes.getSize());
			r.append(" | favorit=").append(kes.getFavorit()).append(" bestOf=").append(kes.getBestOf()).append(" hodnocení=").append(kes.getHodnoceni()).append('/')
					.append(kes.getHodnoceniPocet()).append(" známka=").append(kes.getZnamka());
			r.append(" | hint=").append(zkracene(kes.getHint()));
		}
		r.append(" | url=").append(text(k.getUrl())).append('\n');
		for (final Wpt w : k.getWpts()) {
			r.append("  ").append(waypoint(w)).append('\n');
		}
		return r.toString();
	}

	private String waypoint(final Wpt w) {
		final List<String> alely = new ArrayList<>();
		for (final Alela a : w.getGenotyp().getAlely()) {
			// Výchozí alely (~~) jen nafukují vzor, gen bez zapsané alely ji má výchozí.
			if (!a.isVychozi()) {
				alely.add(a.qualName());
			}
		}
		Collections.sort(alely);
		return text(w.getName()) + " | sym=" + text(w.getSym()) + " | " + String.format(Locale.ROOT, "%.6f %.6f", w.lat, w.lon) + " | výška=" + w.getElevation() + " | "
				+ w.getZorder() + " | název=" + text(w.getNazev()) + " | ručně=" + (w.isRucnePridany() ? "ano" : "ne") + " | "
				+ (w.getKesoidPlugin() == null ? "bez pluginu" : w.getKesoidPlugin().getClass().getSimpleName()) + " | hlavní=" + (w.isMainWpt() ? "ano" : "ne") + " | "
				+ String.join(" ", alely);
	}

	/** Záznam o rozpuštěné skupině; zdroje, kvůli kterým se skupina čte, jsou v pořadí hashovací mapy, proto se seřadí. */
	private static String rozpusteni(final String zaznam) {
		final String uvod = "překryv: ";
		final int zacatek = zaznam.indexOf(uvod);
		final int konec = zaznam.lastIndexOf(", ");
		if (zacatek < 0 || konec < zacatek) {
			return zaznam;
		}
		final List<String> kvuli = new ArrayList<>(Arrays.asList(zaznam.substring(zacatek + uvod.length(), konec).split(", ")));
		Collections.sort(kvuli);
		return zaznam.substring(0, zacatek + uvod.length()) + String.join(", ", kvuli) + zaznam.substring(konec);
	}

	// ---------- pomocné ----------

	private String relativne(final File f) {
		final Path p = koren.toPath().relativize(f.toPath());
		final List<String> casti = new ArrayList<>();
		for (final Path cast : p) {
			casti.add(cast.toString());
		}
		return nfc(String.join("/", casti));
	}

	/** Cestu pod kořenem dat v hodnotě zapíše relativně s oddělovačem „/“. */
	private String cesta(final String hodnota) {
		if (hodnota == null) {
			return null;
		}
		String vysledek = hodnota;
		boolean zmena = false;
		for (final String predpona : predponyKorene) {
			if (vysledek.contains(predpona)) {
				vysledek = vysledek.replace(predpona, "");
				zmena = true;
			}
		}
		return zmena ? nfc(vysledek.replace('\\', '/')) : vysledek;
	}

	/** Jména souborů s diakritikou mohou být na disku rozložená (macOS), ve vzoru jsou složená. */
	static String nfc(final String s) {
		return Normalizer.normalize(s, Normalizer.Form.NFC);
	}

	/** Dlouhý text (hint) zkráceně: délka a začátek, aby diffy vzorů zůstaly čitelné. */
	private String zkracene(final String hodnota) {
		if (hodnota == null || hodnota.length() <= DELKA_ZACATKU) {
			return text(hodnota);
		}
		return hodnota.length() + " znaků " + text(hodnota.substring(0, DELKA_ZACATKU)) + "…";
	}

	/** Hodnota na jeden řádek: cesty relativně, konce řádků a tabulátory jako escape. */
	private String text(final String hodnota) {
		if (hodnota == null) {
			return "null";
		}
		return "„" + cesta(hodnota).replace("\r", "\\r").replace("\n", "\\n").replace("\t", "\\t") + "“";
	}

	private void radek(final String radek) {
		sb.append(radek).append('\n');
	}
}
