package cz.geokuk.plugins.kesoid.mvc;

import static com.google.common.truth.Truth.assertThat;

import java.io.File;
import java.util.*;
import java.util.function.Predicate;

import org.junit.*;

import cz.geokuk.core.program.FPref;
import cz.geokuk.framework.MyPreferences;
import cz.geokuk.plugins.kesoid.Kesoid;
import cz.geokuk.plugins.kesoid.KesoidFilterModel;
import cz.geokuk.plugins.kesoid.filtr.FilterDefinitionChangedEvent;
import cz.geokuk.plugins.kesoid.importek.PriponyFotek;
import cz.geokuk.plugins.kesoid.importek.TypZdroje;
import cz.geokuk.util.file.Filex;

/** Uložení složky a přípon zdroje Fotky. */
public class FotkyNastaveniTest {

	private final MyPreferences koren = MyPreferences.current().node("test-fotky-nastaveni");
	private final List<Object> udalosti = new ArrayList<>();
	private final KesoidModel model = new KesoidModel() {
		@Override
		protected MyPreferences currPrefe() {
			return koren;
		}

		@Override
		public void fire(final cz.geokuk.framework.Event0<?> event) {
			udalosti.add(event);
		}

		@Override
		public void startIkonLoad(final boolean prenacti) {}

		/** Časovač ikon v modelu by po nastavení umístění začal načítat ikony. */
		@Override
		public KesoidUmisteniSouboru getUmisteniSouboru() {
			return null;
		}
	};

	@After
	public void uklid() throws Exception {
		koren.removeNode();
	}

	private String ulozenePripony() {
		return koren.node(FPref.UMISTENI_SOUBORU_node).get(FPref.PRIPONY_FOTEK_value, null);
	}

	@Test
	public void bezNastaveniJeZdrojVypnutySeVsemiPriponami() {
		final KesoidUmisteniSouboru u = model.loadUmisteniSouboru();
		assertThat(u.getFotkyDir().isActive()).isFalse();
		assertThat((Iterable<String>) u.getPriponyFotek()).containsExactlyElementsIn(PriponyFotek.VYCHOZI);
		assertThat((Iterable<TypZdroje>) JPrepinaceZdroju.povoleneTypy(u)).doesNotContain(TypZdroje.FOTKY);
	}

	@Test
	public void slozkaAPriponySeUloziANactou() {
		final KesoidUmisteniSouboru u = model.loadUmisteniSouboru();
		final File slozka = new File("fotky-z-vyletu").getAbsoluteFile();
		u.setFotkyDir(new Filex(slozka, false, true));
		u.setPriponyFotek(Set.of("jpg"));
		model.setUmisteniSouboru(u);

		final KesoidUmisteniSouboru nactene = model.loadUmisteniSouboru();
		assertThat(nactene.getFotkyDir().getEffectiveFileIfActive()).isEqualTo(slozka);
		assertThat((Iterable<String>) nactene.getPriponyFotek()).containsExactly("jpg");
		assertThat(JPrepinaceZdroju.slozky(nactene).get(TypZdroje.FOTKY)).isEqualTo(slozka);
		assertThat((Iterable<TypZdroje>) JPrepinaceZdroju.povoleneTypy(nactene)).contains(TypZdroje.FOTKY);
		assertThat(nactene.equalsDataLocations(u)).isTrue();

		nactene.setPriponyFotek(PriponyFotek.VYCHOZI);
		assertThat(nactene.equalsDataLocations(u)).isFalse();
		assertThat(ulozenePripony()).isEqualTo("jpg");
		model.setUmisteniSouboru(nactene);
		assertThat(ulozenePripony()).isNull();
	}

	/** Na událost se překreslí mapa a panel filtru; stejný filtr nic nepřekresluje. */
	@Test
	public void zmenaFiltruFotekSeOznamiJednou() {
		model.inject(new KesoidFilterModel());
		final Predicate<Kesoid> filtr = k -> false;
		model.setFiltrFotek(filtr);
		assertThat((Iterable<Object>) udalosti).hasSize(1);
		assertThat(udalosti.get(0)).isInstanceOf(FilterDefinitionChangedEvent.class);
		model.setFiltrFotek(filtr);
		assertThat((Iterable<Object>) udalosti).hasSize(1);
		model.setFiltrFotek(null);
		assertThat((Iterable<Object>) udalosti).hasSize(2);
	}

	@Test
	public void implicitniVyberZrusiFiltrFotekAOznamiTo() {
		model.inject(new KesoidFilterModel());
		model.setFiltrFotek(k -> false);
		assertThat(model.getFiltrFotek()).isNotNull();
		udalosti.clear();
		model.nastavImplicitniFiltr();
		assertThat(model.getFiltrFotek()).isNull();
		assertThat((Iterable<Object>) udalosti).isNotEmpty();
	}

	@Test
	public void priponaKterouProgramNeznaSeZNastaveniVynecha() {
		koren.node(FPref.UMISTENI_SOUBORU_node).put(FPref.PRIPONY_FOTEK_value, "jpg xyz");
		assertThat((Iterable<String>) model.loadUmisteniSouboru().getPriponyFotek()).containsExactly("jpg");
		koren.node(FPref.UMISTENI_SOUBORU_node).put(FPref.PRIPONY_FOTEK_value, "xyz");
		assertThat((Iterable<String>) model.loadUmisteniSouboru().getPriponyFotek()).containsExactlyElementsIn(PriponyFotek.VYCHOZI);
	}
}
