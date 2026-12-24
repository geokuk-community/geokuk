package cz.geokuk.plugins.kesoid.importek;

import java.io.File;
import java.lang.reflect.Field;
import java.util.*;

import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;

import cz.geokuk.core.coordinates.Wgs;
import cz.geokuk.framework.ProgressModel;
import cz.geokuk.plugins.kesoid.*;
import cz.geokuk.plugins.kesoid.Wpt.EZOrder;
import cz.geokuk.plugins.kesoid.genetika.Genom;
import cz.geokuk.plugins.kesoid.kind.kes.*;
import cz.geokuk.plugins.kesoid.sestaveni.*;
import cz.geokuk.util.lang.CompactText;

/** Sestavení kešoidů: sémantika builderu před a po hotovo(), pořadí waypointů, zdroje a nálezy duplicit. */
public class SestavovacKesoiduTest {

	private static final Zdroj ZDROJ = new Zdroj(new File("a.gpx"));
	private final KesPlugin plugin = new KesPlugin();
	private final List<String> vazby = new ArrayList<>();
	private SestavovacKesoidu sestavovac;
	private KesoidyBuilder builder;

	@Before
	public void setUp() {
		final ProgressModel progress = new ProgressModel();
		progress.inject(udalost -> {});
		sestavovac = new SestavovacKesoidu(new Genom(), progress, (zdroj, klic) -> vazby.add(zdroj.soubor().getName() + ":" + klic));
		sestavovac.setSledovaneZdroje(f -> true);
		builder = sestavovac.pohled(plugin);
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

	private void hotovo() {
		sestavovac.done(Collections.emptyMap(), Collections.emptySet(), InformaceOZdrojich.builder().done());
	}

	@Test
	public void kesoidBezHotovoNeniVBagu() {
		builder.kesoid(kes("GC1"), KesPlugin.KES, bod("GC1", 50));
		hotovo();
		Assert.assertEquals(0, sestavovac.getKesBag().getWpts().size());
		Assert.assertFalse(sestavovac.maWaypointyZe(ZDROJ.soubor()));
	}

	@Test
	public void udajePrvnihoWaypointu() {
		final KesoidBuilder<Kes> kb = builder.kesoid(kes("GC1"), KesPlugin.KES, bod("GC1", 50)).sym("Traditional Cache").zorder(EZOrder.FIRST).nazev("Keš")
				.vyska(new Vyska.Znama(321));
		kb.hotovo();
		final Wpt wpt = kb.kesoid().getFirstWpt();
		Assert.assertEquals("GC1", wpt.getName());
		Assert.assertEquals("Keš", wpt.getNazev());
		Assert.assertEquals("Traditional Cache", wpt.getSym());
		Assert.assertEquals(EZOrder.FIRST, wpt.getZorder());
		Assert.assertEquals(321, wpt.getElevation());
		Assert.assertSame(plugin, wpt.getKesoidPlugin());
		Assert.assertSame(KesPlugin.KES, wpt.getKepodr());
		Assert.assertTrue("hned při hotovo, čte se během čtení", sestavovac.maWaypointyZe(ZDROJ.soubor()));
	}

	@Test
	public void vychoziUdajeZBodu() {
		final KesoidBuilder<Kes> kb = builder.kesoid(kes("GC1"), KesPlugin.KES, bod("GC1", 50));
		kb.hotovo();
		final Wpt wpt = kb.kesoid().getFirstWpt();
		Assert.assertEquals("název GC1", wpt.getNazev());
		Assert.assertEquals(0, wpt.getElevation());
		Assert.assertEquals(EZOrder.OTHER, wpt.getZorder());
	}

	@Test
	public void jmenoWaypointuJineNezIdentita() {
		final KesoidBuilder<Kes> kb = builder.kesoid(kes("GC1"), KesPlugin.KES, bod("GC1", 50)).jmeno("123-456");
		kb.hotovo();
		Assert.assertEquals("123-456", kb.kesoid().getFirstWpt().getName());
	}

	@Test(expected = IllegalStateException.class)
	public void waypointPredHotovo() {
		builder.kesoid(kes("GC1"), KesPlugin.KES, bod("GC1", 50)).waypoint(KesPlugin.KESADWPT, bod("PK1", 50.1));
	}

	@Test(expected = IllegalStateException.class)
	public void udajePoHotovo() {
		final KesoidBuilder<Kes> kb = builder.kesoid(kes("GC1"), KesPlugin.KES, bod("GC1", 50));
		kb.hotovo();
		kb.sym("Traditional Cache");
	}

	@Test(expected = IllegalStateException.class)
	public void hotovoPodruhe() {
		final KesoidBuilder<Kes> kb = builder.kesoid(kes("GC1"), KesPlugin.KES, bod("GC1", 50));
		kb.hotovo();
		kb.hotovo();
	}

	@Test(expected = IllegalStateException.class)
	public void waypointPoHotovo() {
		final KesoidBuilder<Kes> kb = builder.kesoid(kes("GC1"), KesPlugin.KES, bod("GC1", 50));
		kb.hotovo();
		final WptBuilder wb = kb.waypoint(KesPlugin.KESADWPT, bod("PK1", 50.1));
		wb.hotovo();
		wb.sym("Parking Area");
	}

	@Test
	public void poradiWaypointuVKesoiduIVBagu() {
		final KesoidBuilder<Kes> a = builder.kesoid(kes("GC1"), KesPlugin.KES, bod("GC1", 50));
		a.hotovo();
		final KesoidBuilder<Kes> b = builder.kesoid(kes("GC2"), KesPlugin.KES, bod("GC2", 49));
		b.hotovo();
		a.waypoint(KesPlugin.KESADWPT, bod("PK1", 50.1)).sym("Parking Area").hotovo();
		final Wpt fin = a.waypoint(KesPlugin.KESADWPT, bod("FI1", 50.2)).sym("Final Location").zorder(EZOrder.FINAL).hotovo();
		hotovo();
		final List<String> kruh = new ArrayList<>();
		for (final Wpt w : a.kesoid().getWpts()) {
			kruh.add(w.getName());
		}
		Assert.assertEquals(Arrays.asList("GC1", "PK1", "FI1"), kruh);
		final List<String> bag = new ArrayList<>();
		for (final Wpt w : sestavovac.getKesBag().getWpts()) {
			bag.add(w.getName());
		}
		Assert.assertEquals(Arrays.asList("GC1", "GC2", "PK1", "FI1"), bag);
		Assert.assertEquals(Arrays.asList("GC1", "GC2", "PK1", "FI1"), jmena(sestavovac.getWptyPodleZdroje().get(ZDROJ.soubor())));
		Assert.assertEquals(EZOrder.FINAL, fin.getZorder());
	}

	@Test
	public void stejneNazvyPridavnychWaypointuSeSdileji() throws Exception {
		final KesoidBuilder<Kes> a = builder.kesoid(kes("GC1"), KesPlugin.KES, bod("GC1", 50));
		a.hotovo();
		final Wpt p1 = a.waypoint(KesPlugin.KESADWPT, bod("PK1", 50.1)).nazev(new String("Parkoviště u lesa")).hotovo();
		// Sdílení nesmí stát jen na posledních textech.
		for (int i = 0; i < 50_000; i++) {
			CompactText.pack("jiný " + i);
		}
		final Wpt p2 = a.waypoint(KesPlugin.KESADWPT, bod("PK2", 50.1)).nazev(new String("Parkoviště u lesa")).hotovo();
		final Field nazev = Wpt.class.getDeclaredField("nazev");
		nazev.setAccessible(true);
		Assert.assertEquals("Parkoviště u lesa", p2.getNazev());
		Assert.assertSame(nazev.get(p1), nazev.get(p2));
	}

	@Test
	public void vazbaJdePrijemci() {
		builder.vazba(ZDROJ, "cgp:1-2");
		builder.vazba(null, "cgp:3-4");
		Assert.assertEquals(Collections.singletonList("a.gpx:cgp:1-2"), vazby);
	}

	@Test
	public void nalezDuplicityDostanePluginPrvnihoWaypointu() {
		final KesoidBuilder<Kes> a = builder.kesoid(kes("GC1"), KesPlugin.KES, bod("GC1", 50));
		a.hotovo();
		a.waypoint(KesPlugin.KESADWPT, bod("PK1", 50.1)).hotovo();
		final KesoidBuilder<Kes> b = builder.kesoid(kes("GC2"), KesPlugin.KES, bod("GC2", 50));
		b.hotovo();
		final Map<String, Nalez> nalezy = new HashMap<>();
		nalezy.put("GC1", new Nalez("2020-05-01"));
		nalezy.put("PK1", new Nalez("2020-05-01"));
		nalezy.put("GC2", new Nalez("2020-05-01"));
		sestavovac.done(nalezy, Collections.singleton("GC2"), InformaceOZdrojich.builder().done());
		Assert.assertEquals(EKesVztah.FOUND, a.kesoid().getVztah());
		Assert.assertEquals("2020-05-01", a.kesoid().getFountTime());
		Assert.assertEquals("převzatým se nález nepřikládá", EKesVztah.NORMAL, b.kesoid().getVztah());
	}

	private static List<String> jmena(final List<Wpt> wpty) {
		final List<String> vysledek = new ArrayList<>();
		for (final Wpt w : wpty) {
			vysledek.add(w.getName());
		}
		return vysledek;
	}
}
