package cz.geokuk.plugins.kesoid.kind.photo;

import java.io.File;
import java.time.ZoneId;
import java.util.*;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

import java.awt.Dimension;

import javax.swing.Icon;
import javax.swing.SwingUtilities;

import cz.geokuk.framework.AfterInjectInit;
import cz.geokuk.plugins.kesoid.*;
import cz.geokuk.plugins.kesoid.importek.KatalogFotek;
import cz.geokuk.plugins.kesoid.importek.KatalogFotek.FotkaVKatalogu;
import cz.geokuk.plugins.kesoid.importek.KatalogFotek.VytahFotek;
import cz.geokuk.plugins.kesoid.kind.kes.Kes;
import cz.geokuk.plugins.kesoid.mvc.KesoidUmisteniSouboruChangedEvent;
import cz.geokuk.plugins.kesoid.mvc.KeskyNactenyEvent;

/**
 * Odznak fotek: počet fotek z nálezu u nalezených keší na mapě. Počty se počítají z celého indexu fotek jedním průchodem na pozadí po načtení keší a po změně
 * nastavení, ne dotazem na každou keš.
 */
public class OdznakFotek implements OdznakKesoidu, AfterInjectInit {

	private final NahledyFotek nahledy;
	private final FotkyUNalezu fotkyUNalezu;
	KatalogFotek katalog = new KatalogFotek();
	ZoneId pasmo = ZoneId.systemDefault();
	/** Kde se počítá; jedno vlákno, novější výpočet čeká za starším. */
	Executor naPozadi = Executors.newSingleThreadExecutor(r -> {
		final Thread t = new Thread(r, "Odznak fotek");
		t.setDaemon(true);
		t.setPriority(Thread.MIN_PRIORITY);
		return t;
	});

	private OdznakKesoiduModel model;
	private FotkyKNalezuModel fotkyKNalezu;
	/** Strana náhledů v bublině, když není model (testy). */
	private int strana = IkonaPruhuFotek.VYCHOZI_STRANA;
	private Map<Kesoid, Integer> pocty = Map.of();
	private boolean zapnuto = true;
	private NastaveniFotekKNalezu nastaveni = NastaveniFotekKNalezu.VYCHOZI;
	private KesBag kese;
	private List<File> slozky;
	/** Složky zdrojů fotek, které se teprve poprvé čtou; jejich fotky se nepočítají. */
	private List<File> nedoctene = List.of();
	/** Počty patří k tomuto bagu a nastavení; null = ještě nespočítané. */
	private KesBag spocitaneKese;
	private NastaveniFotekKNalezu spocitaneNastaveni;
	/** Zvýší se s každým výpočtem; starší výpočet se přeskočí nebo jeho výsledek zahodí. */
	private final AtomicInteger vypocet = new AtomicInteger();
	private volatile Kesoid bublinaKes;
	private List<FotkaVKatalogu> bublinaFotky;

	OdznakFotek(final NahledyFotek nahledy, final FotkyUNalezu fotkyUNalezu) {
		this.nahledy = nahledy;
		this.fotkyUNalezu = fotkyUNalezu;
	}

	public void inject(final OdznakKesoiduModel model) {
		this.model = model;
	}

	public void inject(final FotkyKNalezuModel fotkyKNalezu) {
		this.fotkyKNalezu = fotkyKNalezu;
	}

	@Override
	public void initAfterInject() {
		model.nastav(this);
	}

	public void onEvent(final KeskyNactenyEvent event) {
		if (event.getVsechny() == null || event.getVsechny() == kese) {
			return;
		}
		kese = event.getVsechny();
		if (!kese.getNedocteneZdrojeFotek().equals(nedoctene)) {
			nedoctene = kese.getNedocteneZdrojeFotek();
			nastavKatalog();
		}
		pocty = Map.of();
		bublinaKes = null;
		prepocitej();
	}

	public void onEvent(final KesoidUmisteniSouboruChangedEvent event) {
		final List<File> nove = KatalogFotek.slozkyFotek(event.getUmisteniSouboru());
		if (nove.equals(slozky)) {
			return;
		}
		slozky = nove;
		nastavKatalog();
		spocitaneKese = null;
		bublinaKes = null;
		prepocitej();
	}

	public void onEvent(final FotkyKNalezuEvent event) {
		final boolean zmenaZapnuti = event.isOdznak() != zapnuto;
		zapnuto = event.isOdznak();
		if (!event.getNastaveni().equals(nastaveni)) {
			nastaveni = event.getNastaveni();
			bublinaKes = null;
		}
		prepocitej();
		if (zmenaZapnuti) {
			model.zmena();
		}
	}

	private void nastavKatalog() {
		if (slozky != null) {
			katalog.setSlozky(slozky, nedoctene);
		}
	}

	/** Spočítá počty na pozadí, když jsou odznaky zapnuté a od posledního výpočtu se změnily keše nebo nastavení. */
	private void prepocitej() {
		final KesBag bag = kese;
		if (!zapnuto || bag == null || bag == spocitaneKese && nastaveni.equals(spocitaneNastaveni)) {
			return;
		}
		spocitaneKese = bag;
		spocitaneNastaveni = nastaveni;
		final int toto = vypocet.incrementAndGet();
		final List<Kesoid> kesoidy = bag.getKesoidy();
		final NastaveniFotekKNalezu n = nastaveni;
		final KatalogFotek k = katalog;
		final ZoneId z = pasmo;
		naPozadi.execute(() -> {
			if (toto != vypocet.get()) {
				return;
			}
			final Map<Kesoid, Integer> nove = spocitej(kesoidy, k.vytah(), n, z);
			SwingUtilities.invokeLater(() -> {
				if (toto == vypocet.get()) {
					pocty = nove;
					model.zmena();
				}
			});
		});
	}

	/** Počty fotek z nálezu nalezených keší; keše bez fotek v mapě nejsou. */
	static Map<Kesoid, Integer> spocitej(final List<Kesoid> kesoidy, final VytahFotek vytah, final NastaveniFotekKNalezu nastaveni, final ZoneId pasmo) {
		final Map<Kesoid, Integer> vysledek = new HashMap<>();
		if (vytah.velikost() == 0) {
			return vysledek;
		}
		final PoradiNalezu poradi = new PoradiNalezu(kesoidy, nastaveni, pasmo);
		for (final Kesoid kesoid : kesoidy) {
			if (kesoid instanceof final Kes kes && kes.getVztah() == EKesVztah.FOUND && kes.getMainWpt() != null) {
				final PravidloNalezu p = poradi.pravidlo(kes);
				if (p != null) {
					final int n = vytah.pocetKNalezu(kes.getMainWpt().getWgs(), p.okno(), p.metru(), p.oknoBezPolohy());
					if (n > 0) {
						vysledek.put(kes, n);
					}
				}
			}
		}
		return vysledek;
	}

	@Override
	public int pocet(final Kesoid kesoid) {
		if (!zapnuto) {
			return 0;
		}
		final Integer n = pocty.get(kesoid);
		return n == null ? 0 : n;
	}

	@Override
	public String popis(final Kesoid kesoid) {
		if (kesoid == bublinaKes && bublinaFotky != null && !bublinaFotky.isEmpty()) {
			return "Fotky z nálezu: " + NahledyVPruhu.rozpis(bublinaFotky);
		}
		return "Fotky z nálezu (" + pocet(kesoid) + ")";
	}

	@Override
	public Icon bublina(final Kesoid kesoid, final Dimension mapa, final Runnable poNacteni) {
		if (kesoid != bublinaKes) {
			bublinaKes = kesoid;
			bublinaFotky = null;
			fotkyUNalezu.hledej(kesoid, () -> bublinaKes == kesoid, fotky -> {
				if (bublinaKes == kesoid) {
					bublinaFotky = fotky;
					poNacteni.run();
				}
			});
			return null;
		}
		return bublinaFotky == null || bublinaFotky.isEmpty() ? null : new IkonaPruhuFotek(nahledy, bublinaFotky, poNacteni, strana(), mapa);
	}

	/** Ctrl+kolečko nad odznakem mění velikost náhledů v bublině. */
	@Override
	public boolean kolecko(final Kesoid kesoid, final int zuby) {
		final int nova = IkonaPruhuFotek.omezStranu(strana() - zuby * IkonaPruhuFotek.KROK_STRANY);
		if (fotkyKNalezu != null) {
			fotkyKNalezu.setStranaBubliny(nova);
		} else {
			strana = nova;
		}
		return true;
	}

	int strana() {
		return fotkyKNalezu != null ? fotkyKNalezu.getStranaBubliny() : strana;
	}

	@Override
	public ZvyrazneniNaMape zvyrazneni(final Kesoid kesoid) {
		return kesoid == bublinaKes && bublinaFotky != null ? zvyrazneni(kesoid, bublinaFotky) : null;
	}

	/** Fotky s polohou se zvýrazní na místě pořízení, za fotky bez polohy keš. */
	static ZvyrazneniNaMape zvyrazneni(final Kesoid kesoid, final List<FotkaVKatalogu> fotky) {
		final List<cz.geokuk.core.coordinates.Mou> body = new ArrayList<>();
		boolean bezPolohy = false;
		for (final FotkaVKatalogu f : fotky) {
			if (f.poloha() != null) {
				body.add(f.poloha().toMou());
			} else {
				bezPolohy = true;
			}
		}
		final Wpt w = kesoid.getMainWpt();
		final boolean kes = bezPolohy && w != null && !w.hasEmptyCoords();
		return new ZvyrazneniNaMape(body, kes ? List.of(w.getMou()) : List.of());
	}

	@Override
	public void otevri(final Kesoid kesoid) {
		fotkyUNalezu.otevriOkno(kesoid);
	}
}
