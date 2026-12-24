package cz.geokuk.plugins.vylety;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.FileSystemException;
import java.util.*;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.atomic.AtomicInteger;

import javax.swing.SwingUtilities;

import org.junit.*;
import org.junit.rules.TemporaryFolder;

import cz.geokuk.plugins.kesoid.KesBag;
import cz.geokuk.plugins.kesoid.kind.kes.Kes;
import cz.geokuk.plugins.kesoid.mvc.KesoidModel;
import cz.geokuk.plugins.kesoid.mvc.KesoidUmisteniSouboru;
import cz.geokuk.util.file.Filex;
import cz.geokuk.util.file.ZamceneSoubory;

/** Přepnutí výletu, které selže uprostřed (soubor drží jiný program), nesmí nechat v souborech jiný výlet, než jaký je v okně. */
public class VyletyNezdarenePrepnutiTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private File ano;
	private File ne;
	private VyletovyZperzistentnovac soubory;
	private String sumava;
	/** Ve Windows jde soubor, který drží jiný program, ani přečíst. */
	private volatile boolean cteniSelze;

	@Before
	public void setUp() throws Exception {
		ano = new File(tmp.getRoot(), "lovim.ggt").getAbsoluteFile();
		ne = new File(tmp.getRoot(), "tedne.ggt").getAbsoluteFile();
		final KesoidUmisteniSouboru umisteni = new KesoidUmisteniSouboru();
		umisteni.setAnoGgtFile(new Filex(ano, false, true));
		umisteni.setNeGgtFile(new Filex(ne, false, true));
		soubory = new VyletovyZperzistentnovac() {
			@Override
			public Vylet immediatlyNactiVylet(final KesBag vsechny) {
				if (cteniSelze) {
					throw new RuntimeException(new FileSystemException(ne.getPath(), null, "Proces nemá přístup k souboru, neboť jej využívá jiný proces."));
				}
				return super.immediatlyNactiVylet(vsechny);
			}
		};
		soubory.inject(new KesoidModel() {
			@Override
			public KesoidUmisteniSouboru getUmisteniSouboru() {
				return umisteni;
			}
		});
		zapis(ano, "GC1");
		zapis(ne, "GC9");
		sumava = soubory.novyVylet("Šumava");
		zapis(ulozeny(sumava, "lovim.ggt"), "GCS1");
		zapis(ulozeny(sumava, "tedne.ggt"), "GCS2");
	}

	private static void zapis(final File f, final String... kody) throws Exception {
		Files.write(f.toPath(), Arrays.asList(kody), StandardCharsets.UTF_8);
	}

	private static List<String> radky(final File f) throws Exception {
		return Files.readAllLines(f.toPath(), StandardCharsets.UTF_8);
	}

	private File ulozeny(final String id, final String soubor) {
		return new File(tmp.getRoot().getAbsoluteFile(), "ulozene/" + id + "/" + soubor);
	}

	@After
	public void uvolni() {
		ZamceneSoubory.odemkni();
	}

	private void prepnutiSelze() {
		try {
			soubory.aktivujVylet(sumava);
			Assert.fail("přepnutí má selhat");
		} catch (final RuntimeException e) {
			// čeká se
		}
	}

	private void overPuvodniVylet() throws Exception {
		// Otevření seznamu výletů dokončuje přerušené přepnutí; v okně programu je ale pořád původní výlet.
		Assert.assertTrue(soubory.seznamVyletu().get(0).isAktivni());
		soubory.immediatlyZapisVylet(Arrays.asList("GC1", "GC2"), Collections.emptyList());
		Assert.assertEquals("výlet, na který se nepřepnulo, se nepřepíše", Collections.singletonList("GCS1"), radky(ulozeny(sumava, "lovim.ggt")));
		Assert.assertEquals(Collections.singletonList("GCS2"), radky(ulozeny(sumava, "tedne.ggt")));
		Assert.assertEquals(Arrays.asList("GC1", "GC2"), radky(ulozeny("v1", "lovim.ggt")));

		soubory.aktivujVylet(sumava);
		Assert.assertEquals("další pokus projde", Collections.singletonList("GCS1"), radky(ano));
		Assert.assertEquals(Collections.singletonList("GCS2"), radky(ne));
	}

	@Test
	public void prvniSouborNejdeZapsat() throws Exception {
		ZamceneSoubory.zamkni(ano::equals);
		overPoSelhani();
	}

	@Test
	public void druhySouborNejdeZapsat() throws Exception {
		ZamceneSoubory.zamkni(ne::equals);
		overPoSelhani();
	}

	@Test
	public void seznamVyletuNejdeZapsat() throws Exception {
		ZamceneSoubory.zamkni(new File(ano.getParentFile(), "vylety.txt")::equals);
		overPoSelhani();
	}

	private void overPoSelhani() throws Exception {
		prepnutiSelze();
		Assert.assertEquals("GC1 zůstala v lovim.ggt", Collections.singletonList("GC1"), radky(ano));
		Assert.assertEquals("GC9 zůstala v tedne.ggt", Collections.singletonList("GC9"), radky(ne));
		Assert.assertFalse("přepnutí se nemá později dokončit", new File(ano.getParentFile(), "aktivace.txt").exists());
		ZamceneSoubory.odemkni();
		overPuvodniVylet();
	}

	/** Soubory se zamknou uprostřed přepnutí, takže nejde ani návrat; dokončí se při příštím čtení. */
	@Test
	public void navratSeDokonciPozdeji() throws Exception {
		final AtomicInteger zapisuLovim = new AtomicInteger();
		ZamceneSoubory.zamkni(f -> f.equals(ne) || f.equals(ano) && zapisuLovim.incrementAndGet() > 1);
		prepnutiSelze();
		Assert.assertEquals(Collections.singletonList("GCS1"), radky(ano));
		ZamceneSoubory.odemkni();
		soubory.immediatlyNactiVylet(null);
		Assert.assertEquals(Collections.singletonList("GC1"), radky(ano));
		overPuvodniVylet();
	}

	/** Výlet se po nezdařeném přepnutí načítá znovu ze stejného zamčeného souboru; chyba se ukáže jen jednou, u přepnutí. */
	@Test
	public void nacteniPoNezdarenemPrepnutiNehlasiDruhouChybu() throws Exception {
		final VyletModel model = new VyletModel();
		model.inject(soubory);
		model.inject(event -> {});
		model.initAfterInject();
		model.prevezmiNactenyVylet(model.nactiPoZapisech(null), 0, 0);

		final List<Throwable> nezachycene = Collections.synchronizedList(new ArrayList<>());
		final Thread.UncaughtExceptionHandler puvodni = Thread.getDefaultUncaughtExceptionHandler();
		Thread.setDefaultUncaughtExceptionHandler((vlakno, t) -> nezachycene.add(t));
		try {
			ZamceneSoubory.zamkni(ne::equals);
			cteniSelze = true;
			try {
				model.aktivovat(sumava).get();
				Assert.fail("přepnutí má selhat");
			} catch (final ExecutionException e) {
				Assert.assertTrue(e.getCause().getMessage(), e.getCause().getMessage().startsWith("Výlety nelze zpracovat:"));
			}
			for (int i = 0; i < 200 && model.isPrepina(); i++) {
				Thread.sleep(50);
			}
			SwingUtilities.invokeAndWait(() -> {});
		} finally {
			Thread.setDefaultUncaughtExceptionHandler(puvodni);
		}
		Assert.assertEquals("chyba opětovného načtení se nehlásí jako neošetřená", Collections.emptyList(), nezachycene);
		Assert.assertFalse("úpravy výletu se zase povolí", model.isPrepina());
		Assert.assertEquals("v programu zůstává původní výlet", Collections.singletonList("GC1"), model.vyletKody(EVylet.ANO));
		Assert.assertEquals(Collections.singletonList("GC9"), model.vyletKody(EVylet.NE));
		Assert.assertEquals(Collections.singletonList("GC1"), radky(ano));
		Assert.assertEquals(Collections.singletonList("GC9"), radky(ne));

		cteniSelze = false;
		ZamceneSoubory.odemkni();
		final Kes kes = new Kes();
		kes.setIdentifier("GC2");
		SwingUtilities.invokeAndWait(() -> model.add(EVylet.ANO, kes));
		model.nactiPoZapisech(null);
		Assert.assertEquals("úprava patří původnímu výletu", Arrays.asList("GC1", "GC2"), radky(ano));
		Assert.assertEquals(Collections.singletonList("GCS1"), radky(ulozeny(sumava, "lovim.ggt")));
		Assert.assertEquals(Collections.singletonList("GCS2"), radky(ulozeny(sumava, "tedne.ggt")));
	}
}
