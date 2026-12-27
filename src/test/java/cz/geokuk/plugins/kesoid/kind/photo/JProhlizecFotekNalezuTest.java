package cz.geokuk.plugins.kesoid.kind.photo;

import static com.google.common.truth.Truth.assertThat;
import static cz.geokuk.plugins.kesoid.kind.photo.FotkyUNalezuTest.naEdt;
import static cz.geokuk.plugins.kesoid.kind.photo.FotkyUNalezuTest.seznam;

import java.util.List;

import org.junit.Test;

/** Okénko fotek z nálezu: proužek všech fotek, šipky dokola, popis vybrané fotky. */
public class JProhlizecFotekNalezuTest {

	@Test
	public void sipkyDokola() throws Exception {
		naEdt(() -> {
			final JProhlizecFotekNalezu p = new JProhlizecFotekNalezu(new NahledyFotek());
			p.ukaz(seznam(3), 1);
			assertThat(p.nahledu()).isEqualTo(3);
			assertThat(p.popis()).isEqualTo("2 / 3: f1.jpg, 1. 6. 2026 10:01");
			p.posun(1);
			p.posun(1);
			assertThat(p.vybrana()).isEqualTo(0);
			p.posun(-1);
			assertThat(p.vybrana()).isEqualTo(2);
		});
	}

	@Test
	public void bezFotekNicNevybira() throws Exception {
		naEdt(() -> {
			final JProhlizecFotekNalezu p = new JProhlizecFotekNalezu(new NahledyFotek());
			p.ukaz(List.of(), 0);
			p.posun(1);
			assertThat(p.vybrana()).isEqualTo(0);
			assertThat(p.nahledu()).isEqualTo(0);
		});
	}

	@Test
	public void titulekOkna() {
		assertThat(OknoFotekNalezu.titulek("GC1 Keš", 4)).isEqualTo("Fotky z nálezu: GC1 Keš (4)");
	}
}
