package cz.geokuk.plugins.kesoidpopisky;

import static com.google.common.truth.Truth.assertThat;

import java.util.Map;

import org.junit.Test;

import cz.geokuk.core.coordinates.Wgs;
import cz.geokuk.plugins.kesoid.Wpt;
import cz.geokuk.plugins.kesoid.kind.simplewaypoint.SimpleWaypoint;
import cz.geokuk.plugins.kesoid.kind.simplewaypoint.SimpleWaypointPlugin;

/** Popisek ze vzoru: náhražky, stálý text a dělení na řádky. */
public class SestavovacPopiskuTest {

	private final Map<String, PopiskyNahrazovac> nahrazovace = new SimpleWaypointPlugin().getPopiskyDef(SimpleWaypointPlugin.SIMPLEWAYPOINT).getNahrazovace();

	static Wpt wpt(final String jmeno, final String nazev) {
		final Wpt wpt = new Wpt();
		wpt.setName(jmeno);
		wpt.setNazev(nazev);
		wpt.setWgs(new Wgs(50.0755, 14.4378));
		wpt.setKesoidPlugin(new SimpleWaypointPlugin());
		wpt.setKepodr(SimpleWaypointPlugin.SIMPLEWAYPOINT);
		new SimpleWaypoint().addWpt(wpt);
		return wpt;
	}

	private String[] popisek(final String vzor) {
		return new SestavovacPopisku(vzor, nahrazovace).sestavPopisek(wpt("WP1", "Studánka"));
	}

	@Test
	public void nahrazkySeStalymTextem() {
		assertThat(popisek("* {nazev} ({wpt})!")).asList().containsExactly("* Studánka (WP1)!");
	}

	@Test
	public void stejnaNahrazkaVickrat() {
		assertThat(popisek("{wpt}{nazev}{wpt}")).asList().containsExactly("WP1StudánkaWP1");
	}

	@Test
	public void odradkovani() {
		assertThat(popisek("{nazev}{br}{wpt}{br}konec")).asList().containsExactly("Studánka", "WP1", "konec").inOrder();
		assertThat(popisek("{br}{wpt}{br}")).asList().containsExactly("", "WP1", "").inOrder();
	}

	@Test
	public void neznamaNahrazkaZustane() {
		assertThat(popisek("{neznam} {wpt}")).asList().containsExactly("{neznam} WP1");
	}

	@Test
	public void prazdnyVzorJePrazdnyRadek() {
		assertThat(popisek("")).asList().containsExactly("");
	}

	/** Jeden sestavovač slouží všem waypointům druhu, texty se mezi nimi nesmí míchat. */
	@Test
	public void opakovanePouziti() {
		final SestavovacPopisku s = new SestavovacPopisku("{wpt}{br}{nazev}", nahrazovace);
		assertThat(s.sestavPopisek(wpt("A", "první"))).asList().containsExactly("A", "první").inOrder();
		assertThat(s.sestavPopisek(wpt("B", "druhý"))).asList().containsExactly("B", "druhý").inOrder();
	}
}
