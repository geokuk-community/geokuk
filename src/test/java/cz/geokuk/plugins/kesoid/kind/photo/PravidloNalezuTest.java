package cz.geokuk.plugins.kesoid.kind.photo;

import static com.google.common.truth.Truth.assertThat;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;

import org.junit.Test;

import cz.geokuk.core.coordinates.Wgs;
import cz.geokuk.plugins.kesoid.EKesVztah;
import cz.geokuk.plugins.kesoid.Wpt;
import cz.geokuk.plugins.kesoid.importek.KatalogFotek.CasoveOkno;
import cz.geokuk.plugins.kesoid.kind.kes.Kes;

/** Okno kolem nálezu (kolem času nálezu, bez něj dny podle typu keše) a vzdálenost podle typu keše. */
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
		k.setSize(cz.geokuk.plugins.kesoid.kind.kes.EKesSize.REGULAR);
		k.setDifficulty(cz.geokuk.plugins.kesoid.kind.kes.EKesDiffTerRating.ONE);
		k.setTerrain(cz.geokuk.plugins.kesoid.kind.kes.EKesDiffTerRating.ONE);
		final Wpt w = new Wpt();
		w.setWgs(new Wgs(49.5, 16.25));
		w.setSym(sym);
		k.addWpt(w);
		return k;
	}

	private static final NastaveniFotekKNalezu PODLE_CASU = NastaveniFotekKNalezu.VYCHOZI;
	private static final NastaveniFotekKNalezu JEN_DEN = new NastaveniFotekKNalezu(false, 2);

	private static PravidloNalezu pro(final Kes kes) {
		return PravidloNalezu.pro(kes, PRAHA, PODLE_CASU);
	}

	private static PravidloNalezu dny(final LocalDate den, final int dni, final double metru) {
		return new PravidloNalezu(CasoveOkno.kolemDne(den, dni), metru, CasoveOkno.kolemDne(den, 0));
	}

	@Test
	public void tradicniDenKolemNalezu() {
		assertThat(pro(kes("Traditional Cache", EKesVztah.FOUND, "2026-06-01T19:00:00Z", "2010-01-01"))).isEqualTo(dny(NALEZ, 1, 500));
		assertThat(pro(kes("Geocache Found", EKesVztah.FOUND, "20260601", "2010-01-01"))).isEqualTo(dny(NALEZ, 1, 500));
	}

	/** Vlastní keš se zapsaným nálezem (adoptovaná po nálezu) má fotky z nálezu; vlastní bez nálezu ne. */
	@Test
	public void vlastniSNalezem() {
		assertThat(pro(kes("Traditional Cache", EKesVztah.OWN, "2026-06-01T19:00:00Z", "2010-01-01"))).isEqualTo(dny(NALEZ, 1, 500));
		assertThat(pro(kes("Traditional Cache", EKesVztah.OWN, null, "2010-01-01"))).isNull();
	}

	@Test
	public void mysteryAMultiDal() {
		assertThat(pro(kes("Unknown Cache", EKesVztah.FOUND, "2026-06-01", null)).metru()).isEqualTo(3000.0);
		assertThat(pro(kes("Multi-cache", EKesVztah.FOUND, "2026-06-01", null)).metru()).isEqualTo(3000.0);
		assertThat(pro(kes("Wherigo Cache", EKesVztah.FOUND, "2026-06-01", null)).metru()).isEqualTo(3000.0);
		assertThat(pro(kes("Lab Cache", EKesVztah.FOUND, "2026-06-01", null)).metru()).isEqualTo(3000.0);
		assertThat(pro(kes("Labyrinth", EKesVztah.FOUND, "2026-06-01", null)).metru()).isEqualTo(500.0);
	}

	@Test
	public void eventVDenKonani() {
		assertThat(pro(kes("Event Cache", EKesVztah.FOUND, "2026-06-01", "2026-05-30"))).isEqualTo(dny(KONANI, 0, 1000));
		assertThat(pro(kes("Cache In Trash Out Event", EKesVztah.FOUND, "2026-06-01", null))).isEqualTo(dny(NALEZ, 0, 1000));
	}

	@Test
	public void megaAGigaDvaDny() {
		assertThat(pro(kes("Mega-Event Cache", EKesVztah.FOUND, "2026-06-01", "2026-05-30"))).isEqualTo(dny(NALEZ, 2, 5000));
		assertThat(pro(kes("Giga-Event Cache", EKesVztah.FOUND, null, "2026-05-30"))).isEqualTo(dny(KONANI, 2, 5000));
	}

	@Test
	public void bezNalezuNic() {
		assertThat(pro(kes("Traditional Cache", EKesVztah.NORMAL, "2026-06-01", null))).isNull();
		assertThat(pro(kes("Traditional Cache", EKesVztah.FOUND, null, "2010-01-01"))).isNull();
		assertThat(pro(kes("Traditional Cache", EKesVztah.FOUND, "nevím", null))).isNull();
	}

	/** Se známým časem nálezu fotky s polohou i bez ní jen kolem něj, vzdálenost podle typu. */
	@Test
	public void casNalezuOmeziOkno() {
		final CasoveOkno dveHodiny = CasoveOkno.kolemCasu(LocalDateTime.of(2026, 6, 1, 18, 45), Duration.ofHours(2));
		assertThat(pro(kes("Traditional Cache", EKesVztah.FOUND, "2026-06-01T18:45", null))).isEqualTo(new PravidloNalezu(dveHodiny, 500, dveHodiny));
		assertThat(pro(kes("Event Cache", EKesVztah.FOUND, "2026-06-01T18:45", "2026-05-30"))).isEqualTo(new PravidloNalezu(dveHodiny, 1000, dveHodiny));
		final CasoveOkno osm = CasoveOkno.kolemCasu(LocalDateTime.of(2026, 6, 1, 18, 45), Duration.ofHours(8));
		assertThat(PravidloNalezu.pro(kes("Multi-cache", EKesVztah.FOUND, "2026-06-01T18:45", null), PRAHA, new NastaveniFotekKNalezu(true, 8)))
				.isEqualTo(new PravidloNalezu(osm, 3000, osm));
	}

	/** Okno kolem času pozdě večer sahá přes půlnoc do dalšího dne. */
	@Test
	public void casNalezuPresPulnoc() {
		final PravidloNalezu p = pro(kes("Traditional Cache", EKesVztah.FOUND, "2026-06-01T23:30", null));
		assertThat(p.okno().od()).isEqualTo(LocalDateTime.of(2026, 6, 1, 21, 30));
		assertThat(p.okno().doCasu()).isEqualTo(LocalDateTime.of(2026, 6, 2, 1, 30, 1));
	}

	/** Bez času, se zástupným časem nebo s volbou „jen den nálezu“ celý den. */
	@Test
	public void bezCasuCelyDen() {
		assertThat(pro(kes("Traditional Cache", EKesVztah.FOUND, "2026-06-01T00:00:00.000", null))).isEqualTo(dny(NALEZ, 1, 500));
		assertThat(pro(kes("Traditional Cache", EKesVztah.FOUND, "2026-06-01T18:45:00Z", null))).isEqualTo(dny(NALEZ, 1, 500));
		assertThat(PravidloNalezu.pro(kes("Traditional Cache", EKesVztah.FOUND, "2026-06-01T18:45", null), PRAHA, JEN_DEN)).isEqualTo(dny(NALEZ, 1, 500));
	}

	/** Okénko popisuje čas fotky vůči času nálezu, bez něj vůči dni, u eventu vůči dni konání. */
	@Test
	public void stredProPopisFotek() {
		final Kes sCasem = kes("Traditional Cache", EKesVztah.FOUND, "2026-06-01T12:21", "2010-01-01");
		assertThat(PravidloNalezu.stred(sCasem, PRAHA, PODLE_CASU)).isEqualTo(new CasVuciNalezu(java.time.LocalDateTime.of(2026, 6, 1, 12, 21), null));
		assertThat(PravidloNalezu.stred(sCasem, PRAHA, JEN_DEN)).isEqualTo(new CasVuciNalezu(null, NALEZ));
		assertThat(PravidloNalezu.stred(kes("Traditional Cache", EKesVztah.FOUND, "20260601", "2010-01-01"), PRAHA, PODLE_CASU)).isEqualTo(new CasVuciNalezu(null, NALEZ));
		assertThat(PravidloNalezu.stred(kes("Event Cache", EKesVztah.FOUND, "20260601", "2026-05-30"), PRAHA, PODLE_CASU)).isEqualTo(new CasVuciNalezu(null, KONANI));
		assertThat(PravidloNalezu.stred(kes("Traditional Cache", EKesVztah.NORMAL, "20260601", "2010-01-01"), PRAHA, PODLE_CASU)).isNull();
	}
}
