package cz.geokuk.plugins.kesoid.importek;

import static com.google.common.truth.Truth.assertThat;

import java.io.File;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import org.junit.Assert;
import org.junit.Test;

import cz.geokuk.util.file.Filex;

public class MultiNacitacLoaderManagerTest {

	/** Uložená neplatná cesta ke složce cest nebo ikon nesmí zastavit načítání keší. */
	/** Skupina změněných databází se zkontroluje hned po konci okna poslední z nich, ne až při dalším průchodu diskem. */
	@Test
	public void kontrolaZmenyVTerminu() {
		final RegistrStavuZdroju registr = new RegistrStavuZdroju();
		Assert.assertFalse(MultiNacitacLoaderManager.kontrolaVTerminu(registr.getSnimek(), 100_000));
		final Map<File, Long> zmeny = new HashMap<>();
		zmeny.put(new File("a.db3"), 115_000L);
		zmeny.put(new File("b.db3"), 175_000L);
		zmeny.put(new File("c.db3"), StavZdroju.ZMENA_ZAPIS);
		registr.setZmeny(zmeny);
		Assert.assertFalse("do jedné se zapisuje", MultiNacitacLoaderManager.kontrolaVTerminu(registr.getSnimek(), 1_000_000));
		zmeny.remove(new File("c.db3"));
		registr.setZmeny(zmeny);
		Assert.assertEquals(175_000L, registr.getSnimek().kontrolaSkupiny());
		Assert.assertFalse("jedné okno uplynulo, druhé ne", MultiNacitacLoaderManager.kontrolaVTerminu(registr.getSnimek(), 174_999));
		Assert.assertTrue(MultiNacitacLoaderManager.kontrolaVTerminu(registr.getSnimek(), 175_000));
		registr.setZmeny(Collections.singletonMap(new File("c.db3"), StavZdroju.ZMENA_ZAPIS));
		Assert.assertFalse("při zápisu se nečeká na termín", MultiNacitacLoaderManager.kontrolaVTerminu(registr.getSnimek(), 1_000_000));
		registr.setZmeny(Collections.singletonMap(new File("a.db3"), StavZdroju.ZMENA_KONTROLA));
		Assert.assertFalse(MultiNacitacLoaderManager.kontrolaVTerminu(registr.getSnimek(), 1_000_000));
	}

	@Test
	public void neplatnaVynechanaSlozkaSePreskoci() {
		final File platna = new File("cesty").getAbsoluteFile();
		assertThat((Iterable<File>) MultiNacitacLoaderManager.vynechane(new Filex(new File("a\0b").getAbsoluteFile(), false, true), new Filex(platna, false, true)))
				.containsExactly(platna.toPath().normalize().toFile());
	}
}
