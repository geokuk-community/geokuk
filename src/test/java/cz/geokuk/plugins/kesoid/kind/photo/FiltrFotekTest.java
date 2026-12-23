package cz.geokuk.plugins.kesoid.kind.photo;

import static com.google.common.truth.Truth.assertThat;

import java.time.LocalDate;
import java.util.*;

import org.junit.Test;

import cz.geokuk.plugins.kesoid.kind.kes.Kes;

/** Filtr fotek podle data pořízení a složek a strom složek, ze kterého se vybírá. */
public class FiltrFotekTest {

	private static final LocalDate PRVNI = LocalDate.of(2026, 6, 1);

	static Photo fotka(final String cesta, final String porizeno) {
		final Photo fotka = new Photo();
		fotka.setIdentifier(cesta);
		fotka.setPorizeno(porizeno);
		return fotka;
	}

	private static boolean projde(final LocalDate od, final LocalDate doDne, final String porizeno) {
		return new FiltrFotek(od, doDne, Set.of()).test(fotka("/f/a.jpg", porizeno));
	}

	@Test
	public void obaKrajniDnyPlati() {
		assertThat(projde(PRVNI, PRVNI, "2026:06:01 00:00:00")).isTrue();
		assertThat(projde(PRVNI, PRVNI, "2026:06:01 23:59:59")).isTrue();
		assertThat(projde(PRVNI, null, "2026:05:31 23:59:59")).isFalse();
		assertThat(projde(null, PRVNI, "2026:06:02 00:00:00")).isFalse();
		assertThat(projde(PRVNI, null, "2027:01:01 00:00:00")).isTrue();
	}

	@Test
	public void fotkaBezDataProjdeJenBezOmezeniData() {
		assertThat(projde(null, null, null)).isTrue();
		assertThat(projde(PRVNI, null, null)).isFalse();
		assertThat(projde(null, PRVNI, "0000:00:00 00:00:00")).isFalse();
	}

	@Test
	public void slozkaPlatiSPodslozkamiANeSPodobnymJmenem() {
		final FiltrFotek filtr = new FiltrFotek(null, null, Set.of("/f/leto", "/f/a.zip"));
		assertThat(filtr.test(fotka("/f/leto/a.jpg", null))).isTrue();
		assertThat(filtr.test(fotka("/f/leto/more/a.jpg", null))).isTrue();
		assertThat(filtr.test(fotka("/f/a.zip/den/a.jpg", null))).isTrue();
		assertThat(filtr.test(fotka("/f/leto2/a.jpg", null))).isFalse();
		assertThat(filtr.test(fotka("/f/a.jpg", null))).isFalse();
	}

	@Test
	public void ostatniKesoidyProjdou() {
		assertThat(new FiltrFotek(PRVNI, PRVNI, Set.of("/f")).test(new Kes())).isTrue();
	}

	@Test
	public void stromSpojiPrazdneSlozkyAPocitaIPodslozky() {
		final List<SlozkaVeStromu> strom = SlozkaVeStromu.strom(List.of(fotka("/d/foto/2026/leto/a.jpg", null), fotka("/d/foto/2026/leto/b.jpg", null),
				fotka("/d/foto/2026/zima/lyze/c.jpg", null), fotka("/d/foto/d.jpg", null)));
		assertThat(strom).hasSize(1);
		final SlozkaVeStromu foto = strom.get(0);
		assertThat(foto.toString()).isEqualTo("/d/foto (4)");
		assertThat(foto.cesta()).isEqualTo("/d/foto");
		final SlozkaVeStromu rok = foto.podslozky().get(0);
		assertThat(rok.toString()).isEqualTo("2026 (3)");
		assertThat(rok.podslozky().get(0).toString()).isEqualTo("leto (2)");
		assertThat(rok.podslozky().get(1).toString()).isEqualTo("zima/lyze (1)");
		assertThat(rok.podslozky().get(1).cesta()).isEqualTo("/d/foto/2026/zima/lyze");
	}

	@Test
	public void stromBezSpolecneSlozkyMaVicVrcholu() {
		final List<SlozkaVeStromu> strom = SlozkaVeStromu.strom(List.of(fotka("C:/foto/a.jpg", null), fotka("D:/karta/b.jpg", null)));
		assertThat(strom.toString()).isEqualTo("[C:/foto (1), D:/karta (1)]");
		assertThat(SlozkaVeStromu.strom(List.of())).isEmpty();
	}
}
