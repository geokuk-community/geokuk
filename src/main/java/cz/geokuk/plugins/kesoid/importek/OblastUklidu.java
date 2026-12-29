package cz.geokuk.plugins.kesoid.importek;

import java.io.File;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.Collection;
import java.util.List;
import java.util.Objects;

/**
 * Složky, podle kterých úklid indexu fotek pozná, co s fotkou, která se nenašla: ve skenovaných složkách (zapnuté zdroje fotek, složka GPX) se zjistí, jestli
 * je na disku, ve složkách vypnutých zdrojů zůstane, a mimo obojí (odebraný nebo změněný zdroj) se smaže bez dotazu na disk.
 */
record OblastUklidu(List<Path> skenovane, List<Path> vypnute) {

	OblastUklidu {
		skenovane = List.copyOf(skenovane);
		vypnute = List.copyOf(vypnute);
	}

	static OblastUklidu z(final Collection<File> skenovane, final Collection<File> vypnute) {
		return new OblastUklidu(cesty(skenovane), cesty(vypnute));
	}

	private static List<Path> cesty(final Collection<File> slozky) {
		return slozky.stream().filter(Objects::nonNull).map(OblastUklidu::cesta).filter(Objects::nonNull).toList();
	}

	/** Null u neplatné cesty. */
	static Path cesta(final File f) {
		try {
			return f.toPath().toAbsolutePath().normalize();
		} catch (final InvalidPathException e) {
			return null;
		}
	}

	boolean jeVeSkenu(final Path p) {
		return skenovane.stream().anyMatch(p::startsWith);
	}

	boolean jeVeVypnutem(final Path p) {
		return vypnute.stream().anyMatch(p::startsWith);
	}
}
