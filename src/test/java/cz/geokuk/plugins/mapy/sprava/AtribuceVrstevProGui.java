package cz.geokuk.plugins.mapy.sprava;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import com.google.common.io.ByteStreams;

/** Katalog vrstev s plnou atribucí a stav „máme“ pro testy GUI (konstruktory stavu jsou jen pro balíček správy map). */
public final class AtribuceVrstevProGui {

	private AtribuceVrstevProGui() {}

	/** Vrstva DEM pro Česko s plnou atribucí (povinná věta u Copernicu). */
	public static KatalogVrstev katalog(final String atribuceDlouha) {
		try {
			return KatalogVrstev.nacti(KatalogVrstevTest.katalog(KatalogVrstevTest.vrstva("dem/europe/czech-republic", "dem", "europe/czech-republic", "hgt-zip",
					KatalogVrstevTest.soubor("czech_republic_hgt.zip", "v1/czech_republic_hgt.zip", 80_000_000, KatalogVrstevTest.SHA),
					", \"attributionFull\": \"" + atribuceDlouha + "\"")), KatalogMap.vestaveny());
		} catch (final IOException e) {
			throw new IllegalStateException(e);
		}
	}

	/** Výběr vrstev ze zveřejněného katalogu geokuk-maps (vydání layers-2026-11). */
	public static KatalogVrstev katalogGeokukMaps() {
		try (InputStream in = AtribuceVrstevProGui.class.getResourceAsStream("layers-2026-11.json")) {
			return KatalogVrstev.nacti(new String(ByteStreams.toByteArray(in), StandardCharsets.UTF_8), KatalogMap.vestaveny());
		} catch (final IOException e) {
			throw new IllegalStateException(e);
		}
	}

	public static StavVrstvy mame(final KatalogovaVrstva v) {
		return StavVrstvy.novy(v).sMistni(StavVrstvy.Mistni.MAME, v.getVelikost(), false);
	}
}
