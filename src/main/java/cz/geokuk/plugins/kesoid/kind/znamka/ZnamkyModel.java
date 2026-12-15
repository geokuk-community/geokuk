package cz.geokuk.plugins.kesoid.kind.znamka;

import java.time.Clock;
import java.time.Duration;
import java.util.concurrent.ExecutionException;

import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.Timer;

import cz.geokuk.core.onoffline.OnofflineModelChangeEvent;
import cz.geokuk.core.program.FConst;
import cz.geokuk.framework.Model0;
import cz.geokuk.plugins.kesoid.mvc.KesoidUmisteniSouboru;
import cz.geokuk.util.net.ConditionalGet;
import lombok.extern.slf4j.Slf4j;

/**
 * Stahování feedu turistických známek. Feed se stáhne, když načtení najde sbírku a program je v online režimu; pak jednou za den. Po stažení nic nevolá:
 * kořen {@code data/znamky} sleduje sken načítání a změnu feedu najde sám. Bez sbírky se nic nestahuje ani nezakládá.
 */
@Slf4j
public class ZnamkyModel extends Model0 {

	private static final int PERIODA_CASOVACE_MS = (int) Duration.ofHours(1).toMillis();
	private static final long MAX_VELIKOST = 64L * 1024 * 1024;

	private final SpravaFeeduZnamek sprava;
	private final Clock hodiny;
	private boolean online;
	/** Načtení našlo sbírku; null = ještě nevíme. */
	private Boolean sbirka;
	private boolean bezi;
	private Timer casovac;

	public ZnamkyModel() {
		this(new SpravaFeeduZnamek(KesoidUmisteniSouboru.ZNAMKY_DIR.toPath(),
				new ConditionalGet("Geokuk/" + FConst.VERSION + " (" + FConst.WEB_PAGE_URL + ")", Duration.ofSeconds(60), MAX_VELIKOST)::fetch), Clock.systemUTC());
	}

	ZnamkyModel(final SpravaFeeduZnamek sprava, final Clock hodiny) {
		this.sprava = sprava;
		this.hodiny = hodiny;
	}

	@Override
	protected void initAndFire() {
		casovac = new Timer(PERIODA_CASOVACE_MS, e -> tik());
		casovac.start();
	}

	public void onEvent(final OnofflineModelChangeEvent event) {
		online = event.isOnlineMOde();
		tik();
	}

	/** Výsledek načtení kešoidů; volá ho procák z vlákna načítání. */
	void hlaseniZNacteni(final ZnamkaProcak.Vysledek vysledek) {
		SwingUtilities.invokeLater(() -> hlaseni(vysledek));
	}

	void hlaseni(final ZnamkaProcak.Vysledek vysledek) {
		sbirka = vysledek.sbirka();
		if (sprava.hlaseni(vysledek.sbirka(), hodiny.instant()) && online) {
			zkontroluj();
		}
	}

	void tik() {
		if (Boolean.TRUE.equals(sbirka) && online && sprava.potrebaKontroly(hodiny.instant())) {
			zkontroluj();
		}
	}

	private void zkontroluj() {
		if (bezi) {
			return;
		}
		bezi = true;
		new SwingWorker<Boolean, Void>() {
			@Override
			protected Boolean doInBackground() throws Exception {
				return sprava.stahni(hodiny.instant());
			}

			@Override
			protected void done() {
				bezi = false;
				try {
					get();
				} catch (final ExecutionException e) {
					// Další pokus s časovačem za hodinu.
					log.info("Feed turistických známek nejde stáhnout: {}", e.getCause() == null ? e.toString() : e.getCause().toString());
				} catch (final InterruptedException e) {
					Thread.currentThread().interrupt();
				}
			}
		}.execute();
	}

	/** Jen pro testy. */
	boolean isBezi() {
		return bezi;
	}
}
