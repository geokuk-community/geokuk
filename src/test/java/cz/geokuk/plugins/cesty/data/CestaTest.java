package cz.geokuk.plugins.cesty.data;

import java.util.*;
import java.util.function.Consumer;

import org.junit.*;
import org.mockito.Mockito;

import cz.geokuk.core.coordinates.*;
import cz.geokuk.plugins.kesoid.Wpt;

/** Úpravy cest tak, jak je dělá uživatel v mapě. */
public class CestaTest {

	private static final Mou A = new Wgs(50.00, 14.00).toMou();
	private static final Mou B = new Wgs(50.01, 14.00).toMou();
	private static final Mou C = new Wgs(50.01, 14.02).toMou();
	private static final Mou D = new Wgs(50.00, 14.02).toMou();

	private final Updator updator = new Updator();
	private Doc doc;

	@Before
	public void setUp() {
		doc = new Doc();
	}

	private Cesta cesta(final Mou... body) {
		final Cesta cesta = Cesta.create();
		updator.xadd(doc, cesta);
		for (final Mou mou : body) {
			updator.pridejNaKonec(cesta, mou);
		}
		cesta.kontrolaKonzistence();
		return cesta;
	}

	private static List<Mou> body(final Cesta cesta) {
		final List<Mou> vysledek = new ArrayList<>();
		for (final Bod bod : cesta.getBody()) {
			vysledek.add(bod.getMou());
		}
		return vysledek;
	}

	private static Bod bod(final Cesta cesta, final int index) {
		final Iterator<Bod> it = cesta.getBody().iterator();
		for (int i = 0; i < index; i++) {
			it.next();
		}
		return it.next();
	}

	private static double dalka(final Mou... body) {
		double suma = 0;
		for (int i = 1; i < body.length; i++) {
			suma += FGeoKonvertor.dalka(body[i - 1].toWgs(), body[i].toWgs());
		}
		return suma;
	}

	@Test
	public void odebranyBodNeexistuje() {
		final Cesta dlouha = cesta(A, B, C);
		final Bod prostredni = bod(dlouha, 1);
		final Bod krajni = bod(dlouha, 2);
		Assert.assertTrue(prostredni.existuje());
		updator.removeBod(prostredni);
		Assert.assertFalse("odebraný ze středu cesty", prostredni.existuje());
		updator.removeBod(krajni);
		Assert.assertFalse("odebraný z kraje cesty", krajni.existuje());
		Assert.assertTrue("zbylý bod", bod(dlouha, 0).existuje());

		final Cesta kratka = cesta(C, D);
		final Bod zbyly = bod(kratka, 1);
		updator.removeBod(bod(kratka, 0));
		updator.removeBod(zbyly);
		Assert.assertFalse("bod zrušené cesty", zbyly.existuje());
	}

	@Test
	public void prazdnaAJednobodova() {
		final Cesta prazdna = cesta();
		Assert.assertTrue(prazdna.isEmpty());
		Assert.assertFalse(prazdna.isJednobodova());
		Assert.assertFalse(prazdna.isKruh());
		Assert.assertEquals(0, prazdna.dalka(), 0);

		final Cesta jednobodova = cesta(A);
		Assert.assertTrue(jednobodova.isJednobodova());
		Assert.assertFalse(jednobodova.isKruh());
		Assert.assertEquals(0, jednobodova.dalka(), 0);
		Assert.assertEquals(A, jednobodova.getStart().getMou());
		Assert.assertEquals(A, jednobodova.getCil().getMou());
	}

	/** Pata kolmice musí na úsek padnout i tehdy, když je opsaný obdélník úseku široký nula; chyba zaokrouhlení závisí na poloze úseku. */
	@Test
	public void svislyAVodorovnyUsekSeNajde() {
		for (int i = 0; i < 200; i++) {
			final Mou zacatek = new Mou(123_456_789 + i * 1_234_567, 512_345_678 + i * 1_357_911);
			final int delka = 20_003 + i * 997;
			for (final boolean svisly : new boolean[] { true, false }) {
				doc = new Doc();
				final Cesta cesta = cesta(zacatek, svisly ? new Mou(zacatek.xx, zacatek.yy + delka) : new Mou(zacatek.xx + delka, zacatek.yy));
				final Mou mys = svisly ? new Mou(zacatek.xx + 300, zacatek.yy + delka / 2) : new Mou(zacatek.xx + delka / 2, zacatek.yy + 300);
				Assert.assertSame((svisly ? "svislý " : "vodorovný ") + zacatek, cesta.getStart().getUvpred(),
						cesta.locateNejblizsiDoKvadratuVzdalenosi(mys, 400 * 400, false).bousek);
			}
		}
	}

	@Test
	public void dokumentSPrazdnouCestouSpocitaJednobodoveAPrazdne() {
		cesta();
		cesta(A);
		cesta(A, B);
		Assert.assertEquals(1, doc.getPocetJednobodovychCest());
		Assert.assertEquals(1, doc.getPocetPrazdnychCest());
	}

	@Test
	public void delkaJeSoucetUseku() {
		final Cesta cesta = cesta(A, B, C, D);
		Assert.assertEquals(Arrays.asList(A, B, C, D), body(cesta));
		Assert.assertEquals(dalka(A, B, C, D), cesta.dalka(), 0.01);
		Assert.assertEquals(dalka(A, D), cesta.dalkaStartuACile(), 0.01);
		Assert.assertEquals(1112, dalka(A, B), 2);
	}

	@Test
	public void kruh() {
		final Cesta cesta = cesta(A, B, C, D, A);
		Assert.assertTrue(cesta.isKruh());
		Assert.assertEquals(0, cesta.dalkaStartuACile(), 0.01);
	}

	@Test
	public void obraceni() {
		final Cesta cesta = cesta(A, B, C);
		final double dalka = cesta.dalka();
		updator.reverse(cesta);
		cesta.kontrolaKonzistence();
		Assert.assertEquals(Arrays.asList(C, B, A), body(cesta));
		Assert.assertEquals(dalka, cesta.dalka(), 0.01);
	}

	@Test
	public void odebraniBoduUprostred() {
		final Cesta cesta = cesta(A, B, C);
		final Bod b = bod(cesta, 1);
		updator.removeBod(b);
		cesta.kontrolaKonzistence();
		Assert.assertEquals(Arrays.asList(A, C), body(cesta));
		Assert.assertEquals(dalka(A, C), cesta.dalka(), 0.01);
	}

	@Test
	public void rozdeleniVBode() {
		final Cesta cesta = cesta(A, B, C, D);
		final double celkem = cesta.dalka();
		final Bod b = bod(cesta, 1);
		final Cesta druha = updator.rozdelCestuVBode(b);
		cesta.kontrolaKonzistence();
		druha.kontrolaKonzistence();
		Assert.assertEquals(Arrays.asList(A, B), body(cesta));
		Assert.assertEquals(Arrays.asList(B, C, D), body(druha));
		Assert.assertEquals(celkem, cesta.dalka() + druha.dalka(), 0.01);
		doc.kontrolaKonzistence();
	}

	@Test
	public void pripojeniCestyZa() {
		final Cesta prvni = cesta(A, B);
		final Cesta druha = cesta(C, D);
		updator.pipojitCestuZa(prvni, druha);
		prvni.kontrolaKonzistence();
		Assert.assertEquals(Arrays.asList(A, B, C, D), body(prvni));
		Assert.assertEquals(dalka(A, B, C, D), prvni.dalka(), 0.01);
	}

	@Test
	public void pripojeniNavazujiciCestySlouciSpolecnyBod() {
		final Cesta prvni = cesta(A, B);
		final Cesta druha = cesta(B, C);
		updator.pipojitCestuZa(prvni, druha);
		prvni.kontrolaKonzistence();
		Assert.assertEquals(Arrays.asList(A, B, C), body(prvni));
	}

	@Test
	public void vlozeniBoduDoUseku() {
		final Cesta cesta = cesta(A, C);
		final Usek usek = cesta.getUseky().iterator().next();
		updator.rozdelUsekNaDvaNove(usek, B);
		cesta.kontrolaKonzistence();
		Assert.assertEquals(Arrays.asList(A, B, C), body(cesta));
	}

	@Test
	public void vzdusneUseky() {
		final Cesta cesta = cesta(A, B, C, D);
		final Iterator<Usek> useky = cesta.getUseky().iterator();
		updator.setVzdusny(useky.next(), true);
		useky.next();
		updator.setVzdusny(useky.next(), true);
		Assert.assertEquals(2, cesta.getPocetVzdusnychUseku());
		Assert.assertEquals(2, cesta.getPocetPodcestVzdusnychUseku());
	}

	@Test
	public void nejblizsiBodNeboUsek() {
		final Cesta cesta = cesta(A, B, C, D);
		final Bousek0 naBode = cesta.locateNejblizsi(C);
		Assert.assertTrue(naBode instanceof Bod);
		Assert.assertEquals(C, ((Bod) naBode).getMou());

		final Bousek0 uprostredUseku = cesta.locateNejblizsi(new Wgs(50.0101, 14.01).toMou());
		Assert.assertTrue(uprostredUseku instanceof Usek);
		Assert.assertEquals(B, ((Usek) uprostredUseku).getBvzad().getMou());
	}

	/** Název cesty z GPX se v nabídkách zobrazí jako text. */
	@Test
	public void nazevVHtmlJeText() {
		final Cesta cesta = Cesta.create();
		cesta.setNazev("Výlet <img src=http://sledovac/c> & spol.");
		Assert.assertEquals(" <i>\"Výlet &lt;img src=http://sledovac/c&gt; &amp; spol.\"</i>", cesta.getNazevHtml());
	}

	@Test
	public void pripojeniCestyPred() {
		final Cesta prvni = cesta(C, D);
		final Cesta druha = cesta(A, B);
		updator.pipojitCestuPred(prvni, druha);
		doc.kontrolaKonzistence();
		Assert.assertEquals(Arrays.asList(A, B, C, D), body(prvni));
		Assert.assertEquals(1, doc.getPocetCest());
	}

	/** Na společném konci jednobodové cesty bod nepřibude. */
	@Test
	public void pripojeniJednobodoveCesty() {
		final Cesta prvni = cesta(A, B);
		updator.pipojitCestuZa(prvni, cesta(B));
		doc.kontrolaKonzistence();
		Assert.assertEquals(Arrays.asList(A, B), body(prvni));
		updator.pipojitCestuZa(prvni, cesta(C));
		doc.kontrolaKonzistence();
		Assert.assertEquals(Arrays.asList(A, B, C), body(prvni));
	}

	@Test
	public void pridaniNaMisto() {
		final Cesta cesta = Cesta.create();
		updator.xadd(doc, cesta);
		updator.pridejNaMisto(cesta, B);
		Assert.assertEquals(Collections.singletonList(B), body(cesta));
		updator.pridejNaMisto(cesta, A);
		Assert.assertEquals("před jediný bod", Arrays.asList(A, B), body(cesta));
		updator.pridejNaMisto(cesta, new Wgs(50.02, 14.00).toMou());
		Assert.assertEquals("za konec", Arrays.asList(A, B, new Wgs(50.02, 14.00).toMou()), body(cesta));
		updator.pridejNaMisto(cesta, new Wgs(49.99, 14.00).toMou());
		Assert.assertEquals("před začátek", new Wgs(49.99, 14.00).toMou(), cesta.getStart().getMou());
		final Mou stred = new Wgs(50.005, 14.0001).toMou();
		updator.pridejNaMisto(cesta, stred);
		cesta.kontrolaKonzistence();
		Assert.assertEquals("do úseku", stred, body(cesta).get(2));
		Assert.assertEquals(5, body(cesta).size());
	}

	/** Dvojí kliknutí na konec cesty nepřidá druhý bod na stejné místo. */
	@Test
	public void bodNaStejneMistoSeNeprida() {
		final Cesta cesta = cesta(A, B);
		Assert.assertSame(cesta.getCil(), updator.pridejNaKonec(cesta, new Mou(B.xx + 10, B.yy - 10)));
		Assert.assertEquals(Arrays.asList(A, B), body(cesta));
		updator.pridejNaKonec(cesta, new Mou(B.xx + 40, B.yy));
		Assert.assertEquals(3, body(cesta).size());
	}

	@Test
	public void delkyOdBoduKeKoncum() {
		final Cesta cesta = cesta(A, B, C, D);
		Assert.assertEquals(dalka(B, C, D), bod(cesta, 1).dalkaCestaVpred(null), 0.01);
		Assert.assertEquals(dalka(A, B), bod(cesta, 1).dalkaCestaVzad(null), 0.01);
		Assert.assertEquals(0, cesta.getCil().dalkaCestaVpred(null), 0);
		Assert.assertEquals(0, cesta.getStart().dalkaCestaVzad(null), 0);
		Assert.assertEquals(dalka(A, D), cesta.dalkaStartuACile(), 0.01);
	}

	/** Spojit jde jen konec cesty se začátkem jiné na stejném místě, okruh ne. */
	@Test
	public void spojeniSKoncemDruheCesty() {
		final Cesta prvni = cesta(A, B, C);
		final Cesta druha = cesta(C, D);
		Assert.assertSame(druha.getStart(), prvni.getCil().getKoncovyBodDruheCestyVhodnyProSpojeni());
		Assert.assertSame(prvni.getCil(), druha.getStart().getKoncovyBodDruheCestyVhodnyProSpojeni());
		Assert.assertNull("vnitřní bod", bod(prvni, 1).getKoncovyBodDruheCestyVhodnyProSpojeni());
		Assert.assertNull("nikdo nenavazuje", prvni.getStart().getKoncovyBodDruheCestyVhodnyProSpojeni());
		final Cesta okruh = cesta(D, A, D);
		Assert.assertNull("okruh s ničím", okruh.getStart().getKoncovyBodDruheCestyVhodnyProSpojeni());
		Assert.assertNull("nic s okruhem", druha.getCil().getKoncovyBodDruheCestyVhodnyProSpojeni());
	}

	@Test
	public void polohaBoduVCeste() {
		final Cesta cesta = cesta(A, B, C, D);
		Assert.assertTrue(cesta.getStart().isKrajovy());
		Assert.assertFalse(bod(cesta, 1).isKrajovy());
		Assert.assertTrue(bod(cesta, 1).isVnitrni());
		Assert.assertFalse(cesta.getCil().isVnitrni());
		Assert.assertTrue(cesta.getStart().isNaHraniciSegmentu());
		Assert.assertFalse(bod(cesta, 1).isNaHraniciSegmentu());
		updator.setVzdusny(bod(cesta, 1).getUvpred(), true);
		Assert.assertTrue(bod(cesta, 1).isNaHraniciSegmentu());
		Assert.assertTrue(bod(cesta, 2).isNaHraniciSegmentu());
		Assert.assertFalse(bod(cesta, 1).isSamostatny());
		Assert.assertTrue(cesta(A).getStart().isSamostatny());
		Assert.assertFalse(cesta.getStart().isStartocil());
		Assert.assertTrue(cesta(A, B, A).getStart().isStartocil());
	}

	@Test
	public void pospojovaniVzdusnychUseku() {
		final Cesta cesta = cesta(A, B, C, D);
		updator.setVzdusny(bod(cesta, 0).getUvpred(), true);
		updator.setVzdusny(bod(cesta, 1).getUvpred(), true);
		updator.pospojujVzdusneUseky(cesta);
		cesta.kontrolaKonzistence();
		Assert.assertEquals(Arrays.asList(A, C, D), body(cesta));
		Assert.assertTrue(cesta.getStart().getUvpred().isVzdusny());
		Assert.assertFalse(cesta.getCil().getUvzad().isVzdusny());
	}

	/** Odklon rozhoduje, které body jde bez velké změny trasy vynechat. */
	@Test
	public void odklonBodu() {
		final Mou zacatek = new Mou(100_000_000, 600_000_000);
		final Cesta cesta = cesta(zacatek, new Mou(100_015_000, 600_005_000), new Mou(100_030_000, 600_040_000), new Mou(100_090_000, 600_040_000));
		// spojnice sousedů má směr (3, 4), bod je od ní 9000 jednotek
		final double ocekavany = 9000.0 * 9000;
		Assert.assertEquals(ocekavany, bod(cesta, 1).computeKvadratOdklonu(), ocekavany * 0.001);
		Assert.assertEquals("krajní bod", Long.MAX_VALUE, cesta.getStart().computeKvadratOdklonu());
		Assert.assertEquals(Long.MAX_VALUE, cesta.getCil().computeKvadratOdklonu());
		cesta.kontrolaKonzistence();
	}

	@Test
	public void hledaniVDokumentu() {
		final Cesta prvni = cesta(A, B);
		final Cesta druha = cesta(C, D);
		Assert.assertSame(druha.getStart(), doc.findBod(C));
		Assert.assertSame(prvni.getStart(), doc.findBod(prvni.getStart()));
		Assert.assertNull(doc.findBod(new Wgs(51, 15).toMou()));
		Assert.assertNull(doc.findBod(null));
		Assert.assertSame(druha, doc.findNejblizsiCesta(new Wgs(50.005, 14.019).toMou()));
		Assert.assertSame(prvni, doc.findNejblizsiCesta(new Wgs(50.005, 14.001).toMou()));
		Assert.assertNull(new Doc().findNejblizsiCesta(A));
		Assert.assertNull(new Doc().getPrvniCesta());
		Assert.assertSame(prvni, doc.getPrvniCesta());
		Assert.assertTrue(prvni.hasBod(new Mou(B)));
		Assert.assertFalse(prvni.hasBod(C));
	}

	/** Úsek jedné cesty blíž než bod druhé: přednost má bod, bez přednosti ten bližší. */
	@Test
	public void prednostBoduPredUsekemPresCesty() {
		final Mou konec = new Wgs(50.01, 14.0002).toMou();
		final Mou mys = new Wgs(50.005, 14.0002).toMou();
		final Mou bodVedle = new Wgs(50.005, 14.0010).toMou();
		final long mez = mys.getKvadratVzdalenosti(bodVedle) * 2;
		for (final boolean usekPrvni : new boolean[] { true, false }) {
			doc = new Doc();
			final Cesta sUsekem = usekPrvni ? cesta(A, konec) : null;
			final Cesta sBodem = cesta(bodVedle, C);
			final Cesta usekova = usekPrvni ? sUsekem : cesta(A, konec);
			Assert.assertSame(sBodem.getStart(), doc.locateNejblizsiDoKvadratuVzdalenosi(mys, mez, null, true));
			Assert.assertSame(usekova.getStart().getUvpred(), doc.locateNejblizsiDoKvadratuVzdalenosi(mys, mez, null, false));
			Assert.assertSame("preferovaná cesta", sBodem.getStart(), doc.locateNejblizsiDoKvadratuVzdalenosi(mys, mez, sBodem, false));
		}
	}

	/** Podle příznaku změny se program při zavření ptá na uložení, chybět nesmí po žádné úpravě. */
	@Test
	public void kazdaUpravaOznaciDokumentZaZmeneny() {
		final Map<String, Consumer<Cesta>> upravy = new LinkedHashMap<>();
		upravy.put("bod na konec", c -> updator.pridejNaKonec(c, new Wgs(50.03, 14.03).toMou()));
		upravy.put("bod na místo", c -> updator.pridejNaMisto(c, new Wgs(50.03, 14.03).toMou()));
		upravy.put("posun bodu", c -> updator.setMouable(bod(c, 1), new Wgs(50.03, 14.03).toMou()));
		upravy.put("smazání bodu", c -> updator.removeBod(bod(c, 1)));
		upravy.put("odebrání bodu", c -> updator.odeberBod(bod(c, 1)));
		upravy.put("rozdělení úseku", c -> updator.rozdelUsekNaDvaNove(c.getStart().getUvpred(), new Wgs(50.03, 14.03).toMou()));
		upravy.put("rozdělení v bodě", c -> updator.rozdelCestuVBode(bod(c, 1)));
		upravy.put("rozdělení v úseku", c -> updator.rozdelCestuVUseku(c.getStart().getUvpred(), new Wgs(50.03, 14.03).toMou()));
		upravy.put("smazání úseku", c -> updator.smazatUsekAOtevritNeboRozdelitCestu(bod(c, 1).getUvpred()));
		upravy.put("obrácení", c -> updator.reverse(c));
		upravy.put("vzdušný úsek", c -> updator.setVzdusny(c.getStart().getUvpred(), true));
		upravy.put("smazání cesty", c -> updator.remove(c));
		upravy.put("připojení cesty", c -> updator.pipojitCestuZa(c, doc.getPrvniCesta()));
		for (final Map.Entry<String, Consumer<Cesta>> e : upravy.entrySet()) {
			doc = new Doc();
			Assert.assertFalse(doc.isChanged());
			cesta(D, new Wgs(49.9, 14.1).toMou());
			final Cesta cesta = cesta(A, B, C, D);
			doc.resetChanged();
			Assert.assertFalse(doc.isChanged());
			e.getValue().accept(cesta);
			Assert.assertTrue(e.getKey(), doc.isChanged());
			doc.kontrolaKonzistence();
		}
	}

	@Test
	public void posunBoduZmeniDelku() {
		final Cesta cesta = cesta(A, B, C);
		Assert.assertEquals(dalka(A, B, C), cesta.dalka(), 0.01);
		updator.setMouable(bod(cesta, 1), D);
		Assert.assertEquals(dalka(A, D, C), cesta.dalka(), 0.01);
	}

	/** Smazaný úsek okruh otevře, obyčejnou cestu rozdělí na dvě. */
	@Test
	public void smazaniUseku() {
		final Cesta okruh = cesta(A, B, C, D, A);
		updator.smazatUsekAOtevritNeboRozdelitCestu(bod(okruh, 1).getUvpred());
		doc.kontrolaKonzistence();
		Assert.assertEquals(1, doc.getPocetCest());
		Assert.assertEquals(Arrays.asList(C, D, A, B), body(okruh));

		doc = new Doc();
		final Cesta cesta = cesta(A, B, C, D);
		updator.smazatUsekAOtevritNeboRozdelitCestu(bod(cesta, 1).getUvpred());
		doc.kontrolaKonzistence();
		Assert.assertEquals(2, doc.getPocetCest());
		Assert.assertEquals(Arrays.asList(A, B), body(cesta));
	}

	@Test
	public void waypointyVCeste() {
		final Wpt kes = waypoint(B);
		final Wpt jina = waypoint(D);
		final Cesta cesta = cesta(A);
		updator.pridejNaKonec(cesta, kes);
		updator.pridejNaKonec(cesta, C);
		updator.pridejNaKonec(cesta, kes);
		Assert.assertEquals("dvakrát projetá se počítá dvakrát", 2, cesta.getPocetWaypointu());
		Assert.assertEquals(Collections.singleton(kes), cesta.getWpts());
		Assert.assertTrue(cesta.hasWpt(kes));
		Assert.assertFalse(cesta.hasWpt(jina));
		Assert.assertTrue(bod(cesta, 1).isWpt());
		Assert.assertFalse(bod(cesta, 2).isWpt());
		updator.pridejNaKonec(cesta(A), jina);
		Assert.assertEquals(3, doc.getPocetWaypointu());
		Assert.assertTrue(doc.hasWpt(jina));
		Assert.assertFalse(doc.hasWpt(waypoint(B)));
	}

	private static Wpt waypoint(final Mou mou) {
		final Wpt wpt = Mockito.mock(Wpt.class);
		Mockito.when(wpt.getMou()).thenReturn(mou);
		return wpt;
	}
}
