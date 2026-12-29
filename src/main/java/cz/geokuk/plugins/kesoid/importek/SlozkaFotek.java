package cz.geokuk.plugins.kesoid.importek;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.*;
import java.util.regex.Pattern;

import com.google.common.hash.Hasher;
import com.google.common.hash.Hashing;

import cz.geokuk.util.file.*;

/**
 * Fotky jednoho zdroje fotek z posledního skenu. V přehledu zdrojů i v nastavení je jedna položka, ať je v ní fotek kolik chce; jako soubor zdroje vystupuje složka zdroje,
 * a když je stejná složka ve víc zapnutých zdrojích, složka s id zdroje.
 */
final class SlozkaFotek {

	/** Složka zdrojů fotek, jak ji prochází sken; definice nese zdroje nad touto složkou. */
	static final class Def extends Root.Def {
		final List<ZdrojFotek> zdroje;
		final Path koren;

		Def(final File slozka, final List<ZdrojFotek> zdroje) {
			super(Integer.MAX_VALUE, Pattern.compile("(?i).*\\.(" + String.join("|", new TreeSet<>(vsechnyPripony(zdroje))) + ")"), null, true);
			this.zdroje = List.copyOf(zdroje);
			koren = slozka.toPath().toAbsolutePath().normalize();
		}

		private static Set<String> vsechnyPripony(final List<ZdrojFotek> zdroje) {
			final Set<String> pripony = new HashSet<>();
			zdroje.forEach(z -> pripony.addAll(z.pripony()));
			return pripony;
		}

		/** Složka se neprochází, jen když ji vynechají všechny zdroje nad touto složkou. */
		@Override
		public boolean vynechatSlozku(final Path slozka) {
			final Path cesta = slozka.toAbsolutePath().normalize();
			return zdroje.stream().allMatch(z -> z.vynechanaSlozka(koren, cesta));
		}

		/** Definice vzniká při každé kontrole změn znovu a {@link Pattern} se podle obsahu neporovnává. */
		@Override
		public boolean equals(final Object obj) {
			return obj instanceof final Def d && zdroje.equals(d.zdroje) && koren.equals(d.koren);
		}

		@Override
		public int hashCode() {
			return zdroje.hashCode();
		}
	}

/** Složky náhledů a pomocných souborů jiných programů, koš a systémová složka disku; fotky z nich na mapu nepatří. */
	private static final Set<String> SLOZKY_NAHLEDU = Set.of("thumbnails.exfoto", "@eadir", "$recycle.bin", "system volume information");

	/** Skrytá složka (začíná tečkou), složka náhledů jiného programu, koš nebo systémová složka disku, která se neprochází. */
	static boolean jeSlozkaNahledu(final String jmeno) {
		return jmeno.startsWith(".") || SLOZKY_NAHLEDU.contains(jmeno.toLowerCase(Locale.ROOT));
	}

	final KeFile zdroj;
	final ZdrojFotek zdrojFotek;
	/** Fotky seřazené podle cesty. */
	final List<File> fotky;
	/** Fotky ze skenu i s časem změny a velikostí, ve stejném pořadí. */
	final List<KeFile> polozky;
	/** Změní se s každou přidanou, smazanou, přejmenovanou i přepsanou fotkou. */
	final String otisk;
	final long velikost;
	/** Čas změny a velikost fotek tak, jak je našel sken. */
	private final Map<File, IndexFotek.Klic> klice = new HashMap<>();

	private SlozkaFotek(final ZdrojFotek zdrojFotek, final File identita, final Collection<KeFile> soubory) {
		this.zdrojFotek = zdrojFotek;
		final List<File> seznam = new ArrayList<>();
		final Hasher hasher = Hashing.murmur3_128().newHasher();
		long nejnovejsi = 0;
		long celkem = 0;
		for (final KeFile f : soubory) {
			seznam.add(f.getFile());
			klice.put(f.getFile(), new IndexFotek.Klic(f.getFile().getPath(), f.getLastModified(), f.getVelikost()));
			hasher.putString(f.getFile().getPath(), StandardCharsets.UTF_8).putLong(f.getLastModified()).putLong(f.getVelikost());
			nejnovejsi = Math.max(nejnovejsi, f.getLastModified());
			celkem += f.getVelikost();
		}
		final File koren = zdrojFotek.koren();
		zdroj = new KeFile(new FileAndTime(identita, nejnovejsi), new Root(koren, new Def(koren, List.of(zdrojFotek))));
		fotky = Collections.unmodifiableList(seznam);
		polozky = List.copyOf(soubory);
		otisk = hasher.hash().toString();
		velikost = celkem;
	}

	/** Složka zdroje fotek, i když je soubor zdroje složka s id. */
	File koren() {
		return zdrojFotek.koren();
	}

	/** Klíč indexu fotky podle skenu, null u fotky mimo složku. */
	IndexFotek.Klic klic(final File fotka) {
		return klice.get(fotka);
	}

	/**
	 * Soubor zdroje v přehledu zdrojů: složka zdroje, a když je stejná složka ve víc zapnutých zdrojích, podsložka s id zdroje, která na disku není.
	 */
	static File identita(final ZdrojFotek zdroj, final List<ZdrojFotek> zdroje) {
		return ZdrojFotek.identita(zdroj, zdroje);
	}

	/**
	 * Přesune ze skenu do zdrojů fotek všechny fotky, které leží ve složce některého zapnutého zdroje, i když je našla složka GPX; ta může být stejná, uvnitř nebo
	 * nad ní. Fotka patří prvnímu zapnutému zdroji v pořadí, který ji přijme ({@link ZdrojFotek#zdrojFotky}); fotka, kterou nepřijme žádný, se nenačte.
	 *
	 * @param sken
	 *            seznam, ze kterého se fotky odeberou
	 * @return zdroje v pořadí zdrojů; zdroj bez fotek jen tehdy, když jeho složka je, aby byl v přehledu zdrojů vidět
	 */
	static List<SlozkaFotek> oddel(final List<KeFile> sken, final List<ZdrojFotek> zdroje) {
		final List<ZdrojFotek> zapnute = zdroje.stream().filter(ZdrojFotek::jeZapnuty).toList();
		if (zapnute.isEmpty()) {
			return List.of();
		}
		final List<Path> koreny = zapnute.stream().map(z -> z.koren().toPath().toAbsolutePath().normalize()).toList();
		final Map<ZdrojFotek, Map<String, KeFile>> poZdrojich = new LinkedHashMap<>();
		zapnute.forEach(z -> poZdrojich.put(z, new TreeMap<>()));
		sken.removeIf(f -> {
			if (!NacitacImageMetadata.jeFotka(f.getFile())) {
				return false;
			}
			final Path cesta = f.getFile().toPath().toAbsolutePath().normalize();
			if (koreny.stream().noneMatch(cesta::startsWith)) {
				return false;
			}
			for (int i = 0; i < zapnute.size(); i++) {
				if (zapnute.get(i).prijima(koreny.get(i), cesta)) {
					poZdrojich.get(zapnute.get(i)).put(cesta.toString(), f);
					break;
				}
			}
			return true;
		});
		final List<SlozkaFotek> vysledek = new ArrayList<>();
		for (final Map.Entry<ZdrojFotek, Map<String, KeFile>> e : poZdrojich.entrySet()) {
			if (!e.getValue().isEmpty() || e.getKey().koren().isDirectory()) {
				vysledek.add(new SlozkaFotek(e.getKey(), identita(e.getKey(), zapnute), e.getValue().values()));
			}
		}
		return vysledek;
	}
}
