package cz.geokuk.util.file;

import java.io.File;
import java.nio.file.*;
import java.util.function.Predicate;

/** Napodobí soubory, které drží jiný program: {@link BezpecnyZapis} je nemůže nahradit. */
public final class ZamceneSoubory {

	/** Nahrazení souborů, které vyhoví, bude selhávat, dokud se nezavolá {@link #odemkni}. */
	public static void zamkni(final Predicate<File> soubor) {
		BezpecnyZapis.presun = (zdroj, cil, volby) -> {
			if (soubor.test(cil.toFile())) {
				throw new AccessDeniedException(cil.toString());
			}
			Files.move(zdroj, cil, volby);
		};
	}

	public static void odemkni() {
		BezpecnyZapis.presun = Files::move;
	}

	private ZamceneSoubory() {}
}
