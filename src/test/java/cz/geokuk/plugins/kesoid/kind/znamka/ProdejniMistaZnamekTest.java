package cz.geokuk.plugins.kesoid.kind.znamka;

import static com.google.common.truth.Truth.assertThat;

import java.io.File;
import java.util.List;
import java.util.stream.Collectors;

import org.junit.Test;

import cz.geokuk.core.coordinates.Wgs;
import cz.geokuk.plugins.kesoid.importek.ZnamkaZFeedu;
import cz.geokuk.plugins.kesoid.importek.ZnamkaZFeedu.MistoZFeedu;
import cz.geokuk.plugins.kesoid.sestaveni.BodZdroje;
import cz.geokuk.plugins.kesoid.sestaveni.Vyska;
import cz.geokuk.plugins.kesoid.sestaveni.Zdroj;

public class ProdejniMistaZnamekTest {

	private static final Zdroj ZDROJ = new Zdroj(new File("feed"));
	private static final Wgs POLOHA = new Wgs(50.0, 15.0);

	private static ZnamkaZFeedu zf(final long id, final MistoZFeedu... mista) {
		final BodZdroje bod = new BodZdroje("TZ" + id, false, POLOHA, "Známka " + id, Vyska.NEUVEDENA, null, ZDROJ);
		return new ZnamkaZFeedu(bod, id, "CZ", "Czech Republic", (int) id, null, null, null, null, null, null, List.of(mista));
	}

	private static Znamka znamka(final long id) {
		final Znamka z = new Znamka();
		z.setIdentifier("TZ" + id);
		z.setId(id);
		z.setCislo((int) id);
		return z;
	}

	private static MistoZFeedu misto(final long id, final Wgs wgs) {
		return new MistoZFeedu(id, false, "Místo " + id, wgs, "https://example.test/" + id);
	}

	private static List<Long> idZnamek(final ProdejniMistaZnamek.SebraneMisto m) {
		return m.znamky().stream().map(Znamka::getId).collect(Collectors.toList());
	}

	@Test
	public void mistoUDvouZnamekJeJednoSeDvemaZnamkami() {
		final ProdejniMistaZnamek p = new ProdejniMistaZnamek();
		p.pridej(zf(5, misto(1, POLOHA)), znamka(5));
		p.pridej(zf(2, misto(1, POLOHA)), znamka(2));
		final List<ProdejniMistaZnamek.SebraneMisto> mista = p.mista();
		assertThat(mista).hasSize(1);
		assertThat(idZnamek(mista.get(0))).containsExactly(2L, 5L).inOrder();
	}

	/** Feed dává 0/0 místo chybějících souřadnic; KesBag by takový waypoint zahodil, místo proto na mapu nejde. */
	@Test
	public void souradnice00JsouBezSouradnic() {
		assertThat(ProdejniMistaZnamek.maSouradnice(new Wgs(0, 0))).isFalse();
		assertThat(ProdejniMistaZnamek.maSouradnice(new Wgs(0, 15))).isTrue();
		assertThat(ProdejniMistaZnamek.maSouradnice(null)).isFalse();
		// Shodně s Wpt.hasEmptyCoords, podle kterého KesBag waypoint zahodí.
		for (final Wgs wgs : List.of(new Wgs(0, 0), new Wgs(0, 15), POLOHA)) {
			final cz.geokuk.plugins.kesoid.Wpt w = new cz.geokuk.plugins.kesoid.Wpt();
			w.setWgs(wgs);
			assertThat(ProdejniMistaZnamek.maSouradnice(wgs)).isEqualTo(!w.hasEmptyCoords());
		}
		final ProdejniMistaZnamek p = new ProdejniMistaZnamek();
		p.pridej(zf(1, misto(7, new Wgs(0, 0))), znamka(1));
		assertThat(p.mista()).isEmpty();
		assertThat(p.bezSouradnic()).isEqualTo(1);
		// Souřadnice z jiného výskytu stačí.
		p.pridej(zf(2, misto(7, POLOHA)), znamka(2));
		assertThat(p.mista()).hasSize(1);
		assertThat(p.mista().get(0).wgs()).isEqualTo(POLOHA);
	}

	@Test
	public void systemoveMistoSeVynecha() {
		final ProdejniMistaZnamek p = new ProdejniMistaZnamek();
		p.pridej(zf(1, new MistoZFeedu(9, true, "Prodej dočasně pozastaven", POLOHA, null)), znamka(1));
		assertThat(p.mista()).isEmpty();
		assertThat(p.systemovych()).isEqualTo(1);
	}

	@Test
	public void mistoBezSouradnicSeVynecha() {
		final ProdejniMistaZnamek p = new ProdejniMistaZnamek();
		p.pridej(zf(1, misto(1, null)), znamka(1));
		assertThat(p.mista()).isEmpty();
		assertThat(p.bezSouradnic()).isEqualTo(1);
	}

	@Test
	public void souradniceMimoRozsahSeVynechaji() {
		final ProdejniMistaZnamek p = new ProdejniMistaZnamek();
		p.pridej(zf(1, misto(1, new Wgs(88.0, 15.0))), znamka(1));
		assertThat(p.mista()).isEmpty();
	}

	@Test
	public void mistoBezIdSeVynecha() {
		final ProdejniMistaZnamek p = new ProdejniMistaZnamek();
		p.pridej(zf(1, misto(0, POLOHA), misto(0, POLOHA)), znamka(1));
		assertThat(p.mista()).isEmpty();
		assertThat(p.bezId()).isEqualTo(2);
	}

	@Test
	public void mistoBezNazvuMaPrazdnyNazev() {
		final ProdejniMistaZnamek p = new ProdejniMistaZnamek();
		p.pridej(zf(1, new MistoZFeedu(4, false, null, POLOHA, null)), znamka(1));
		assertThat(p.mista().get(0).nazev()).isEqualTo("");
	}

	@Test
	public void udajeZPrvnihoVyskytuSeSouradnicemi() {
		final ProdejniMistaZnamek p = new ProdejniMistaZnamek();
		p.pridej(zf(1, new MistoZFeedu(4, false, "Bez polohy", null, "https://example.test/stary")), znamka(1));
		final Wgs jinde = new Wgs(49.5, 16.0);
		p.pridej(zf(2, new MistoZFeedu(4, false, "S polohou", jinde, "https://example.test/novy")), znamka(2));
		p.pridej(zf(3, new MistoZFeedu(4, false, "Další", POLOHA, "https://example.test/dalsi")), znamka(3));
		final ProdejniMistaZnamek.SebraneMisto m = p.mista().get(0);
		assertThat(m.nazev()).isEqualTo("S polohou");
		assertThat(m.wgs()).isEqualTo(jinde);
		assertThat(m.web()).isEqualTo("https://example.test/novy");
		assertThat(idZnamek(m)).containsExactly(1L, 2L, 3L).inOrder();
	}

	@Test
	public void stejneMistoUJedneZnamkyJenJednou() {
		final ProdejniMistaZnamek p = new ProdejniMistaZnamek();
		p.pridej(zf(1, misto(1, POLOHA), misto(1, POLOHA)), znamka(1));
		assertThat(idZnamek(p.mista().get(0))).containsExactly(1L);
	}

	@Test
	public void poradiMistPodlePrvnihoVyskytu() {
		final ProdejniMistaZnamek p = new ProdejniMistaZnamek();
		p.pridej(zf(1, misto(7, POLOHA), misto(3, POLOHA)), znamka(1));
		p.pridej(zf(2, misto(5, POLOHA), misto(7, POLOHA)), znamka(2));
		assertThat(p.mista().stream().map(ProdejniMistaZnamek.SebraneMisto::id).collect(Collectors.toList())).containsExactly(7L, 3L, 5L).inOrder();
	}

	@Test
	public void zdrojMistaJeZdrojZnamky() {
		final ProdejniMistaZnamek p = new ProdejniMistaZnamek();
		p.pridej(zf(1, misto(1, POLOHA)), znamka(1));
		assertThat(p.mista().get(0).zdroj()).isSameAs(ZDROJ);
	}
}
