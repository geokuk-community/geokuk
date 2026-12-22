package cz.geokuk.core.program;

import java.awt.GraphicsEnvironment;
import java.io.File;
import java.nio.channels.FileLock;
import java.nio.charset.Charset;
import java.util.function.Function;
import java.util.prefs.BackingStoreException;

import javax.imageio.ImageIO;
import javax.swing.JDialog;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;

import org.slf4j.bridge.SLF4JBridgeHandler;

import cz.geokuk.core.lookandfeel.LafSupport;
import cz.geokuk.core.napoveda.Diagnostika;
import cz.geokuk.core.napoveda.Vykon;
import cz.geokuk.core.ovladani.DalkoveOvladani;
import cz.geokuk.core.profile.Nastaveni;
import cz.geokuk.framework.Dlg;
import cz.geokuk.framework.MyPreferences;
import cz.geokuk.start.Start;
import cz.geokuk.util.exception.*;
import lombok.extern.slf4j.Slf4j;

/**
 * @author Martin Veverka
 *
 */
@Slf4j
public class GeokukMain {

	/** Drží se po celý běh, spouštěč podle něj pozná, že GeoKuk skončil. */
	@SuppressWarnings("unused")
	private static FileLock zamek;

	public static void main(final String[] args) {
		if (!Boolean.getBoolean(NacteniTrid.VYPNUTO)) {
			NacteniTrid.spust();
		}
		cz.geokuk.plugins.mapy.kachle.podklady.KachloDownloader.nastavMaxSpojeni();
		new GeokukMain().execute(args);
	}

	/** Hláška druhé instance vždy nahoře: jinak se na Windows otevře za oknem běžícího GeoKuku a proces čeká na OK, které nikdo nevidí. */
	static JDialog dialogUzBezi() {
		final JDialog dialog = new JOptionPane("GeoKuk už běží. Přepněte se do jeho okna.", JOptionPane.INFORMATION_MESSAGE).createDialog(null, "GeoKuk");
		dialog.setAlwaysOnTop(true);
		return dialog;
	}

	public void execute(final String[] args) {
		FConst.logInit();
		Diagnostika.znackaStartu("log připraven");
		if (!GraphicsEnvironment.isHeadless()) {
			PredehrevaniStartu.spust();
		}
		AppUserModelId.nastav();
		presmerujJulDoSlf4j();
		final File souborZamku = new File(FConst.DATA_DIR, Start.ZAMEK);
		zamek = zamkni(souborZamku, Start::zamkni);
		if (uzBezi(zamek, souborZamku)) {
			log.info("GeoKuk nad složkou {} už běží, druhá instance končí.", FConst.DATA_DIR);
			try {
				if (!GraphicsEnvironment.isHeadless()) {
					final JDialog dialog = dialogUzBezi();
					dialog.setVisible(true);
					dialog.dispose();
				}
			} finally {
				System.exit(0);
			}
		}
		// Obrázky číst v paměti: s cache v TEMP by při plném disku nešly načíst ikony ani dlaždice.
		ImageIO.setUseCache(false);
		Diagnostika.sledujKliknuti();
		Vykon.merEdt();
		log.info("Default character encoding: {}", Charset.defaultCharset());
		final String zaloha = System.getProperty(Start.ZALOHA);
		if (zaloha != null) {
			log.warn("Spouštěč spustil zálohu geokuk.jar.bak, důvod: {}", zaloha);
		}
		nastavSkin();
		Thread.setDefaultUncaughtExceptionHandler(new MyExceptionHandler());
		promazPreferencePokudJeToPrikazano(args);
		final Integer portOvladani = DalkoveOvladani.portZParametru(args);
		final boolean vyvojoveOvladani = DalkoveOvladani.vyvojovaZParametru(args);

		SwingUtilities.invokeLater(() -> {
			Diagnostika.znackaStartu("začátek inicializace na EDT");
			final Inicializator inicializator = new Inicializator();
			inicializator.inicializace();
			Diagnostika.znackaStartu("modely inicializovány");
			final JMainFrame mainFrame = new JMainFrame();
			inicializator.setMainFrame(mainFrame);
			mainFrame.init();
			Diagnostika.znackaStartu("okno sestaveno");
			mainFrame.setVisible(true);
			Diagnostika.znackaStartu("okno zobrazeno");
			// Okno se nejdřív vykreslí, dialogy a zbytek startu jsou až v dalších událostech.
			SwingUtilities.invokeLater(() -> {
				final String varovani = Nastaveni.prevzitVarovani();
				if (varovani != null) {
					Dlg.error(varovani);
				}
				if (zaloha != null) {
					Dlg.upozorneni(textZalohy());
				}
				SwingUtilities.invokeLater(() -> dokonciStart(inicializator, portOvladani, vyvojoveOvladani));
			});
		});
	}

	private void dokonciStart(final Inicializator inicializator, final Integer portOvladani, final boolean vyvojoveOvladani) {
		Diagnostika.znackaStartu("dokončení startu");
		SwingUtilities.invokeLater(KontrolaUmisteni::zkontroluj);
		IkonaProgramu.aktualizujVeSlozceProgramuNaPozadi();
		VytvoritZastupceAction.aktualizujZastupceVeSlozce();
		new Thread(LicenceVeSlozce::doplnPriStartu, "Licence").start();
		new Thread(PrehledovaMapa::doplnPriStartu, "Přehledová mapa").start();
		final boolean automatizace = portOvladani != null || vyvojoveOvladani || GraphicsEnvironment.isHeadless();
		// Průvodce map je při první instalaci důležitější než zástupce, nabídne se první.
		SwingUtilities.invokeLater(() -> {
			inicializator.nabidniPruvodceMap(automatizace);
			VytvoritZastupceAction.nabidniStart(automatizace);
		});
		if (portOvladani != null) {
			inicializator.spustDalkoveOvladani(portOvladani, vyvojoveOvladani);
		} else if (DalkoveOvladani.jeZapnuteVNastaveni()) {
			inicializator.spustDalkoveOvladani(DalkoveOvladani.VYCHOZI_PORT, vyvojoveOvladani);
		} else if (vyvojoveOvladani) {
			inicializator.spustDalkoveOvladani(0, true);
		}
		inicializator.zkontrolovatAktualizace();
		inicializator.poStartu();
		Diagnostika.znackaStartu("start dokončen");
	}

	/** Hláška pro uživatele, když spouštěč spustil předchozí verzi ze zálohy. */
	static String textZalohy() {
		return "Novou verzi GeoKuku se nepodařilo správně nainstalovat, proto se spustila předchozí verze. Můžete s ní normálně pracovat.\n"
				+ "Novou verzi nainstalujte znovu přes Nápověda > Zkontrolovat aktualizace.\n"
				+ "Když to nepomůže, stáhněte " + UmisteniProgramu.balik() + " s programem z " + FConst.WEB_PAGE_URL + "/releases/latest a " + UmisteniProgramu.jakNovyBalik()
				+ ". Data a nastavení zůstanou.";
	}

	/** Zámek; když ho jiná instance pustila mezi pokusem a kontrolou, zkusí se ještě jednou. */
	static FileLock zamkni(final File souborZamku, final Function<File, FileLock> zamykac) {
		final FileLock prvni = zamykac.apply(souborZamku);
		return prvni != null || Start.jeZamceno(souborZamku) ? prvni : zamykac.apply(souborZamku);
	}

	/** Druhá instance nad stejnými daty by si s první přepisovaly nastavení a výlety. */
	static boolean uzBezi(final FileLock zamek, final File souborZamku) {
		return zamek == null && Start.jeZamceno(souborZamku);
	}

	/** Zprávy z java.util.logging do logu programu. */
	static void presmerujJulDoSlf4j() {
		if (!SLF4JBridgeHandler.isInstalled()) {
			SLF4JBridgeHandler.removeHandlersForRootLogger();
			SLF4JBridgeHandler.install();
		}
	}

	private void nastavSkin() {
		try {
			LafSupport.updateLookAndFeel();
		} catch (final Throwable t) {
			FExceptionDumper.dump(t, EExceptionSeverity.WORKARROUND, "Nastavení vzhledu programu");
		}
	}

	private void promazPreferencePokudJeToPrikazano(final String[] args) {
		for (final String s : args) {
			if (s.trim().equalsIgnoreCase("--reset")) {
				try {
					MyPreferences.root().removeNode();
				} catch (final BackingStoreException e) {
					FExceptionDumper.dump(e, EExceptionSeverity.DISPLAY, "Mazání nastavení (--reset)");
				}
			}
		}
	}

}
