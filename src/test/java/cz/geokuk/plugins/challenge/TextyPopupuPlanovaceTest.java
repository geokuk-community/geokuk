package cz.geokuk.plugins.challenge;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.BitSet;

import org.junit.Test;

/** Texty popupu plánovače: české tvary, vzdálenosti, pořadí chybějících sektorů. */
public class TextyPopupuPlanovaceTest {

	/** Výsledek, kde chybí zadané sektory; kandidáti jsou dvojice sektor → vzdálenosti v metrech. */
	static VysledekSektoru vysledek(final int[] chybi, final int[] nejiste, final double[][] kandidati) {
		final BitSet obsazene = new BitSet(360);
		obsazene.set(0, 360);
		final VysledekSektoru.Kandidati[] k = new VysledekSektoru.Kandidati[360];
		for (final int s : chybi) {
			obsazene.clear(s);
			k[s] = new VysledekSektoru.Kandidati(s);
		}
		for (final double[] radek : kandidati) {
			final int s = (int) radek[0];
			for (int i = 1; i < radek.length; i++) {
				k[s].pridej("GC" + s + "_" + i, radek[i]);
			}
		}
		final BitSet n = new BitSet(360);
		for (final int s : nejiste) {
			n.set(s);
		}
		return new VysledekSektoru(obsazene, n, k, 1000);
	}

	@Test
	public void tvaryKandidatu() {
		assertEquals("0 kandidátů", TextyPopupuPlanovace.kandidatu(0));
		assertEquals("1 kandidát", TextyPopupuPlanovace.kandidatu(1));
		assertEquals("2 kandidáti", TextyPopupuPlanovace.kandidatu(2));
		assertEquals("4 kandidáti", TextyPopupuPlanovace.kandidatu(4));
		assertEquals("5 kandidátů", TextyPopupuPlanovace.kandidatu(5));
		assertEquals("22 kandidátů", TextyPopupuPlanovace.kandidatu(22));
	}

	@Test
	public void vzdalenostRadkuSektoruMaStejnyZapisJakoNaMape() {
		final VysledekSektoru.Kandidati k = new VysledekSektoru.Kandidati(213);
		k.pridej("GC1", 38_140);
		assertEquals("213°  1 kandidát  nejbližší 38,1 km od středu", TextyPopupuPlanovace.radekSektoru(213, k));
		assertEquals("Střed: domov · 38,1 km", TextyKresleni.stredMimoVyrez("domov", 38_140, Double.NaN));
		assertEquals("38,1 km", StitkyPruhu.vzdalenost(38_140));
	}

	@Test
	public void radkySektoru() {
		final VysledekSektoru v = vysledek(new int[] { 213, 305 }, new int[0], new double[][] { { 213, 4000, 2790, 3000, 5000, 6000 } });
		assertEquals("213°  5 kandidátů  nejbližší 2,8 km od středu", TextyPopupuPlanovace.radekSektoru(213, v.kandidati(213)));
		assertEquals("305°  0 kandidátů  –", TextyPopupuPlanovace.radekSektoru(305, v.kandidati(305)));
		assertEquals("10°  0 kandidátů  –", TextyPopupuPlanovace.radekSektoru(10, null));
	}

	@Test
	public void souhrnAProcenta() {
		final int[] chybi = new int[82];
		for (int i = 0; i < chybi.length; i++) {
			chybi[i] = i;
		}
		final VysledekSektoru v = vysledek(chybi, new int[0], new double[0][]);
		assertEquals("Splněno 278 z 360 (77 %), chybí 82", TextyPopupuPlanovace.souhrn(v));
		assertEquals("77 %", TextyPopupuPlanovace.procenta(v));
	}

	@Test
	public void nejisteSektoryMajiLegenduStitkuPodlePrvnihoNejistehoSektoru() {
		assertEquals("", TextyPopupuPlanovace.nejiste(vysledek(new int[] { 1 }, new int[0], new double[0][])));
		assertEquals("„≈7°“ u keše: leží těsně u hranice sektoru.", TextyPopupuPlanovace.nejiste(vysledek(new int[] { 1 }, new int[] { 7 }, new double[0][])));
		assertEquals("první nejistý sektor", "„≈41°“ u keše: leží těsně u hranice sektoru.", TextyPopupuPlanovace.nejiste(vysledek(new int[] { 1 }, new int[] { 200, 41, 300 }, new double[0][])));
		assertEquals("text je stejný jako štítek na mapě", "„" + ZvyrazneniKese.textNejiste(41) + "“ u keše: leží těsně u hranice sektoru.", TextyPopupuPlanovace.nejiste(vysledek(new int[] { 1 }, new int[] { 41 }, new double[0][])));
	}

	@Test
	public void chybejiciPoKruzniciOdNulyJakoPosun() {
		final VysledekSektoru v = vysledek(new int[] { 47, 211, 213, 305, 2 }, new int[0], new double[][] { { 213, 2800 }, { 211, 4000 }, { 47, 6200, 9000 } });
		assertEquals(Arrays.asList(2, 47, 211, 213, 305), TextyPopupuPlanovace.chybejiciPoKruznici(v));
	}

	@Test
	public void napovedaATooltipRadku() {
		assertEquals("Shift+←/→ předchozí / další · Ctrl+Shift+šipka nejbližší kandidát · F4 jen kandidáti", TextyPopupuPlanovace.napovedaSeznamu(Challenge.Typ.SEKTORY_360));
		assertEquals("Shift+←/→ předchozí / další · Ctrl+Shift+šipka nejbližší kandidát · F4 jen kandidáti", TextyPopupuPlanovace.napovedaSeznamu(Challenge.Typ.DT_MATICE));
		assertEquals("Vybrané políčko: D3/T4 – 5 kandidátů", TextyPopupuPlanovace.vybranePolicko("D3/T4", 5, false, true));
		assertEquals("Vybrané políčko: D3/T4 – 50 nejbližších ke středu mapy", TextyPopupuPlanovace.vybranePolicko("D3/T4", 50, true, false));
		assertEquals("Obtížnost × terén – klikněte na políčko s číslem, na mapě se zvýrazní jeho keše:", TextyPopupuPlanovace.vybranePolicko(null, 0, false, false));
		assertEquals("Klik: vybrat sektor", TextyPopupuPlanovace.tipRadku(Challenge.Typ.SEKTORY_360, false));
		assertEquals("Klik: vybrat políčko", TextyPopupuPlanovace.tipRadku(Challenge.Typ.DT_MATICE, false));
		assertEquals("Klik: zrušit výběr", TextyPopupuPlanovace.tipRadku(Challenge.Typ.SEKTORY_360, true));
		assertEquals("", TextyPopupuPlanovace.bezKandidatu(Challenge.Typ.SEKTORY_360, 0));
		assertEquals("+ 1 sektor bez kandidátů", TextyPopupuPlanovace.bezKandidatu(Challenge.Typ.SEKTORY_360, 1));
		assertEquals("+ 140 sektorů bez kandidátů", TextyPopupuPlanovace.bezKandidatu(Challenge.Typ.SEKTORY_360, 140));
		assertEquals("+ 3 políčka bez kandidátů", TextyPopupuPlanovace.bezKandidatu(Challenge.Typ.DT_MATICE, 3));
	}

	@Test
	public void pravidlaAStred() {
		assertEquals("Stator", TextyPopupuPlanovace.pravidla(Challenge.ZdrojPravidel.STATOR));
		assertEquals("Project-GC", TextyPopupuPlanovace.pravidla(Challenge.ZdrojPravidel.PGC));
		assertEquals("domov", TextyPopupuPlanovace.stred(Challenge.Stred.domov()));
		assertEquals("keš GC12345", TextyPopupuPlanovace.stred(Challenge.Stred.listing("GC12345")));
		assertEquals("N50°05.220 E14°25.260", TextyPopupuPlanovace.stred(Challenge.Stred.souradnice(50.087, 14.421)));
	}

	@Test
	public void nalezyBezData() {
		assertEquals("1 nález nemá v načtených datech datum, do kalendáře se nepočítá.", TextyPopupuPlanovace.nalezyBezData(1));
		assertEquals("3 nálezy nemají v načtených datech datum, do kalendáře se nepočítají.", TextyPopupuPlanovace.nalezyBezData(3));
		assertEquals("300 nálezů nemá v načtených datech datum, do kalendáře se nepočítá.", TextyPopupuPlanovace.nalezyBezData(300));
	}

	@Test
	public void policka() {
		final VysledekPolicek p = new VysledekPolicek(81, Arrays.asList("D1/T1", "D5/T5"), java.util.Collections.emptyList());
		assertEquals("Splněno 79 z 81 (98 %), chybí 2", TextyPopupuPlanovace.souhrn(p));
		assertEquals("98 %", TextyPopupuPlanovace.procenta(p));
		assertEquals("0 %", TextyPopupuPlanovace.procenta(new VysledekPolicek(0, java.util.Collections.emptyList(), java.util.Collections.emptyList())));
		assertEquals("Chybějící políčka D/T s kandidáty (po řádcích):", TextyPopupuPlanovace.nadpisSeznamu(Challenge.Typ.DT_MATICE));
		assertEquals("Chybějící dny (od nejbližšího) a eventy, které je doplní:", TextyPopupuPlanovace.nadpisSeznamu(Challenge.Typ.KALENDAR));
		assertEquals("Chybějící sektory s kandidáty (od severu po směru hodin):", TextyPopupuPlanovace.nadpisSeznamu(Challenge.Typ.SEKTORY_360));
	}

	@Test
	public void omezeniStitkuSeUkazeJenKdyzSeUplatniStrop() {
		assertEquals(" ", TextyPopupuPlanovace.omezeniStitku(-1));
		assertEquals(" ", TextyPopupuPlanovace.omezeniStitku(200));
		assertEquals("Štítky na mapě: 200 nejbližších z 1\u00a0234", TextyPopupuPlanovace.omezeniStitku(1234));
	}

	@Test
	public void polickaSOpakovanimUkazujePostupVNalezech() {
		final int[] nalezu = new int[81];
		nalezu[0] = 2;
		nalezu[1] = 1;
		final java.util.List<String> chybejici = new java.util.ArrayList<>();
		for (int i = 0; i < 81; i++) {
			if (nalezu[i] < 3) {
				chybejici.add(VypocetMatice.stitek(i / 9, i % 9));
			}
		}
		final VysledekPolicek p = new VysledekPolicek(81, chybejici, java.util.Collections.<KandidatPolicka> emptyList(), 50, 3, nalezu);
		assertEquals("Splněno 3 z 243 nálezů (1 %), chybí 240 nálezů v 81 políčkách", TextyPopupuPlanovace.souhrn(p));
		assertEquals("Chybí 240 nálezů v 81 políčkách z 81 – klik ukáže podrobnosti", TextyPopupuPlanovace.tipOdznakuNalezu(p));
		assertEquals("Vybrané políčko: D1/T1 – 2 z 3 nálezů, 5 kandidátů", TextyPopupuPlanovace.vybranePolicko("D1/T1", 5, false, true, 2, 3));
		assertEquals("Vybrané políčko: D1/T1 – 0 z 3 nálezů, 1 kandidát", TextyPopupuPlanovace.vybranePolicko("D1/T1", 1, false, false, 0, 3));
		assertEquals("1 nález", TextyPopupuPlanovace.nalezu(1));
		assertEquals("3 nálezy", TextyPopupuPlanovace.nalezu(3));
		assertEquals("v 1 políčku", TextyPopupuPlanovace.vPolickach(1));
		assertEquals("1 %", TextyPopupuPlanovace.procenta(p));
	}
}
