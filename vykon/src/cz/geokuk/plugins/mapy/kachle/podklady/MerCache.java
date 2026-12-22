package cz.geokuk.plugins.mapy.kachle.podklady;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.IntFunction;

import javax.imageio.ImageIO;

import cz.geokuk.plugins.mapy.kachle.data.*;
import cz.geokuk.plugins.mapy.kachle.podklady.KachleManager.ItemToSave;
import cz.geokuk.util.file.Filex;

/**
 * Měření růstu a rychlosti cache dlaždic. {@code MerCache priprav slozka=… offline=N online=N} založí společný soubor cache jako po delším používání.
 * {@code MerCache relace slozka=… cislo=S offline=N online=N [ctenich=N]} je jedno spuštění programu (vlastní JVM): otevře cache, čte náhodné dlaždice podle
 * stáří, zapíše nové, čte při souběžném zápisu a vypíše řádek tabulky. Soubory před spuštěním zestárnou o hodinu, jako by se program spouštěl s odstupem.
 * {@code MerCache uzivatelska slozka=…} změří čtení a zápis uživatelské mapy a růst po změně její adresy.
 */
public class MerCache {

	private static final String TYP = "o0000002a.0000ffff";
	private static final int ZOOM = 15;
	private static final int DAVKA = 50;
	private static final int VLAKEN = 3;
	/** Sady dlaždic: původní offline a online, pak offline a online každé relace. */
	private static final int PUVODNI_OFFLINE = 0;
	private static final int PUVODNI_ONLINE = 1;

	private static final List<byte[]> OBRAZKY = new ArrayList<>();

	public static void main(final String[] a) throws Exception {
		final Map<String, String> p = new HashMap<>();
		for (int i = 1; i < a.length; i++) {
			final int r = a[i].indexOf('=');
			p.put(a[i].substring(0, r), a[i].substring(r + 1));
		}
		ImageIO.setUseCache(false);
		obrazky();
		final File slozka = new File(p.get("slozka"));
		switch (a[0]) {
		case "priprav" -> priprav(slozka, cislo(p, "offline", 40000), cislo(p, "online", 30000));
		case "relace" -> relace(slozka, p);
		case "uzivatelska" -> uzivatelska(slozka);
		default -> throw new IllegalArgumentException(a[0]);
		}
		System.exit(0);
	}

	private static int cislo(final Map<String, String> p, final String klic, final int vychozi) {
		return Integer.parseInt(p.getOrDefault(klic, String.valueOf(vychozi)));
	}

	/** PNG 256×256 velké 5 až 60 kB: část plochy je šum, zbytek jednobarevný. */
	private static void obrazky() throws Exception {
		final Random nahoda = new Random(1);
		for (int i = 0; i < 64; i++) {
			final BufferedImage o = new BufferedImage(256, 256, BufferedImage.TYPE_INT_RGB);
			final int radku = 6 + i * 66 / 64;
			for (int y = 0; y < radku; y++) {
				for (int x = 0; x < 256; x++) {
					o.setRGB(x, y * 256 / radku, nahoda.nextInt() & 0xFFFFFF);
				}
			}
			final ByteArrayOutputStream out = new ByteArrayOutputStream();
			ImageIO.write(o, "png", out);
			OBRAZKY.add(out.toByteArray());
		}
	}

	private static KachleCacheFolderHolder holder(final File slozka) {
		final KachleCacheFolderHolder h = new KachleCacheFolderHolder();
		h.setKachleCacheDir(new Filex(slozka, false, true));
		return h;
	}

	private static KaLoc misto(final int sada, final int i) {
		return KaLoc.ofXyz(1000 + sada * 210 + i % 200, 1000 + i / 200, ZOOM);
	}

	private static Ka offline(final int sada, final int i) {
		return new Ka(misto(sada, i), EKaType.OFFLINE_MF);
	}

	private static Ka online(final int sada, final int i) {
		return new Ka(misto(sada, i), EKaType.TURIST_M);
	}

	private static byte[] obrazek(final int i) {
		return OBRAZKY.get(Math.floorMod(i * 31, OBRAZKY.size()));
	}

	private static ItemToSave polozkaOffline(final int sada, final int i) {
		return new ItemToSave(offline(sada, i), TYP, obrazek(i));
	}

	private static ItemToSave polozkaOnline(final int sada, final int i) {
		return new ItemToSave(online(sada, i), obrazek(i));
	}

	private static void zapis(final KachleManager m, final int pocet, final IntFunction<ItemToSave> polozka) {
		for (int od = 0; od < pocet; od += DAVKA) {
			final List<ItemToSave> davka = new ArrayList<>();
			for (int i = od; i < Math.min(pocet, od + DAVKA); i++) {
				davka.add(polozka.apply(i));
			}
			if (!m.save(davka)) {
				throw new IllegalStateException("zápis selhal");
			}
		}
	}

	private static void priprav(final File slozka, final int offline, final int online) throws Exception {
		Files.createDirectories(slozka.toPath());
		final KachleManager m = new KachleDBManager(holder(slozka));
		final long t = System.nanoTime();
		zapis(m, offline, i -> polozkaOffline(PUVODNI_OFFLINE, i));
		zapis(m, online, i -> polozkaOnline(PUVODNI_ONLINE, i));
		System.out.printf(Locale.ROOT, "výchozí cache: %d offline a %d online dlaždic, %d MB, zápis %d dlaždic/s%n", offline, online, velikost(slozka), Math.round((offline + online) / sekund(t)));
	}

	private static double sekund(final long od) {
		return (System.nanoTime() - od) / 1e9;
	}

	private static long velikost(final File slozka) {
		long b = 0;
		for (final File f : Objects.requireNonNull(slozka.listFiles())) {
			b += f.length();
		}
		return b >> 20;
	}

	/** Doby čtení v ms; {@code nalezeno} je podíl dlaždic, které v cache jsou. */
	private static final class Cteni {
		final List<Double> ms = Collections.synchronizedList(new ArrayList<>());
		int nalezeno;

		double kvantil(final double q) {
			final List<Double> s = new ArrayList<>(ms);
			Collections.sort(s);
			return s.isEmpty() ? Double.NaN : s.get((int) Math.min(s.size() - 1, Math.floor(q * s.size())));
		}

		String text() {
			return ms.isEmpty() ? "–" : String.format(Locale.ROOT, "%.2f/%.2f", kvantil(0.5), kvantil(0.95));
		}
	}

	private static void cti(final KachleManager m, final Cteni c, final Ka ka, final String typ) {
		final long t = System.nanoTime();
		final boolean je = m.load(ka, typ) != null;
		c.ms.add((System.nanoTime() - t) / 1e6);
		if (je) {
			c.nalezeno++;
		}
	}

	private static Cteni ctiSadu(final KachleManager m, final int pocet, final int vSade, final int sada, final boolean offline, final Random nahoda) {
		final Cteni c = new Cteni();
		for (int k = 0; k < pocet && vSade > 0; k++) {
			final Ka ka = offline ? offline(sada, nahoda.nextInt(vSade)) : online(sada, nahoda.nextInt(vSade));
			cti(m, c, ka, offline ? TYP : ka.typToString());
		}
		return c;
	}

	private static void relace(final File slozka, final Map<String, String> p) throws Exception {
		final int s = cislo(p, "cislo", 1);
		final int[] offline = Arrays.stream(p.get("offline").split(",")).mapToInt(Integer::parseInt).toArray();
		final int online = cislo(p, "online", 1000);
		final int ctenich = cislo(p, "ctenich", 1000);
		final int puvodnichOffline = cislo(p, "puvodnichoffline", 40000);
		final int puvodnichOnline = cislo(p, "puvodnichonline", 30000);
		for (final File f : Objects.requireNonNull(slozka.listFiles())) {
			f.setLastModified(f.lastModified() - 3_600_000);
		}
		final long predtim = velikost(slozka);
		final KachleManager m = KachleManagerFactory.getInstance(holder(slozka));
		long t = System.nanoTime();
		m.predotevri();
		final double otevreni = sekund(t) * 1000;
		// Mazání starých generací běží na pozadí.
		Thread.sleep(1500);
		final long poStartu = velikost(slozka);
		final Random nahoda = new Random(s);
		// Zahřátí dekódování obrázků.
		for (int i = 0; i < 300; i++) {
			KachloDownloader.precti(new java.io.ByteArrayInputStream(obrazek(i)));
		}
		final Cteni on = ctiSadu(m, ctenich, puvodnichOnline, PUVODNI_ONLINE, false, nahoda);
		final Cteni puv = ctiSadu(m, ctenich, puvodnichOffline, PUVODNI_OFFLINE, true, nahoda);
		final Cteni minule = s > 1 ? ctiSadu(m, ctenich, offline[s - 2], 2 * (s - 1), true, nahoda) : new Cteni();
		final Cteni chybi = ctiSadu(m, ctenich, 1000, 149, true, nahoda);
		final StringBuilder zbylo = new StringBuilder();
		for (int r = 1; r < s; r++) {
			final int pocet = Math.min(200, offline[r - 1]);
			int je = 0;
			for (int k = 0; k < pocet; k++) {
				if (m.exists(offline(2 * r, k * (offline[r - 1] / pocet)), TYP)) {
					je++;
				}
			}
			zbylo.append(r == 1 ? "" : " ").append(100 * je / Math.max(1, pocet));
		}

		t = System.nanoTime();
		zapis(m, offline[s - 1] / 2, i -> polozkaOffline(2 * s, i));
		zapis(m, online, i -> polozkaOnline(2 * s + 1, i));
		final long zapisZaS = Math.round((offline[s - 1] / 2 + online) / sekund(t));

		// Druhá polovina offline dlaždic se zapisuje bez přestávek a současně se čte ve třech vláknech, polovina online a polovina offline dlaždice.
		final Cteni soubezneOnline = new Cteni();
		final Cteni soubezneOffline = new Cteni();
		final AtomicBoolean konec = new AtomicBoolean();
		final ExecutorService ex = Executors.newFixedThreadPool(VLAKEN);
		final List<Future<?>> ukoly = new ArrayList<>();
		for (int v = 0; v < VLAKEN; v++) {
			final Random r = new Random(100 * s + v);
			ukoly.add(ex.submit(() -> {
				while (!konec.get()) {
					final Ka ka = online(PUVODNI_ONLINE, r.nextInt(puvodnichOnline));
					cti(m, soubezneOnline, ka, ka.typToString());
					cti(m, soubezneOffline, offline(2 * s, r.nextInt(offline[s - 1] / 2)), TYP);
				}
			}));
		}
		final int zaklad = offline[s - 1] / 2;
		t = System.nanoTime();
		zapis(m, offline[s - 1] - zaklad, i -> polozkaOffline(2 * s, zaklad + i));
		final long soubeznyZapis = Math.round((offline[s - 1] - zaklad) / sekund(t));
		konec.set(true);
		for (final Future<?> f : ukoly) {
			f.get();
		}
		ex.shutdown();

		if (s == 1) {
			System.out.println("čtení = medián/p95 v ms s dekódováním; zbylo = kolik % offline dlaždic dřívějších spuštění je při startu v cache");
			System.out.println("spuštění | nových offline | MB před | MB po startu | MB na konci | soubory | otevření ms | online | offline původní | offline minulé | chybějící | zápis dl./s | při zápisu online (max) | při zápisu offline (max) | zápis při čtení dl./s | zbylo % (spuštění 1, 2, …)");
		}
		final StringBuilder soubory = new StringBuilder();
		final File[] vse = slozka.listFiles((d, j) -> j.endsWith(".sqlite"));
		Arrays.sort(Objects.requireNonNull(vse));
		for (final File f : vse) {
			soubory.append(soubory.length() == 0 ? "" : " ").append(f.getName().replace("tiles", "").replace(".sqlite", "")).append(":").append(f.length() >> 20);
		}
		System.out.printf(Locale.ROOT, "%d | %d | %d | %d | %d | %s | %.0f | %s | %s | %s | %s | %d | %s (%.0f) | %s (%.0f) | %d | %s%n", s, offline[s - 1], predtim, poStartu, velikost(slozka), soubory, otevreni, on.text(), puv.text(),
				minule.text(), chybi.text(), zapisZaS, soubezneOnline.text(), soubezneOnline.kvantil(1), soubezneOffline.text(), soubezneOffline.kvantil(1), soubeznyZapis, zbylo);
		if (on.nalezeno != ctenich || puv.nalezeno != ctenich || chybi.nalezeno != 0) {
			System.out.printf("CHYBA: online %d, původní offline %d z %d, chybějící %d%n", on.nalezeno, puv.nalezeno, ctenich, chybi.nalezeno);
		}
	}

	private static EKaType mapa(final File slozka, final String adresa) throws Exception {
		Files.createDirectories(slozka.toPath());
		Files.write(new File(slozka, "mer.mapa").toPath(), Arrays.asList("nazev=Mereni", "url=" + adresa), StandardCharsets.UTF_8);
		final Method m = Class.forName("cz.geokuk.plugins.mapy.kachle.data.UzivatelskeMapy").getDeclaredMethod("nactiSlozku", File.class);
		m.setAccessible(true);
		m.invoke(null, slozka);
		return Objects.requireNonNull(EKaType.podleJmena("user-mer"), "mapa se nenačetla");
	}

	private static void uzivatelska(final File slozka) throws Exception {
		final int n = 5000;
		for (int adresa = 1; adresa <= 2; adresa++) {
			final EKaType mapa = mapa(new File(slozka, "mapy"), "https://mapa" + adresa + ".example/{z}/{x}/{y}.png");
			final File cache = new File(slozka, "cache");
			Files.createDirectories(cache.toPath());
			final KachleManager m = KachleManagerFactory.getInstance(holder(cache));
			int cizich = 0;
			for (int i = 0; i < 200; i++) {
				if (m.exists(new Ka(misto(0, i), mapa))) {
					cizich++;
				}
			}
			long t = System.nanoTime();
			zapis(m, n, i -> new ItemToSave(new Ka(misto(0, i), mapa), obrazek(i)));
			final long zapis = Math.round(n / sekund(t));
			final Cteni c = new Cteni();
			final Random nahoda = new Random(1);
			for (int k = 0; k < 4000; k++) {
				final Ka ka = new Ka(misto(0, nahoda.nextInt(n)), mapa);
				if (k < 1000) {
					m.load(ka);
				} else {
					cti(m, c, ka, ka.typToString());
				}
			}
			System.out.printf(Locale.ROOT, "uživatelská mapa, %d. adresa: před zápisem v cache %d z 200 dlaždic, zápis %d dlaždic/s, čtení %s ms, cache %d MB%n", adresa, cizich, zapis, c.text(), velikost(cache));
		}
	}
}
