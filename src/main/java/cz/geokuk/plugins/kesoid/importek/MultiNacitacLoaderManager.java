package cz.geokuk.plugins.kesoid.importek;

import java.io.File;
import java.nio.file.InvalidPathException;
import java.util.*;
import java.util.concurrent.TimeUnit;

import javax.swing.Timer;

import cz.geokuk.plugins.kesoid.genetika.Genom;
import cz.geokuk.plugins.kesoid.mvc.KesoidModel;
import cz.geokuk.plugins.kesoid.mvc.KesoidUmisteniSouboru;
import cz.geokuk.util.file.Filex;
import cz.geokuk.util.gui.RidnutiVNecinnosti;

public class MultiNacitacLoaderManager {

	private final MultiNacitac multiNacitac;

	private MultiNacitacSwingWorker klsw;

	private Timer iTimer;

	private final KesoidModel kesoidModel;

	private Genom posledniGenom;

	public MultiNacitacLoaderManager(final KesoidModel kesoidModel) {
		this.kesoidModel = kesoidModel;
		multiNacitac = new MultiNacitac(kesoidModel);
	}

	public void startLoad(final boolean prenacti, final Genom genom) {
		posledniGenom = genom;
		if (iTimer != null) {
			iTimer.stop();
		}
		final KesoidUmisteniSouboru u = kesoidModel.getUmisteniSouboru();
		// Uložená cesta ani ikony nejsou keše; leží-li v datové složce, každé uložení by přenačetlo všechna data.
		final Set<File> vynechane = vynechane(u.getCestyDir(), u.getImageMyDir(), u.getImage3rdPartyDir());
		multiNacitac.setRootDirs(prenacti, u.getKesDir().getEffectiveFileIfActive(), u.getGeogetDataDir().getEffectiveFileIfActive(), u.getGsakDataDir().getEffectiveFileIfActive(),
				u.getOpensakDataDir() == null ? null : u.getOpensakDataDir().getEffectiveFileIfActive(), KesoidUmisteniSouboru.ZNAMKY_DIR, vynechane);
		if (prenacti && klsw != null && !klsw.isDone()) {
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

	/** Uplynulo okno po zápisu do některé změněné databáze. */
	static boolean kontrolaVTerminu(final StavZdroju stav, final long ted) {
		final long kontrola = stav.nejblizsiKontrola();
		return kontrola != 0 && ted >= kontrola;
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

	private void startTimer(final Genom genom) {
		final RidnutiVNecinnosti ridnuti = new RidnutiVNecinnosti(60, TimeUnit.SECONDS);
		final int[] tiky = { 0 };
		// Tiká po sekundě, aby se změna databáze zkontrolovala hned po konci okna; disk se prochází po 10 s.
		iTimer = new Timer(1000, e -> {
			if (++tiky[0] >= 10) {
				tiky[0] = 0;
				if (ridnuti.ted()) {
					startLoad(false, genom);
					return;
				}
			}
			if (kontrolaVTerminu(multiNacitac.getRegistr().getSnimek(), System.currentTimeMillis())) {
				startLoad(false, genom);
			}
		});
		iTimer.start();

	}

}
