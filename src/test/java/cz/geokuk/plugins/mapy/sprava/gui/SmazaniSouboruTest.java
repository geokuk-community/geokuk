package cz.geokuk.plugins.mapy.sprava.gui;

import java.io.File;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import org.junit.Assert;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import cz.geokuk.plugins.mapy.sprava.KatalogMap;
import cz.geokuk.plugins.mapy.sprava.KatalogVrstev;
import cz.geokuk.plugins.mapy.sprava.KatalogovaMapa;
import cz.geokuk.plugins.mapy.sprava.KatalogovaVrstva;
import cz.geokuk.plugins.mapy.sprava.VrstvyProGui;

/** Mazání vrstev a map: smaže jen soubory dané vrstvy nebo mapy (i s kontrolním součtem a rozpracovanými soubory) a vždy po potvrzení. */
public class SmazaniSouboruTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private static Set<String> jmena(final List<File> f) {
		final Set<String> j = new TreeSet<>();
		for (final File x : f) {
			j.add(x.getName());
		}
		return j;
	}

	private File vytvor(final File slozka, final String jmeno, final int bajtu) throws Exception {
		final File f = new File(slozka, jmeno);
		Files.write(f.toPath(), new byte[bajtu]);
		return f;
	}

	@Test
	public void souboryVrstvyVcetneSouctuARozpracovanych() throws Exception {
		final File slozka = tmp.newFolder("layers");
		final KatalogVrstev katalog = VrstvyProGui.katalogCesko();
		final KatalogovaVrstva trasy = katalog.podleId("tourist/europe/czech-republic").get();
		final String cesta = trasy.getSoubory().get(0).getCesta();
		final String vrstevnice = katalog.podleId("contours/europe/czech-republic").get().getSoubory().get(0).getCesta();
		Files.createDirectories(new File(slozka, cesta).getParentFile().toPath());
		final File[] vytvorene = { vytvor(slozka, cesta, 100), vytvor(slozka, cesta + ".sha256", 64), vytvor(slozka, cesta + ".stahuje", 10),
				vytvor(slozka, cesta + ".stahuje.info", 10), vytvor(slozka, cesta + ".stara", 10) };
		vytvor(slozka, vrstevnice, 100);
		vytvor(slozka, "cizi.map", 100);
		final List<File> soubory = SmazaniSouboru.souboryVrstvy(slozka, trasy);
		Assert.assertEquals(5, soubory.size());
		Assert.assertEquals(new TreeSet<>(Arrays.asList(vytvorene[0].getName(), vytvorene[1].getName(), vytvorene[2].getName(), vytvorene[3].getName(), vytvorene[4].getName())), jmena(soubory));
		Assert.assertTrue("bez složky nic", SmazaniSouboru.souboryVrstvy(null, trasy).isEmpty());
		Assert.assertTrue(SmazaniSouboru.smaz(soubory, () -> {}).isEmpty());
		Assert.assertTrue("cizí a jiná vrstva zůstaly", new File(slozka, "cizi.map").isFile() && new File(slozka, vrstevnice).isFile());
		Assert.assertTrue("smazat už smazané nevadí", SmazaniSouboru.smaz(soubory, () -> {}).isEmpty());
	}

	/** Smazání vrstvy tras smaže i její starší verzi (*.routes.map). */
	@Test
	public void souboryVrstvyVcetneStarsiVerze() throws Exception {
		final File slozka = tmp.newFolder("layers");
		final KatalogovaVrstva trasy = VrstvyProGui.katalogCesko().podleId("tourist/europe/czech-republic").get();
		Files.createDirectories(new File(slozka, "europe").toPath());
		final File stara = vytvor(slozka, "europe/czech-republic.routes.map", 100);
		final File soucet = vytvor(slozka, "europe/czech-republic.routes.map.sha256", 64);
		vytvor(slozka, "europe/slovakia.routes.map", 100);
		Assert.assertEquals(Arrays.asList(stara, soucet), SmazaniSouboru.souboryVrstvy(slozka, trasy));
	}

	@Test
	public void souboryMapyAPopis() throws Exception {
		final File slozka = tmp.newFolder("mapy");
		final KatalogovaMapa bayern = KatalogMap.vestaveny().podleId("europe/germany/bayern").get();
		vytvor(slozka, bayern.getNazevSouboru().toUpperCase(), 2_000_000);
		vytvor(slozka, "jina.map", 5);
		final List<File> soubory = SmazaniSouboru.souboryMapy(slozka, bayern);
		Assert.assertEquals(1, soubory.size());
		final String popis = SmazaniSouboru.popis(soubory);
		Assert.assertTrue(popis, popis.contains(bayern.getNazevSouboru().toUpperCase()));
		Assert.assertTrue(popis, popis.contains("2 MB"));
		Assert.assertTrue(popis, popis.contains("změněno"));
		Assert.assertTrue(popis, popis.endsWith("Celkem 2 MB"));
		Assert.assertTrue(SmazaniSouboru.souboryMapy(slozka, KatalogMap.vestaveny().podleId("europe/czech-republic").get()).isEmpty());
	}

	/** Bez potvrzení se nic nesmaže; po potvrzení se smaže, mimo EDT. */
	@Test(timeout = 20000)
	public void smazaniPoPotvrzeni() throws Exception {
		final File slozka = tmp.newFolder("vrstvy2");
		final File a = vytvor(slozka, "a.map", 10);
		final File b = vytvor(slozka, "b.map", 10);
		final JBlokMap[] blok = new JBlokMap[1];
		final List<String> texty = new ArrayList<>();
		final boolean[] ano = { false };
		javax.swing.SwingUtilities.invokeAndWait(() -> {
			blok[0] = new JBlokMap();
			blok[0].setZdrojSlozky(() -> slozka);
			blok[0].potvrzeni = (titulek, text) -> {
				texty.add(titulek + "|" + text);
				return ano[0];
			};
			blok[0].smazSPotvrzenim("Smazat testovací", Arrays.asList(a, b));
		});
		Assert.assertTrue(a.exists() && b.exists());
		Assert.assertTrue(texty.get(0), texty.get(0).contains("a.map") && texty.get(0).contains("b.map") && texty.get(0).contains("nejde vrátit"));
		ano[0] = true;
		javax.swing.SwingUtilities.invokeAndWait(() -> blok[0].smazSPotvrzenim("Smazat testovací", Arrays.asList(a, b)));
		while (a.exists() || b.exists()) {
			Thread.sleep(20);
		}
		javax.swing.SwingUtilities.invokeAndWait(() -> blok[0].smazSPotvrzenim("Smazat nic", new ArrayList<>()));
		Assert.assertEquals("prázdný seznam se ani neptá", 2, texty.size());
	}

	/** Zavření map před smazáním čeká na rozdělané otevírání map; EDT na něj čekat nesmí (#823), smaže se, až otevírání doběhne. */
	@Test(timeout = 20000)
	public void smazaniNecekaNaEdtNaOteviraniMap() throws Exception {
		final File slozka = tmp.newFolder("vrstvy3");
		final File a = vytvor(slozka, "a.map", 10);
		final cz.geokuk.plugins.mapy.kachle.KachleModel model = new cz.geokuk.plugins.mapy.kachle.KachleModel();
		final cz.geokuk.plugins.mapy.kachle.podklady.KachleZiskavac ziskavac = new cz.geokuk.plugins.mapy.kachle.podklady.KachleZiskavac();
		model.inject(ziskavac);
		final JBlokMap[] blok = new JBlokMap[1];
		javax.swing.SwingUtilities.invokeAndWait(() -> {
			blok[0] = new JBlokMap();
			blok[0].setZdrojSlozky(() -> slozka);
			blok[0].potvrzeni = (titulek, text) -> true;
		});
		// Jen model se získavačem; celé inject(KachleModel) by chtělo umístění souborů z nastavení.
		final java.lang.reflect.Field f = JBlokMap.class.getDeclaredField("kachleModel");
		f.setAccessible(true);
		f.set(blok[0], model);
		final java.util.concurrent.CountDownLatch pust = new java.util.concurrent.CountDownLatch(1);
		final Thread otevirani = cz.geokuk.plugins.mapy.kachle.podklady.OfflineMapyEdtTestPristup.drzZamek(ziskavac.getOfflineMapy(), pust);
		try {
			final long start = System.nanoTime();
			final java.util.concurrent.CountDownLatch hotovo = new java.util.concurrent.CountDownLatch(1);
			javax.swing.SwingUtilities.invokeLater(() -> {
				blok[0].smazSPotvrzenim("Smazat testovací", Arrays.asList(a));
				hotovo.countDown();
			});
			final boolean vcas = hotovo.await(1000, java.util.concurrent.TimeUnit.MILLISECONDS);
			final long ms = java.util.concurrent.TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);
			System.out.println("#823 měření: smazSPotvrzenim na EDT při drženém zámku trvalo " + (vcas ? ms : ">1000") + " ms");
			Assert.assertTrue("EDT čeká na zámek otevírání map", vcas && ms < 500);
			Assert.assertTrue("dokud otevírání neskončí, mapy nejsou zavřené a nemaže se", a.exists());
		} finally {
			pust.countDown();
			otevirani.join();
		}
		while (a.exists()) {
			Thread.sleep(20);
		}
	}

	/** Moduly, které si offline mapy otevírají samy, je zavřou dřív, než se mapa smaže. */
	@Test(timeout = 20000)
	public void predSmazanimSeUvolniVsechnyOfflineMapy() throws Exception {
		final File slozka = tmp.newFolder("vrstvy4");
		final File a = vytvor(slozka, "a.map", 10);
		final cz.geokuk.plugins.mapy.kachle.KachleModel model = new cz.geokuk.plugins.mapy.kachle.KachleModel();
		final List<Boolean> existovala = Collections.synchronizedList(new ArrayList<>());
		model.pridejUvolneniOfflineMap(() -> existovala.add(a.exists()));
		final java.lang.reflect.Field f = JBlokMap.class.getDeclaredField("kachleModel");
		f.setAccessible(true);
		javax.swing.SwingUtilities.invokeAndWait(() -> {
			final JBlokMap blok = new JBlokMap();
			blok.setZdrojSlozky(() -> slozka);
			blok.potvrzeni = (titulek, text) -> true;
			try {
				f.set(blok, model);
			} catch (final IllegalAccessException e) {
				throw new IllegalStateException(e);
			}
			blok.smazSPotvrzenim("Smazat testovací", Arrays.asList(a));
		});
		while (a.exists()) {
			Thread.sleep(20);
		}
		Assert.assertEquals(Collections.singletonList(true), existovala);
	}

	/** Hledání trasy, které čekalo ve frontě, mapu po uvolnění znovu otevře; Windows ji pak napoprvé nesmaže. */
	@Test
	public void znovuOtevrenaMapaSeSmazeDalsimPokusem() {
		final File a = new File("a.map");
		final File b = new File("b.map");
		final List<String> kroky = new ArrayList<>();
		final int[] otevreni = { 2 };
		final List<File> nesmazane = SmazaniSouboru.smaz(Arrays.asList(a, b), () -> kroky.add("uvolnit"), f -> {
			kroky.add(f.getName());
			if (f == b && otevreni[0]-- > 0) {
				throw new java.nio.file.FileSystemException("b.map");
			}
		}, 0);
		Assert.assertEquals(Collections.emptyList(), nesmazane);
		Assert.assertEquals(Arrays.asList("uvolnit", "a.map", "b.map", "uvolnit", "b.map", "uvolnit", "b.map"), kroky);
	}

	@Test
	public void trvaleOtevrenaMapaSeOhlasi() {
		final File a = new File("a.map");
		final int[] pokusu = { 0 };
		Assert.assertEquals(Collections.singletonList(a), SmazaniSouboru.smaz(Collections.singletonList(a), () -> pokusu[0]++, f -> {
			throw new java.nio.file.FileSystemException("a.map");
		}, 0));
		Assert.assertEquals(3, pokusu[0]);
	}

	/** Země stažená s jedním regionem: nabídne se jen smazání regionu; celá země až když jsou stažené všechny regiony; vždy jen jedna z kopií. */
	@Test
	public void souboryDvojitychMap() throws Exception {
		final File slozka = tmp.newFolder("dvojite");
		final KatalogMap katalog = KatalogMap.vestaveny();
		final KatalogovaMapa celek = katalog.podleId("europe/germany").get();
		vytvor(slozka, celek.getNazevSouboru(), 3);
		final List<KatalogovaMapa> vsechny = katalog.regiony(celek);
		Assert.assertTrue(vsechny.size() > 1);
		vytvor(slozka, vsechny.get(0).getNazevSouboru(), 2);

		final cz.geokuk.plugins.mapy.sprava.PokrytiMap.DvojitaMapa cast = cz.geokuk.plugins.mapy.sprava.PokrytiMap.dvojiteMapy(slozka, katalog).get(0);
		Assert.assertFalse("stažen jediný region, zbytek země by se smazáním celku ztratil", cast.isRegionyPokryvajiCelek());
		Assert.assertEquals(Arrays.asList(vsechny.get(0).getNazevSouboru()), nazvy(SmazaniSouboru.souboryDvojite(slozka, cast, true)));
		Assert.assertTrue(SmazaniSouboru.souboryDvojite(slozka, cast, false).isEmpty());

		for (final KatalogovaMapa r : vsechny) {
			final File f = new File(slozka, r.getNazevSouboru());
			if (!f.exists()) {
				vytvor(slozka, r.getNazevSouboru(), 2);
			}
		}
		final cz.geokuk.plugins.mapy.sprava.PokrytiMap.DvojitaMapa cela = cz.geokuk.plugins.mapy.sprava.PokrytiMap.dvojiteMapy(slozka, katalog).get(0);
		Assert.assertTrue(cela.isRegionyPokryvajiCelek());
		Assert.assertEquals(Arrays.asList(celek.getNazevSouboru()), nazvy(SmazaniSouboru.souboryDvojite(slozka, cela, false)));
		Assert.assertEquals(vsechny.size(), SmazaniSouboru.souboryDvojite(slozka, cela, true).size());
		Assert.assertFalse(nazvy(SmazaniSouboru.souboryDvojite(slozka, cela, true)).contains(celek.getNazevSouboru()));
	}

	private static List<String> nazvy(final List<File> f) {
		final List<String> n = new ArrayList<>();
		for (final File x : f) {
			n.add(x.getName());
		}
		return n;
	}
}
