package cz.geokuk.plugins.kesoid.importek;

import static com.google.common.truth.Truth.assertThat;
import static com.google.common.truth.Truth.assertWithMessage;

import org.junit.Test;

public class KodZnamkyGeogetuTest {

	@Test
	public void rozpoznaKodyZnamek() {
		for (final String kod : new String[] { "TA0001ac", "TA3535aa", "PA2000aa", "VT0123ab", "SK0001aa", "GE0001aa", "TALS12", "TALS045ab" }) {
			assertWithMessage(kod).that(KodZnamkyGeogetu.je(kod)).isTrue();
		}
	}

	@Test
	public void ostatniKodyNejsouZnamky() {
		for (final String kod : new String[] { null, "", "TA", "GC0001ac", "TA001ac", "TA0001AC", "TA0001a", "TA0001acd", "TAXXXXac", "GE12345", "SK0001", "PK0001ab",
				"WM0001ac" }) {
			assertWithMessage(String.valueOf(kod)).that(KodZnamkyGeogetu.je(kod)).isFalse();
		}
	}

	@Test
	public void cisloAPodobaCeskeZnamky() {
		assertThat(KodZnamkyGeogetu.cisloCeske("TA0001ac")).isEqualTo(1);
		assertThat(KodZnamkyGeogetu.podobaCeske("TA0001ac")).isEqualTo("ac");
		assertThat(KodZnamkyGeogetu.cisloCeske("TA3535aa")).isEqualTo(3535);
		// putovní, Labská stezka a jiné kódy nejsou české turistické známky
		assertThat(KodZnamkyGeogetu.cisloCeske("PA2000aa")).isEqualTo(0);
		assertThat(KodZnamkyGeogetu.cisloCeske("TALS12")).isEqualTo(0);
		assertThat(KodZnamkyGeogetu.podobaCeske("GC0001ac")).isNull();
	}
}
