package cz.geokuk.plugins.kesoid.kind.kes;

import static com.google.common.truth.Truth.assertThat;

import org.junit.Test;

/** Karta keše ukáže u nálezu i čas, když ho zdroj keší zná. */
public class JKesDetailNalezTest {

	@Test
	public void casZGeogetu() {
		assertThat(JKesDetail.nalezeno("2009-09-13T12:21")).isEqualTo("13.09.2009 12:21");
		assertThat(JKesDetail.nalezeno("2009-09-13T08:05")).isEqualTo("13.09.2009 8:05");
	}

	@Test
	public void casZGsakuSeSekundami() {
		assertThat(JKesDetail.nalezeno("2009-09-13 23:59:30")).isEqualTo("13.09.2009 23:59");
	}

	/** Bez času, s půlnocí nebo s časem v jiném pásmu (gc.com) zůstane jen datum, stejně jako u hledání fotek z nálezu. */
	@Test
	public void bezCasuJenDatum() {
		assertThat(JKesDetail.nalezeno("20090913")).isEqualTo("13.09.2009");
		assertThat(JKesDetail.nalezeno("2009-09-13")).isEqualTo("13.09.2009");
		assertThat(JKesDetail.nalezeno("2009-09-13T00:00")).isEqualTo("13.09.2009");
		assertThat(JKesDetail.nalezeno("2009-09-13T19:00:00Z")).isEqualTo("13.09.2009");
		assertThat(JKesDetail.nalezeno(null)).isNull();
	}
}
