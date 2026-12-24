package cz.geokuk.plugins.cesty.routovani;

import static org.junit.Assert.*;

import java.util.*;
import java.util.concurrent.CancellationException;

import org.junit.Test;

/** Graf cest: spojování bodů, přichycení k cestě a nejlevnější trasa. */
public class GrafCestTest {

	private static final int LAT = 50_000_000;
	private static final int LON = 14_000_000;

	private static GrafCest graf() {
		return new GrafCest(LAT - 1000, LON - 1000, LAT + 100_000, LON + 100_000);
	}

	private static GrafCest.Prichyceni prichyt(final GrafCest graf, final int lat, final int lon) {
		return graf.nejblizsiVKomponentach(lat, lon)[0];
	}

	@Test
	public void bodyLisiciSeOMikrostupenJsouJedenUzel() {
		final GrafCest graf = graf();
		graf.pridejCaru(new int[] { LAT, LON, LAT, LON + 100 }, 1);
		graf.pridejCaru(new int[] { LAT + 1, LON + 99, LAT + 100, LON + 100 }, 1);
		graf.pridejCaru(new int[] { LAT + 102, LON + 100, LAT + 200, LON + 100 }, 1);
		graf.dokonci();
		assertEquals(5, graf.pocetUzlu());
		assertEquals(3, graf.pocetHran());
		assertEquals("o dva mikrostupně vedle už je jiný uzel", 2, graf.pocetKomponent());
		assertEquals(LAT + 100, graf.lat(2));
		assertEquals(LON + 100, graf.lon(2));
	}

	@Test
	public void opakovanyBodCaryNeniHrana() {
		final GrafCest graf = graf();
		graf.pridejCaru(new int[] { LAT, LON, LAT, LON, LAT, LON + 100 }, 1);
		assertEquals(1, graf.pocetHran());
	}

	@Test
	public void komponentaZaOkrajemJeOtevrena() {
		final GrafCest graf = graf();
		graf.pridejCaru(new int[] { LAT, LON, LAT, LON + 100 }, 1);
		graf.pridejCaru(new int[] { LAT + 500, LON, LAT + 500, LON - 1001 }, 1);
		graf.pridejCaru(new int[] { LAT + 700, LON, LAT + 100_001, LON }, 1);
		graf.dokonci();
		assertFalse(graf.isOtevrena(0));
		assertTrue(graf.isOtevrena(1));
		assertTrue(graf.isOtevrena(2));
	}

	@Test
	public void prichyceniKNejblizsimuMistu() {
		final GrafCest graf = graf();
		graf.pridejCaru(new int[] { LAT, LON, LAT, LON + 1000, LAT + 1000, LON + 1000 }, 1);
		graf.dokonci();
		final GrafCest.Prichyceni p = prichyt(graf, LAT + 100, LON + 250);
		assertEquals(0, p.hrana);
		assertEquals(0.25, p.t, 1e-9);
		assertEquals(LAT, p.lat);
		assertEquals(LON + 250, p.lon);
		assertEquals(graf.metry(LAT + 100, LON + 250, LAT, LON + 250), p.vzdalenost, 1e-6);
		assertEquals("stupeň šířky má asi 111,2 km", 11.12, p.vzdalenost, 0.01);
		final GrafCest.Prichyceni zaKoncem = prichyt(graf, LAT + 2000, LON + 1000);
		assertEquals(1, zaKoncem.hrana);
		assertEquals(LAT + 1000, zaKoncem.lat);
	}

	@Test
	public void trasaVRamciJedneHranyJdeRovnou() {
		final GrafCest graf = graf();
		graf.pridejCaru(new int[] { LAT, LON, LAT, LON + 1000 }, 1);
		graf.dokonci();
		assertArrayEquals(new int[] { LAT, LON + 700, LAT, LON + 200 }, graf.najdiCestu(prichyt(graf, LAT, LON + 700), prichyt(graf, LAT, LON + 200), () -> false));
	}

	/** Delší, ale výhodnější cesta vyhraje nad kratší po silnici. */
	@Test
	public void koeficientRozhodujeOTrase() {
		for (final float koef : new float[] { 1.2f, 3f }) {
			final GrafCest graf = graf();
			graf.pridejCaru(new int[] { LAT, LON - 100, LAT, LON }, 1);
			graf.pridejCaru(new int[] { LAT, LON, LAT, LON + 1000 }, koef);
			graf.pridejCaru(new int[] { LAT, LON, LAT + 400, LON + 500, LAT, LON + 1000 }, 1);
			graf.pridejCaru(new int[] { LAT, LON + 1000, LAT, LON + 1100 }, 1);
			graf.dokonci();
			final int[] trasa = graf.najdiCestu(prichyt(graf, LAT, LON - 50), prichyt(graf, LAT, LON + 1050), () -> false);
			final int[] ocekavana = koef < 2 ? new int[] { LAT, LON - 50, LAT, LON, LAT, LON + 1000, LAT, LON + 1050 }
					: new int[] { LAT, LON - 50, LAT, LON, LAT + 400, LON + 500, LAT, LON + 1000, LAT, LON + 1050 };
			assertArrayEquals("koeficient " + koef, ocekavana, trasa);
		}
	}

	@Test
	public void meziOddelenymiCestamiTrasaNeni() {
		final GrafCest graf = graf();
		graf.pridejCaru(new int[] { LAT, LON, LAT, LON + 100 }, 1);
		graf.pridejCaru(new int[] { LAT + 500, LON, LAT + 500, LON + 100 }, 1);
		graf.dokonci();
		final GrafCest.Prichyceni[] p = graf.nejblizsiVKomponentach(LAT, LON);
		assertNull(graf.najdiCestu(p[0], p[1], () -> false));
	}

	/** Mřížka větší než počáteční velikost polí; cena trasy se porovná s jednoduchým výpočtem bez odhadu. */
	@Test
	public void velkaMrizkaDaNejlevnejsiTrasu() {
		final int n = 60;
		final int krok = 1000;
		final Random nahoda = new Random(7);
		final GrafCest graf = graf();
		final Map<String, Double> ceny = new HashMap<>();
		final List<int[]> hrany = new ArrayList<>();
		for (int i = 0; i < n; i++) {
			for (int j = 0; j < n; j++) {
				for (int smer = 0; smer < 2; smer++) {
					final int i2 = i + smer;
					final int j2 = j + 1 - smer;
					if (i2 < n && j2 < n) {
						final float koef = 1 + nahoda.nextInt(40) / 10f;
						final int[] h = { LAT + i * krok, LON + j * krok, LAT + i2 * krok, LON + j2 * krok };
						graf.pridejCaru(h, koef);
						final double cena = koef * graf.metry(h[0], h[1], h[2], h[3]);
						ceny.put(Arrays.toString(h), cena);
						ceny.put(Arrays.toString(new int[] { h[2], h[3], h[0], h[1] }), cena);
						hrany.add(new int[] { i * n + j, i2 * n + j2 });
					}
				}
			}
		}
		graf.dokonci();
		assertEquals(n * n, graf.pocetUzlu());
		assertEquals(2 * n * (n - 1), graf.pocetHran());
		assertEquals(1, graf.pocetKomponent());

		// Bellmanův–Fordův výpočet podle polohy v mřížce
		final double[] vzd = new double[n * n];
		Arrays.fill(vzd, Double.POSITIVE_INFINITY);
		vzd[0] = 0;
		for (boolean zmena = true; zmena;) {
			zmena = false;
			for (final int[] h : hrany) {
				final double cena = ceny.get(Arrays.toString(new int[] { LAT + h[0] / n * krok, LON + h[0] % n * krok, LAT + h[1] / n * krok, LON + h[1] % n * krok }));
				if (vzd[h[0]] + cena < vzd[h[1]]) {
					vzd[h[1]] = vzd[h[0]] + cena;
					zmena = true;
				} else if (vzd[h[1]] + cena < vzd[h[0]]) {
					vzd[h[0]] = vzd[h[1]] + cena;
					zmena = true;
				}
			}
		}
		for (final int cil : new int[] { n * n - 1, n - 1, n * (n - 1), n * n / 2 + n / 2 }) {
			final int[] trasa = graf.najdiCestu(prichyt(graf, LAT, LON), prichyt(graf, LAT + cil / n * krok, LON + cil % n * krok), () -> false);
			double cena = 0;
			for (int i = 2; i + 1 < trasa.length; i += 2) {
				if (trasa[i] != trasa[i - 2] || trasa[i + 1] != trasa[i - 1]) {
					cena += ceny.get(Arrays.toString(new int[] { trasa[i - 2], trasa[i - 1], trasa[i], trasa[i + 1] }));
				}
			}
			assertEquals("cíl " + cil, vzd[cil], cena, 1e-3);
		}
	}

	@Test
	public void zruseniPrerusiHledani() {
		final GrafCest graf = graf();
		final int[] cara = new int[2 * 5000];
		for (int i = 0; i < 5000; i++) {
			cara[2 * i] = LAT + i * 10;
			cara[2 * i + 1] = LON;
		}
		graf.pridejCaru(cara, 1);
		graf.dokonci();
		final GrafCest.Prichyceni start = prichyt(graf, LAT, LON);
		final GrafCest.Prichyceni cil = prichyt(graf, LAT + 49_990, LON);
		assertThrows(CancellationException.class, () -> graf.najdiCestu(start, cil, () -> true));
		final int[] trasa = graf.najdiCestu(start, cil, () -> false);
		assertEquals(LAT, trasa[0]);
		assertEquals(LAT + 49_990, trasa[trasa.length - 2]);
	}
}
