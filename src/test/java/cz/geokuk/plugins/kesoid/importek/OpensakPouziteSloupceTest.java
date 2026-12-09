package cz.geokuk.plugins.kesoid.importek;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.RecordComponent;
import java.nio.charset.StandardCharsets;
import java.sql.*;
import java.util.*;

import org.junit.Assert;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import cz.geokuk.plugins.kesoid.sestaveni.BodZdroje;


/** Soubor opensak-pouzite-sloupce.txt, podle kterého týdenní kontrola hlídá schéma OpenSAKu, odpovídá tomu, co načítání skutečně čte. */
public class OpensakPouziteSloupceTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	/**
	 * Načítání čte právě sloupce ze seznamu: bez libovolného jiného sloupce proběhne stejně jako s ním (čtení z ORDER BY, JOIN nebo WHERE by tady spadlo), bez sloupce ze seznamu
	 * se načte jinak nebo skončí chybou.
	 */
	@Test
	public void bezSloupceMimoSeznamSeNacteStejneABezSloupceZeSeznamuJinak() throws Exception {
		final Set<String> pouzite = new HashSet<>(radky("/opensak-pouzite-sloupce.txt"));
		final File zaklad = new File(tmp.getRoot(), "zaklad.db");
		OpensakTestDb.zaloz(zaklad, OpensakTestDb.verze());
		OpensakDbLoaderTest.naplnKese(zaklad);
		final List<String> ocekavane = projekce(OpensakDbLoaderTest.nacti(zaklad));
		Assert.assertFalse(ocekavane.isEmpty());
		for (final Map.Entry<String, List<String>> tabulka : OpensakTestDb.schema().entrySet()) {
			for (final String sloupec : tabulka.getValue()) {
				final File db = new File(tmp.getRoot(), tabulka.getKey() + "-" + sloupec + ".db");
				OpensakTestDb.zaloz(db, OpensakTestDb.verze());
				OpensakDbLoaderTest.naplnKese(db);
				try (Connection c = DriverManager.getConnection("jdbc:sqlite:" + db); Statement s = c.createStatement()) {
					s.execute("ALTER TABLE " + tabulka.getKey() + " DROP COLUMN " + sloupec);
				}
				List<String> vysledek;
				try {
					vysledek = projekce(OpensakDbLoaderTest.nacti(db));
				} catch (final Exception e) {
					vysledek = null;
				}
				final String radek = tabulka.getKey() + " " + sloupec;
				if (pouzite.contains(radek)) {
					Assert.assertNotEquals("sloupec ze seznamu nemá vliv na načtení: " + radek, ocekavane, vysledek);
				} else {
					Assert.assertEquals("sloupec mimo seznam se čte: " + radek, ocekavane, vysledek);
				}
			}
		}
	}

	/** Všechny složky záznamů přes {@link Class#getRecordComponents()}, aby nová složka nezůstala mimo kontrolu; dotahovač jen podle toho, zda něco vrátí. */
	private static List<String> projekce(final Map<String, Zaznam> nactene) throws ReflectiveOperationException {
		final List<String> vysledek = new ArrayList<>();
		for (final Zaznam z : nactene.values()) {
			final List<String> slozky = new ArrayList<>();
			slozky.add(z.getClass().getSimpleName());
			for (final RecordComponent slozka : z.getClass().getRecordComponents()) {
				final Object hodnota = slozka.getAccessor().invoke(z);
				if (hodnota instanceof final BodZdroje b) {
					slozky.add(String.join("|", String.valueOf(b.jmeno()), String.valueOf(b.wgs()), String.valueOf(b.nazev()), String.valueOf(b.vyska()), String.valueOf(b.nalez())));
				} else if (hodnota instanceof final DotahovacZDatabaze d) {
					slozky.add(slozka.getName() + "=" + (d.apply(z.bod().jmeno()) != null));
				} else {
					slozky.add(slozka.getName() + "=" + hodnota);
				}
			}
			vysledek.add(String.join(",", slozky));
		}
		Collections.sort(vysledek);
		return vysledek;
	}

	@Test
	public void souborOdpovidaSloupcumNacitani() throws IOException {
		final List<String> ocekavane = new ArrayList<>();
		OpensakDbLoader.pouziteSloupce().forEach((tabulka, sloupce) -> sloupce.forEach(sloupec -> ocekavane.add(tabulka + " " + sloupec)));
		Assert.assertEquals(ocekavane, radky("/opensak-pouzite-sloupce.txt"));
	}

	@Test
	public void pouziteSloupceJsouVeSchematuTestovaciDatabaze() throws IOException {
		final Set<String> schema = new HashSet<>(radky("/opensak-schema.txt").subList(1, radky("/opensak-schema.txt").size()));
		for (final String radek : radky("/opensak-pouzite-sloupce.txt")) {
			Assert.assertTrue(radek, schema.contains(radek));
		}
	}

	private static List<String> radky(final String zdroj) throws IOException {
		try (InputStream in = OpensakPouziteSloupceTest.class.getResourceAsStream(zdroj)) {
			final List<String> vysledek = new ArrayList<>();
			for (final String radek : new String(com.google.common.io.ByteStreams.toByteArray(in), StandardCharsets.UTF_8).split("\n")) {
				if (!radek.trim().isEmpty()) {
					vysledek.add(radek.trim());
				}
			}
			return vysledek;
		}
	}
}
