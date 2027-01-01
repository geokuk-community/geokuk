package cz.geokuk.plugins.kesoid.kind.photo;

import static com.google.common.truth.Truth.assertThat;
import static cz.geokuk.plugins.kesoid.kind.photo.FotkyUNalezuTest.naEdt;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.io.File;
import java.time.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.*;

import cz.geokuk.plugins.kesoid.*;
import cz.geokuk.plugins.kesoid.genetika.Genom;
import cz.geokuk.plugins.kesoid.importek.KatalogFotek;
import cz.geokuk.plugins.kesoid.importek.KatalogFotek.FotkaVKatalogu;
import cz.geokuk.plugins.kesoid.importek.KatalogFotek.VytahFotek;
import cz.geokuk.plugins.kesoid.kind.kes.Kes;
import cz.geokuk.plugins.kesoid.importek.ZdrojFotek;
import cz.geokuk.plugins.kesoid.mvc.KesoidUmisteniSouboru;
import cz.geokuk.plugins.kesoid.mvc.KesoidUmisteniSouboruChangedEvent;
import cz.geokuk.plugins.kesoid.mvc.KeskyNactenyEvent;
import cz.geokuk.util.file.Filex;

/** Počty odznaku fotek: jen nalezené keše s fotkami, podle nastavení, jeden výpočet na bag a nastavení, vypnutý odznak nic neukáže. */
public class OdznakFotekTest {

	private static final ZoneId PRAHA = ZoneId.of("Europe/Prague");
	private static final java.awt.Dimension MAPA = new java.awt.Dimension(1280, 800);

	/** Fotky u keší z {@link PravidloNalezuTest#kes}: dvě s polohou 1. 6. v 18 a 23 h, jedna bez polohy 1. 6. v 10 h. */
	private static VytahFotek vytah() {
		final LocalDateTime[] casy = { LocalDateTime.of(2026, 6, 1, 10, 0), LocalDateTime.of(2026, 6, 1, 18, 0), LocalDateTime.of(2026, 6, 1, 23, 0) };
		final long[] cas = new long[casy.length];
		for (int i = 0; i < casy.length; i++) {
			cas[i] = casy[i].toEpochSecond(ZoneOffset.UTC);
		}
		return new VytahFotek(cas, new double[] { Double.NaN, 49.5, 49.5 }, new double[] { 0, 16.25, 16.25 });
	}

	private KatalogFotek katalog;
	private OdznakKesoiduModel model;
	private OdznakFotek odznak;
	private final List<Runnable> cekajici = new ArrayList<>();

	@Before
	public void setUp() {
		katalog = mock(KatalogFotek.class);
		when(katalog.vytah()).thenReturn(vytah());
		model = mock(OdznakKesoiduModel.class);
		final FotkyUNalezu fotky = new FotkyUNalezu(new NahledyFotek());
		fotky.katalog = katalog;
		fotky.naPozadi = Runnable::run;
		odznak = new OdznakFotek(new NahledyFotek(), fotky);
		odznak.katalog = katalog;
		odznak.pasmo = PRAHA;
		odznak.naPozadi = cekajici::add;
		odznak.inject(model);
	}

	/** Dva nálezy s časem 1. 6. v 17:00 a 18:20: fotka v 18 h patří oběma, v 10 h jen dřívějšímu a ve 23 h jen pozdějšímu. */
	@Test
	public void spocitejSOriznutimSousednimNalezem() {
		final Kes prvni = PravidloNalezuTest.kes("Traditional Cache", EKesVztah.FOUND, "2026-06-01T17:00", null);
		final Kes druhy = PravidloNalezuTest.kes("Traditional Cache", EKesVztah.FOUND, "2026-06-01T18:20", null);
		final NastaveniFotekKNalezu osm = new NastaveniFotekKNalezu(true, 8);
		assertThat(OdznakFotek.spocitej(List.of(prvni), vytah(), osm, PRAHA)).isEqualTo(Map.of(prvni, 3));
		assertThat(OdznakFotek.spocitej(List.of(prvni, druhy), vytah(), osm, PRAHA)).isEqualTo(Map.of(prvni, 2, druhy, 2));
	}

	/** Vlastní keš se zapsaným nálezem (adoptovaná po nálezu) má odznak i ořízne sousední nález; vlastní bez nálezu ne. */
	@Test
	public void spocitejVlastniSNalezem() {
		final Kes prvni = PravidloNalezuTest.kes("Traditional Cache", EKesVztah.FOUND, "2026-06-01T17:00", null);
		final Kes adoptovana = PravidloNalezuTest.kes("Traditional Cache", EKesVztah.OWN, "2026-06-01T18:20", null);
		final Kes zalozena = PravidloNalezuTest.kes("Traditional Cache", EKesVztah.OWN, null, null);
		final NastaveniFotekKNalezu osm = new NastaveniFotekKNalezu(true, 8);
		assertThat(OdznakFotek.spocitej(List.of(prvni, adoptovana, zalozena), vytah(), osm, PRAHA)).isEqualTo(Map.of(prvni, 2, adoptovana, 2));
	}

	@Test
	public void spocitejPodleNastaveni() {
		final Kes bezCasu = PravidloNalezuTest.kes("Traditional Cache", EKesVztah.FOUND, "2026-06-01", null);
		final Kes sCasem = PravidloNalezuTest.kes("Traditional Cache", EKesVztah.FOUND, "2026-06-01T18:30", null);
		final Kes nenalezena = PravidloNalezuTest.kes("Traditional Cache", EKesVztah.NORMAL, "2026-06-01", null);
		final Kes jindy = PravidloNalezuTest.kes("Traditional Cache", EKesVztah.FOUND, "2026-08-01", null);
		final List<Kesoid> kese = List.of(bezCasu, sCasem, nenalezena, jindy);

		final Map<Kesoid, Integer> podleCasu = OdznakFotek.spocitej(kese, vytah(), NastaveniFotekKNalezu.VYCHOZI, PRAHA);
		assertThat(podleCasu).isEqualTo(Map.of(bezCasu, 3, sCasem, 1));
		final Map<Kesoid, Integer> jenDen = OdznakFotek.spocitej(kese, vytah(), new NastaveniFotekKNalezu(false, 2), PRAHA);
		assertThat(jenDen).isEqualTo(Map.of(bezCasu, 3, sCasem, 3));
		assertThat(OdznakFotek.spocitej(kese, vytah(), new NastaveniFotekKNalezu(true, 8), PRAHA).get(sCasem)).isEqualTo(2);
		assertThat(OdznakFotek.spocitej(kese, VytahFotek.PRAZDNY, NastaveniFotekKNalezu.VYCHOZI, PRAHA)).isEmpty();
	}

	@Test
	public void pocitaJednouNaBagANastaveni() throws Exception {
		final Kes kes = PravidloNalezuTest.kes("Traditional Cache", EKesVztah.FOUND, "2026-06-01", null);
		final KesBag bag = bag(kes);
		naEdt(() -> {
			odznak.onEvent(new KeskyNactenyEvent(bag));
			odznak.onEvent(new KeskyNactenyEvent(bag));
			odznak.onEvent(new FotkyKNalezuEvent(NastaveniFotekKNalezu.VYCHOZI, true));
		});
		assertThat(cekajici).hasSize(1);
		assertThat(odznak.pocet(kes)).isEqualTo(0);
		cekajici.get(0).run();
		naEdt(() -> {});
		assertThat(odznak.pocet(kes)).isEqualTo(3);
		assertThat(odznak.popis(kes)).isEqualTo("Fotky z nálezu (3)");
		verify(model).zmena();

		naEdt(() -> odznak.onEvent(new FotkyKNalezuEvent(new NastaveniFotekKNalezu(false, 2), true)));
		assertThat(cekajici).hasSize(2);
	}

	/** Odznak počítá jen fotky ze složek zdrojů fotek a složky keší; po jejich změně počítá znovu. */
	@Test
	public void pocitaZeSlozekZdroju() throws Exception {
		final Kes kes = PravidloNalezuTest.kes("Traditional Cache", EKesVztah.FOUND, "2026-06-01", null);
		final KesoidUmisteniSouboru umisteni = new KesoidUmisteniSouboru();
		final Filex kese = new Filex(new File("/kese"), false, true);
		final Filex fotky = new Filex(new File("/fotky"), false, true);
		umisteni.setKesDir(kese);
		umisteni.setZdrojeFotek(List.of(ZdrojFotek.novy("f1", "", fotky)));
		naEdt(() -> {
			odznak.onEvent(new KeskyNactenyEvent(bag(kes)));
			odznak.onEvent(new KesoidUmisteniSouboruChangedEvent(umisteni));
			odznak.onEvent(new KesoidUmisteniSouboruChangedEvent(umisteni));
		});
		verify(katalog, times(1)).setSlozky(List.of(kese.getEffectiveFile(), fotky.getEffectiveFile()), List.of());
		assertThat(cekajici).hasSize(2);
	}

	/** Fotky zdroje, který se teprve poprvé čte, se nepočítají, dokud ho načtení nedočte. */
	@Test
	public void nedoctenyZdrojSeNepocita() throws Exception {
		final Kes kes = PravidloNalezuTest.kes("Traditional Cache", EKesVztah.FOUND, "2026-06-01", null);
		final KesoidUmisteniSouboru umisteni = new KesoidUmisteniSouboru();
		final Filex kese = new Filex(new File("/kese"), false, true);
		final Filex fotky = new Filex(new File("/fotky"), false, true);
		umisteni.setKesDir(kese);
		umisteni.setZdrojeFotek(List.of(ZdrojFotek.novy("f1", "", fotky)));
		final List<File> slozky = List.of(kese.getEffectiveFile(), fotky.getEffectiveFile());
		final KesBag cteSe = bag(kes);
		cteSe.setNedocteneZdrojeFotek(List.of(fotky.getEffectiveFile()));
		naEdt(() -> {
			odznak.onEvent(new KesoidUmisteniSouboruChangedEvent(umisteni));
			odznak.onEvent(new KeskyNactenyEvent(cteSe));
		});
		verify(katalog).setSlozky(slozky, List.of(fotky.getEffectiveFile()));
		naEdt(() -> odznak.onEvent(new KeskyNactenyEvent(bag(kes))));
		verify(katalog, times(2)).setSlozky(slozky, List.of());
	}

	/** Výsledek výpočtu, který mezitím předběhla změna nastavení, se nepoužije. */
	@Test
	public void starsiVysledekSeZahodi() throws Exception {
		final Kes kes = PravidloNalezuTest.kes("Traditional Cache", EKesVztah.FOUND, "2026-06-01T18:30", null);
		naEdt(() -> {
			odznak.onEvent(new KeskyNactenyEvent(bag(kes)));
			// Starší výpočet doběhne, ale jeho výsledek přijde na řadu až po změně nastavení.
			cekajici.get(0).run();
			odznak.onEvent(new FotkyKNalezuEvent(new NastaveniFotekKNalezu(false, 2), true));
		});
		naEdt(() -> {});
		assertThat(odznak.pocet(kes)).isEqualTo(0);
		cekajici.get(1).run();
		naEdt(() -> {});
		assertThat(odznak.pocet(kes)).isEqualTo(3);
	}

	/** Výpočet, který na pozadí ještě nezačal a už ho předběhl novější, index fotek nečte. */
	@Test
	public void predbehnutyVypocetSePreskoci() throws Exception {
		final Kes kes = PravidloNalezuTest.kes("Traditional Cache", EKesVztah.FOUND, "2026-06-01", null);
		naEdt(() -> {
			odznak.onEvent(new KeskyNactenyEvent(bag(kes)));
			odznak.onEvent(new FotkyKNalezuEvent(new NastaveniFotekKNalezu(false, 2), true));
		});
		cekajici.get(0).run();
		verify(katalog, never()).vytah();
		cekajici.get(1).run();
		verify(katalog, times(1)).vytah();
	}

	/** Nový bag zahodí počty starého, i když je odznak vypnutý a nic se nepočítá. */
	@Test
	public void novyBagZahodiStarePocty() throws Exception {
		final Kes kes = PravidloNalezuTest.kes("Traditional Cache", EKesVztah.FOUND, "2026-06-01", null);
		naEdt(() -> odznak.onEvent(new KeskyNactenyEvent(bag(kes))));
		cekajici.get(0).run();
		naEdt(() -> {});
		assertThat(odznak.pocet(kes)).isEqualTo(3);
		naEdt(() -> {
			odznak.onEvent(new FotkyKNalezuEvent(NastaveniFotekKNalezu.VYCHOZI, false));
			odznak.onEvent(new KeskyNactenyEvent(bag(PravidloNalezuTest.kes("Traditional Cache", EKesVztah.FOUND, "2026-06-01", null))));
			odznak.onEvent(new FotkyKNalezuEvent(NastaveniFotekKNalezu.VYCHOZI, true));
		});
		assertThat(odznak.pocet(kes)).isEqualTo(0);
	}

	@Test
	public void vypnutyOdznakNeukazujeANepocita() throws Exception {
		final Kes kes = PravidloNalezuTest.kes("Traditional Cache", EKesVztah.FOUND, "2026-06-01", null);
		naEdt(() -> {
			odznak.onEvent(new KeskyNactenyEvent(bag(kes)));
			cekajici.get(0).run();
		});
		naEdt(() -> odznak.onEvent(new FotkyKNalezuEvent(NastaveniFotekKNalezu.VYCHOZI, false)));
		assertThat(odznak.pocet(kes)).isEqualTo(0);
		naEdt(() -> odznak.onEvent(new KeskyNactenyEvent(bag(kes))));
		assertThat(cekajici).hasSize(1);
		naEdt(() -> odznak.onEvent(new FotkyKNalezuEvent(NastaveniFotekKNalezu.VYCHOZI, true)));
		assertThat(cekajici).hasSize(2);
	}

	@Test
	public void bublinaAzSFotkami() throws Exception {
		final Kes kes = PravidloNalezuTest.kes("Traditional Cache", EKesVztah.FOUND, "2026-06-01", null);
		when(katalog.kNalezu(any(), any(), anyDouble(), any())).thenReturn(FotkyUNalezuTest.seznam(8));
		final int[] obnoveno = new int[1];
		naEdt(() -> assertThat(odznak.bublina(kes, MAPA, () -> obnoveno[0]++)).isNull());
		naEdt(() -> {});
		assertThat(obnoveno[0]).isEqualTo(1);
		naEdt(() -> {
			final IkonaPruhuFotek ikona = (IkonaPruhuFotek) odznak.bublina(kes, MAPA, () -> {});
			assertThat(ikona.ukazanych()).isEqualTo(8);
			assertThat(ikona.dalsich()).isEqualTo(0);
			assertThat(odznak.popis(kes)).isEqualTo("Fotky z nálezu: 8 fotek");
		});
		verify(katalog, times(1)).kNalezu(any(), any(), anyDouble(), any());
	}

	/** Najetí na odznak zvýrazní fotky s polohou na místě pořízení a za fotky bez polohy keš; před načtením fotek nic. */
	@Test
	public void zvyrazneniFotekNalezu() throws Exception {
		final Kes kes = PravidloNalezuTest.kes("Traditional Cache", EKesVztah.FOUND, "2026-06-01", null);
		final List<FotkaVKatalogu> fotky = new ArrayList<>(FotkyUNalezuTest.seznam(2));
		when(katalog.kNalezu(any(), any(), anyDouble(), any())).thenReturn(fotky);
		naEdt(() -> assertThat(odznak.zvyrazneni(kes)).isNull());
		naEdt(() -> odznak.bublina(kes, MAPA, () -> {}));
		naEdt(() -> {});
		final cz.geokuk.core.coordinates.Mou misto = fotky.get(0).poloha().toMou();
		assertThat(odznak.zvyrazneni(kes)).isEqualTo(new ZvyrazneniNaMape(List.of(misto, misto), List.of()));
		// Odznak jiné keše fotky z bubliny první nezvýrazní.
		final Kes jina = PravidloNalezuTest.kes("Traditional Cache", EKesVztah.FOUND, "2026-06-02", null);
		assertThat(odznak.zvyrazneni(jina)).isNull();
		fotky.add(new FotkaVKatalogu("/f/a.jpg", null, LocalDateTime.of(2026, 6, 1, 9, 5), null, 0, null));
		assertThat(OdznakFotek.zvyrazneni(kes, fotky)).isEqualTo(new ZvyrazneniNaMape(List.of(misto, misto), List.of(kes.getMainWpt().getMou())));
		assertThat(OdznakFotek.zvyrazneni(kes, fotky.subList(2, 3))).isEqualTo(new ZvyrazneniNaMape(List.of(), List.of(kes.getMainWpt().getMou())));
	}

	/** Bublina s načtenými fotkami rozepíše, kolik jich je bez polohy. */
	@Test
	public void popisBublinyRozepiseFotkyBezPolohy() throws Exception {
		final Kes kes = PravidloNalezuTest.kes("Traditional Cache", EKesVztah.FOUND, "2026-06-01", null);
		final List<FotkaVKatalogu> fotky = new ArrayList<>(FotkyUNalezuTest.seznam(4));
		fotky.add(new FotkaVKatalogu("/f/a.jpg", null, LocalDateTime.of(2026, 6, 1, 9, 5), null, 0, null));
		fotky.add(new FotkaVKatalogu("/f/b.jpg", null, LocalDateTime.of(2026, 6, 1, 9, 6), null, 0, null));
		when(katalog.kNalezu(any(), any(), anyDouble(), any())).thenReturn(fotky);
		naEdt(() -> odznak.bublina(kes, MAPA, () -> {}));
		naEdt(() -> {});
		assertThat(odznak.popis(kes)).isEqualTo("Fotky z nálezu: 6 fotek, 2 bez polohy");
	}

	/** Pod úzký náhled se „bez polohy · podle času“ zalomí na dva řádky, pod široký se vejde celé. */
	@Test
	public void znackaBezPolohyPodNahledem() {
		final java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(1, 1, java.awt.image.BufferedImage.TYPE_INT_RGB);
		final java.awt.Graphics2D g = img.createGraphics();
		final java.awt.FontMetrics fm = g.getFontMetrics(new java.awt.Font(java.awt.Font.SANS_SERIF, java.awt.Font.PLAIN, 10));
		g.dispose();
		assertThat(IkonaPruhuFotek.radkyPopisku(NahledyVPruhu.BEZ_POLOHY, fm, 64)).containsExactly("bez polohy", "podle času").inOrder();
		assertThat(IkonaPruhuFotek.radkyPopisku(NahledyVPruhu.BEZ_POLOHY, fm, 200)).containsExactly(NahledyVPruhu.BEZ_POLOHY);
		assertThat(IkonaPruhuFotek.radkyPopisku("10:00", fm, 64)).containsExactly("10:00");
		// Bublina s fotkou bez polohy má na popisky dva řádky.
		final List<FotkaVKatalogu> fotky = new ArrayList<>(FotkyUNalezuTest.seznam(2));
		final int sPolohou = new IkonaPruhuFotek(null, fotky, () -> {}, 64, MAPA).getIconHeight();
		fotky.add(new FotkaVKatalogu("/f/a.jpg", null, LocalDateTime.of(2026, 6, 1, 9, 5), null, 0, null));
		assertThat(new IkonaPruhuFotek(null, fotky, () -> {}, 64, MAPA).getIconHeight()).isGreaterThan(sPolohou);
	}

	/** Ctrl+kolečko nahoru náhledy zvětší, dolů zmenší, v mezích 64–200. */
	@Test
	public void koleckoMeniVelikostNahledu() {
		final Kes kes = PravidloNalezuTest.kes("Traditional Cache", EKesVztah.FOUND, "2026-06-01", null);
		assertThat(odznak.strana()).isEqualTo(IkonaPruhuFotek.VYCHOZI_STRANA);
		assertThat(odznak.kolecko(kes, -2)).isTrue();
		assertThat(odznak.strana()).isEqualTo(IkonaPruhuFotek.VYCHOZI_STRANA + 2 * IkonaPruhuFotek.KROK_STRANY);
		odznak.kolecko(kes, 100);
		assertThat(odznak.strana()).isEqualTo(IkonaPruhuFotek.NEJMENSI_STRANA);
		odznak.kolecko(kes, -100);
		assertThat(odznak.strana()).isEqualTo(IkonaPruhuFotek.NEJVETSI_STRANA);
	}

	@Test
	public void popiskyPruhu() {
		assertThat(IkonaPruhuFotek.popisek(new FotkaVKatalogu("/f/a.jpg", null, LocalDateTime.of(2026, 6, 1, 9, 5), null, 0, null))).isEqualTo("bez polohy · podle času");
		assertThat(IkonaPruhuFotek.popisek(FotkyUNalezuTest.seznam(1).get(0))).isEqualTo("10:00");
		assertThat(IkonaPruhuFotek.textDalsich(4)).isEqualTo("+4 další");
	}

	private static KesBag bag(final Kes kes) {
		final KesBag bag = new KesBag(new Genom());
		bag.add(kes.getMainWpt());
		bag.done();
		return bag;
	}
}
