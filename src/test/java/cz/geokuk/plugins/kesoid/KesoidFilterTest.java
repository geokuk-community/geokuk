package cz.geokuk.plugins.kesoid;

import java.util.*;

import org.junit.*;
import org.mockito.ArgumentMatchers;
import org.mockito.Mockito;

import cz.geokuk.framework.MyPreferences;
import cz.geokuk.plugins.kesoid.genetika.*;
import cz.geokuk.plugins.kesoid.importek.ImportKesiTestPristup;
import cz.geokuk.plugins.vylety.EVylet;
import cz.geokuk.plugins.vylety.VyletModel;

/** Filtr zobrazených waypointů nad kešemi z importu GPX. */
public class KesoidFilterTest {

	private static final String PARKOVISTE = "<wpt lat=\"50.3\" lon=\"14.6\"><name>PK1111</name><sym>Parking Area</sym><type>Waypoint|Parking Area</type></wpt>\n";
	private static final String FINAL = "<wpt lat=\"50.2\" lon=\"14.5\"><name>FI2222</name><sym>Final Location</sym><type>Waypoint|Final Location</type></wpt>\n";
	private static final String PARKOVISTE_MYSTERY = "<wpt lat=\"50.25\" lon=\"14.55\"><name>PK2222</name><sym>Parking Area</sym><type>Waypoint|Parking Area</type></wpt>\n";

	private List<Wpt> wpts;

	@Before
	public void setUp() throws Exception {
		wpts = ImportKesiTestPristup.importuj(
				ImportKesiTestPristup.kes("GC1111", "Geocache Found", "Traditional Cache", 80, 3, 15), PARKOVISTE,
				ImportKesiTestPristup.kes("GC2222", "Geocache", "Unknown Cache", 95, 10, 50), FINAL, PARKOVISTE_MYSTERY,
				ImportKesiTestPristup.kes("GC3333", "Geocache", "Traditional Cache", 60, 1, 2),
				ImportKesiTestPristup.kesBezHodnoceni("GC4444")).getWpts();
	}

	private Set<String> zobrazene(final FilterDefinition definice) {
		return zobrazene(new KesoidFilter(definice, null, null));
	}

	private static FilterDefinition definice(final boolean jenFinalUNalezenych, final boolean jenDoTerenuUNenalezenych) {
		final FilterDefinition d = new FilterDefinition();
		d.setJenFinalUNalezenych(jenFinalUNalezenych);
		d.setJenDoTerenuUNenalezenych(jenDoTerenuUNenalezenych);
		return d;
	}

	/** Filtr fotek platí současně s podmínkou plánovače challenge, ne místo ní. */
	@Test
	public void filtrFotekSePridaKDoplnkovemu() {
		final KesoidFilterModel model = new KesoidFilterModel();
		model.setFilterDefinition(definice(false, false));
		final Map<String, Wpt> podleKodu = new HashMap<>();
		wpts.forEach(w -> podleKodu.put(w.getName(), w));
		final Wpt prvni = podleKodu.get("GC1111");
		final Wpt treti = podleKodu.get("GC3333");

		model.setFiltrFotek(k -> k != prvni.getKesoid());
		Assert.assertFalse(model.createKesoidFilter().isFiltered(prvni));
		Assert.assertTrue(model.createKesoidFilter().isFiltered(treti));
		model.setDoplnkovyFiltr(k -> k != treti.getKesoid());
		Assert.assertFalse(model.createKesoidFilter().isFiltered(prvni));
		Assert.assertFalse(model.createKesoidFilter().isFiltered(treti));
		model.setFiltrFotek(null);
		Assert.assertTrue(model.createKesoidFilter().isFiltered(prvni));
	}

	/** Časový filtr platí současně s filtrem fotek a podmínkou plánovače. */
	@Test
	public void filtrCasuSePridaKOstatnim() {
		final KesoidFilterModel model = new KesoidFilterModel();
		model.setFilterDefinition(definice(false, false));
		final Map<String, Wpt> podleKodu = new HashMap<>();
		wpts.forEach(w -> podleKodu.put(w.getName(), w));
		final Wpt prvni = podleKodu.get("GC1111");
		final Wpt treti = podleKodu.get("GC3333");

		model.setFiltrCasu(k -> k != prvni.getKesoid());
		Assert.assertFalse(model.createKesoidFilter().isFiltered(prvni));
		Assert.assertTrue(model.createKesoidFilter().isFiltered(treti));
		model.setFiltrFotek(k -> k != treti.getKesoid());
		Assert.assertFalse(model.createKesoidFilter().isFiltered(prvni));
		Assert.assertFalse(model.createKesoidFilter().isFiltered(treti));
		model.setFiltrFotek(null);
		model.setDoplnkovyFiltr(k -> k != treti.getKesoid());
		Assert.assertFalse(model.createKesoidFilter().isFiltered(prvni));
		Assert.assertFalse(model.createKesoidFilter().isFiltered(treti));
		model.setDoplnkovyFiltr(null);
		model.setFiltrCasu(null);
		Assert.assertTrue(model.createKesoidFilter().isFiltered(prvni));
	}

	@Test
	public void bezOmezeniJeVidetVse() {
		Assert.assertEquals(new TreeSet<>(Arrays.asList("GC1111", "PK1111", "GC2222", "FI2222", "PK2222", "GC3333", "GC4444")), zobrazene(definice(false, false)));
	}

	@Test
	public void uNalezenychJenHlavniWaypoint() {
		final Set<String> z = zobrazene(definice(true, false));
		Assert.assertTrue(z.contains("GC1111"));
		Assert.assertFalse(z.contains("PK1111"));
		Assert.assertTrue(z.contains("PK2222"));
	}

	@Test
	public void uVylustenychNenalezenychJenFinal() {
		final Set<String> z = zobrazene(definice(false, true));
		Assert.assertTrue(z.contains("FI2222"));
		Assert.assertFalse("místo listingu je vidět final", z.contains("GC2222"));
		Assert.assertFalse(z.contains("PK2222"));
		Assert.assertTrue("u nalezených se neuplatní", z.contains("PK1111"));
	}

	@Test
	public void kesBezHodnotyNastavenyPrahNesplni() {
		final FilterDefinition d = definice(false, false);
		Assert.assertTrue("bez prahů je vidět", zobrazene(d).contains("GC4444"));
		d.setPrahFavorit(1);
		Assert.assertFalse("favority", zobrazene(d).contains("GC4444"));
		d.setPrahFavorit(0);
		Assert.assertTrue("po vynulování prahů je zase vidět", zobrazene(d).contains("GC4444"));
	}

	@Test
	public void prahFavoritu() {
		final FilterDefinition d = definice(false, false);
		d.setPrahFavorit(20);
		Assert.assertEquals(new TreeSet<>(Arrays.asList("GC2222", "FI2222", "PK2222")), zobrazene(d));
		d.setPrahFavorit(50);
		Assert.assertTrue("přesně na prahu", zobrazene(d).contains("GC2222"));
		d.setPrahFavorit(51);
		Assert.assertFalse(zobrazene(d).contains("GC2222"));
	}

	/**
	 * Hodnocení a BestOf se od roku 2013 nevyplňují, filtr podle nich už není (#916). Práh uložený starší verzí v nastavení se nesmí uplatnit, jinak by
	 * neviditelně skryl všechny novější keše.
	 */
	@Test
	public void ulozenyPrahHodnoceniABestOfSeNeuplatni() throws Exception {
		final MyPreferences pref = MyPreferences.current().node("test-filtr-916");
		try {
			pref.node("filtr").putInt("prahHodnoceni", 90);
			pref.node("filtr").putInt("prahBestOf", 5);
			final FilterDefinition d = pref.getStructure("filtr", definice(false, false));
			Assert.assertEquals(new TreeSet<>(Arrays.asList("GC1111", "PK1111", "GC2222", "FI2222", "PK2222", "GC3333", "GC4444")), zobrazene(d));
		} finally {
			pref.removeNode();
		}
	}

	@Test
	public void doplnkovaPodminkaSePridavaKeVsemuOstatnimuKazdemuWaypointuKesoidu() {
		final KesoidFilter filtr = new KesoidFilter(definice(false, false), null, null).doplnkovy(k -> "GC2222".equals(k.getIdentifier()));
		final Set<String> z = new TreeSet<>();
		for (final Wpt w : wpts) {
			if (filtr.isFiltered(w)) {
				z.add(w.getName());
			}
		}
		Assert.assertTrue(z.toString(), z.contains("GC2222"));
		Assert.assertFalse(z.contains("GC1111"));
		Assert.assertFalse(z.contains("GC4444"));
		final KesoidFilter bez = new KesoidFilter(definice(false, false), null, null).doplnkovy(null);
		Assert.assertTrue(bez.isFiltered(wpts.get(0)));
	}

	private Set<String> zobrazene(final KesoidFilter filtr) {
		final Set<String> vysledek = new TreeSet<>();
		for (final Wpt w : wpts) {
			if (filtr.isFiltered(w)) {
				vysledek.add(w.getName());
			}
		}
		return vysledek;
	}

	private static Set<String> mnozina(final String... jmena) {
		return new TreeSet<>(Arrays.asList(jmena));
	}

	@Test
	public void nechtenaAlelaSkryjeJenSvojeWaypointy() {
		final QualAlelaNames parkoviste = new QualAlelaNames(Collections.singleton("Parking Area:sym"));
		Assert.assertEquals(mnozina("GC1111", "GC2222", "FI2222", "GC3333", "GC4444"), zobrazene(new KesoidFilter(definice(false, false), parkoviste, null)));
		final QualAlelaNames neznama = new QualAlelaNames(new HashSet<>(Arrays.asList("", "neni:sym")));
		Assert.assertEquals("neznámá alela neskryje nic", 7, zobrazene(new KesoidFilter(definice(false, false), neznama, null)).size());
	}

	/** Vypnuté Nehledané skryje nehledané keše, fotku a obecný waypoint bez vztahu ne. */
	@Test
	public void nehledaneNeskryjeKesoidyBezVztahu() {
		final Genom genom = wpts.get(0).getGenotyp().getGenom();
		final Wpt fotka = new Wpt();
		fotka.setName("IMG_1");
		new cz.geokuk.plugins.kesoid.kind.photo.Photo().addWpt(fotka);
		final Wpt obecny = new Wpt();
		obecny.setName("WP1");
		new cz.geokuk.plugins.kesoid.kind.simplewaypoint.SimpleWaypoint().addWpt(obecny);
		fotka.computeGenotypIfNotExistsForAllRing(genom);
		obecny.computeGenotypIfNotExistsForAllRing(genom);
		wpts.add(fotka);
		wpts.add(obecny);
		final QualAlelaNames nehledane = new QualAlelaNames(Collections.singleton(genom.ALELA_hnf.qualName()));
		final Set<String> zobrazene = zobrazene(new KesoidFilter(definice(false, false), nehledane, null));
		Assert.assertTrue(zobrazene.containsAll(mnozina("GC1111", "IMG_1", "WP1")));
		Assert.assertFalse(zobrazene.contains("GC3333"));
	}

	@Test
	public void prahVyletu() {
		final VyletModel vylet = Mockito.mock(VyletModel.class);
		Mockito.when(vylet.get(ArgumentMatchers.any(Kesoid.class))).thenAnswer(v -> {
			final String kod = ((Kesoid) v.getArgument(0)).getIdentifier();
			return "GC1111".equals(kod) ? EVylet.ANO : "GC2222".equals(kod) ? EVylet.NE : EVylet.NEVIM;
		});
		final FilterDefinition d = definice(false, false);
		d.setPrahVyletu(EVylet.NE);
		Assert.assertEquals("všechny", 7, zobrazene(new KesoidFilter(d, null, vylet)).size());
		d.setPrahVyletu(EVylet.NEVIM);
		Assert.assertEquals("bez vynechaných", mnozina("GC1111", "PK1111", "GC3333", "GC4444"), zobrazene(new KesoidFilter(d, null, vylet)));
		d.setPrahVyletu(EVylet.ANO);
		Assert.assertEquals("jen lovené", mnozina("GC1111", "PK1111"), zobrazene(new KesoidFilter(d, null, vylet)));
	}
}
