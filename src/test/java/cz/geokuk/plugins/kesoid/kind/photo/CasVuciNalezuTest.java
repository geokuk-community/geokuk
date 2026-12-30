package cz.geokuk.plugins.kesoid.kind.photo;

import static com.google.common.truth.Truth.assertThat;

import java.time.LocalDate;
import java.time.LocalDateTime;

import org.junit.Test;

/** Popis, kdy byla fotka pořízena vůči nálezu. */
public class CasVuciNalezuTest {

	private static final CasVuciNalezu CAS = new CasVuciNalezu(LocalDateTime.of(2009, 9, 13, 12, 21), null);
	private static final CasVuciNalezu DEN = new CasVuciNalezu(null, LocalDate.of(2009, 9, 13));

	@Test
	public void sCasemNalezu() {
		assertThat(CAS.popis(LocalDateTime.of(2009, 9, 13, 11, 56))).isEqualTo("−25 min od nálezu");
		assertThat(CAS.popis(LocalDateTime.of(2009, 9, 13, 13, 31))).isEqualTo("+1 h 10 min od nálezu");
		assertThat(CAS.popis(LocalDateTime.of(2009, 9, 13, 14, 21))).isEqualTo("+2 h od nálezu");
		assertThat(CAS.popis(LocalDateTime.of(2009, 9, 13, 12, 21, 40))).isEqualTo("v čase nálezu");
		assertThat(CAS.popis(LocalDateTime.of(2009, 9, 14, 15, 30))).isEqualTo("+1 d 3 h od nálezu");
	}

	@Test
	public void bezCasuVeDnech() {
		assertThat(DEN.popis(LocalDateTime.of(2009, 9, 13, 23, 59))).isEqualTo("v den nálezu");
		assertThat(DEN.popis(LocalDateTime.of(2009, 9, 12, 8, 0))).isEqualTo("den před nálezem");
		assertThat(DEN.popis(LocalDateTime.of(2009, 9, 14, 1, 30))).isEqualTo("den po nálezu");
		assertThat(DEN.popis(LocalDateTime.of(2009, 9, 15, 10, 0))).isEqualTo("2 dny po nálezu");
		assertThat(DEN.popis(LocalDateTime.of(2009, 9, 8, 10, 0))).isEqualTo("5 dní před nálezem");
	}

	@Test
	public void fotkaBezCasuPorizeni() {
		assertThat(CAS.popis(null)).isEmpty();
		assertThat(DEN.popis(null)).isEmpty();
	}
}
