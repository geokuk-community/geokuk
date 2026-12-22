package cz.geokuk.plugins.mapy.kachle.podklady;

import java.awt.image.BufferedImage;
import java.io.File;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;
import java.util.concurrent.*;

import org.junit.Assert;
import org.junit.Test;

import cz.geokuk.core.coordinates.Wgs;
import cz.geokuk.plugins.mapy.kachle.data.*;

/**
 * Stáhne dlaždice ze všech mapových podkladů a stínovaného reliéfu a ověří, že vracejí obrázek. Běží jen podle rozvrhu
 * (workflow mapove-podklady), při běžném buildu ne. Výsledek zapíše do target/mapove-podklady.md.
 */
public class MapovePodkladyIT {

	private static final Wgs PRAHA = new Wgs(50.0875, 14.4213);
	private static final Wgs BRATISLAVA = new Wgs(48.1486, 17.1077);
	/** Podklady s omezeným územím se zkouší uvnitř území; mimo něj server vrací chybu, i když funguje. */
	private static final Map<EKaType, Wgs> MISTA = new HashMap<>();
	static {
		MISTA.put(EKaType.CUZK_ORTO, PRAHA);
		MISTA.put(EKaType.CUZK_ZTM, PRAHA);
		MISTA.put(EKaType.RELIEF_CUZK, PRAHA);
		MISTA.put(EKaType.SK_ZBGIS_ORTO, BRATISLAVA);
		MISTA.put(EKaType.DE_TOPPLUS, new Wgs(52.5163, 13.3777));
		MISTA.put(EKaType.AT_BASEMAP, new Wgs(48.2082, 16.3738));
		MISTA.put(EKaType.CH_SWISSTOPO, new Wgs(46.9480, 7.4474));
	}
	private static final int[] ZOOMY = { 8, 13, 16 };
	private static final int TIMEOUT_S = 30;
	/** Server ZBGIS spojení z datových center mimo Slovensko odmítá, kontrola by trvale hlásila chybu. */
	private static final Set<EKaType> BEZ_KONTROLY = Collections.singleton(EKaType.SK_ZBGIS_ORTO);

	@Test
	public void kazdyPodkladSOmezenymUzemimMaMisto() {
		for (final EKaType typ : EKaType.values()) {
			if (typ.isOmezeneUzemi()) {
				Assert.assertTrue("chybí místo uvnitř území podkladu " + typ.name(), MISTA.containsKey(typ));
			}
		}
	}

	@Test
	public void vsechnyPodkladyVraceji() throws Exception {
		final KachloDownloader downloader = new KachloDownloader();
		final ExecutorService executor = Executors.newCachedThreadPool();
		final StringBuilder report = new StringBuilder("| Vrstva | Výsledek |\n|---|---|\n");
		final List<String> nefunkcni = new ArrayList<>();
		// Reliéf se kreslí přes podklad, mezi podklady proto není.
		final List<EKaType> typy = new ArrayList<>(Arrays.asList(EKaType.values()));
		typy.add(EKaType.RELIEF_CUZK);
		try {
			for (final EKaType typ : typy) {
				if (typ.isOffline()) {
					continue;
				}
				if (BEZ_KONTROLY.contains(typ)) {
					report.append("| ").append(typ.name()).append(" (").append(typ.getNazev()).append(") | nekontroluje se |\n");
					continue;
				}
				final Wgs misto = MISTA.containsKey(typ) ? MISTA.get(typ) : typ.name().startsWith("TUR_FREEMAP_SK") ? BRATISLAVA : PRAHA;
				String chyba = null;
				for (final int zoom : ZOOMY) {
					final int z = typ.fitMoumer(zoom);
					final URL url = new Ka(KaLoc.ofJZ(misto.toMou(), z), typ).getUrl();
					try {
						final Future<ImageWithData> stazeni = executor.submit(() -> downloader.downloadImage(url, typ.getHlavicky()));
						final ImageWithData img;
						try {
							img = stazeni.get(TIMEOUT_S, TimeUnit.SECONDS);
						} finally {
							stazeni.cancel(true);
						}
						if (jednobarevny(img)) {
							chyba = "z" + z + ": prázdná dlaždice";
						}
					} catch (final TimeoutException e) {
						chyba = "z" + z + ": bez odpovědi do " + TIMEOUT_S + " s";
					} catch (final ExecutionException e) {
						chyba = "z" + z + ": " + e.getCause();
					}
					if (chyba != null) {
						break;
					}
				}
				report.append("| ").append(typ.name()).append(" (").append(typ.getNazev()).append(") | ").append(chyba == null ? "OK" : chyba.replace("|", "/")).append(" |\n");
				if (chyba != null) {
					nefunkcni.add(typ.name());
				}
			}
		} finally {
			executor.shutdownNow();
			final File soubor = new File("target/mapove-podklady.md");
			Files.write(soubor.toPath(), report.toString().getBytes(StandardCharsets.UTF_8));
			System.out.println(report);
		}
		Assert.assertTrue("Nefunkční podklady: " + nefunkcni, nefunkcni.isEmpty());
	}

	private static boolean jednobarevny(final ImageWithData img) {
		if (!(img.getImg() instanceof BufferedImage)) {
			return false;
		}
		final BufferedImage bi = (BufferedImage) img.getImg();
		final int prvni = bi.getRGB(0, 0);
		for (int y = 0; y < bi.getHeight(); y += 4) {
			for (int x = 0; x < bi.getWidth(); x += 4) {
				if (bi.getRGB(x, y) != prvni) {
					return false;
				}
			}
		}
		return true;
	}
}
