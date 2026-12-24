package cz.geokuk.plugins.kesoid.importek;

import static com.google.common.truth.Truth.assertThat;

import java.io.File;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

import org.junit.Test;

import cz.geokuk.util.file.*;

/** Pořadí ve stromu zdrojů a práce, kterou stojí. */
public class InformaceOZdrojichPoradiTest {

	private static final Root KOREN = new Root(new File("koren"), new Root.Def(Integer.MAX_VALUE, null, null));

	/** Počítá čtení jména, podle kterého se řadí, a dotazy na disk. */
	private static final class PocitanySoubor extends File {
		private static final long serialVersionUID = 1L;
		private static final AtomicInteger JMENA = new AtomicInteger();
		private static final AtomicInteger DISK = new AtomicInteger();

		PocitanySoubor(final String cesta) {
			super(cesta);
		}

		@Override
		public String getName() {
			JMENA.incrementAndGet();
			return super.getName();
		}

		@Override
		public boolean isDirectory() {
			DISK.incrementAndGet();
			return super.isDirectory();
		}

		@Override
		public boolean isFile() {
			DISK.incrementAndGet();
			return super.isFile();
		}
	}

	@Test
	public void slozkyPredSouboryAPakPodleJmena() {
		final InformaceOZdrojich.Builder b = InformaceOZdrojich.builder();
		for (final String cesta : new String[] { "koren/b.gpx", "koren/Z/2.gpx", "koren/A.gpx", "koren/Z/1.gpx", "koren/c/x.gpx", "koren/c/y.gpx" }) {
			b.add(zdroj(new File(cesta)), true);
		}
		final InformaceOZdroji koren = b.done().getRoot().getChildren().get(0);
		assertThat(jmena(koren)).containsExactly("c", "Z", "A.gpx", "b.gpx").inOrder();
		assertThat(jmena(koren.getChildren().get(1))).containsExactly("1.gpx", "2.gpx").inOrder();
	}

	@Test
	public void velkaSlozkaSeRadiJednouABezDisku() {
		final int pocet = 1000;
		PocitanySoubor.JMENA.set(0);
		PocitanySoubor.DISK.set(0);
		final InformaceOZdrojich.Builder b = InformaceOZdrojich.builder();
		for (int i = 0; i < pocet; i++) {
			b.add(zdroj(new PocitanySoubor("koren/" + i * 7919 % pocet + ".jpg")), true);
		}
		b.done();
		assertThat(PocitanySoubor.JMENA.get()).isLessThan(pocet * 40);
		assertThat(PocitanySoubor.DISK.get()).isEqualTo(0);
	}

	private static KeFile zdroj(final File soubor) {
		return new KeFile(new FileAndTime(soubor, 0), KOREN);
	}

	private static List<String> jmena(final InformaceOZdroji slozka) {
		return slozka.getChildren().stream().map(i -> i.jmenoZdroje.getFile().getName()).collect(Collectors.toList());
	}
}
