package cz.geokuk.plugins.kesoid.kind.photo;

import java.time.ZoneId;
import java.util.List;
import java.util.concurrent.*;

import javax.swing.JComponent;
import javax.swing.SwingUtilities;

import cz.geokuk.core.coordinates.Wgs;
import cz.geokuk.framework.AfterInjectInit;
import cz.geokuk.plugins.kesoid.Kesoid;
import cz.geokuk.plugins.kesoid.Wpt;
import cz.geokuk.plugins.kesoid.detail.PanelDetailuKese;
import cz.geokuk.plugins.kesoid.detail.PanelDetailuModel;
import cz.geokuk.plugins.kesoid.importek.KatalogFotek;
import cz.geokuk.plugins.kesoid.importek.KatalogFotek.FotkaVKatalogu;
import cz.geokuk.plugins.kesoid.kind.kes.Kes;

/** Pruh fotek pořízených kolem nálezu keše v detailu keše. Fotky se hledají v indexu fotek jen pro zobrazenou keš, mimo vlákno Swingu. */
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

	private PanelDetailuModel model;
	private JFotkyUNalezu panel;
	/** Keš, ke které patří {@link #fotky}, nebo ke které se hledají. */
	private Kesoid zobrazena;
	/** Null = hledá se nebo keš žádné nemá. */
	private List<FotkaVKatalogu> fotky;
	private int sirka = Integer.MAX_VALUE;
	/** Zvýší se s každým hledáním, starší výsledek se zahodí. */
	private int hledani;

	FotkyUNalezu(final NahledyFotek nahledy) {
		this.nahledy = nahledy;
	}

	public void inject(final PanelDetailuModel model) {
		this.model = model;
	}

	@Override
	public void initAfterInject() {
		model.nastav(this);
	}

	@Override
	public JComponent komponenta() {
		if (panel == null) {
			panel = new JFotkyUNalezu(nahledy);
		}
		return panel;
	}

	@Override
	public void napln(final Wpt wpt, final int nejvetsiSirka) {
		komponenta();
		sirka = nejvetsiSirka;
		final Kesoid kesoid = wpt.getKesoid();
		if (kesoid == zobrazena) {
			if (fotky != null) {
				panel.ukaz(fotky, sirka);
			}
			return;
		}
		zobrazena = kesoid;
		fotky = null;
		final int toto = ++hledani;
		panel.ukaz(List.of(), sirka);
		final PravidloNalezu p = kesoid instanceof final Kes kes ? PravidloNalezu.pro(kes, pasmo) : null;
		if (p == null) {
			return;
		}
		final Wgs bod = kesoid.getMainWpt().getWgs();
		final KatalogFotek k = katalog;
		naPozadi.execute(() -> {
			final List<FotkaVKatalogu> nalezene = k.kNalezu(bod, p.den(), p.dni(), p.metru(), p.dniBezPolohy());
			SwingUtilities.invokeLater(() -> {
				if (toto == hledani) {
					fotky = nalezene;
					panel.ukaz(nalezene, sirka);
				}
			});
		});
	}

	/** Pro testy. */
	JFotkyUNalezu panel() {
		return panel;
	}
}
