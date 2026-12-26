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
 * Složka zdroje Fotky z posledního skenu. V přehledu zdrojů i v nastavení je jedna položka, ať je v ní fotek kolik chce; jako soubor zdroje vystupuje sama složka.
 */
final class SlozkaFotek {

	/** Kořen složky fotek; podle přípon se liší i definice. */
	static final class Def extends Root.Def {
		final Set<String> pripony;

		Def(final Set<String> pripony) {
			super(Integer.MAX_VALUE, Pattern.compile("(?i).*\\.(" + String.join("|", pripony) + ")"), null, true);
			this.pripony = pripony;
		}

		@Override
		public boolean vynechatSlozku(final Path slozka) {
			final Path jmeno = slozka.getFileName();
			return jmeno != null && jeSlozkaNahledu(jmeno.toString());
		}

		/** Definice vzniká při každé kontrole změn znovu a {@link Pattern} se podle obsahu neporovnává. */
		@Override
		public boolean equals(final Object obj) {
			return obj instanceof final Def d && pripony.equals(d.pripony);
		}

		@Override
		public int hashCode() {
			return pripony.hashCode();
		}
	}

	/** Složky náhledů a pomocných souborů jiných programů; fotky v nich nemají polohu a bývá jich hodně. */
	private static final Set<String> SLOZKY_NAHLEDU = Set.of("thumbnails.exfoto", "@eadir");

	/** Skrytá složka (začíná tečkou) nebo složka náhledů jiného programu, která se neprochází. */
	static boolean jeSlozkaNahledu(final String jmeno) {
		return jmeno.startsWith(".") || SLOZKY_NAHLEDU.contains(jmeno.toLowerCase(Locale.ROOT));
	}

	final KeFile zdroj;
	/** Fotky seřazené podle cesty. */
	final List<File> fotky;
	/** Fotky ze skenu i s časem změny a velikostí, ve stejném pořadí. */
	final List<KeFile> polozky;
	/** Změní se s každou přidanou, smazanou, přejmenovanou i přepsanou fotkou. */
	final String otisk;
	final long velikost;
	/** Čas změny a velikost fotek tak, jak je našel sken. */
	private final Map<File, IndexFotek.Klic> klice = new HashMap<>();

	private SlozkaFotek(final Root root, final Collection<KeFile> soubory) {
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
		zdroj = new KeFile(new FileAndTime(root.dir, nejnovejsi), root);
		fotky = Collections.unmodifiableList(seznam);
		polozky = List.copyOf(soubory);
		otisk = hasher.hash().toString();
		velikost = celkem;
	}

	/** Klíč indexu fotky podle skenu, null u fotky mimo složku. */
	IndexFotek.Klic klic(final File fotka) {
		return klice.get(fotka);
	}

	/**
	 * Přesune ze skenu do složky fotek všechny fotky, které v ní leží, i když je našla složka GPX; ta může být stejná, uvnitř nebo nad ní.
	 *
	 * @param sken
	 *            seznam, ze kterého se fotky odeberou
	 * @return null, když ve složce žádná fotka s vybranou příponou není
	 */
	static SlozkaFotek oddel(final List<KeFile> sken, final Root root) {
		final Path koren = root.dir.toPath().toAbsolutePath().normalize();
		final Set<String> pripony = ((Def) root.def).pripony;
		final Map<String, KeFile> fotky = new TreeMap<>();
		sken.removeIf(f -> {
			final Path cesta = f.getFile().toPath().toAbsolutePath().normalize();
			if (!NacitacImageMetadata.jeFotka(f.getFile()) || !cesta.startsWith(koren)) {
				return false;
			}
			if (pripony.contains(NacitacImageMetadata.pripona(f.getFile().getName())) && !veSlozceNahledu(koren.relativize(cesta))) {
				fotky.put(cesta.toString(), f);
			}
			return true;
		});
		return fotky.isEmpty() ? null : new SlozkaFotek(root, fotky.values());
	}

	/** Fotku ve složce náhledů najde i složka GPX, pokud zdroj Fotky obsahuje. */
	private static boolean veSlozceNahledu(final Path relativni) {
		for (int i = 0; i < relativni.getNameCount() - 1; i++) {
			if (jeSlozkaNahledu(relativni.getName(i).toString())) {
				return true;
			}
		}
		return false;
	}
}
