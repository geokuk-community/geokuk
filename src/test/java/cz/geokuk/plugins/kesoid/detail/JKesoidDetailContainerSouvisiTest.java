package cz.geokuk.plugins.kesoid.detail;

import static com.google.common.truth.Truth.assertThat;
import static cz.geokuk.plugins.kesoid.detail.JSouvisiTest.naEdt;

import java.util.List;

import org.junit.Test;

import cz.geokuk.plugins.kesoid.KesBag;
import cz.geokuk.plugins.kesoid.SouvislostiProTesty;
import cz.geokuk.plugins.kesoid.kind.znamka.ProdejniMisto;
import cz.geokuk.plugins.kesoid.kind.znamka.Znamka;
import cz.geokuk.plugins.kesoid.mvc.KeskyVyfiltrovanyEvent;

/** Oddíl Souvisí v kontejneru detailu: souvislosti a viditelnost z události filtru, nástupce starého objektu po přenačtení. */
public class JKesoidDetailContainerSouvisiTest {

	private final SouvislostiProTesty t = new SouvislostiProTesty();

	@Test
	public void souvislostiAViditelnostZUdalostiFiltru() throws Exception {
		final Znamka z1 = SouvislostiProTesty.znamka("TZ301", "Rozhledna", 0, 50, 15);
		final Znamka z2 = SouvislostiProTesty.znamka("TZ302", "Hrad", 0, 50.1, 15.1);
		final ProdejniMisto m = SouvislostiProTesty.misto("TZP31", "Chata", 50.2, 15.2);
		final KesBag vsechny = t.bag(List.of(z1, z2, m), List.of(SouvislostiProTesty.prodej(m, z1), SouvislostiProTesty.prodej(m, z2)));
		naEdt(() -> {
			final JKesoidDetailContainer detail = new JKesoidDetailContainer();
			detail.ukazSouvisi(m.getMainWpt());
			assertThat(detail.oddilSouvisi().isVisible()).isFalse();

			detail.onEvent(new KeskyVyfiltrovanyEvent(t.filtrovany(List.of(z1, m)), vsechny));
			final JSouvisi o = detail.oddilSouvisi();
			assertThat(o.isVisible()).isTrue();
			// Řazení podle názvu: Hrad, Rozhledna.
			assertThat(o.seznamy().get(0).getModel().getElementAt(0).kesoid()).isSameAs(z2);
			assertThat(o.seznamy().get(0).getModel().getElementAt(0).viditelny()).isFalse();
			assertThat(o.seznamy().get(0).getModel().getElementAt(1).viditelny()).isTrue();

			detail.ukazSouvisi(z1.getMainWpt());
			assertThat(o.nadpisy()).containsExactly("Prodává se v (1):");
		});
	}

	@Test
	public void staryObjektUkazeSouvislostiNastupce() throws Exception {
		final Znamka staraZnamka = SouvislostiProTesty.znamka("TZ301", "Rozhledna", 0, 50, 15);
		final Znamka z1 = SouvislostiProTesty.znamka("TZ301", "Rozhledna", 1, 50, 15);
		final ProdejniMisto m = SouvislostiProTesty.misto("TZP31", "Chata", 50.2, 15.2);
		final KesBag vsechny = t.bag(List.of(z1, m), List.of(SouvislostiProTesty.prodej(m, z1)));
		naEdt(() -> {
			final JKesoidDetailContainer detail = new JKesoidDetailContainer();
			detail.onEvent(new KeskyVyfiltrovanyEvent(vsechny, vsechny));
			detail.ukazSouvisi(staraZnamka.getMainWpt());
			assertThat(detail.oddilSouvisi().isVisible()).isTrue();
			assertThat(detail.oddilSouvisi().seznamy().get(0).getModel().getElementAt(0).kesoid()).isSameAs(m);
		});
	}

	/** Nový bag, ve kterém zobrazený kešoid ani jeho nástupce není: oddíl se skryje. Samotné načtení (bez doběhnutí filtru) oddíl nemění. */
	@Test
	public void novyBagBezKesoiduOddilSkryje() throws Exception {
		final Znamka z1 = SouvislostiProTesty.znamka("TZ301", "Rozhledna", 0, 50, 15);
		final ProdejniMisto m = SouvislostiProTesty.misto("TZP31", "Chata", 50.2, 15.2);
		final KesBag stary = t.bag(List.of(z1, m), List.of(SouvislostiProTesty.prodej(m, z1)));
		final Znamka jina = SouvislostiProTesty.znamka("TZ999", "Jiná", 0, 49, 14);
		final KesBag novy = t.bag(List.of(jina), List.of());
		naEdt(() -> {
			final JKesoidDetailContainer detail = new JKesoidDetailContainer();
			detail.onEvent(new KeskyVyfiltrovanyEvent(stary, stary));
			detail.ukazSouvisi(z1.getMainWpt());
			assertThat(detail.oddilSouvisi().isVisible()).isTrue();
			detail.onEvent(new KeskyVyfiltrovanyEvent(novy, novy));
			assertThat(detail.oddilSouvisi().isVisible()).isFalse();
		});
	}
}
