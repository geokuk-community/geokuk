package cz.geokuk.plugins.kesoid.importek;

import java.io.File;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.Assert;
import org.junit.Test;

import cz.geokuk.framework.ProgressModel;

public class RegistrStavuZdrojuTest {

	private final File a = new File("a.db3");
	private final File b = new File("b.db3");
	private final File g = new File("c.gpx");
	private final Set<File> vypnute = new HashSet<>();
	private final Set<TypZdroje> vypnuteTypy = new HashSet<>();
	private final RegistrStavuZdroju registr = new RegistrStavuZdroju();
	private final AtomicInteger zmen = new AtomicInteger();

	private int gen;

	private void prepis(final File... soubory) {
		gen = registr.prepis(Arrays.asList(soubory), f -> f == g ? TypZdroje.GPX : TypZdroje.GEOGET, File::getName, f -> !vypnute.contains(f), vypnuteTypy::contains, f -> 7);
	}

	private StavPolozky polozka(final File f) {
		return registr.getSnimek().getPolozky().stream().filter(p -> p.getSoubor().equals(f)).findFirst().get();
	}

	@Test
	public void novaPolozkaCekaNaRaduVypnutaJeVypnuta() {
		vypnute.add(b);
		prepis(a, b, g);
		Assert.assertEquals(StavZdroje.CEKA_NA_RADU, polozka(a).getStav());
		Assert.assertEquals(StavZdroje.VYPNUTO, polozka(b).getStav());
		Assert.assertFalse(polozka(b).isZapnuto());
		Assert.assertEquals(TypZdroje.GPX, polozka(g).getTyp());
		Assert.assertEquals(7, polozka(a).getVelikostNaDisku());
		Assert.assertEquals(StavPolozky.NEZNAMO, polozka(a).getWpCelkem());
	}

	@Test
	public void nactenaPolozkaZustaneNactenaPoNovemSkenu() {
		prepis(a, b);
		registr.zacina(gen, a);
		registr.postup(gen, a, 40);
		Assert.assertEquals(40, polozka(a).getPostup());
		registr.hotovo(gen, a, 10, 8);
		prepis(a, b);
		Assert.assertEquals(StavZdroje.NACTENO, polozka(a).getStav());
		Assert.assertEquals(10, polozka(a).getWpCelkem());
		Assert.assertEquals(2, polozka(a).getPocetDuplicit());
		Assert.assertEquals(StavZdroje.CEKA_NA_RADU, polozka(b).getStav());
	}

	@Test
	public void postupNeklesaAJenKdyzSeNacita() {
		prepis(a);
		registr.postup(gen, a, 30);
		Assert.assertEquals("nezačalo", 0, polozka(a).getPostup());
		registr.zacina(gen, a);
		registr.postup(gen, a, 30);
		registr.postup(gen, a, 10);
		registr.postup(gen, a, 100);
		Assert.assertEquals(99, polozka(a).getPostup());
	}

	@Test
	public void vypnutouPolozkuZpozdenyZapisNepreprise() {
		prepis(a);
		registr.zacina(gen, a);
		vypnute.add(a);
		registr.prepisZapnuti(f -> !vypnute.contains(f), vypnuteTypy::contains);
		Assert.assertEquals(StavZdroje.VYPNUTO, polozka(a).getStav());
		registr.postup(gen, a, 50);
		registr.hotovo(gen, a, 1, 1);
		registr.cekaNaZapis(gen, a);
		registr.chyba(gen, a, "x");
		Assert.assertEquals(StavZdroje.VYPNUTO, polozka(a).getStav());
	}

	@Test
	public void zpozdenyZapisZrusenehoBehuPoVypnutiAZapnutiNeprojde() {
		prepis(a);
		final int stary = gen;
		registr.zacina(stary, a);
		vypnute.add(a);
		registr.prepisZapnuti(f -> !vypnute.contains(f), vypnuteTypy::contains);
		vypnute.clear();
		registr.prepisZapnuti(f -> !vypnute.contains(f), vypnuteTypy::contains);
		registr.hotovo(stary, a, 5, 5);
		registr.chyba(stary, a, "x");
		Assert.assertEquals(StavZdroje.CEKA_NA_RADU, polozka(a).getStav());
		Assert.assertEquals(StavPolozky.NEZNAMO, polozka(a).getWpCelkem());
		prepis(a);
		registr.hotovo(stary, a, 5, 5);
		Assert.assertEquals("ani po novém skenu", StavZdroje.CEKA_NA_RADU, polozka(a).getStav());
		registr.hotovo(gen, a, 5, 5);
		Assert.assertEquals(StavZdroje.NACTENO, polozka(a).getStav());
	}

	@Test
	public void zapnutiHnedCekaNaRaduAPoslouchaSeJednou() {
		vypnute.add(a);
		prepis(a, b);
		registr.setPosluchac(zmen::incrementAndGet);
		vypnute.clear();
		registr.prepisZapnuti(f -> !vypnute.contains(f), vypnuteTypy::contains);
		Assert.assertEquals(1, zmen.get());
		Assert.assertEquals(StavZdroje.CEKA_NA_RADU, polozka(a).getStav());
		registr.prepisZapnuti(f -> !vypnute.contains(f), vypnuteTypy::contains);
		Assert.assertEquals("beze změny se neohlašuje", 1, zmen.get());
	}

	@Test
	public void stavTypuPodleZapnutychPolozek() {
		vypnute.add(b);
		prepis(a, b, g);
		StavZdroju s = registr.getSnimek();
		Assert.assertEquals(StavZdroje.NACITA_SE, s.getStavTypu(TypZdroje.GEOGET));
		Assert.assertTrue(s.isNacitaSe());
		Assert.assertFalse(s.isCelyTypZapnut(TypZdroje.GEOGET));
		Assert.assertTrue(s.isTypZapnut(TypZdroje.GEOGET));
		Assert.assertEquals(StavZdroje.VYPNUTO, s.getStavTypu(TypZdroje.GSAK));
		registr.hotovo(gen, a, 1, 1);
		registr.hotovo(gen, g, 1, 1);
		s = registr.getSnimek();
		Assert.assertEquals(StavZdroje.NACTENO, s.getStavTypu(TypZdroje.GEOGET));
		Assert.assertFalse(s.isNacitaSe());
		registr.cekaNaZapis(gen, a);
		Assert.assertEquals(StavZdroje.CEKA_NA_ZAPIS, registr.getSnimek().getStavTypu(TypZdroje.GEOGET));
		registr.chyba(gen, a, "vadné");
		Assert.assertEquals(StavZdroje.CHYBA, registr.getSnimek().getStavTypu(TypZdroje.GEOGET));
		Assert.assertEquals("vadné", polozka(a).getChyba());
	}

	@Test
	public void poradiPodleTypuPakPodleNazvu() {
		prepis(b, g, a);
		final List<String> jmena = new java.util.ArrayList<>();
		registr.getSnimek().getPolozky().forEach(p -> jmena.add(p.getNazev()));
		Assert.assertEquals(Arrays.asList("c.gpx", "a.db3", "b.db3"), jmena);
		Assert.assertEquals("a.db3", polozka(a).getCesta());
	}

	/** Soubor, který počítá čtení cesty; u stejných názvů podle ní řadí porovnání položek. */
	private static final class PocitanaCesta extends File {
		private static final long serialVersionUID = 1L;
		private final AtomicInteger cteni;

		PocitanaCesta(final String cesta, final AtomicInteger cteni) {
			super(cesta);
			this.cteni = cteni;
		}

		@Override
		public String getPath() {
			if (cteni != null) {
				cteni.incrementAndGet();
			}
			return super.getPath();
		}

		@Override
		public int hashCode() {
			return System.identityHashCode(this);
		}

		@Override
		public boolean equals(final Object o) {
			return this == o;
		}
	}

	/** Postup se hlásí po procentech u každého souboru, řazení by u stovek souborů zabralo sekundy. */
	@Test
	public void postupNacitaniPolozkyNeradi() {
		final AtomicInteger cteni = new AtomicInteger();
		final File x = new PocitanaCesta("x/a.gpx", cteni);
		final File y = new PocitanaCesta("y/a.gpx", cteni);
		final int beh = registr.prepis(Arrays.asList(y, x), f -> TypZdroje.GPX, File::getName, f -> true, t -> false, f -> 7);
		Assert.assertEquals(Arrays.asList(x, y), registr.getSoubory(TypZdroje.GPX));
		cteni.set(0);
		registr.zacina(beh, y);
		registr.postup(beh, y, 50);
		registr.hotovo(beh, y, 10, 10);
		Assert.assertEquals("položky se znovu porovnávaly", 0, cteni.get());
		Assert.assertEquals(Arrays.asList(x, y), registr.getSoubory(TypZdroje.GPX));
		Assert.assertEquals(StavZdroje.NACTENO, polozka(y).getStav());
	}

	@Test
	public void vypnutiTypuNemeniVolbuPolozek() {
		vypnute.add(b);
		prepis(a, b, g);
		vypnuteTypy.add(TypZdroje.GEOGET);
		registr.prepisZapnuti(f -> !vypnute.contains(f), vypnuteTypy::contains);
		Assert.assertEquals(StavZdroje.VYPNUTO, polozka(a).getStav());
		Assert.assertTrue(polozka(a).isZapnuto());
		Assert.assertTrue(polozka(a).isTypVypnut());
		Assert.assertFalse(polozka(a).isNacitat());
		Assert.assertFalse(polozka(b).isZapnuto());
		Assert.assertEquals(StavZdroje.CEKA_NA_RADU, polozka(g).getStav());
		Assert.assertEquals(StavZdroju.StavVyberu.VYPNUTO, registr.getSnimek().getStavVyberuTypu(TypZdroje.GEOGET));

		vypnuteTypy.clear();
		registr.prepisZapnuti(f -> !vypnute.contains(f), vypnuteTypy::contains);
		Assert.assertEquals(StavZdroje.CEKA_NA_RADU, polozka(a).getStav());
		Assert.assertEquals("výběr z doby před vypnutím typu zůstal", StavZdroje.VYPNUTO, polozka(b).getStav());
		Assert.assertFalse(polozka(b).isZapnuto());
		Assert.assertEquals(StavZdroju.StavVyberu.CASTECNE, registr.getSnimek().getStavVyberuTypu(TypZdroje.GEOGET));
		vypnute.clear();
		registr.prepisZapnuti(f -> !vypnute.contains(f), vypnuteTypy::contains);
		Assert.assertEquals(StavZdroju.StavVyberu.ZAPNUTO, registr.getSnimek().getStavVyberuTypu(TypZdroje.GEOGET));
	}

	@Test
	public void souboryTypu() {
		prepis(a, b, g);
		final List<File> db = registr.getSoubory(TypZdroje.GEOGET);
		Assert.assertEquals(Arrays.asList(a, b), db);
	}

	@Test
	public void sledovacPostupuVidiProcentaJenVeSvemVlakne() {
		final ProgressModel model = new ProgressModel();
		model.inject(udalost -> {});
		final int[] posledni = { -1 };
		ProgressModel.setSledovacPostupu(p -> posledni[0] = p);
		try {
			final cz.geokuk.framework.Progressor progressor = model.start(200, "x");
			progressor.setProgress(50);
			Assert.assertEquals(25, posledni[0]);
			progressor.addProgress(100);
			Assert.assertEquals(75, posledni[0]);
		} finally {
			ProgressModel.setSledovacPostupu(null);
		}
		posledni[0] = -1;
		model.start(10, "y").setProgress(5);
		Assert.assertEquals("bez sledovače se nic nehlásí", -1, posledni[0]);
	}
}
