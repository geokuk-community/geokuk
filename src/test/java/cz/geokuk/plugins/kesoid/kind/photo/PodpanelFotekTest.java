package cz.geokuk.plugins.kesoid.kind.photo;

import static com.google.common.truth.Truth.assertThat;

import java.io.File;
import java.util.List;

import javax.swing.SwingUtilities;

import org.junit.Test;

import cz.geokuk.plugins.kesoid.importek.ZapnutiOddilu;
import cz.geokuk.plugins.kesoid.importek.ZdrojFotek;
import cz.geokuk.plugins.kesoid.mvc.KesoidModel;
import cz.geokuk.plugins.kesoid.mvc.KesoidUmisteniSouboru;
import cz.geokuk.plugins.kesoid.mvc.KesoidUmisteniSouboruChangedEvent;
import cz.geokuk.util.file.Filex;

/** Podpanel Fotky: zdroje se zaškrtávátkem, Vše a Nic, Neukazovat. */
public class PodpanelFotekTest {

	private KesoidUmisteniSouboru umisteni = new KesoidUmisteniSouboru();
	private final KesoidModel model = new KesoidModel() {
		@Override
		public KesoidUmisteniSouboru getUmisteniSouboru() {
			return umisteni;
		}

		@Override
		public void setUmisteniSouboru(final KesoidUmisteniSouboru u) {
			umisteni = u;
		}
	};
	private final PodpanelFotek podpanel = new PodpanelFotek();

	private final ZdrojFotek fotak = ZdrojFotek.novy("f1", "Foťák", new Filex(new File("fotak").getAbsoluteFile(), false, true));
	private final ZdrojFotek mobil = ZdrojFotek.novy("f2", "Mobil", new Filex(new File("mobil").getAbsoluteFile(), false, false));
	private final ZdrojFotek bezSlozky = ZdrojFotek.novy("f3", "", new Filex(null, false, false));

	private void pred() {
		umisteni.setZdrojeFotek(List.of(fotak, mobil, bezSlozky));
		umisteni.setZapnutiFotek(ZapnutiOddilu.ZAPNUTO);
		podpanel.inject(model);
		podpanel.onEvent(new KesoidUmisteniSouboruChangedEvent(umisteni));
		podpanel.obsah();
	}

	@Test
	public void radkyJsouZdrojeSeSlozkou() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			pred();
			assertThat((Iterable<String>) podpanel.zaskrtavatka.keySet()).containsExactly("f1", "f2").inOrder();
			assertThat(podpanel.zaskrtavatka.get("f1").isSelected()).isTrue();
			assertThat(podpanel.zaskrtavatka.get("f2").isSelected()).isFalse();
			assertThat(podpanel.zaskrtavatka.get("f2").getText()).isEqualTo("Mobil");
		});
	}

	@Test
	public void zaskrtnutiVseANicMeniZdrojeVUmisteni() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			pred();
			final KesoidUmisteniSouboru puvodni = umisteni;
			podpanel.zaskrtavatka.get("f2").doClick();
			assertThat(umisteni).isNotSameAs(puvodni);
			assertThat(umisteni.getZdrojeFotek().get(1).jeZapnuty()).isTrue();
			assertThat(puvodni.getZdrojeFotek().get(1).jeZapnuty()).isFalse();

			podpanel.nic.doClick();
			assertThat(umisteni.getZdrojeFotek().stream().noneMatch(ZdrojFotek::jeZapnuty)).isTrue();
			assertThat(umisteni.getZapnutiFotek()).isEqualTo(ZapnutiOddilu.ZAPNUTO);

			podpanel.vse.doClick();
			assertThat(umisteni.getZdrojeFotek().get(0).jeZapnuty()).isTrue();
			assertThat(umisteni.getZdrojeFotek().get(1).jeZapnuty()).isTrue();
			assertThat(umisteni.getZdrojeFotek().get(2)).isEqualTo(bezSlozky);
		});
	}

	@Test
	public void neukazovatSkryjeFotky() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			pred();
			umisteni.setZapnutiFotek(ZapnutiOddilu.NEZVOLENO);
			podpanel.neukazovat();
			assertThat(umisteni.getZapnutiFotek()).isEqualTo(ZapnutiOddilu.SKRYTO);
			assertThat(umisteni.getZdrojeFotek()).containsExactly(fotak, mobil, bezSlozky).inOrder();
		});
	}

	@Test
	public void zapnutiZdrojeZachovaRelativniCestu() {
		final ZdrojFotek relativni = ZdrojFotek.novy("f1", "", new Filex(new File("fotky"), true, false));
		final ZdrojFotek zapnuty = relativni.sZapnutim(true);
		assertThat(zapnuty.slozka().isActive()).isTrue();
		assertThat(zapnuty.slozka().isRelativeToProgram()).isTrue();
		assertThat(zapnuty.sZapnutim(true)).isSameAs(zapnuty);
		assertThat(bezSlozky.sZapnutim(true)).isSameAs(bezSlozky);
	}
}
