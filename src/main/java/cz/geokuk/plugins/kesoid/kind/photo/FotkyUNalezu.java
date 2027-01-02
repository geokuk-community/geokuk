package cz.geokuk.plugins.kesoid.kind.photo;

import java.awt.Rectangle;
import java.awt.Window;
import java.io.File;
import java.time.ZoneId;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.Supplier;

import javax.swing.JComponent;
import javax.swing.SwingUtilities;

import cz.geokuk.core.coord.PoziceModel;
import cz.geokuk.core.coord.VyrezModel;
import cz.geokuk.core.coordinates.Wgs;
import cz.geokuk.core.program.MainFrameHolder;
import cz.geokuk.framework.AfterInjectInit;
import cz.geokuk.plugins.kesoid.KesBag;
import cz.geokuk.plugins.kesoid.Kesoid;
import cz.geokuk.plugins.kesoid.OdznakKesoiduModel;
import cz.geokuk.plugins.kesoid.Wpt;
import cz.geokuk.plugins.kesoid.detail.PanelDetailuKese;
import cz.geokuk.plugins.kesoid.detail.PanelDetailuModel;
import cz.geokuk.plugins.kesoid.importek.KatalogFotek;
import cz.geokuk.plugins.kesoid.importek.KatalogFotek.FotkaVKatalogu;
import cz.geokuk.plugins.kesoid.kind.kes.Kes;
import cz.geokuk.plugins.kesoid.mvc.KeskyNactenyEvent;
import cz.geokuk.plugins.kesoid.mvc.KesoidUmisteniSouboruChangedEvent;
import cz.geokuk.util.process.BrowserOpener;

/**
 * Fotky pořízené kolem nálezu keše: řádek v detailu keše a okénko fotek, které otevře detail i odznak fotek na mapě. Fotky se hledají v indexu fotek mimo vlákno
 * Swingu.
 */
public class FotkyUNalezu implements PanelDetailuKese, AfterInjectInit {

	private final NahledyFotek nahledy;
	KatalogFotek katalog = new KatalogFotek();
	ZoneId pasmo = ZoneId.systemDefault();
	/** Kde se hledá; jedno vlákno, novější hledání čeká za starším. */
	Executor naPozadi = Executors.newSingleThreadExecutor(r -> {
		final Thread t = new Thread(r, "Fotky u nálezu");
		t.setDaemon(true);
		return t;
	});
	/** Otevření okénka s fotkami keše; nahraditelné v testech. */
	OtevreniOkna otevreniOkna = this::ukazOkno;

	interface OtevreniOkna {
		void otevri(Kesoid kes, List<FotkaVKatalogu> fotky, int index);
	}

	/** Otevření okénka kolem fotky z mapy; nahraditelné v testech. */
	OtevreniKolemFotky otevreniKolemFotky = this::ukazKolemFotky;

	interface OtevreniKolemFotky {
		void otevri(Photo fotka, KolemFotky kolem);
	}

	/**
	 * Fotky kolem fotky z mapy.
	 *
	 * @param fotka
	 *            fotka z mapy, jak je v indexu
	 * @param vychozi
	 *            fotky výchozího zúžení
	 * @param vsechny
	 *            fotky intervalu z nastavení
	 * @param fotkyDne
	 *            fotky dne fotky pro volbu „Celý den“
	 */
	record KolemFotky(FotkaVKatalogu fotka, List<FotkaVKatalogu> vychozi, List<FotkaVKatalogu> vsechny, List<FotkaVKatalogu> fotkyDne, ZuzeniFotek zuzeni) {}

	private PanelDetailuModel model;
	private OdznakKesoiduModel odznakModel;
	/** Keš, jejíž fotky ukazuje okénko. */
	private Kesoid vOkne;
	private MainFrameHolder hlavniOkno;
	private FotkyKNalezuModel fotkyKNalezu;
	private PoziceModel poziceModel;
	private VyrezModel vyrezModel;
	private JFotkyUNalezu panel;
	private OknoFotekNalezu okno;
	private NastaveniFotekKNalezu nastaveni = NastaveniFotekKNalezu.VYCHOZI;
	private List<File> slozky;
	/** Složky zdrojů fotek, které se teprve poprvé čtou; jejich fotky se neukazují. */
	private List<File> nedoctene = List.of();
	/** Keše posledního načtení, z nich pořadí nálezů. */
	private List<Kesoid> kesoidy = List.of();
	/** Pořadí nálezů pro {@link #kesoidy}, {@link #nastaveni} a {@link #pasmo}; null = spočítat znovu. */
	private volatile PoradiNalezu poradi;
	/** Počet otevření okénka; pozdě došlé rozšíření staršího otevření se zahodí. */
	private int otevreni;
	/** Keš, ke které patří {@link #fotky}, nebo ke které se hledají. */
	private Kesoid zobrazena;
	private Wpt posledni;
	/** Null = hledá se nebo keš žádné nemá. */
	private List<FotkaVKatalogu> fotky;
	/** Zvýší se s každým hledáním pro detail, starší výsledek se zahodí. */
	private volatile int hledani;

	FotkyUNalezu(final NahledyFotek nahledy) {
		this.nahledy = nahledy;
	}

	public void inject(final PanelDetailuModel model) {
		this.model = model;
	}

	public void inject(final OdznakKesoiduModel odznakModel) {
		this.odznakModel = odznakModel;
	}

	public void inject(final MainFrameHolder hlavniOkno) {
		this.hlavniOkno = hlavniOkno;
	}

	public void inject(final FotkyKNalezuModel fotkyKNalezu) {
		this.fotkyKNalezu = fotkyKNalezu;
	}

	public void inject(final PoziceModel poziceModel) {
		this.poziceModel = poziceModel;
	}

	public void inject(final VyrezModel vyrezModel) {
		this.vyrezModel = vyrezModel;
	}

	@Override
	public void initAfterInject() {
		model.nastav(this);
	}

	public void onEvent(final FotkyKNalezuEvent event) {
		if (event.getNastaveni().equals(nastaveni)) {
			return;
		}
		nastaveni = event.getNastaveni();
		poradi = null;
		zobrazena = null;
		if (posledni != null && panel != null) {
			napln(posledni);
		}
	}

	public void onEvent(final KesoidUmisteniSouboruChangedEvent event) {
		final List<File> nove = KatalogFotek.slozkyFotek(event.getUmisteniSouboru());
		if (nove.equals(slozky)) {
			return;
		}
		slozky = nove;
		nastavKatalog();
	}

	public void onEvent(final KeskyNactenyEvent event) {
		final KesBag bag = event.getVsechny();
		if (bag != null && bag.getKesoidy() != kesoidy) {
			kesoidy = bag.getKesoidy();
			poradi = null;
		}
		if (bag == null || bag.getNedocteneZdrojeFotek().equals(nedoctene)) {
			return;
		}
		nedoctene = bag.getNedocteneZdrojeFotek();
		nastavKatalog();
	}

	private void nastavKatalog() {
		if (slozky == null) {
			return;
		}
		katalog.setSlozky(slozky, nedoctene);
		zobrazena = null;
		if (posledni != null && panel != null) {
			napln(posledni);
		}
	}

	NastaveniFotekKNalezu nastaveni() {
		return nastaveni;
	}

	@Override
	public JComponent komponenta() {
		if (panel == null) {
			panel = new JFotkyUNalezu(() -> {
				if (zobrazena != null && fotky != null && !fotky.isEmpty()) {
					otevreniOkna.otevri(zobrazena, fotky, 0);
				}
			});
		}
		return panel;
	}

	@Override
	public void napln(final Wpt wpt) {
		komponenta();
		posledni = wpt;
		final Kesoid kesoid = wpt.getKesoid();
		if (kesoid == zobrazena) {
			if (fotky != null) {
				panel.ukaz(fotky);
			}
			return;
		}
		zobrazena = kesoid;
		fotky = null;
		final int toto = ++hledani;
		panel.ukaz(List.of());
		hledej(kesoid, () -> toto == hledani, nalezene -> {
			if (toto == hledani) {
				fotky = nalezene;
				panel.ukaz(nalezene);
			}
		});
	}

	/** Najde fotky k nálezu keše mimo vlákno Swingu a předá je na vlákně Swingu; u nenalezené keše nic nepředá. */
	void hledej(final Kesoid kesoid, final Consumer<List<FotkaVKatalogu>> naEdt) {
		hledej(kesoid, () -> true, naEdt);
	}

	/** Jako {@link #hledej(Kesoid, Consumer)}, ale když {@code jesteTreba} na pozadí řekne ne, katalog se nečte a nic se nepředá. */
	void hledej(final Kesoid kesoid, final BooleanSupplier jesteTreba, final Consumer<List<FotkaVKatalogu>> naEdt) {
		if (!(kesoid instanceof final Kes kes) || kes.getMainWpt() == null) {
			return;
		}
		final KatalogFotek k = katalog;
		final Supplier<PoradiNalezu> pr = poradiProVypocet();
		naPozadi.execute(() -> {
			if (!jesteTreba.getAsBoolean()) {
				return;
			}
			final PravidloNalezu p = pr.get().pravidlo(kes);
			if (p == null) {
				return;
			}
			final List<FotkaVKatalogu> nalezene = k.kNalezu(kes.getMainWpt().getWgs(), p.okno(), p.metru(), p.oknoBezPolohy());
			SwingUtilities.invokeLater(() -> naEdt.accept(nalezene));
		});
	}

	/** Pořadí nálezů ze stavu na vlákně Swingu; spočítá se až na pozadí a jen jednou pro stejné keše a nastavení. */
	private Supplier<PoradiNalezu> poradiProVypocet() {
		final PoradiNalezu hotove = poradi;
		if (hotove != null) {
			return () -> hotove;
		}
		final List<Kesoid> k = kesoidy;
		final NastaveniFotekKNalezu n = nastaveni;
		final ZoneId z = pasmo;
		return () -> {
			final PoradiNalezu nove = new PoradiNalezu(k, n, z);
			SwingUtilities.invokeLater(() -> {
				if (kesoidy == k && nastaveni.equals(n) && pasmo.equals(z)) {
					poradi = nove;
				}
			});
			return nove;
		};
	}

	/** Najde fotky k nálezu keše a otevře je v okénku. */
	public void otevriOkno(final Kesoid kesoid) {
		hledej(kesoid, nalezene -> {
			if (!nalezene.isEmpty()) {
				otevreniOkna.otevri(kesoid, nalezene, 0);
			}
		});
	}

	/** Najde fotky kolem fotky z mapy mimo vlákno Swingu a otevře je v okénku. */
	public void otevriFotku(final Photo fotka) {
		final KatalogFotek k = katalog;
		final Supplier<PoradiNalezu> pr = poradiProVypocet();
		final NastaveniFotekKNalezu n = nastaveni;
		final FotkaVKatalogu sama = fotkaZMapy(fotka);
		naPozadi.execute(() -> {
			final KolemFotky kolem = kolemFotky(sama, pr.get(), k, n);
			SwingUtilities.invokeLater(() -> otevreniKolemFotky.otevri(fotka, kolem));
		});
	}

	static FotkaVKatalogu fotkaZMapy(final Photo fotka) {
		final Wgs poloha = fotka.getMainWpt() == null ? null : fotka.getMainWpt().getWgs();
		return new FotkaVKatalogu(fotka.getIdentifier(), poloha, fotka.getPorizeno(), null, fotka.getOrientace(), null);
	}

	/** Fotky kolem fotky podle času pořízení, bez ohledu na místo; fotka bez času jen sama. */
	static KolemFotky kolemFotky(final FotkaVKatalogu fotka, final PoradiNalezu poradi, final KatalogFotek katalog, final NastaveniFotekKNalezu nastaveni) {
		final ZuzeniFotek zuzeni = ZuzeniFotek.kolemFotky(fotka.porizeno(), poradi, nastaveni);
		if (zuzeni.volby().isEmpty()) {
			return new KolemFotky(fotka, List.of(fotka), List.of(fotka), List.of(), zuzeni);
		}
		final List<FotkaVKatalogu> vsechny = sFotkou(katalog.vCase(zuzeni.osa().rozsah()), fotka);
		final List<FotkaVKatalogu> dne = sFotkou(katalog.vCase(zuzeni.osaDne().rozsah()), fotka);
		final FotkaVKatalogu vIndexu = vsechny.stream().filter(f -> f.cesta().equals(fotka.cesta())).findFirst().orElse(fotka);
		return new KolemFotky(vIndexu, zuzeni.volby().get(0).vyber(vsechny), vsechny, dne, zuzeni);
	}

	/** Fotky podle času, s fotkou z mapy i tehdy, když v indexu ještě není. */
	private static List<FotkaVKatalogu> sFotkou(final List<FotkaVKatalogu> fotky, final FotkaVKatalogu fotka) {
		if (fotky.stream().anyMatch(f -> f.cesta().equals(fotka.cesta()))) {
			return fotky;
		}
		final List<FotkaVKatalogu> vysledek = new ArrayList<>(fotky);
		vysledek.add(fotka);
		vysledek.sort(Comparator.comparing(FotkaVKatalogu::porizeno, Comparator.nullsLast(Comparator.naturalOrder())));
		return vysledek;
	}

	private void ukazKolemFotky(final Photo photo, final KolemFotky kolem) {
		zalozOkno();
		vOkne = null;
		otevreni++;
		int index = 0;
		for (int i = 0; i < kolem.vychozi().size(); i++) {
			if (kolem.vychozi().get(i).cesta().equals(kolem.fotka().cesta())) {
				index = i;
			}
		}
		final String jmeno = photo.getMainWpt() == null ? photo.getIdentifier() : photo.getMainWpt().getName();
		final String cas = photo.casPorizeni();
		final CasVuciNalezu vuci = kolem.fotka().porizeno() == null ? null : new CasVuciNalezu(kolem.fotka().porizeno(), null, OknoFotekNalezu.FOTKY_Z_MAPY);
		okno.ukazKolemFotky(cas == null ? jmeno : cas + ": " + jmeno, kolem.vychozi(), index, vuci);
		if (!kolem.zuzeni().volby().isEmpty()) {
			okno.setRozsireni(kolem.vsechny(), kolem.fotkyDne(), kolem.zuzeni(), Map.of());
		}
	}

	private void zalozOkno() {
		if (okno == null) {
			final Window vlastnik = hlavniOkno == null ? null : hlavniOkno.getMainFrame();
			final FotkyKNalezuModel m = fotkyKNalezu;
			okno = new OknoFotekNalezu(vlastnik, nahledy, m == null ? OknoFotekNalezu.Ulozeni.ZADNE : new OknoFotekNalezu.Ulozeni() {
				@Override
				public Rectangle nacti() {
					return m.getUmisteniProhlizece();
				}

				@Override
				public void uloz(final Rectangle umisteni) {
					m.setUmisteniProhlizece(umisteni);
				}
			});
			okno.setAkceKarty(akceKarty());
			okno.priVyberu(fotka -> {
				if (odznakModel != null) {
					odznakModel.zvyrazni(fotka == null || vOkne == null ? null : OdznakFotek.zvyrazneni(vOkne, List.of(fotka)));
				}
			});
		}
	}

	private void ukazOkno(final Kesoid kesoid, final List<FotkaVKatalogu> nalezene, final int index) {
		zalozOkno();
		vOkne = kesoid;
		final CasVuciNalezu vuci = kesoid instanceof final Kes kes ? PravidloNalezu.stred(kes, pasmo, nastaveni) : null;
		okno.ukaz(kesoid.getIdentifier() + " " + kesoid.getNazev(), nalezene, index, vuci);
		if (kesoid instanceof final Kes kes) {
			final OknoFotekNalezu o = okno;
			final int toto = ++otevreni;
			hledejRozsireni(kes, nalezene, r -> {
				if (toto == otevreni && o.isVisible()) {
					o.setRozsireni(r.vsechny(), r.fotkyDne(), r.zuzeni(), r.takeU());
				}
			});
		}
	}

	/** Karta keše z osy okénka: fotky jiné keše v tomtéž okénku, vystředění mapy a listing. */
	JKartaKese.Akce akceKarty() {
		return new JKartaKese.Akce() {
			@Override
			public void fotky(final Kes kes) {
				otevriOkno(kes);
			}

			@Override
			public void naMape(final Kes kes) {
				if (poziceModel != null && vyrezModel != null && kes.getMainWpt() != null) {
					poziceModel.setPoziceNaObjekt(kes.getMainWpt());
					vyrezModel.vystredovatNaPozici();
				}
			}

			@Override
			public void listing(final Kes kes) {
				BrowserOpener.displayURL(kes.getUrlShow());
			}

			@Override
			public void pocetFotek(final Kes kes, final IntConsumer naEdt) {
				hledej(kes, nalezene -> naEdt.accept(nalezene.size()));
			}
		};
	}

	/** Fotky celého intervalu nálezu (pro zúžení v okénku), všechny fotky dne nálezu, zúžení a sousední keše, u kterých jsou fotky také. */
	record Rozsireni(List<FotkaVKatalogu> vsechny, List<FotkaVKatalogu> fotkyDne, ZuzeniFotek zuzeni, Map<String, String> takeU) {}

	/** Mimo vlákno Swingu najde {@link Rozsireni} k fotkám nálezu a předá ho na vlákně Swingu. */
	void hledejRozsireni(final Kes kes, final List<FotkaVKatalogu> nalezene, final Consumer<Rozsireni> naEdt) {
		final KatalogFotek k = katalog;
		final Supplier<PoradiNalezu> pr = poradiProVypocet();
		final NastaveniFotekKNalezu n = nastaveni;
		final ZoneId z = pasmo;
		naPozadi.execute(() -> {
			final Rozsireni vysledek = rozsireni(kes, nalezene, pr.get(), k, n, z);
			SwingUtilities.invokeLater(() -> naEdt.accept(vysledek));
		});
	}

	static Rozsireni rozsireni(final Kes kes, final List<FotkaVKatalogu> nalezene, final PoradiNalezu poradi, final KatalogFotek katalog, final NastaveniFotekKNalezu nastaveni,
			final ZoneId pasmo) {
		final ZuzeniFotek zuzeni = kes.getMainWpt() == null ? ZuzeniFotek.ZADNE : ZuzeniFotek.pro(kes, poradi, pasmo, nastaveni);
		List<FotkaVKatalogu> vsechny = nalezene;
		if (!zuzeni.volby().isEmpty()) {
			final PravidloNalezu cele = PravidloNalezu.pro(kes, pasmo, nastaveni);
			vsechny = katalog.kNalezu(kes.getMainWpt().getWgs(), cele.okno(), cele.metru(), cele.oknoBezPolohy());
		}
		final List<FotkaVKatalogu> dne = zuzeni.osaDne() == null ? List.of() : katalog.vCase(zuzeni.osaDne().rozsah());
		return new Rozsireni(vsechny, dne, zuzeni, takeU(kes, vsechny, poradi, katalog));
	}

	/** Cesta fotky → sousední keše (předchozí a další nález), u kterých je fotka také. */
	static Map<String, String> takeU(final Kes kes, final List<FotkaVKatalogu> fotkyKese, final PoradiNalezu poradi, final KatalogFotek katalog) {
		final Set<String> cesty = new HashSet<>();
		fotkyKese.forEach(f -> cesty.add(f.cesta()));
		final Map<String, String> vysledek = new HashMap<>();
		for (final Kes soused : poradi.sousede(kes)) {
			final PravidloNalezu p = soused.getMainWpt() == null ? null : poradi.pravidlo(soused);
			if (p == null) {
				continue;
			}
			for (final FotkaVKatalogu f : katalog.kNalezu(soused.getMainWpt().getWgs(), p.okno(), p.metru(), p.oknoBezPolohy())) {
				if (cesty.contains(f.cesta())) {
					vysledek.merge(f.cesta(), soused.getIdentifier() + " " + soused.getNazev(), (a, b) -> a + ", " + b);
				}
			}
		}
		return vysledek;
	}

	/** Pro testy; null, dokud se okénko neotevřelo. */
	OknoFotekNalezu okno() {
		return okno;
	}

	/** Pro testy. */
	JFotkyUNalezu panel() {
		return panel;
	}
}
