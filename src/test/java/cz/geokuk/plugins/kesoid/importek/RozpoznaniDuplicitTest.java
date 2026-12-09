package cz.geokuk.plugins.kesoid.importek;

import java.io.File;
import java.util.Collections;

import org.junit.Assert;
import org.junit.Test;

import cz.geokuk.core.coordinates.Wgs;
import cz.geokuk.plugins.kesoid.sestaveni.*;

/** Rozpoznání duplicit podle jména bodu: první vyhrává, prohraná kopie přispěje jen nálezem. */
public class RozpoznaniDuplicitTest {

	private static final File A = new File("a.gpx");
	private static final File B = new File("b.gpx");

	private static BodZdroje bod(final String jmeno, final String nalez, final File zdroj) {
		return new BodZdroje(jmeno, false, new Wgs(50, 14), "?", Vyska.NEUVEDENA, nalez == null ? null : new Nalez(nalez), new Zdroj(zdroj));
	}

	@Test
	public void prvniVyhrava() {
		final RozpoznaniDuplicit r = new RozpoznaniDuplicit();
		Assert.assertTrue(r.pust(bod("GC1", null, A)));
		Assert.assertFalse(r.pust(bod("GC1", null, B)));
		Assert.assertTrue(r.zna("GC1"));
		Assert.assertTrue(r.getNalezyDuplicit().isEmpty());
	}

	@Test
	public void nalezProhraneKopieNejstarsi() {
		final RozpoznaniDuplicit r = new RozpoznaniDuplicit();
		r.pust(bod("GC1", null, A));
		r.pust(bod("GC1", "2021-03-04", B));
		r.pust(bod("GC1", "2019-01-02T10:00", B));
		r.pust(bod("GC1", "", A));
		Assert.assertEquals(new Nalez("2019-01-02T10:00"), r.getNalezyDuplicit().get("GC1"));
		Assert.assertEquals(new Nalez("2019-01-02T10:00"), r.getNalezyPodleZdroje().get(B).get("GC1"));
		Assert.assertEquals(new Nalez(""), r.getNalezyPodleZdroje().get(A).get("GC1"));
	}

	@Test
	public void nalezVitezeSeNepamatuje() {
		final RozpoznaniDuplicit r = new RozpoznaniDuplicit();
		r.pust(bod("GC1", "2021-03-04", A));
		Assert.assertTrue(r.getNalezyDuplicit().isEmpty());
	}

	@Test
	public void prevzataJmena() {
		final RozpoznaniDuplicit r = new RozpoznaniDuplicit();
		Assert.assertTrue(r.prevezmiJmeno("GC1"));
		Assert.assertFalse(r.prevezmiJmeno("GC1"));
		Assert.assertFalse(r.pust(bod("GC1", null, A)));
		Assert.assertEquals(Collections.singleton("GC1"), r.getPrevzataJmena());
	}

	@Test
	public void prevzateNalezySeSloucijenZamcenehoZdroje() {
		final RozpoznaniDuplicit r = new RozpoznaniDuplicit();
		r.prevezmiNalezy(A, Collections.singletonMap("GC1", new Nalez("2020-01-01")), false);
		Assert.assertTrue(r.getNalezyDuplicit().isEmpty());
		Assert.assertEquals(new Nalez("2020-01-01"), r.getNalezyPodleZdroje().get(A).get("GC1"));
		r.prevezmiNalezy(B, Collections.singletonMap("GC2", new Nalez("2020-01-01")), true);
		Assert.assertEquals(new Nalez("2020-01-01"), r.getNalezyDuplicit().get("GC2"));
	}

	@Test
	public void starsiNalezPodleDne() {
		Assert.assertEquals(new Nalez("2019-01-02"), new Nalez("2020-01-01").starsi(new Nalez("2019-01-02")));
		Assert.assertEquals(new Nalez("2020-01-01"), new Nalez("2020-01-01").starsi(new Nalez("")));
		Assert.assertEquals(new Nalez("2020-01-01"), new Nalez("").starsi(new Nalez("2020-01-01")));
		Assert.assertEquals("2019-01-02", Nalez.starsiDatum(null, "2019-01-02"));
	}
}
