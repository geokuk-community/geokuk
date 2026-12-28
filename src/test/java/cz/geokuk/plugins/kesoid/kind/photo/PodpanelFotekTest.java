package cz.geokuk.plugins.kesoid.kind.photo;

import static com.google.common.truth.Truth.assertThat;

import java.io.File;
import java.util.*;

import javax.swing.SwingUtilities;

import org.junit.Test;

import cz.geokuk.plugins.kesoid.importek.*;
import cz.geokuk.plugins.kesoid.mvc.*;
import cz.geokuk.util.file.Filex;

/** Podpanel Fotky: zdroje se zaškrtávátkem a počtem podle stavu zdrojů, Vše a Nic. */
public class PodpanelFotekTest {

	private final List<String> volani = new ArrayList<>();
	private final OvladaniZdroju ovladani = new OvladaniZdroju() {
		@Override
		public void setNacitatTyp(final TypZdroje typ, final boolean nacitat) {
			volani.add("typ " + typ + " " + nacitat);
		}

		@Override
		public void setNacitatVseVTypu(final TypZdroje typ, final boolean nacitat) {
			volani.add("vše " + typ + " " + nacitat);
		}

		@Override
		public void setNacitatVse(final boolean nacitat) {
			volani.add("vše " + nacitat);
		}

		@Override
		public void setNacitatPolozku(final File soubor, final boolean nacitat) {
			volani.add(soubor.getName() + " " + nacitat);
		}

		@Override
		public void setNacitatJenPolozku(final TypZdroje typ, final File soubor) {}

		@Override
		public void setNacitatJenTyp(final TypZdroje typ) {}
	};

	private final File slozka = new File("fotky").getAbsoluteFile();
	/** Dva zdroje nad stejnou složkou a jeden vypnutý v nastavení. */
	private final ZdrojFotek fotak = ZdrojFotek.novy("f1", "Foťák", new Filex(slozka, false, true));
	private final ZdrojFotek mobil = ZdrojFotek.novy("f2", "Mobil", new Filex(slozka, false, true));
	private final ZdrojFotek vypnuty = ZdrojFotek.novy("f3", "Starý", new Filex(new File("stare").getAbsoluteFile(), false, false));
	private final ZdrojFotek bezSlozky = ZdrojFotek.novy("f4", "", new Filex(null, false, false));

	private PodpanelFotek podpanel() {
		final List<ZdrojFotek> zdroje = List.of(fotak, mobil, vypnuty, bezSlozky);
		final File f1 = ZdrojFotek.identita(fotak, zdroje);
		final File f2 = ZdrojFotek.identita(mobil, zdroje);
		final RegistrStavuZdroju registr = new RegistrStavuZdroju();
		registr.prepis(List.of(f1, f2), f -> TypZdroje.FOTKY, File::getName, f -> !f.equals(f2), t -> false, f -> 0L);
		registr.hotovo(registr.getGenerace(), f1, 31200, 31200);

		final KesoidUmisteniSouboru u = new KesoidUmisteniSouboru();
		u.setZdrojeFotek(zdroje);
		final PodpanelFotek p = new PodpanelFotek();
		p.setOvladani(ovladani);
		p.onEvent(new KesoidUmisteniSouboruChangedEvent(u));
		p.setStav(registr.getSnimek());
		p.obsah();
		return p;
	}

	@Test
	public void radkyPodleZdrojuAStavu() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			final PodpanelFotek p = podpanel();
			assertThat((Iterable<String>) p.zaskrtavatka.keySet()).containsExactly("f1", "f2", "f3").inOrder();
			assertThat(p.zaskrtavatka.get("f1").isSelected()).isTrue();
			assertThat(p.pocty.get("f1").getText()).isEqualTo(String.format(Locale.forLanguageTag("cs"), "%,d", 31200));
			assertThat(p.zaskrtavatka.get("f2").isSelected()).isFalse();
			assertThat(p.zaskrtavatka.get("f3").isEnabled()).isFalse();
			assertThat(p.zaskrtavatka.get("f2").getText()).isEqualTo("Mobil");
		});
	}

	@Test
	public void zaskrtnutiVseANicPrepinajiPolozkyBezZmenyNastaveni() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			final PodpanelFotek p = podpanel();
			p.zaskrtavatka.get("f2").doClick();
			p.zaskrtavatka.get("f1").doClick();
			p.nic.doClick();
			p.vse.doClick();
			assertThat(volani).containsExactly("#f2 true", "#f1 false", "vše FOTKY false", "vše FOTKY true").inOrder();
		});
	}
}
