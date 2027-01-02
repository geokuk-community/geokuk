package cz.geokuk.plugins.kesoid.kind.photo;

import static com.google.common.truth.Truth.assertThat;
import static cz.geokuk.plugins.kesoid.kind.photo.FotkyUNalezuTest.naEdt;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;

import org.junit.Test;

import cz.geokuk.plugins.kesoid.kind.kes.EKesSize;
import cz.geokuk.plugins.kesoid.kind.kes.Kes;

/** Karta keše z osy: údaje keše, čas nálezu vůči nálezu okénka, počet fotek až po zjištění, tlačítka volají akce a kartu zavřou. */
public class JKartaKeseTest {

	private static final LocalDateTime NALEZ = LocalDateTime.of(2026, 6, 1, 10, 5);

	/** Zapisuje, co karta zavolala; počet fotek předá až na vyžádání. */
	private static final class Zaznam implements JKartaKese.Akce {
		final List<String> volano = new ArrayList<>();
		IntConsumer pocet;

		@Override
		public void fotky(final Kes kes) {
			volano.add("fotky " + kes.getIdentifier());
		}

		@Override
		public void naMape(final Kes kes) {
			volano.add("mapa " + kes.getIdentifier());
		}

		@Override
		public void listing(final Kes kes) {
			volano.add("listing " + kes.getIdentifier());
		}

		@Override
		public void pocetFotek(final Kes kes, final IntConsumer naEdt) {
			pocet = naEdt;
		}
	}

	private static Kes kes() {
		final Kes k = ZuzeniFotekTest.tradicni("GC2B7", NALEZ.toString());
		k.getMainWpt().setNazev("Mlýnský náhon");
		k.getMainWpt().setSym("Multi-cache");
		k.setSize(EKesSize.SMALL);
		return k;
	}

	@Test
	public void jinyNalez() throws Exception {
		naEdt(() -> {
			final Zaznam akce = new Zaznam();
			final int[] zavreno = { 0 };
			final JKartaKese k = new JKartaKese(kes(), NALEZ, new CasVuciNalezu(NALEZ.plusMinutes(25), null), akce, () -> zavreno[0]++);
			assertThat(k.text()).isEqualTo("Mlýnský náhon | GC2B7 · Multi-cache | 1 / 1 | malá | 1. 6. 2026 10:05 (−25 min od nálezu) | …");
			akce.pocet.accept(6);
			assertThat(k.text()).endsWith("| 6 fotek");
			assertThat(k.maFotky()).isTrue();
			k.tlacitkoFotky().doClick();
			k.tlacitkoNaMape().doClick();
			assertThat(akce.volano).containsExactly("fotky GC2B7", "mapa GC2B7").inOrder();
			assertThat(zavreno[0]).isEqualTo(2);
			// Bez adresy listingu je tlačítko Listing vypnuté.
			assertThat(k.tlacitkoListing().isEnabled()).isFalse();
		});
	}

	/** Karta nálezu, ke kterému je okénko otevřené: bez Fotky této keše a bez času vůči nálezu. */
	@Test
	public void vlastniNalez() throws Exception {
		naEdt(() -> {
			final JKartaKese k = new JKartaKese(kes(), NALEZ, null, new Zaznam(), () -> {});
			assertThat(k.maFotky()).isFalse();
			assertThat(k.text()).contains("| 1. 6. 2026 10:05 |");
		});
	}

	@Test
	public void velikosti() {
		for (final EKesSize s : EKesSize.values()) {
			assertThat(JKartaKese.velikost(s)).isNotEmpty();
		}
		assertThat(JKartaKese.velikost(EKesSize.REGULAR)).isEqualTo("normální");
		assertThat(JKartaKese.hodnoceni(cz.geokuk.plugins.kesoid.kind.kes.EKesDiffTerRating.TWO_HALF)).isEqualTo("2,5");
		assertThat(JKartaKese.hodnoceni(cz.geokuk.plugins.kesoid.kind.kes.EKesDiffTerRating.UNKNOWN)).isEqualTo("?");
	}
}
