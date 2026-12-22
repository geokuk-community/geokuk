package cz.geokuk.core.napoveda;

import java.util.function.LongSupplier;

import javax.swing.SwingUtilities;

import cz.geokuk.core.onoffline.OnofflineModelChangeEvent;
import cz.geokuk.core.program.FPref;
import cz.geokuk.framework.Model0;
import cz.geokuk.util.process.BrowserOpener;

public class NapovedaModel extends Model0 {

	static final long DNU_ODKLADU = 7L;
	private static final String ODLOZENA_VERZE_value = "odlozenaVerze";

	/** Automatická kontrola po startu čeká, ať síť a vykreslení nesoutěží se stavbou okna a prvním pohledem na mapu. */
	static final long ZPOZDENI_KONTROLY_PO_STARTU_MS = 45_000L;

	/** Program, který běží dlouho, hledá novou verzi znovu nejdřív po této době od poslední provedené kontroly. */
	static final long ODSTUP_KONTROL_MS = 24L * 60L * 60L * 1000L;
	/** Jak často se během běhu porovná čas poslední kontroly; po probuzení z uspání doběhne nejpozději po této době. */
	static final long INTERVAL_POROVNANI_MS = 60L * 60L * 1000L;

	private long zpozdeniKontrolyPoStartuMs = ZPOZDENI_KONTROLY_PO_STARTU_MS;
	private long intervalPorovnaniMs = INTERVAL_POROVNANI_MS;
	/** Čas pro odstup kontrol; skutečný čas, ne monotónní, ten se v hibernaci na některých systémech zastaví. V testech nahrazený. */
	LongSupplier hodiny = System::currentTimeMillis;
	/** Kolik výsledků kontroly čeká na zobrazení nebo se právě ukazuje (třeba okno s nabídkou verze). */
	private int nabidek;
	private boolean onlineMode;
	private ZkontrolovatAktualizaceSwingWorker probihajiciKontrola;

	public void onEvent(final OnofflineModelChangeEvent event) {
		onlineMode = event.isOnlineMOde();
	}

	public void zkontrolujNoveAktualizace(final boolean zobrazovatInfoPriSpravneVerzi) {
		if (!onlineMode) {
			return;
		}
		// S uloženou verzí rozhodne o odkladu kontrola až podle nalezené verze.
		if (!zobrazovatInfoPriSpravneVerzi && odlozenaVerze() == null && odlozenoVse(System.currentTimeMillis(), konecOdkladu())) {
			return;
		}
		// Běžící kontrola ukáže výsledek, druhý dialog by byl stejný.
		if (probihajiciKontrola != null && probihajiciKontrola.isBetaKanal() == Diagnostika.betaKanal()) {
			if (zobrazovatInfoPriSpravneVerzi) {
				probihajiciKontrola.zobrazitDialogPriPosledniVerzi();
			}
			return;
		}
		probihajiciKontrola = new ZkontrolovatAktualizaceSwingWorker(zobrazovatInfoPriSpravneVerzi, this);
		spust(probihajiciKontrola);
	}

	/**
	 * Po startu: kontrola se zadá až po {@link #ZPOZDENI_KONTROLY_PO_STARTU_MS}, ve vláknu událostí jako dosud. Pak vlákno každých
	 * {@link #INTERVAL_POROVNANI_MS} ověří, jestli od poslední provedené kontroly neuběhl {@link #ODSTUP_KONTROL_MS}.
	 */
	public void zkontrolujNoveAktualizacePoStartu() {
		final Thread t = new Thread(() -> {
			try {
				Thread.sleep(zpozdeniKontrolyPoStartuMs);
				SwingUtilities.invokeLater(() -> zkontrolujNoveAktualizace(false));
				while (true) {
					Thread.sleep(intervalPorovnaniMs);
					SwingUtilities.invokeLater(this::porovnejCasKontroly);
				}
			} catch (final InterruptedException e) {
				Thread.currentThread().interrupt();
			}
		}, "Kontrola aktualizace");
		t.setDaemon(true);
		t.start();
	}

	void zpozdeniKontrolyPoStartuMs(final long ms) {
		zpozdeniKontrolyPoStartuMs = ms;
	}

	void intervalPorovnaniMs(final long ms) {
		intervalPorovnaniMs = ms;
	}

	/**
	 * Krok časovače na EDT: od poslední provedené kontroly uběhl den, nebo je uložený čas v budoucnosti (hodiny šly zpět), a nabídka verze nevisí; kontrola
	 * se zadá znovu.
	 */
	void porovnejCasKontroly() {
		final long ted = hodiny.getAsLong();
		final long posledni = posledniKontrola();
		if (nabidek == 0 && (ted < posledni || ted - posledni >= ODSTUP_KONTROL_MS)) {
			zkontrolujNoveAktualizace(false);
		}
	}

	/** Kontrola zjistila poslední verzi: čas se uloží, další automatická kontrola až za {@link #ODSTUP_KONTROL_MS}. */
	void kontrolaProvedena() {
		currPrefe().node(FPref.VSEOBECNE_node).putLong(FPref.POSLEDNI_KONTROLA_AKTUALIZACI_value, hodiny.getAsLong());
	}

	long posledniKontrola() {
		return currPrefe().node(FPref.VSEOBECNE_node).getLong(FPref.POSLEDNI_KONTROLA_AKTUALIZACI_value, 0L);
	}

	/** Výsledek kontroly čeká na zobrazení (může viset okno s nabídkou verze); do jeho konce se další automatická kontrola nezadá. */
	void nabidkaZacina() {
		nabidek++;
	}

	void nabidkaSkoncila() {
		nabidek--;
	}

	void spust(final ZkontrolovatAktualizaceSwingWorker kontrola) {
		kontrola.execute();
	}

	void kontrolaSkoncila(final ZkontrolovatAktualizaceSwingWorker kontrola) {
		if (probihajiciKontrola == kontrola) {
			probihajiciKontrola = null;
		}
	}

	/** Odloží automatickou nabídku verze {@code verze}, novější verze se nabídne hned. */
	public void odlozKontroluAktualizaci(final String verze) {
		final long ms = System.currentTimeMillis() + DNU_ODKLADU * 24L * 60L * 60L * 1000L;
		currPrefe().node(FPref.VSEOBECNE_node).putLong(FPref.NEXT_UPDATE_CHECK_TIMESTAMP_value, ms);
		currPrefe().node(FPref.VSEOBECNE_node).put(ODLOZENA_VERZE_value, verze);
	}

	boolean jeOdlozena(final String verze) {
		return odlozeno(System.currentTimeMillis(), konecOdkladu(), odlozenaVerze(), verze);
	}

	static boolean odlozeno(final long ted, final long konecOdkladu, final String odlozena, final String nabizena) {
		if (odlozena == null) {
			return odlozenoVse(ted, konecOdkladu);
		}
		return ted < konecOdkladu && !ZkontrolovatAktualizaceSwingWorker.jeNovejsi(nabizena, odlozena);
	}

	/** Odklad bez verze: trvale vypnutá kontrola, nebo starší odklad zkrácený na nejvýš {@link #DNU_ODKLADU} dní. */
	static boolean odlozenoVse(final long ted, final long konecOdkladu) {
		return konecOdkladu == Long.MAX_VALUE || ted < konecOdkladu && konecOdkladu - ted <= DNU_ODKLADU * 24L * 60L * 60L * 1000L;
	}

	private long konecOdkladu() {
		return currPrefe().node(FPref.VSEOBECNE_node).getLong(FPref.NEXT_UPDATE_CHECK_TIMESTAMP_value, 0L);
	}

	private String odlozenaVerze() {
		return currPrefe().node(FPref.VSEOBECNE_node).get(ODLOZENA_VERZE_value, null);
	}

	public void zobrazNapovedu(final String tema) {
		BrowserOpener.displayURL(NapovedaWiki.url(tema));
	}

	@Override
	protected void initAndFire() {
		fire(new NapovedaModelChangedEvent());
	}

}
