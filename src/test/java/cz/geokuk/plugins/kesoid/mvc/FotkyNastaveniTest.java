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
import cz.geokuk.plugins.kesoid.VzhledZdroje;
import cz.geokuk.plugins.kesoid.filtr.FilterDefinitionChangedEvent;
import cz.geokuk.plugins.kesoid.importek.PriponyFotek;
import cz.geokuk.plugins.kesoid.importek.TypZdroje;
import cz.geokuk.plugins.kesoid.importek.ZapnutiOddilu;
import cz.geokuk.plugins.kesoid.importek.ZdrojFotek;
import cz.geokuk.util.file.Filex;

/** Uložení zdrojů fotek a převod jedné složky fotek ze starší bety. */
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

	private MyPreferences umisteni() {
		return koren.node(FPref.UMISTENI_SOUBORU_node);
	}

	private ZdrojFotek jediny(final KesoidUmisteniSouboru u) {
		assertThat(u.getZdrojeFotek()).hasSize(1);
		return u.getZdrojeFotek().get(0);
	}

	@Test
	public void bezNastaveniJeJedenZdrojVypnutySeVsemiPriponami() {
		final KesoidUmisteniSouboru u = model.loadUmisteniSouboru();
		final ZdrojFotek z = jediny(u);
		assertThat(z.jeZapnuty()).isFalse();
		assertThat((Iterable<String>) z.pripony()).containsExactlyElementsIn(PriponyFotek.VYCHOZI);
		assertThat(z.vynechatNahledy()).isTrue();
		assertThat((Iterable<TypZdroje>) JPrepinaceZdroju.povoleneTypy(u)).doesNotContain(TypZdroje.FOTKY);
	}

	/** Nastavení ze 6.6.0-beta.1 a beta.2: jedna složka a přípony se stanou zdrojem f1 a staré klíče zůstanou pro návrat na starší verzi. */
	@Test
	public void slozkaZeStarsiBetySePrevedeNaPrvniZdroj() {
		final File slozka = new File("fotky-z-bety").getAbsoluteFile();
		umisteni().putFilex(FPref.FOTKY_DIR_value, new Filex(slozka, false, true));
		umisteni().put(FPref.PRIPONY_FOTEK_value, "jpg heic");

		final KesoidUmisteniSouboru u = model.loadUmisteniSouboru();
		final ZdrojFotek z = jediny(u);
		assertThat(z.id()).isEqualTo("f1");
		assertThat(z.koren()).isEqualTo(slozka);
		assertThat(z.jeZapnuty()).isTrue();
		assertThat((Iterable<String>) z.pripony()).containsExactly("jpg", "heic");
		assertThat(z.zahrnout()).isEmpty();
		assertThat(z.vyloucit()).isEmpty();
		assertThat((Iterable<File>) z.vynechaneSlozky()).isEmpty();
		assertThat(z.vynechatNahledy()).isTrue();

		model.setUmisteniSouboru(u);
		assertThat(umisteni().node(FPref.ZDROJE_FOTEK_node).get("poradi", null)).isEqualTo("f1");
		assertThat(umisteni().getFilex(FPref.FOTKY_DIR_value, null).getEffectiveFile()).isEqualTo(slozka);
		assertThat(umisteni().get(FPref.PRIPONY_FOTEK_value, null)).isEqualTo("jpg heic");

		// Po převodu se stará složka už nečte: změna v ní (návrat na starší betu) zdroje nepřepíše.
		umisteni().putFilex(FPref.FOTKY_DIR_value, new Filex(new File("jina").getAbsoluteFile(), false, true));
		assertThat(jediny(model.loadUmisteniSouboru()).koren()).isEqualTo(slozka);
	}

	@Test
	public void vypnutaSlozkaZeStarsiBetyZustaneVypnuta() {
		umisteni().putFilex(FPref.FOTKY_DIR_value, new Filex(new File("vypnuta").getAbsoluteFile(), false, false));
		final ZdrojFotek z = jediny(model.loadUmisteniSouboru());
		assertThat(z.jeZapnuty()).isFalse();
		assertThat(z.koren()).isEqualTo(new File("vypnuta").getAbsoluteFile());
	}

	@Test
	public void viceZdrojuSeUloziANactouVPoradi() throws Exception {
		final KesoidUmisteniSouboru u = model.loadUmisteniSouboru();
		final File slozka = new File("fotky-z-vyletu").getAbsoluteFile();
		final File vynechana = new File(slozka, "skeny");
		final ZdrojFotek fotak = new ZdrojFotek("f1", "Foťák", new Filex(slozka, false, true), Set.of("jpg"), "", "PXL_*", List.of(vynechana), false, null);
		final ZdrojFotek mobil = new ZdrojFotek("f3", "Mobil", new Filex(slozka, false, false), PriponyFotek.VYCHOZI, "PXL_*", "", List.of(), true, new VzhledZdroje(0x123456, 0xABCDEF, VzhledZdroje.Vzor.UHLOPRICKA));
		u.setZdrojeFotek(List.of(mobil, fotak));
		u.setZapnutiFotek(ZapnutiOddilu.ZAPNUTO);
		model.setUmisteniSouboru(u);

		final KesoidUmisteniSouboru nactene = model.loadUmisteniSouboru();
		assertThat(nactene.getZdrojeFotek()).containsExactly(mobil, fotak).inOrder();
		assertThat(nactene.equalsDataLocations(u)).isTrue();
		assertThat(JPrepinaceZdroju.slozky(nactene).get(TypZdroje.FOTKY)).isEqualTo(slozka);
		assertThat((Iterable<TypZdroje>) JPrepinaceZdroju.povoleneTypy(nactene)).contains(TypZdroje.FOTKY);

		// Odebraný zdroj zmizí i z nastavení.
		nactene.setZdrojeFotek(List.of(fotak));
		assertThat(nactene.equalsDataLocations(u)).isFalse();
		model.setUmisteniSouboru(nactene);
		assertThat(model.loadUmisteniSouboru().getZdrojeFotek()).containsExactly(fotak);
		assertThat(umisteni().node(FPref.ZDROJE_FOTEK_node).nodeExists("f3")).isFalse();
	}

	/** Vlajka se uloží jako dvě barvy a vzor, plná barva jen jako barva; vadný vzhled se nepoužije a zdroj má vzhled podle pořadí. */
	@Test
	public void vzhledZdrojeSeUlozi() throws Exception {
		final File slozka = new File("vzhled").getAbsoluteFile();
		final ZdrojFotek vlajka = new ZdrojFotek("f1", "", new Filex(slozka, false, true), null, "", "", List.of(), true,
				new VzhledZdroje(VzhledZdroje.HNEDA, VzhledZdroje.ORANZOVA, VzhledZdroje.Vzor.SVISLE));
		final KesoidUmisteniSouboru u = model.loadUmisteniSouboru();
		u.setZdrojeFotek(List.of(vlajka));
		model.setUmisteniSouboru(u);
		final MyPreferences uzel = umisteni().node(FPref.ZDROJE_FOTEK_node).node("f1");
		assertThat(uzel.get(FPref.ZDROJ_FOTEK_BARVA_value, null)).isEqualTo("8B4A1C");
		assertThat(uzel.get(FPref.ZDROJ_FOTEK_BARVA2_value, null)).isEqualTo("F07800");
		assertThat(uzel.get(FPref.ZDROJ_FOTEK_VZOR_value, null)).isEqualTo("SVISLE");
		assertThat(jediny(model.loadUmisteniSouboru())).isEqualTo(vlajka);

		final ZdrojFotek plna = vlajka.sVzhledem(VzhledZdroje.plny(VzhledZdroje.RUZOVA));
		final KesoidUmisteniSouboru u2 = model.loadUmisteniSouboru();
		u2.setZdrojeFotek(List.of(plna));
		model.setUmisteniSouboru(u2);
		assertThat(uzel.get(FPref.ZDROJ_FOTEK_BARVA_value, null)).isEqualTo("FF9ACB");
		assertThat(uzel.get(FPref.ZDROJ_FOTEK_BARVA2_value, null)).isNull();
		assertThat(uzel.get(FPref.ZDROJ_FOTEK_VZOR_value, null)).isNull();
		assertThat(jediny(model.loadUmisteniSouboru())).isEqualTo(plna);

		// Jen barva bez vzoru je plná barva.
		uzel.put(FPref.ZDROJ_FOTEK_BARVA_value, "#123456");
		assertThat(jediny(model.loadUmisteniSouboru()).vzhled()).isEqualTo(VzhledZdroje.plny(0x123456));
		uzel.put(FPref.ZDROJ_FOTEK_VZOR_value, "KOSTKY");
		assertThat(jediny(model.loadUmisteniSouboru()).vzhled()).isNull();
		uzel.put(FPref.ZDROJ_FOTEK_VZOR_value, "UHLOPRICKA");
		assertThat(jediny(model.loadUmisteniSouboru()).vzhled()).isNull();
		uzel.put(FPref.ZDROJ_FOTEK_BARVA2_value, "1A1A1A");
		assertThat(jediny(model.loadUmisteniSouboru()).vzhled()).isEqualTo(new VzhledZdroje(0x123456, VzhledZdroje.CERNA, VzhledZdroje.Vzor.UHLOPRICKA));
	}

	@Test
	public void nejvycDesetZdroju() {
		final List<ZdrojFotek> zdroje = new ArrayList<>();
		for (int i = 1; i <= 12; i++) {
			zdroje.add(ZdrojFotek.novy("f" + i, "", new Filex(new File("s" + i).getAbsoluteFile(), false, true)));
		}
		final KesoidUmisteniSouboru u = model.loadUmisteniSouboru();
		u.setZdrojeFotek(zdroje);
		model.setUmisteniSouboru(u);
		assertThat(model.loadUmisteniSouboru().getZdrojeFotek()).hasSize(ZdrojFotek.NEJVIC);
		assertThat(ZdrojFotek.volneId(zdroje.subList(0, ZdrojFotek.NEJVIC))).isNull();
		assertThat(ZdrojFotek.volneId(zdroje.subList(1, 3))).isEqualTo("f1");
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
		umisteni().put(FPref.PRIPONY_FOTEK_value, "jpg xyz");
		assertThat((Iterable<String>) jediny(model.loadUmisteniSouboru()).pripony()).containsExactly("jpg");
		umisteni().put(FPref.PRIPONY_FOTEK_value, "xyz");
		assertThat((Iterable<String>) jediny(model.loadUmisteniSouboru()).pripony()).containsExactlyElementsIn(PriponyFotek.VYCHOZI);
	}

	/** Nový uživatel Fotky nezvolil: nic se nečte a stavový řádek místo Fotek nabízí zástupný symbol. */
	@Test
	public void novyUzivatelMaFotkyNezvolene() {
		final KesoidUmisteniSouboru u = model.loadUmisteniSouboru();
		assertThat(u.getZapnutiFotek()).isEqualTo(ZapnutiOddilu.NEZVOLENO);
		assertThat(u.getZdrojeFotekKNacteni()).isEmpty();
		assertThat((Iterable<TypZdroje>) JPrepinaceZdroju.zastupne(u)).containsExactly(TypZdroje.FOTKY);
		assertThat((Iterable<TypZdroje>) JPrepinaceZdroju.povoleneTypy(u)).doesNotContain(TypZdroje.FOTKY);
	}

	/** Uživatel se složkou fotek z bety (stará složka i zdroje fotek bez uloženého zapnutí) začíná se zapnutými Fotkami a o zdroje nepřijde. */
	@Test
	public void stavajiciUzivatelSeSlozkouFotekMaFotkyZapnute() {
		final File slozka = new File("fotky-stavajici").getAbsoluteFile();
		umisteni().putFilex(FPref.FOTKY_DIR_value, new Filex(slozka, false, true));
		final KesoidUmisteniSouboru zeStareSlozky = model.loadUmisteniSouboru();
		assertThat(zeStareSlozky.getZapnutiFotek()).isEqualTo(ZapnutiOddilu.ZAPNUTO);
		assertThat(zeStareSlozky.getZdrojeFotekKNacteni()).hasSize(1);
		assertThat((Iterable<TypZdroje>) JPrepinaceZdroju.zastupne(zeStareSlozky)).isEmpty();
		assertThat((Iterable<TypZdroje>) JPrepinaceZdroju.povoleneTypy(zeStareSlozky)).contains(TypZdroje.FOTKY);

		umisteni().node(FPref.ZDROJE_FOTEK_node).put(FPref.ZDROJE_FOTEK_PORADI_value, "f2");
		umisteni().node(FPref.ZDROJE_FOTEK_node).node("f2").putFilex(FPref.ZDROJ_FOTEK_SLOZKA_value, new Filex(slozka, false, true));
		final KesoidUmisteniSouboru zeZdroju = model.loadUmisteniSouboru();
		assertThat(zeZdroju.getZapnutiFotek()).isEqualTo(ZapnutiOddilu.ZAPNUTO);
		assertThat(zeZdroju.getZdrojeFotekKNacteni().get(0).id()).isEqualTo("f2");
	}

	/** Zapnutí se ukládá jako název konstanty a po uložení platí, i když zapnutý zdroj je. */
	@Test
	public void zapnutiSeUloziJakoNazevKonstanty() {
		final KesoidUmisteniSouboru u = model.loadUmisteniSouboru();
		u.setZdrojeFotek(List.of(ZdrojFotek.novy("f1", "", new Filex(new File("skryte").getAbsoluteFile(), false, true))));
		u.setZapnutiFotek(ZapnutiOddilu.SKRYTO);
		model.setUmisteniSouboru(u);
		assertThat(umisteni().node(FPref.ZDROJE_FOTEK_node).get(FPref.ZDROJE_FOTEK_ZAPNUTI_value, null)).isEqualTo("SKRYTO");

		final KesoidUmisteniSouboru nactene = model.loadUmisteniSouboru();
		assertThat(nactene.getZapnutiFotek()).isEqualTo(ZapnutiOddilu.SKRYTO);
		assertThat(nactene.getZdrojeFotekKNacteni()).isEmpty();
		assertThat(nactene.getPrvniSlozkaFotek()).isNull();
		assertThat((Iterable<TypZdroje>) JPrepinaceZdroju.zastupne(nactene)).isEmpty();
		assertThat((Iterable<TypZdroje>) JPrepinaceZdroju.povoleneTypy(nactene)).doesNotContain(TypZdroje.FOTKY);

		// Změna zapnutí je změna dat: načítá se znovu.
		final KesoidUmisteniSouboru zapnute = nactene.kopie();
		zapnute.setZapnutiFotek(ZapnutiOddilu.ZAPNUTO);
		assertThat(zapnute.equalsDataLocations(nactene)).isFalse();
		assertThat(zapnute.getZdrojeFotekKNacteni()).hasSize(1);
	}

	/** Se zapnutými Fotkami a všemi zdroji vypnutými zůstane buňka Fotek ve stavovém řádku, aby šly zdroje v podpanelu zase zapnout. */
	@Test
	public void zapnuteFotkySeVsemiZdrojiVypnutymiZustanouVPanelu() {
		final KesoidUmisteniSouboru u = model.loadUmisteniSouboru();
		u.setZapnutiFotek(ZapnutiOddilu.ZAPNUTO);
		assertThat(u.getZdrojeFotek().get(0).jeZapnuty()).isFalse();
		assertThat((Iterable<TypZdroje>) JPrepinaceZdroju.povoleneTypy(u)).contains(TypZdroje.FOTKY);
	}

	@Test
	public void neznameUlozeneZapnutiSePrevedeJakoChybejici() {
		assertThat(ZapnutiOddilu.z("JINE", true)).isEqualTo(ZapnutiOddilu.ZAPNUTO);
		assertThat(ZapnutiOddilu.z(null, false)).isEqualTo(ZapnutiOddilu.NEZVOLENO);
		assertThat(ZapnutiOddilu.z("SKRYTO", true)).isEqualTo(ZapnutiOddilu.SKRYTO);
	}
}
