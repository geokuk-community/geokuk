package cz.geokuk.plugins.kesoid.kind.photo;

import static com.google.common.truth.Truth.assertThat;
import static cz.geokuk.plugins.kesoid.kind.photo.FotkyUNalezuTest.naEdt;
import static cz.geokuk.plugins.kesoid.kind.photo.FotkyUNalezuTest.seznam;

import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.List;
import java.util.concurrent.*;
import java.util.function.BooleanSupplier;

import org.junit.*;
import org.junit.rules.TemporaryFolder;

/** Fotka v okénku fotek z nálezu ve velikosti okna: geometrie, čtení podle velikosti plátna, paměť. Bez displeje. */
public class VelkeFotkyTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	@Test
	public void fotkaSeVejdeCelaSPomeremStran() {
		assertThat(PlatnoFotky.obdelnik(4000, 3000, 800, 600, 1)).isEqualTo(new Rectangle(0, 0, 800, 600));
		assertThat(PlatnoFotky.obdelnik(3000, 4000, 800, 600, 1)).isEqualTo(new Rectangle(175, 0, 450, 600));
		assertThat(PlatnoFotky.obdelnik(4000, 1000, 800, 600, 1)).isEqualTo(new Rectangle(0, 200, 800, 200));
		// Malá fotka se nezvětšuje, při 200 % má jeden bod Swingu dva body obrázku.
		assertThat(PlatnoFotky.obdelnik(400, 300, 800, 600, 1)).isEqualTo(new Rectangle(200, 150, 400, 300));
		assertThat(PlatnoFotky.obdelnik(1000, 800, 800, 600, 0.5)).isEqualTo(new Rectangle(150, 100, 500, 400));
		// Zástupný náhled se roztáhne na plátno.
		assertThat(PlatnoFotky.obdelnik(240, 180, 800, 600, Double.MAX_VALUE)).isEqualTo(new Rectangle(0, 0, 800, 600));
	}

	@Test
	public void stranaPodlePlatnaPoKrocich() {
		assertThat(VelkeFotky.strana(100, 80, 1)).isEqualTo(512);
		assertThat(VelkeFotky.strana(800, 600, 1)).isEqualTo(1024);
		assertThat(VelkeFotky.strana(1024, 600, 1)).isEqualTo(1024);
		assertThat(VelkeFotky.strana(1900, 1000, 1.5)).isEqualTo(3072);
		assertThat(VelkeFotky.strana(5000, 3000, 2)).isEqualTo(4096);
	}

	/** Fotka se čte ve velikosti plátna; větší plátno ji přečte znovu, celá menší fotka se znovu nečte. */
	@Test
	public void cteSeVelikostPlatnaAMalaFotkaJenJednou() throws Exception {
		final File velka = tmp.newFile("velka.jpg");
		Files.write(velka.toPath(), ObrazkyProTesty.obrazek(3000, 2000, "jpg"));
		final File mala = tmp.newFile("mala.jpg");
		Files.write(mala.toPath(), ObrazkyProTesty.obrazek(600, 400, "jpg"));
		final List<Integer> cteni = new CopyOnWriteArrayList<>();
		final VelkeFotky velke = new VelkeFotky() {
			@Override
			ObrazekFotky.Nacteny nacti(final File soubor, final int orientace, final int strana) throws IOException {
				cteni.add(strana);
				return super.nacti(soubor, orientace, strana);
			}
		};
		assertThat(nactiPockej(velke, velka, 1024).getWidth()).isEqualTo(1024);
		assertThat(velke.najdi(velka.getPath(), 1, 1024, () -> {}).getWidth()).isEqualTo(1024);
		assertThat(velke.najdi(velka.getPath(), 1, 512, () -> {}).getWidth()).isEqualTo(1024);
		assertThat(velke.cteSe()).isFalse();
		assertThat(cteni).containsExactly(1024);

		assertThat(nactiPockej(velke, velka, 2048).getWidth()).isEqualTo(2048);
		assertThat(nactiPockej(velke, mala, 1024).getWidth()).isEqualTo(600);
		assertThat(velke.najdi(mala.getPath(), 1, 4096, () -> {}).getWidth()).isEqualTo(600);
		assertThat(velke.cteSe()).isFalse();
		assertThat(cteni).containsExactly(1024, 2048, 1024).inOrder();
	}

	/** Neexistující fotka se do dalšího otevření okénka nečte znovu. */
	@Test
	public void fotkaKteraNejdeSeNecteDokola() throws Exception {
		final List<Integer> cteni = new CopyOnWriteArrayList<>();
		final VelkeFotky velke = new VelkeFotky() {
			@Override
			ObrazekFotky.Nacteny nacti(final File soubor, final int orientace, final int strana) {
				cteni.add(strana);
				return null;
			}
		};
		assertThat(velke.najdi("/nic/x.heic", 1, 1024, () -> {})).isNull();
		pockej(() -> !cteni.isEmpty() && !velke.cteSe());
		assertThat(velke.najdi("/nic/x.heic", 1, 2048, () -> {})).isNull();
		assertThat(velke.cteSe()).isFalse();
		assertThat(cteni).containsExactly(1024);
		velke.zapomen();
		assertThat(velke.najdi("/nic/x.heic", 1, 2048, () -> {})).isNull();
		pockej(() -> cteni.size() == 2);
	}

	/** Prohlížeč chce fotku ve velikosti plátna a s větším oknem větší. */
	@Test
	public void prohlizecCteFotkuPodleVelikostiPlatna() throws Exception {
		final List<Integer> cteni = new CopyOnWriteArrayList<>();
		final VelkeFotky velke = new VelkeFotky() {
			@Override
			ObrazekFotky.Nacteny nacti(final File soubor, final int orientace, final int strana) {
				cteni.add(strana);
				return ObrazekFotky.Nacteny.z(new BufferedImage(strana, strana * 3 / 4, BufferedImage.TYPE_INT_RGB));
			}
		};
		final JProhlizecFotekNalezu[] p = new JProhlizecFotekNalezu[1];
		naEdt(() -> {
			p[0] = new JProhlizecFotekNalezu(new NahledyFotek(), velke);
			p[0].ukaz(seznam(3), 1);
			p[0].platno().setSize(900, 600);
		});
		pockej(() -> naEdtVrat(() -> p[0].platno().maVelkou()));
		assertThat(cteni).containsExactly(1024);
		naEdt(() -> p[0].platno().setSize(1600, 1000));
		pockej(() -> naEdtVrat(() -> p[0].platno().getObrazek().getWidth(null) == 2048));
		assertThat(cteni).containsExactly(1024, 2048).inOrder();
		naEdt(() -> p[0].posun(1));
		pockej(() -> naEdtVrat(() -> p[0].platno().maVelkou()));
		assertThat(cteni).containsExactly(1024, 2048, 2048).inOrder();
	}

	/** Fotka, která se dočte až po přelistování, nepřepíše na plátně právě vybranou. */
	@Test
	public void opozdenaFotkaNeprepiseVybranou() throws Exception {
		final List<String> cesty = seznam(3).stream().map(f -> new File(f.cesta()).getPath()).toList();
		final CountDownLatch prvni = new CountDownLatch(1);
		final CountDownLatch druha = new CountDownLatch(1);
		final List<String> zacate = new CopyOnWriteArrayList<>();
		final VelkeFotky velke = new VelkeFotky() {
			@Override
			ObrazekFotky.Nacteny nacti(final File soubor, final int orientace, final int strana) throws IOException {
				final int i = cesty.indexOf(soubor.getPath());
				zacate.add(soubor.getPath());
				try {
					(i == 0 ? prvni : druha).await(20, TimeUnit.SECONDS);
				} catch (final InterruptedException e) {
					throw new IOException(e);
				}
				return ObrazekFotky.Nacteny.z(new BufferedImage(700 + i, 500, BufferedImage.TYPE_INT_RGB));
			}
		};
		final JProhlizecFotekNalezu[] p = new JProhlizecFotekNalezu[1];
		naEdt(() -> {
			p[0] = new JProhlizecFotekNalezu(new NahledyFotek(), velke);
			p[0].ukaz(seznam(3), 0);
			p[0].platno().setSize(900, 600);
		});
		pockej(() -> zacate.contains(cesty.get(0)));
		naEdt(() -> p[0].posun(1));
		prvni.countDown();
		pockej(() -> zacate.contains(cesty.get(1)));
		// Obnova po dočtení první fotky je ve frontě Swingu před tímto voláním.
		naEdt(() -> {});
		assertThat(naEdtVrat(() -> !p[0].platno().maVelkou())).isTrue();
		druha.countDown();
		pockej(() -> naEdtVrat(() -> p[0].platno().maVelkou() && p[0].platno().getObrazek().getWidth(null) == 701));
	}

	/** V paměti zůstávají jen dvě naposledy použité fotky; třetí vytlačí tu, na kterou se nejdéle nesáhlo. */
	@Test
	public void vPametiDveNaposledyPouzite() throws Exception {
		final List<String> cteni = new CopyOnWriteArrayList<>();
		final VelkeFotky velke = new VelkeFotky() {
			@Override
			ObrazekFotky.Nacteny nacti(final File soubor, final int orientace, final int strana) {
				cteni.add(soubor.getName());
				return ObrazekFotky.Nacteny.z(new BufferedImage(strana, strana / 2, BufferedImage.TYPE_INT_RGB));
			}
		};
		for (final String f : List.of("a.jpg", "b.jpg")) {
			velke.najdi("/f/" + f, 1, 1024, () -> {});
			pockej(() -> cteni.contains(f) && !velke.cteSe());
		}
		assertThat(velke.najdi("/f/a.jpg", 1, 1024, () -> {})).isNotNull();
		velke.najdi("/f/c.jpg", 1, 1024, () -> {});
		pockej(() -> cteni.contains("c.jpg") && !velke.cteSe());
		assertThat(velke.najdi("/f/a.jpg", 1, 1024, () -> {})).isNotNull();
		assertThat(velke.najdi("/f/c.jpg", 1, 1024, () -> {})).isNotNull();
		assertThat(velke.najdi("/f/b.jpg", 1, 1024, () -> {})).isNull();
		pockej(() -> cteni.size() == 4 && !velke.cteSe());
		assertThat(cteni).containsExactly("a.jpg", "b.jpg", "c.jpg", "b.jpg").inOrder();
	}

	private static BufferedImage nactiPockej(final VelkeFotky velke, final File soubor, final int strana) throws Exception {
		final CompletableFuture<Void> hotovo = new CompletableFuture<>();
		BufferedImage o = velke.najdi(soubor.getPath(), 1, strana, () -> hotovo.complete(null));
		if (o == null || Math.max(o.getWidth(), o.getHeight()) < Math.min(strana, 3000)) {
			hotovo.get(20, TimeUnit.SECONDS);
			o = velke.najdi(soubor.getPath(), 1, strana, () -> {});
		}
		return o;
	}

	private static boolean naEdtVrat(final BooleanSupplier podminka) {
		final boolean[] v = new boolean[1];
		try {
			naEdt(() -> v[0] = podminka.getAsBoolean());
		} catch (final Exception e) {
			throw new AssertionError(e);
		}
		return v[0];
	}

	private static void pockej(final BooleanSupplier podminka) throws InterruptedException {
		final long konec = System.currentTimeMillis() + 20_000;
		while (!podminka.getAsBoolean()) {
			if (System.currentTimeMillis() > konec) {
				throw new AssertionError("nedočkal jsem se");
			}
			Thread.sleep(10);
		}
	}
}
