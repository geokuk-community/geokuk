package cz.geokuk.plugins.kesoid.importek;

import java.io.File;
import java.nio.file.InvalidPathException;
import java.util.*;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;

import javax.swing.SwingWorker;
import javax.swing.Timer;

import cz.geokuk.plugins.kesoid.genetika.Genom;
import cz.geokuk.plugins.kesoid.mvc.KesoidModel;
import cz.geokuk.plugins.kesoid.mvc.KesoidUmisteniSouboru;
import cz.geokuk.util.file.Filex;
import cz.geokuk.util.gui.RidnutiVNecinnosti;
import lombok.extern.slf4j.Slf4j;

@Slf4j
public class MultiNacitacLoaderManager {

	/** Jak často se kontrolují soubory známých databází a složky s fotkami, i když je program na pozadí. */
	private static final int HLIDANI_DATABAZI_S = 5;

	private final MultiNacitac multiNacitac;

	private MultiNacitacSwingWorker klsw;

	private Timer iTimer;

	private final KesoidModel kesoidModel;

	private Genom posledniGenom;
	private File kesDir;

	private final HlidaniDatabazi hlidani;
	/** Běžící zjišťování otisků databází; další se nespustí, dokud nedoběhne (odpojený síťový disk může odpovídat dlouho). */
	private SwingWorker<?, ?> zjistovani;

	public MultiNacitacLoaderManager(final KesoidModel kesoidModel) {
		this.kesoidModel = kesoidModel;
		multiNacitac = new MultiNacitac(kesoidModel);
		multiNacitac.nejdrivBezFotek();
		hlidani = new HlidaniDatabazi(multiNacitac::getPosledniOtisk);
	}

	public void startLoad(final boolean prenacti, final Genom genom) {
		spust(prenacti, prenacti, genom);
	}

	/** Zapnutí nebo vypnutí zdrojů: načítá se znovu, ale bez nového průchodu disku. */
	public void zmenaZapnuti(final Genom genom) {
		multiNacitac.zmenaZapnuti();
		spust(false, true, genom);
	}

	private void spust(final boolean prenacti, final boolean zrusitBezici, final Genom genom) {
		posledniGenom = genom;
		if (iTimer != null) {
			iTimer.stop();
		}
		final KesoidUmisteniSouboru u = kesoidModel.getUmisteniSouboru();
		// Uložená cesta ani ikony nejsou keše; leží-li v datové složce, každé uložení by přenačetlo všechna data.
		final Set<File> vynechane = vynechane(u.getCestyDir(), u.getImageMyDir(), u.getImage3rdPartyDir());
		kesDir = u.getKesDir().getEffectiveFileIfActive();
		multiNacitac.setRootDirs(prenacti, kesDir, u.getGeogetDataDir().getEffectiveFileIfActive(), u.getGsakDataDir().getEffectiveFileIfActive(),
				u.getOpensakDataDir() == null ? null : u.getOpensakDataDir().getEffectiveFileIfActive(), KesoidUmisteniSouboru.ZNAMKY_DIR,
				u.getZdrojeFotek(), vynechane);
		if (zrusitBezici && klsw != null && !klsw.isDone()) {
			// Rozběhnuté načítání by doběhlo se starým nastavením; začne se znovu s novým.
			klsw.cancel(false);
		}
		if (klsw == null || klsw.isDone()) {
			klsw = new MultiNacitacSwingWorker(multiNacitac, genom, kesoidModel);
			klsw.execute();
		}
		startTimer(genom);
	}

	/** Neplatná cesta (třeba se znakem, který systém v názvu nedovolí) žádnou složku neoznačuje, není co vynechat. */
	static Set<File> vynechane(final Filex... slozky) {
		final Set<File> vysledek = new HashSet<>();
		for (final Filex f : slozky) {
			try {
				vysledek.add(f.getEffectiveFile().toPath().toAbsolutePath().normalize().toFile());
			} catch (final InvalidPathException e) {
				// nic
			}
		}
		return vysledek;
	}

	/** Uplynulo okno po zápisu všech změněných databází, můžou se načíst. */
	static boolean kontrolaVTerminu(final StavZdroju stav, final long ted) {
		final long kontrola = stav.kontrolaZmenenych();
		return kontrola != StavZdroju.ZMENA_KONTROLA && ted >= kontrola;
	}

	/** Načte změněné databáze hned, bez čekání na konec okna po zápisu jiného programu. */
	public void nactiHned() {
		multiNacitac.nactiHned();
		if (posledniGenom != null) {
			startLoad(false, posledniGenom);
		}
	}

	/** Zastaví načítání i pravidelné kontroly změn. */
	void zastav() {
		if (iTimer != null) {
			iTimer.stop();
		}
		if (klsw != null) {
			klsw.cancel(false);
		}
	}

	public RegistrStavuZdroju getRegistr() {
		return multiNacitac.getRegistr();
	}

	public boolean jeZamcena(final File databaze) {
		return multiNacitac.jeZamcena(databaze);
	}

	/** Změna souboru známé databáze nebo složky s fotkami spustí kontrolu změn hned, nečeká se na průchod disku. */
	/** Pro testy. */
	HlidaniDatabazi hlidani() {
		return hlidani;
	}

	void zkontrolujDatabaze(final Genom genom) {
		if (zjistovani != null && !zjistovani.isDone() || klsw != null && !klsw.isDone()) {
			return;
		}
		final StavZdroju stav = multiNacitac.getRegistr().getSnimek();
		final List<File> hlidane = HlidaniDatabazi.hlidane(stav, multiNacitac::jeZamcena);
		if (hlidane.isEmpty() && stav.getPolozky().isEmpty()) {
			return;
		}
		final Timer timer = iTimer;
		final File koren = kesDir;
		zjistovani = new SwingWorker<Map<File, HlidaniDatabazi.Otisk>, Void>() {
			@Override
			protected Map<File, HlidaniDatabazi.Otisk> doInBackground() {
				hlidane.addAll(HlidaniDatabazi.slozkyFotek(stav, koren, multiNacitac.getSlozkyFotek()));
				return HlidaniDatabazi.otisky(hlidane);
			}

			@Override
			protected void done() {
				// Mezitím začalo načítání nebo se hlídání zastavilo: otisky se zahodí a zjistí se příště znovu, aby se změna během načítání neztratila.
				if (timer != iTimer || !timer.isRunning() || klsw != null && !klsw.isDone()) {
					return;
				}
				try {
					if (hlidani.zmenilaSe(get())) {
						startLoad(false, genom);
					}
				} catch (final InterruptedException e) {
					Thread.currentThread().interrupt();
				} catch (final ExecutionException e) {
					log.warn("Změnu databází a složek s fotkami nejde zjistit", e.getCause());
				}
			}
		};
		zjistovani.execute();
	}

	private void startTimer(final Genom genom) {
		final RidnutiVNecinnosti ridnuti = new RidnutiVNecinnosti(60, TimeUnit.SECONDS);
		final int[] tiky = { 0 };
		// Tiká po sekundě, aby se změna databáze zkontrolovala hned po konci okna; disk se prochází po 10 s.
		iTimer = new Timer(1000, e -> {
			if (multiNacitac.isCekajiFotky() && klsw != null && klsw.isDone()) {
				startLoad(false, genom);
				return;
			}
			if (++tiky[0] >= 10) {
				tiky[0] = 0;
				if (ridnuti.ted()) {
					startLoad(false, genom);
					return;
				}
			}
			if (kontrolaVTerminu(multiNacitac.getRegistr().getSnimek(), System.currentTimeMillis())) {
				startLoad(false, genom);
				return;
			}
			if (tiky[0] % HLIDANI_DATABAZI_S == 0) {
				zkontrolujDatabaze(genom);
			}
		});
		iTimer.start();

	}

}
