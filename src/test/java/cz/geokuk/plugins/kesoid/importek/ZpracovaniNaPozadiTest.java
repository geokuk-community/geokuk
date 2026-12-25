package cz.geokuk.plugins.kesoid.importek;

import static com.google.common.truth.Truth.assertThat;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;

import java.io.File;
import java.sql.*;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import cz.geokuk.core.coordinates.Wgs;
import cz.geokuk.framework.EventManager;
import cz.geokuk.framework.ProgressModel;
import cz.geokuk.plugins.kesoid.mvc.GsakParametryNacitani;
import cz.geokuk.plugins.kesoid.sestaveni.*;
import cz.geokuk.smoke.SyntetickaDatabazeGeogetu;
import cz.geokuk.smoke.SyntetickaDatabazeGsaku;

public class ZpracovaniNaPozadiTest {

	private static final int DAVKA = 10;

	@Rule
	public final TemporaryFolder slozka = new TemporaryFolder();

	/** Zapisuje záznamy a vlákna, ze kterých přišly; na zvolených jménech vyhodí chybu. */
	private static class Cil implements IImportBuilder {
		final Zdroj zdroj = new Zdroj(new File("databaze.db3"));
		final List<String> jmena = new ArrayList<>();
		final List<Thread> vlakna = new ArrayList<>();
		final Map<String, Throwable> chyby = new HashMap<>();

		@Override
		public void init() {}

		@Override
		public void done() {}

		@Override
		public void pridej(final Zaznam zaznam) {
			if (!vlakna.contains(Thread.currentThread())) {
				vlakna.add(Thread.currentThread());
			}
			final Throwable chyba = chyby.get(zaznam.bod().jmeno());
			if (chyba instanceof RuntimeException e) {
				throw e;
			}
			if (chyba instanceof Error e) {
				throw e;
			}
			jmena.add(zaznam.bod().jmeno());
		}

		@Override
		public Zdroj zdroj() {
			return zdroj;
		}

		@Override
		public String vygenerujJmeno() {
			return "bezejmenny" + jmena.size();
		}
	}

	private static Zaznam zaznam(final String jmeno) {
		return new GeogetWpt(new BodZdroje(jmeno, false, new Wgs(50, 14), jmeno, Vyska.NEUVEDENA, null, null), null, null, null, jmeno);
	}

	private static List<String> pridej(final IImportBuilder vstup, final int od, final int doo) {
		final List<String> jmena = new ArrayList<>();
		for (int i = od; i < doo; i++) {
			jmena.add("W" + i);
			vstup.pridej(zaznam("W" + i));
		}
		return jmena;
	}

	@Test(timeout = 60_000)
	public void poradiZustavaAZpracovavaJinevlakno() {
		final Cil cil = new Cil();
		final List<String> ocekavane;
		try (ZpracovaniNaPozadi vstup = new ZpracovaniNaPozadi(cil, DAVKA, true)) {
			ocekavane = pridej(vstup, 0, 5003);
			assertThat(vstup.dokonci(new Preskocene("waypoint"))).isEqualTo(0);
			assertThat(cil.jmena).isEqualTo(ocekavane);
			ocekavane.addAll(pridej(vstup, 5003, 5010));
		}
		assertThat(cil.jmena).isEqualTo(ocekavane);
		assertThat(cil.vlakna).hasSize(1);
		assertThat(cil.vlakna).doesNotContain(Thread.currentThread());
		assertThat(cil.vlakna.get(0).isAlive()).isFalse();
	}

	/** Čtení pokračuje, i když cílový vstup ještě pracuje na první dávce. */
	@Test(timeout = 60_000)
	public void cteniNecekaNaZpracovani() throws Exception {
		final CountDownLatch precteno = new CountDownLatch(1);
		final boolean[] docteno = new boolean[1];
		final Cil cil = new Cil() {
			@Override
			public void pridej(final Zaznam zaznam) {
				try {
					docteno[0] |= precteno.await(30, TimeUnit.SECONDS);
				} catch (final InterruptedException e) {
					throw new IllegalStateException(e);
				}
				super.pridej(zaznam);
			}
		};
		try (ZpracovaniNaPozadi vstup = new ZpracovaniNaPozadi(cil, DAVKA, true)) {
			pridej(vstup, 0, 5 * DAVKA);
			precteno.countDown();
		}
		assertThat(docteno[0]).isTrue();
		assertThat(cil.jmena).hasSize(5 * DAVKA);
	}

	@Test(timeout = 60_000)
	public void malaDatabazeAJedenProcesorBezVlakna() {
		for (final boolean naPozadi : new boolean[] { true, false }) {
			final Cil cil = new Cil();
			try (ZpracovaniNaPozadi vstup = new ZpracovaniNaPozadi(cil, DAVKA, naPozadi)) {
				pridej(vstup, 0, naPozadi ? DAVKA - 1 : 3 * DAVKA + 1);
			}
			assertThat(cil.jmena).hasSize(naPozadi ? DAVKA - 1 : 3 * DAVKA + 1);
			assertThat(cil.vlakna).containsExactly(Thread.currentThread());
		}
	}

	@Test(timeout = 60_000)
	public void vadnyZaznamSePreskociAOhlasiJednou() {
		final Cil cil = new Cil();
		cil.chyby.put("W3", new IllegalArgumentException("vadný"));
		cil.chyby.put("W25", new IllegalArgumentException("vadný"));
		try (ZpracovaniNaPozadi vstup = new ZpracovaniNaPozadi(cil, DAVKA, true)) {
			pridej(vstup, 0, 40);
			assertThat(vstup.dokonci(new Preskocene("waypoint"))).isEqualTo(2);
			assertThat(vstup.dokonci(new Preskocene("waypoint"))).isEqualTo(0);
		}
		assertThat(cil.jmena).hasSize(38);
		assertThat(cil.jmena).containsNoneOf("W3", "W25");
	}

	/** Nedostatek paměti se nesmí ztratit a vlákno načítání nesmí zůstat čekat na plnou frontu. */
	@Test(timeout = 60_000)
	public void zavaznaChybaSeVyhodiVeVlaknuNacitani() {
		final Cil cil = new Cil();
		cil.chyby.put("W0", new OutOfMemoryError("zkouška"));
		final ZpracovaniNaPozadi vstup = new ZpracovaniNaPozadi(cil, DAVKA, true);
		assertThrows(OutOfMemoryError.class, () -> {
			pridej(vstup, 0, 100 * DAVKA);
			vstup.dokonci(new Preskocene("waypoint"));
		});
		vstup.close();
		assertThat(cil.jmena).isEmpty();
	}

	/** Chybu z předané dávky vyhodí už další plná dávka, zbytek databáze se nečte zbytečně. */
	@Test(timeout = 60_000)
	public void zavaznaChybaZastaviCteniPriDalsiDavce() {
		for (final boolean naPozadi : new boolean[] { true, false }) {
			final Cil cil = new Cil();
			final OutOfMemoryError chyba = new OutOfMemoryError("zkouška");
			cil.chyby.put("W0", chyba);
			try (ZpracovaniNaPozadi vstup = new ZpracovaniNaPozadi(cil, DAVKA, naPozadi)) {
				pridej(vstup, 0, DAVKA);
				vstup.vygenerujJmeno(); // počká, až pomocné vlákno dávku zpracuje
				assertSame(chyba, assertThrows(OutOfMemoryError.class, () -> pridej(vstup, DAVKA, 2 * DAVKA)));
			}
			assertThat(cil.jmena).isEmpty();
		}
	}

	/** Chyba v poslední neúplné dávce se vyhodí při dokončení. */
	@Test(timeout = 60_000)
	public void zavaznaChybaVPosledniDavceSeVyhodiPriDokonceni() {
		for (final boolean naPozadi : new boolean[] { true, false }) {
			final Cil cil = new Cil();
			final OutOfMemoryError chyba = new OutOfMemoryError("zkouška");
			cil.chyby.put("W" + DAVKA, chyba);
			try (ZpracovaniNaPozadi vstup = new ZpracovaniNaPozadi(cil, DAVKA, naPozadi)) {
				pridej(vstup, 0, DAVKA + 2);
				assertSame(chyba, assertThrows(OutOfMemoryError.class, () -> vstup.dokonci(new Preskocene("waypoint"))));
			}
			assertThat(cil.jmena).hasSize(DAVKA);
		}
	}

	@Test(timeout = 60_000)
	public void bezVlaknaSePlnaDavkaZpracujeHned() {
		final Cil cil = new Cil();
		try (ZpracovaniNaPozadi vstup = new ZpracovaniNaPozadi(cil, DAVKA, false)) {
			pridej(vstup, 0, DAVKA - 1);
			assertThat(cil.jmena).isEmpty();
			pridej(vstup, DAVKA - 1, DAVKA);
			assertThat(cil.jmena).hasSize(DAVKA);
		}
	}

	/** Jméno vydá cílový vstup až po všech dřívějších záznamech, jako bez pomocného vlákna. */
	@Test(timeout = 60_000)
	public void vygenerovaneJmenoCekaNaPredchoziZaznamy() {
		final Cil cil = new Cil();
		try (ZpracovaniNaPozadi vstup = new ZpracovaniNaPozadi(cil, DAVKA, true)) {
			pridej(vstup, 0, 57);
			assertThat(vstup.vygenerujJmeno()).isEqualTo("bezejmenny57");
		}
	}

	@Test(timeout = 60_000)
	public void preruseniNicNeztrati() {
		final Cil cil = new Cil();
		try (ZpracovaniNaPozadi vstup = new ZpracovaniNaPozadi(cil, DAVKA, true)) {
			pridej(vstup, 0, 20);
			Thread.currentThread().interrupt();
			pridej(vstup, 20, 45);
		}
		assertThat(Thread.interrupted()).isTrue();
		assertThat(cil.jmena).hasSize(45);
	}

	/** Skutečné databáze o víc dávkách: vstup dostane tytéž záznamy ve stejném pořadí, jako když se čtou po jednom vlákně. */
	@Test(timeout = 120_000)
	public void databazeDajiStejneZaznamy() throws Exception {
		final File gsak = slozka.newFile("gsak.db3");
		final File geoget = slozka.newFile("geoget.db3");
		assertThat(gsak.delete() && geoget.delete()).isTrue();
		SyntetickaDatabazeGsaku.zapis(gsak, 3500, 4200);
		SyntetickaDatabazeGeogetu.zapis(geoget, 3500, 4200);
		for (final File db : List.of(gsak, geoget)) {
			final Cil cil = new Cil();
			final ProgressModel progressModel = new ProgressModel();
			progressModel.inject(new EventManager());
			final Nacitac0 nacitac = db == gsak ? new GsakDbLoader(GsakParametryNacitani::new) : new GeogetLoader();
			nacitac.nacti(db, cil, null, progressModel);
			assertThat(cil.jmena).isEqualTo(jmena(db, db == gsak));
			if (Runtime.getRuntime().availableProcessors() > 1) {
				assertThat(cil.vlakna).doesNotContain(Thread.currentThread());
			}
		}
	}

	/** Jména keší a po nich waypointů přímo z databáze, v pořadí řádků. */
	private static List<String> jmena(final File db, final boolean gsak) throws SQLException {
		final List<String> jmena = new ArrayList<>();
		final String[] dotazy = gsak ? new String[] { "SELECT Code FROM Caches", "SELECT cCode FROM Waypoints" }
				: new String[] { "SELECT id FROM geocache", "SELECT prefixid || substr(id, 3) FROM waypoint" };
		try (Connection c = DriverManager.getConnection("jdbc:sqlite:" + db); Statement s = c.createStatement()) {
			for (final String dotaz : dotazy) {
				try (ResultSet rs = s.executeQuery(dotaz)) {
					while (rs.next()) {
						jmena.add(rs.getString(1));
					}
				}
			}
		}
		return jmena;
	}
}
