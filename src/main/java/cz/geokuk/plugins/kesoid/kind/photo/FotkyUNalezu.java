package cz.geokuk.plugins.kesoid.kind.photo;

import java.awt.Rectangle;
import java.awt.Window;
import java.io.File;
import java.time.ZoneId;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;

import javax.swing.JComponent;
import javax.swing.SwingUtilities;

import cz.geokuk.core.coordinates.Wgs;
import cz.geokuk.core.program.MainFrameHolder;
import cz.geokuk.framework.AfterInjectInit;
import cz.geokuk.plugins.kesoid.KesBag;
import cz.geokuk.plugins.kesoid.Kesoid;
import cz.geokuk.plugins.kesoid.Wpt;
import cz.geokuk.plugins.kesoid.detail.PanelDetailuKese;
import cz.geokuk.plugins.kesoid.detail.PanelDetailuModel;
import cz.geokuk.plugins.kesoid.importek.KatalogFotek;
import cz.geokuk.plugins.kesoid.importek.KatalogFotek.FotkaVKatalogu;
import cz.geokuk.plugins.kesoid.kind.kes.Kes;
import cz.geokuk.plugins.kesoid.mvc.KeskyNactenyEvent;
import cz.geokuk.plugins.kesoid.mvc.KesoidUmisteniSouboruChangedEvent;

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

	private PanelDetailuModel model;
	private MainFrameHolder hlavniOkno;
	private FotkyKNalezuModel fotkyKNalezu;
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
	/** Počet otevření okénka; pozdě došlé „Také u“ staršího otevření se zahodí. */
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

	public void inject(final MainFrameHolder hlavniOkno) {
		this.hlavniOkno = hlavniOkno;
	}

	public void inject(final FotkyKNalezuModel fotkyKNalezu) {
		this.fotkyKNalezu = fotkyKNalezu;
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

	private void ukazOkno(final Kesoid kesoid, final List<FotkaVKatalogu> nalezene, final int index) {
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
		}
		final CasVuciNalezu vuci = kesoid instanceof final Kes kes ? PravidloNalezu.stred(kes, pasmo, nastaveni) : null;
		okno.ukaz(kesoid.getIdentifier() + " " + kesoid.getNazev(), nalezene, index, vuci);
		if (kesoid instanceof final Kes kes) {
			final OknoFotekNalezu o = okno;
			final int toto = ++otevreni;
			hledejTakeU(kes, nalezene, takeU -> {
				if (toto == otevreni && o.isVisible()) {
					o.setTakeU(takeU);
				}
			});
		}
	}

	/** Mimo vlákno Swingu zjistí, u kterých sousedních nálezů jsou fotky také, a předá to na vlákně Swingu. */
	void hledejTakeU(final Kes kes, final List<FotkaVKatalogu> fotkyKese, final Consumer<Map<String, String>> naEdt) {
		final KatalogFotek k = katalog;
		final Supplier<PoradiNalezu> pr = poradiProVypocet();
		naPozadi.execute(() -> {
			final Map<String, String> vysledek = takeU(kes, fotkyKese, pr.get(), k);
			SwingUtilities.invokeLater(() -> naEdt.accept(vysledek));
		});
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
