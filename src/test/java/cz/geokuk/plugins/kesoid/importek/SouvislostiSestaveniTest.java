package cz.geokuk.plugins.kesoid.importek;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.util.*;

import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;

import cz.geokuk.core.coordinates.Wgs;
import cz.geokuk.framework.ProgressModel;
import cz.geokuk.plugins.kesoid.*;
import cz.geokuk.plugins.kesoid.Souvislosti.Souvisejici;
import cz.geokuk.plugins.kesoid.genetika.Genom;
import cz.geokuk.plugins.kesoid.kind.kes.*;
import cz.geokuk.plugins.kesoid.kind.waymark.Waymark;
import cz.geokuk.plugins.kesoid.kind.waymark.WaymarkPlugin;
import cz.geokuk.plugins.kesoid.mvc.GccomNick;
import cz.geokuk.plugins.kesoid.sestaveni.*;
import cz.geokuk.util.file.*;

/** Ohlášení a vyřešení souvislostí v sestavovači kešoidů a jejich index. */
public class SouvislostiSestaveniTest {

	private static final Zdroj ZDROJ = new Zdroj(new File("a.gpx"));
	private static final Zdroj JINY = new Zdroj(new File("d.gpx"));
	private static final TypSouvislosti TYP = new TypSouvislosti("test.typ", "Prodává", "Prodává se v", false);
	private static final TypSouvislosti SERAZENY = new TypSouvislosti("test.serazeny", "Dobrodružství", "Zastávky", true);

	private final Genom genom = new Genom();
	private final List<String> vazby = new ArrayList<>();
	private SestavovacKesoidu sestavovac;
	private KesoidyBuilder builder;

	@Before
	public void setUp() {
		final ProgressModel progress = new ProgressModel();
		progress.inject(udalost -> {});
		sestavovac = new SestavovacKesoidu(genom, progress, (zdroj, klic) -> vazby.add(zdroj.soubor().getName() + ":" + klic));
		sestavovac.setSledovaneZdroje(f -> true);
		builder = sestavovac.pohled(new KesPlugin());
	}

	private static BodZdroje bod(final String jmeno, final double lat) {
		return new BodZdroje(jmeno, false, new Wgs(lat, 14.4), "název " + jmeno, Vyska.NEUVEDENA, null, ZDROJ);
	}

	private static Kes kes(final String kod) {
		final Kes kes = new Kes();
		kes.setIdentifier(kod);
		kes.setSize(EKesSize.SMALL);
		kes.setDifficulty(EKesDiffTerRating.ONE);
		kes.setTerrain(EKesDiffTerRating.ONE);
		return kes;
	}

	/** Hotová keš, jméno bodu je kód. */
	private KesoidBuilder<Kes> hotova(final String kod) {
		final KesoidBuilder<Kes> kb = builder.kesoid(kes(kod), KesPlugin.KES, bod(kod, 50));
		kb.hotovo();
		return kb;
	}

	private KesoidBuilder<Kes> hotova(final String kod, final String nazev) {
		final KesoidBuilder<Kes> kb = builder.kesoid(kes(kod), KesPlugin.KES, bod(kod, 50)).nazev(nazev);
		kb.hotovo();
		return kb;
	}

	private KesBag hotovo() {
		sestavovac.done(Collections.emptyMap(), Collections.emptySet(), InformaceOZdrojich.builder().done());
		return sestavovac.getKesBag();
	}

	private static List<String> kody(final List<Kesoid> kesoidy) {
		final List<String> vysledek = new ArrayList<>();
		for (final Kesoid k : kesoidy) {
			vysledek.add(k.getIdentifier());
		}
		return vysledek;
	}

	@Test
	public void vznikneAJeVidetZObouKoncu() {
		final Kes misto = hotova("GCM1").souvisi(TYP, "GCZ1", ZDROJ).kesoid();
		final Kes znamka = hotova("GCZ1").kesoid();
		final Souvislosti s = hotovo().getSouvislosti();
		Assert.assertEquals(1, s.pocet());
		final Souvislost sv = s.vsechny().get(0);
		Assert.assertSame(misto, sv.prvni());
		Assert.assertSame(znamka, sv.druhy());
		Assert.assertSame(znamka, sv.protejsek(misto));
		Assert.assertSame(misto, sv.protejsek(znamka));

		final List<Souvisejici> uMista = s.souvisejici(misto);
		Assert.assertEquals(1, uMista.size());
		Assert.assertTrue(uMista.get(0).prvniKonec());
		Assert.assertEquals("Prodává", uMista.get(0).nadpis());
		Assert.assertEquals(Collections.singletonList("GCZ1"), kody(uMista.get(0).kesoidy()));

		final List<Souvisejici> uZnamky = s.souvisejici(znamka);
		Assert.assertFalse(uZnamky.get(0).prvniKonec());
		Assert.assertEquals("Prodává se v", uZnamky.get(0).nadpis());
		Assert.assertEquals(Collections.singletonList("GCM1"), kody(uZnamky.get(0).kesoidy()));
		Assert.assertTrue(s.ma(misto));
		Assert.assertEquals(0, sestavovac.getVysledekSouvislosti().nevyresenych());
	}

	@Test
	public void kesoidBezSouvislostiNemaSkupiny() {
		hotova("GCM1").souvisi(TYP, "GCZ1", ZDROJ);
		hotova("GCZ1");
		final Kes jina = hotova("GC0003").kesoid();
		final Souvislosti s = hotovo().getSouvislosti();
		Assert.assertTrue(s.souvisejici(jina).isEmpty());
		Assert.assertFalse(s.ma(jina));
	}

	@Test
	public void neexistujiciDruhyNedaSouvislost() {
		hotova("GCM1").souvisi(TYP, "GCNENI", ZDROJ);
		final KesBag bag = hotovo();
		Assert.assertSame(Souvislosti.ZADNE, bag.getSouvislosti());
		Assert.assertEquals(1, sestavovac.getVysledekSouvislosti().nevyresenych());
		Assert.assertEquals(0, sestavovac.getVysledekSouvislosti().samaNaSebe());
	}

	@Test
	public void samaNaSebeSeZahodi() {
		hotova("GCM1").souvisi(TYP, "GCM1", ZDROJ);
		Assert.assertEquals(0, hotovo().getSouvislosti().pocet());
		Assert.assertEquals(1, sestavovac.getVysledekSouvislosti().samaNaSebe());
		Assert.assertEquals(0, sestavovac.getVysledekSouvislosti().nevyresenych());
	}

	@Test
	public void opakovanaSeSloucisNejmensimPoradim() {
		hotova("GCM1").souvisi(SERAZENY, "GCZ1", 5, ZDROJ).souvisi(SERAZENY, "GCZ1", 2, ZDROJ);
		hotova("GCZ1");
		final Souvislosti s = hotovo().getSouvislosti();
		Assert.assertEquals(1, s.pocet());
		Assert.assertEquals(2, s.vsechny().get(0).poradi());
	}

	@Test
	public void mNaN() {
		final List<Kes> mista = new ArrayList<>();
		for (int i = 1; i <= 3; i++) {
			mista.add(hotova("GCM" + i).souvisi(TYP, "GCZ1", ZDROJ).souvisi(TYP, "GCZ2", ZDROJ).kesoid());
		}
		final Kes z1 = hotova("GCZ1").kesoid();
		hotova("GCZ2");
		final Souvislosti s = hotovo().getSouvislosti();
		Assert.assertEquals(6, s.pocet());
		Assert.assertEquals(Arrays.asList("GCM1", "GCM2", "GCM3"), kody(s.souvisejici(z1).get(0).kesoidy()));
		Assert.assertEquals(Arrays.asList("GCZ1", "GCZ2"), kody(s.souvisejici(mista.get(1)).get(0).kesoidy()));
	}

	@Test
	public void serazenyTypPodlePoradiNeserazenyPrirozenePodleNazvu() {
		hotova("GCA3", "Zastávka A").souvisi(SERAZENY, "GCD", 3, ZDROJ);
		hotova("GCA1", "Zastávka B").souvisi(SERAZENY, "GCD", 1, ZDROJ);
		hotova("GCA2", "Zastávka C").souvisi(SERAZENY, "GCD", 2, ZDROJ);
		final Kes dobrodruzstvi = hotova("GCD").kesoid();
		final Kes misto = hotova("GCM", "Místo").souvisi(TYP, "GCN10", ZDROJ).souvisi(TYP, "GCN2", ZDROJ).souvisi(TYP, "GCCH", ZDROJ).souvisi(TYP, "GCC", ZDROJ)
				.kesoid();
		hotova("GCN10", "No. 10 Desítka");
		hotova("GCN2", "No. 2 Dvojka");
		hotova("GCCH", "Čáp");
		hotova("GCC", "Cesta");
		final Souvislosti s = hotovo().getSouvislosti();
		Assert.assertEquals("z pohledu druhého konce podle pořadí", Arrays.asList("GCA1", "GCA2", "GCA3"), kody(s.souvisejici(dobrodruzstvi).get(0).kesoidy()));
		Assert.assertEquals("„No. 2“ před „No. 10“, „Č“ za „C“", Arrays.asList("GCC", "GCCH", "GCN2", "GCN10"), kody(s.souvisejici(misto).get(0).kesoidy()));
	}

	@Test
	public void skupinyKesoiduPodleNadpisu() {
		final Kes k = hotova("GCK").souvisi(TYP, "GCZ", ZDROJ).souvisi(SERAZENY, "GCD", 1, ZDROJ).kesoid();
		hotova("GCZ");
		hotova("GCD");
		hotova("GCX").souvisi(TYP, "GCK", ZDROJ);
		final List<Souvisejici> skupiny = hotovo().getSouvislosti().souvisejici(k);
		final List<String> nadpisy = new ArrayList<>();
		for (final Souvisejici g : skupiny) {
			nadpisy.add(g.nadpis());
		}
		Assert.assertEquals(Arrays.asList("Dobrodružství", "Prodává", "Prodává se v"), nadpisy);
	}

	@Test
	public void nullNazevANullIdentifikatorNespadnou() throws Exception {
		final KesoidBuilder<Kes> bk = builder.kesoid(kes(null), KesPlugin.KES, bod("BEZ", 50)).nazev("Místo 2").souvisi(TYP, "GCZ1", ZDROJ);
		bk.hotovo();
		final Kes bezKodu = bk.kesoid();
		final KesoidBuilder<Kes> bezNazvu = hotova("GCZ1");
		// Builder název null nedovolí, index ho přesto má snést (Kesoid.getNazev může null vrátit).
		final Field nazev = Wpt.class.getDeclaredField("nazev");
		nazev.setAccessible(true);
		nazev.set(bezNazvu.kesoid().getFirstWpt(), null);
		final Kes prvni = hotova("GCA", "Áčko").souvisi(TYP, "GCZ1", ZDROJ).kesoid();
		hotova("GCM", "Místo").souvisi(TYP, "GCZ1", ZDROJ).souvisi(TYP, "GCA", ZDROJ);
		final Kes misto2 = hotova("GCM2", "Místo 2").souvisi(TYP, "GCZ1", ZDROJ).souvisi(TYP, "GCA", ZDROJ).kesoid();
		final Souvislosti s = hotovo().getSouvislosti();

		Assert.assertEquals("null název na konci", Arrays.asList("GCA", "GCZ1"), kody(s.souvisejici(misto2).get(0).kesoidy()));
		final List<String> uZnamky = kody(s.souvisejici(bezNazvu.kesoid()).get(0).kesoidy());
		Assert.assertEquals("kešoid bez identifikátoru souvislost má, při shodě názvu null kód na konci", Arrays.asList("GCA", "GCM", "GCM2", null), uZnamky);
		Assert.assertTrue(s.ma(bezKodu));
		Assert.assertSame("kešoid indexu i bez identifikátoru", bezKodu, s.nastupce(bezKodu));
		Assert.assertNull("jiný kešoid bez identifikátoru nástupce nemá", s.nastupce(kes(null)));
		Assert.assertSame(prvni, s.nastupce(prvni));

		final List<String> vsechny = new ArrayList<>();
		for (final Souvislost sv : s.vsechny()) {
			vsechny.add(sv.prvni().getIdentifier() + ">" + sv.druhy().getIdentifier());
		}
		Assert.assertEquals(Arrays.asList("GCA>GCZ1", "GCM>GCA", "GCM>GCZ1", "GCM2>GCA", "GCM2>GCZ1", "null>GCZ1"), vsechny);
	}

	@Test(expected = IllegalArgumentException.class)
	public void nullKodDruhehoNejde() {
		hotova("GCM1").souvisi(TYP, null, ZDROJ);
	}

	/** Bez zdroje by se ohlášení neuložilo a souvislost by se po přenačtení tiše ztratila. */
	@Test(expected = IllegalArgumentException.class)
	public void nullZdrojNejde() {
		hotova("GCM1").souvisi(TYP, "GCZ1", null);
	}

	@Test(expected = IllegalArgumentException.class)
	public void nullTypNejde() {
		hotova("GCM1").souvisi(null, "GCZ1", ZDROJ);
	}

	@Test
	public void ohlaseniPredIPoHotovo() {
		final KesoidBuilder<Kes> kb = builder.kesoid(kes("GCM1"), KesPlugin.KES, bod("GCM1", 50)).souvisi(TYP, "GCZ1", ZDROJ);
		kb.hotovo();
		kb.souvisi(TYP, "GCZ2", ZDROJ);
		hotova("GCZ1");
		hotova("GCZ2");
		Assert.assertEquals(Arrays.asList("GCZ1", "GCZ2"), kody(hotovo().getSouvislosti().souvisejici(kb.kesoid()).get(0).kesoidy()));
	}

	@Test
	public void bezHotovoSeOhlaseniZahodiBezZapocteni() {
		builder.kesoid(kes("GCM1"), KesPlugin.KES, bod("GCM1", 50)).souvisi(TYP, "GCZ1", ZDROJ);
		hotova("GCZ1");
		Assert.assertEquals(0, hotovo().getSouvislosti().pocet());
		Assert.assertEquals(0, sestavovac.getVysledekSouvislosti().nevyresenych());
	}

	@Test
	public void napricDruhy() {
		final KesoidyBuilder waymarky = sestavovac.pohled(new WaymarkPlugin());
		final Waymark wm = new Waymark();
		wm.setIdentifier("WM1");
		final KesoidBuilder<Waymark> wb = waymarky.kesoid(wm, WaymarkPlugin.WAYMARK, bod("WM1", 49));
		wb.hotovo();
		wb.souvisi(TYP, "GCZ1", JINY);
		final Kes z = hotova("GCZ1").kesoid();
		final Souvislosti s = hotovo().getSouvislosti();
		Assert.assertEquals(Collections.singletonList("WM1"), kody(s.souvisejici(z).get(0).kesoidy()));
	}

	/** Pořadí bagu se mezi plným a částečným načtením liší, vítěz proto nezávisí na něm, ale na jménu prvního waypointu. */
	@Test
	public void stejnyIdentifikatorVyhrajeNejmensiJmenoPrvnihoWaypointu() {
		hotova("GCM1").souvisi(TYP, "GCZ1", ZDROJ);
		builder.kesoid(kes("GCZ1"), KesPlugin.KES, bod("B2", 50)).hotovo();
		final KesoidBuilder<Kes> mensi = builder.kesoid(kes("GCZ1"), KesPlugin.KES, bod("A1", 50));
		mensi.hotovo();
		final Souvislosti s = hotovo().getSouvislosti();
		Assert.assertEquals(1, s.pocet());
		Assert.assertSame("ač je v bagu druhý", mensi.kesoid(), s.vsechny().get(0).druhy());
	}

	@Test
	public void kesoidyBezIdentifikatoruSeRadiPodleJmenaPrvnihoWaypointuNezavisleNaPoradiOhlaseni() {
		for (final boolean obracene : new boolean[] { false, true }) {
			setUp();
			final String[] jmena = obracene ? new String[] { "BB", "AA" } : new String[] { "AA", "BB" };
			final Kes[] kesoidy = new Kes[2];
			for (int i = 0; i < 2; i++) {
				final KesoidBuilder<Kes> kb = builder.kesoid(kes(null), KesPlugin.KES, bod(jmena[i], 50)).nazev("Stejný název").souvisi(TYP, "GCZ1", ZDROJ);
				kb.hotovo();
				kesoidy[i] = kb.kesoid();
			}
			final Kes z = hotova("GCZ1").kesoid();
			final Souvislosti s = hotovo().getSouvislosti();
			final List<String> poradi = new ArrayList<>();
			for (final Kesoid k : s.souvisejici(z).get(0).kesoidy()) {
				poradi.add(k.getFirstWpt().getName());
			}
			Assert.assertEquals("obráceně " + obracene, Arrays.asList("AA", "BB"), poradi);
			final List<String> vsechny = new ArrayList<>();
			for (final Souvislost sv : s.vsechny()) {
				vsechny.add(sv.prvni().getFirstWpt().getName());
			}
			Assert.assertEquals("obráceně " + obracene, Arrays.asList("AA", "BB"), vsechny);
		}
	}

	@Test
	public void serazenyTypZPohleduPrvnihoKoncePodleNazvu() {
		// zastávka patří do dvou dobrodružství; pořadí zastávky v nich na řazení u zastávky nemá vliv
		final Kes zastavka = hotova("GCS", "Zastávka").souvisi(SERAZENY, "GCD2", 1, ZDROJ).souvisi(SERAZENY, "GCD1", 5, ZDROJ).kesoid();
		hotova("GCD1", "Alfa");
		hotova("GCD2", "Beta");
		final Souvislosti s = hotovo().getSouvislosti();
		Assert.assertTrue(s.souvisejici(zastavka).get(0).prvniKonec());
		Assert.assertEquals(Arrays.asList("GCD1", "GCD2"), kody(s.souvisejici(zastavka).get(0).kesoidy()));
	}

	@Test
	public void protejsek() {
		final Kes a = kes("GCA");
		final Kes b = kes("GCB");
		final Souvislost sv = new Souvislost(TYP, a, b, 0);
		Assert.assertSame(b, sv.protejsek(a));
		Assert.assertSame(a, sv.protejsek(b));
		Assert.assertThrows(IllegalArgumentException.class, () -> sv.protejsek(kes("GCC")));
	}

	@Test
	public void nastupceStejnehoKoduATridy() {
		hotova("GCM1").souvisi(TYP, "GCZ1", ZDROJ);
		final Kes z = hotova("GCZ1").kesoid();
		final Souvislosti s = hotovo().getSouvislosti();
		Assert.assertSame("objekt z jiného bagu", z, s.nastupce(kes("GCZ1")));
		final Waymark jinaTrida = new Waymark();
		jinaTrida.setIdentifier("GCZ1");
		Assert.assertNull(s.nastupce(jinaTrida));
		Assert.assertNull(s.nastupce(kes("GC0404")));
		Assert.assertNull(s.nastupce(null));
	}

	@Test
	public void ohlaseniNepridaVazbuZdroju() {
		hotova("GCM1").souvisi(TYP, "GCZ1", ZDROJ).souvisi(TYP, "GCZ1", JINY);
		hotova("GCZ1");
		hotovo();
		Assert.assertEquals(Collections.emptyList(), vazby);
	}

	@Test
	public void ohlaseniSeUkladajiPodleZdrojeOhlaseni() {
		final Kes m = hotova("GCM1").souvisi(TYP, "GCZ1", ZDROJ).souvisi(TYP, "GCZ2", JINY).kesoid();
		hotova("GCZ1");
		hotova("GCZ2");
		Assert.assertEquals(2, hotovo().getSouvislosti().pocet());
		final Map<File, List<OhlasenaSouvislost>> poZdrojich = sestavovac.getSouvislostiPodleZdroje();
		Assert.assertEquals(new HashSet<>(Arrays.asList(ZDROJ.soubor(), JINY.soubor())), poZdrojich.keySet());
		Assert.assertEquals(Collections.singletonList(new OhlasenaSouvislost(TYP, m, "GCZ2", 0, JINY)), poZdrojich.get(JINY.soubor()));
	}

	@Test
	public void nesledovanyZdrojSeNeuklada() {
		sestavovac.setSledovaneZdroje(f -> false);
		hotova("GCM1").souvisi(TYP, "GCZ1", ZDROJ);
		hotova("GCZ1");
		Assert.assertEquals(1, hotovo().getSouvislosti().pocet());
		Assert.assertTrue(sestavovac.getSouvislostiPodleZdroje().isEmpty());
	}

	@Test
	public void prevzataOhlaseniSeVyresiProtiNovemuBagu() {
		// minulé načtení
		final Kes m = hotova("GCM1").souvisi(TYP, "GCZ1", ZDROJ).kesoid();
		hotovo();
		final List<OhlasenaSouvislost> stara = sestavovac.getSouvislostiPodleZdroje().get(ZDROJ.soubor());
		final List<Wpt> wpty = sestavovac.getWptyPodleZdroje().get(ZDROJ.soubor());
		// nové načtení: zdroj ohlášení převzatý ze skupiny, druhý kešoid je nový objekt
		setUp();
		sestavovac.prevezmiZeSkupiny(ZDROJ.soubor(), wpty, stara, "skupina", null);
		final Kes z = hotova("GCZ1").kesoid();
		final Souvislosti s = hotovo().getSouvislosti();
		Assert.assertEquals(1, s.pocet());
		Assert.assertSame(m, s.vsechny().get(0).prvni());
		Assert.assertSame(z, s.vsechny().get(0).druhy());
		Assert.assertEquals("znovu uložené pro další převzetí", stara, sestavovac.getSouvislostiPodleZdroje().get(ZDROJ.soubor()));
		Assert.assertNotSame("kopie, seznam skupiny se nemění", stara, sestavovac.getSouvislostiPodleZdroje().get(ZDROJ.soubor()));
	}

	@Test
	public void prevzataOhlaseniZamcenehoZdrojeSeUlozi() {
		final Kes m = hotova("GCM1").souvisi(TYP, "GCZ1", ZDROJ).kesoid();
		hotovo();
		final List<OhlasenaSouvislost> stara = sestavovac.getSouvislostiPodleZdroje().get(ZDROJ.soubor());
		setUp();
		for (final Wpt w : m.getWpts()) {
			sestavovac.pridejPrevzaty(w, ZDROJ.soubor());
		}
		sestavovac.pridejPrevzateSouvislosti(ZDROJ.soubor(), stara);
		hotova("GCZ1");
		Assert.assertEquals(1, hotovo().getSouvislosti().pocet());
		Assert.assertEquals(stara, sestavovac.getSouvislostiPodleZdroje().get(ZDROJ.soubor()));
	}

	@Test
	public void popisDoDiagnostikyBezKodu() {
		hotova("GCM1").souvisi(TYP, "GCZ1", ZDROJ).souvisi(TYP, "GCNENI", ZDROJ).souvisi(TYP, "GCM1", ZDROJ);
		hotova("GCZ1");
		hotovo();
		Assert.assertEquals(", souvislostí 1, nevyřešených 1, samých na sebe 1", MultiNacitac.popisSouvislosti(sestavovac.getVysledekSouvislosti()));
		Assert.assertEquals(", souvislostí 0", MultiNacitac.popisSouvislosti(new SestaveniSouvislosti.Vysledek(Souvislosti.ZADNE, 0, 0)));
		Assert.assertEquals("bez ohlášení se záznam nemění", "", MultiNacitac.popisSouvislosti(null));
	}

	@Test
	public void bezOhlaseniZadne() {
		hotova("GCZ1");
		Assert.assertSame(Souvislosti.ZADNE, hotovo().getSouvislosti());
		Assert.assertNull(sestavovac.getVysledekSouvislosti());
		Assert.assertEquals(0, Souvislosti.ZADNE.pocet());
		Assert.assertTrue(Souvislosti.ZADNE.souvisejici(kes("GCZ1")).isEmpty());
		Assert.assertNull(Souvislosti.ZADNE.nastupce(kes("GCZ1")));
	}

	@Test(expected = IllegalStateException.class)
	public void souvislostiBaguPredDone() {
		new KesBag(new Genom()).setSouvislosti(Souvislosti.ZADNE);
	}

	@Test(expected = IllegalStateException.class)
	public void souvislostiBaguPodruhe() {
		hotova("GCM1").souvisi(TYP, "GCZ1", ZDROJ);
		hotova("GCZ1");
		hotovo().setSouvislosti(Souvislosti.ZADNE);
	}

	@Test
	public void klicezdrojuSeOhlasenimNemeni() throws Exception {
		final KliceZdroje bez = klice("<wpt lat=\"50.1\" lon=\"14.4\"><name>SVA1</name><sym>Waypoint</sym></wpt>\n");
		final KliceZdroje s = klice("<wpt lat=\"50.1\" lon=\"14.4\"><name>SVA1</name><cmt>GC0001 TZP1234</cmt><sym>Waypoint</sym></wpt>\n");
		Assert.assertArrayEquals("ohlášení nepřidá klíč kódu druhého", bez.klice, s.klice);
	}

	/** Klíče jediného zdroje po přečtení GPX přes vstup načítání s testovacím pluginem; souvislosti se opravdu ohlásily. */
	private static KliceZdroje klice(final String wpt) throws Exception {
		final ProgressModel progress = new ProgressModel();
		progress.inject(udalost -> {});
		final KesoidImportBuilder ib = new KesoidImportBuilder(new Genom(), new GccomNick("Ja", 42), progress, new KesoidPluginManagerSTestovacimPluginem());
		ib.init();
		ib.setSledovaneZdroje(f -> true);
		final File adresar = new File("data");
		final File soubor = new File(adresar, "a.gpx");
		ib.setCurrentlyLoading(new KeFile(new FileAndTime(soubor, 0), new Root(adresar, new Root.Def(0, null, null))), true);
		new NacitacGpx().nacti(new ByteArrayInputStream(ImportKesiTest.gpx(wpt).getBytes(StandardCharsets.UTF_8)), "a.gpx", ib, null);
		final KliceZdroje klice = ib.getKliceZdroju().get(soubor);
		ib.done();
		final boolean ohlaseno = wpt.contains("<cmt>");
		Assert.assertEquals(ohlaseno ? 2 : 0, ib.getSouvislostiPodleZdroje().getOrDefault(soubor, List.of()).size());
		return klice;
	}
}
