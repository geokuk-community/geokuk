package cz.geokuk.plugins.kesoid.kind.photo;

import static com.google.common.truth.Truth.assertThat;

import java.time.LocalDate;
import java.time.ZoneId;

import org.junit.Test;

import cz.geokuk.core.coordinates.Wgs;
import cz.geokuk.plugins.kesoid.EKesVztah;
import cz.geokuk.plugins.kesoid.Wpt;
import cz.geokuk.plugins.kesoid.kind.kes.Kes;

/** Okno kolem nálezu a vzdálenost podle typu keše. */
public class PravidloNalezuTest {

	private static final ZoneId PRAHA = ZoneId.of("Europe/Prague");
	private static final LocalDate NALEZ = LocalDate.of(2026, 6, 1);
	private static final LocalDate KONANI = LocalDate.of(2026, 5, 30);

	static Kes kes(final String sym, final EKesVztah vztah, final String nalez, final String zalozeni) {
		final Kes k = new Kes();
		k.setIdentifier("GC1");
		k.setVztahx(vztah);
		k.setFoundTime(nalez);
		k.setHidden(zalozeni);
		final Wpt w = new Wpt();
		w.setWgs(new Wgs(49.5, 16.25));
		w.setSym(sym);
		k.addWpt(w);
		return k;
	}

	@Test
	public void tradicniDenKolemNalezu() {
		assertThat(PravidloNalezu.pro(kes("Traditional Cache", EKesVztah.FOUND, "2026-06-01T19:00:00Z", "2010-01-01"), PRAHA))
				.isEqualTo(new PravidloNalezu(NALEZ, 1, 500, 0));
		assertThat(PravidloNalezu.pro(kes("Geocache Found", EKesVztah.FOUND, "20260601", "2010-01-01"), PRAHA)).isEqualTo(new PravidloNalezu(NALEZ, 1, 500, 0));
	}

	@Test
	public void mysteryAMultiDal() {
		assertThat(PravidloNalezu.pro(kes("Unknown Cache", EKesVztah.FOUND, "2026-06-01", null), PRAHA).metru()).isEqualTo(3000.0);
		assertThat(PravidloNalezu.pro(kes("Multi-cache", EKesVztah.FOUND, "2026-06-01", null), PRAHA).metru()).isEqualTo(3000.0);
		assertThat(PravidloNalezu.pro(kes("Wherigo Cache", EKesVztah.FOUND, "2026-06-01", null), PRAHA).metru()).isEqualTo(3000.0);
		assertThat(PravidloNalezu.pro(kes("Lab Cache", EKesVztah.FOUND, "2026-06-01", null), PRAHA).metru()).isEqualTo(3000.0);
		assertThat(PravidloNalezu.pro(kes("Labyrinth", EKesVztah.FOUND, "2026-06-01", null), PRAHA).metru()).isEqualTo(500.0);
	}

	@Test
	public void eventVDenKonani() {
		assertThat(PravidloNalezu.pro(kes("Event Cache", EKesVztah.FOUND, "2026-06-01", "2026-05-30"), PRAHA)).isEqualTo(new PravidloNalezu(KONANI, 0, 1000, 0));
		assertThat(PravidloNalezu.pro(kes("Cache In Trash Out Event", EKesVztah.FOUND, "2026-06-01", null), PRAHA)).isEqualTo(new PravidloNalezu(NALEZ, 0, 1000, 0));
	}

	@Test
	public void megaAGigaDvaDny() {
		assertThat(PravidloNalezu.pro(kes("Mega-Event Cache", EKesVztah.FOUND, "2026-06-01", "2026-05-30"), PRAHA)).isEqualTo(new PravidloNalezu(NALEZ, 2, 5000, 0));
		assertThat(PravidloNalezu.pro(kes("Giga-Event Cache", EKesVztah.FOUND, null, "2026-05-30"), PRAHA)).isEqualTo(new PravidloNalezu(KONANI, 2, 5000, 0));
	}

	@Test
	public void bezNalezuNic() {
		assertThat(PravidloNalezu.pro(kes("Traditional Cache", EKesVztah.NORMAL, "2026-06-01", null), PRAHA)).isNull();
		assertThat(PravidloNalezu.pro(kes("Traditional Cache", EKesVztah.FOUND, null, "2010-01-01"), PRAHA)).isNull();
		assertThat(PravidloNalezu.pro(kes("Traditional Cache", EKesVztah.FOUND, "nevím", null), PRAHA)).isNull();
	}
}
