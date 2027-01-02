package cz.geokuk.plugins.kesoid.kind.photo;

import static com.google.common.truth.Truth.assertThat;

import java.awt.Dimension;
import java.awt.event.MouseEvent;
import java.io.File;
import java.nio.file.Files;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

import javax.swing.*;

import org.junit.*;
import org.junit.rules.TemporaryFolder;
import org.mockito.Mockito;

import cz.geokuk.core.coord.Coord;
import cz.geokuk.core.coordinates.Wgs;
import cz.geokuk.plugins.kesoid.*;
import cz.geokuk.plugins.kesoid.genetika.Genom;
import cz.geokuk.plugins.kesoid.importek.Fotka;
import cz.geokuk.plugins.kesoid.mvc.KeskyVyfiltrovanyEvent;
import cz.geokuk.plugins.kesoid.sestaveni.*;

/** Náhled fotky se načte mimo vlákno Swingu a doplní se do bubliny na mapě i do detailu. */
public class NahledyFotekTest {

	private static final Wgs WGS = new Wgs(50.0755, 14.4378);

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private final NahledyFotek nahledy = new NahledyFotek();

	private Photo fotka(final String jmeno) throws Exception {
		final File soubor = tmp.newFile(jmeno);
		Files.write(soubor.toPath(), ObrazkyProTesty.obrazek(480, 320, "png"));
		final Photo fotka = new Photo();
		fotka.setIdentifier(soubor.getPath());
		fotka.setPorizeno("2026:06:01 10:20:30");
		final Wpt wpt = new Wpt();
		wpt.setName(jmeno);
		wpt.setNazev(jmeno);
		wpt.setWgs(WGS);
		fotka.addWpt(wpt);
		return fotka;
	}

	@Test
	public void nacteSeJednouAOznamiVeVlakneSwingu() throws Exception {
		final Photo fotka = fotka("a.png");
		final CompletableFuture<Boolean> vEdt = new CompletableFuture<>();
		final AtomicInteger pocet = new AtomicInteger();
		final Runnable poNacteni = () -> {
			pocet.incrementAndGet();
			vEdt.complete(SwingUtilities.isEventDispatchThread());
		};
		synchronized (nahledy) {
			assertThat(nahledy.najdi(fotka, poNacteni)).isNull();
			assertThat(nahledy.najdi(fotka, poNacteni)).isNull();
		}
		assertThat(vEdt.get(20, TimeUnit.SECONDS)).isTrue();
		SwingUtilities.invokeAndWait(() -> {});
		assertThat(pocet.get()).isEqualTo(1);
		final Icon nahled = nahledy.najdi(fotka, poNacteni);
		assertThat(nahled.getIconWidth()).isEqualTo(240);

		// Druhé hledání bere obrázek z paměti, i když soubor už není.
		Files.delete(new File(fotka.getIdentifier()).toPath());
		assertThat(nahledy.najdi(fotka, poNacteni)).isSameAs(nahled);
		nahledy.zapomen();
		assertThat(nahledy.najdi(fotka, poNacteni)).isNull();
	}

	/** Fotka na odpojeném disku dostane náhled i bez nového načtení keší. */
	@Test
	public void nedostupnaFotkaSeZaChviliZkusiZnovu() throws Exception {
		zkusiSeZnovu(false);
	}

	/** Rozepsanou nebo zamčenou fotku zatím nejde přečíst. */
	@Test
	public void neprectenaFotkaSeZaChviliZkusiZnovu() throws Exception {
		zkusiSeZnovu(true);
	}

	private void zkusiSeZnovu(final boolean slozkaMistoSouboru) throws Exception {
		final Photo fotka = fotka("a.png");
		final Photo dalsi = fotka("b.png");
		final java.nio.file.Path soubor = new File(fotka.getIdentifier()).toPath();
		final byte[] obsah = Files.readAllBytes(soubor);
		Files.delete(soubor);
		if (slozkaMistoSouboru) {
			Files.createDirectory(soubor);
		}
		final AtomicLong ted = new AtomicLong(1_000);
		nahledy.hodiny = ted::get;
		// Naposledy žádaná fotka se čte první: až bude náhled druhé, má první platnost spočítanou podle času před posunem.
		synchronized (nahledy) {
			assertThat(nahledy.najdi(dalsi, () -> {})).isNull();
			assertThat(nahledy.najdi(fotka, () -> {})).isNull();
		}
		cekej(() -> nahledy.najdi(dalsi, () -> {}) != null);

		Files.deleteIfExists(soubor);
		Files.write(soubor, obsah);
		ted.addAndGet(NahledyFotek.ZNOVU_ZA_MS - 1);
		final CompletableFuture<Void> nacteno = new CompletableFuture<>();
		assertThat(nahledy.najdi(fotka, () -> nacteno.complete(null))).isNull();
		final Photo treti = fotka("c.png");
		cekej(() -> nahledy.najdi(treti, () -> {}) != null);
		assertThat(nacteno.isDone()).isFalse();

		ted.incrementAndGet();
		assertThat(nahledy.najdi(fotka, () -> nacteno.complete(null))).isNull();
		nacteno.get(20, TimeUnit.SECONDS);
		assertThat(nahledy.najdi(fotka, () -> {})).isNotNull();
	}

	/** Při rychlém přejíždění myší přijde na řadu nejdřív naposledy žádaná fotka. */
	@Test
	public void posledniZadanaJePrvni() throws Exception {
		final Photo[] fotky = { fotka("a.png"), fotka("b.png"), fotka("c.png") };
		final BlockingQueue<String> poradi = new LinkedBlockingQueue<>();
		synchronized (nahledy) {
			for (final Photo f : fotky) {
				nahledy.najdi(f, () -> poradi.add(f.getFirstWpt().getName()));
			}
		}
		assertThat(poradi.poll(20, TimeUnit.SECONDS)).isEqualTo("c.png");
		assertThat(poradi.poll(20, TimeUnit.SECONDS)).isEqualTo("b.png");
		assertThat(poradi.poll(20, TimeUnit.SECONDS)).isEqualTo("a.png");
	}

	@Test
	public void detailUkazeNahledACas() throws Exception {
		final Photo fotka = fotka("a.png");
		final JPhotoDetail[] detail = new JPhotoDetail[1];
		SwingUtilities.invokeAndWait(() -> {
			detail[0] = new JPhotoDetail(nahledy, f -> {});
			detail[0].napln(fotka.getFirstWpt());
			assertThat(detail[0].popisek().getText()).isEqualTo("1. 6. 2026 10:20");
		});
		cekej(() -> detail[0].popisek().getIcon() != null);
	}

	@Test
	public void detailUvedeRaw() throws Exception {
		final Photo fotka = fotka("a.png");
		fotka.pridejRaw("a.nef");
		fotka.pridejRaw("a.dng");
		SwingUtilities.invokeAndWait(() -> {
			final JPhotoDetail detail = new JPhotoDetail(nahledy, f -> {});
			detail.napln(fotka.getFirstWpt());
			assertThat(detail.popisek().getText()).isEqualTo("1. 6. 2026 10:20 · RAW: a.nef, a.dng");
			fotka.setPorizeno(null);
			detail.napln(fotka.getFirstWpt());
			assertThat(detail.popisek().getText()).isEqualTo("RAW: a.nef, a.dng");
		});
	}

	@Test
	public void bublinaNaMapeDostaneNahled() throws Exception {
		final Wpt wpt = fotka("a.png").getFirstWpt();
		wpt.setKesoidPlugin(new PhotoPlugin());
		final KesBag bag = new KesBag(new Genom());
		bag.add(wpt);
		bag.done();
		final JKesoidySlide[] slide = new JKesoidySlide[1];
		SwingUtilities.invokeAndWait(() -> {
			slide[0] = new JKesoidySlide(true);
			slide[0].setSize(800, 600);
			slide[0].setSoord(new Coord(12, WGS.toMou(), new Dimension(800, 600), 0));
			slide[0].onEvent(new KeskyVyfiltrovanyEvent(bag, bag));
			slide[0].mouseMoved(new MouseEvent(slide[0], MouseEvent.MOUSE_MOVED, 0, 0, 400, 300, 0, false), null);
			assertThat(bublina(slide[0]).isVisible()).isTrue();
			assertThat(bublina(slide[0]).getText()).isEqualTo("<html><b>a.png</b><br>1. 6. 2026 10:20");
		});
		cekej(() -> bublina(slide[0]).getIcon() != null);
		SwingUtilities.invokeAndWait(() -> {
			final JLabel bublina = bublina(slide[0]);
			assertThat(bublina.getHeight()).isAtLeast(160);
			assertThat(bublina.getY() + bublina.getHeight()).isEqualTo(300);

			// U horního a pravého okraje se bublina s obrázkem vejde do mapy.
			slide[0].setSize(420, 300);
			slide[0].setSoord(new Coord(12, WGS.toMou(), new Dimension(420, 300), 0));
			slide[0].mouseMoved(new MouseEvent(slide[0], MouseEvent.MOUSE_MOVED, 0, 0, 210, 150, 0, false), null);
			assertThat(bublina.getY()).isGreaterThan(150);
			assertThat(bublina.getX() + bublina.getWidth()).isAtMost(420);
		});
	}

	/** Čas a otočení z EXIF dojdou z načtené fotky až ke kešoidu. */
	@Test
	public void casAOtoceniZNacteneFotky() {
		final Photo[] fotka = new Photo[1];
		final KesoidyBuilder builder = Mockito.mock(KesoidyBuilder.class, Mockito.RETURNS_DEEP_STUBS);
		Mockito.when(builder.kesoid(Mockito.any(), Mockito.any(), Mockito.any())).thenAnswer(volani -> {
			fotka[0] = volani.getArgument(0);
			fotka[0].addWpt(new Wpt());
			return Mockito.mock(KesoidyBuilder.class.getMethod("kesoid", Kesoid.class, Kepodr.class, BodZdroje.class).getReturnType(), Mockito.RETURNS_SELF);
		});
		new PhotoGpxWptProcak(builder).process(new Fotka(new BodZdroje("/x/a.jpg", false, WGS, null, null, null, null), "/x/a.jpg", "2026:06:01 10:20:30", 6));
		assertThat(fotka[0].casPorizeni()).isEqualTo("1. 6. 2026 10:20");
		assertThat(fotka[0].getOrientace()).isEqualTo(6);
	}

	@Test
	public void neplatnyCasSeNeukaze() throws Exception {
		final Photo fotka = fotka("a.png");
		fotka.setPorizeno("0000:00:00 00:00:00");
		assertThat(fotka.casPorizeni()).isNull();
		fotka.setPorizeno(null);
		assertThat(fotka.casPorizeni()).isNull();
	}

	private static JLabel bublina(final JKesoidySlide slide) {
		return (JLabel) slide.getComponent(0);
	}

	private static void cekej(final BooleanSupplierVEdt podminka) throws Exception {
		final long konec = System.nanoTime() + TimeUnit.SECONDS.toNanos(20);
		final boolean[] plati = new boolean[1];
		while (!plati[0]) {
			assertThat(System.nanoTime()).isLessThan(konec);
			SwingUtilities.invokeAndWait(() -> plati[0] = podminka.plati());
			Thread.sleep(10);
		}
	}

	private interface BooleanSupplierVEdt {
		boolean plati();
	}
}
