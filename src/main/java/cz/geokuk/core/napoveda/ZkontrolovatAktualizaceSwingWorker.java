package cz.geokuk.core.napoveda;

import java.io.*;
import java.net.*;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import java.awt.BorderLayout;
import java.awt.Cursor;

import javax.swing.*;

import cz.geokuk.core.program.FConst;
import cz.geokuk.framework.Dlg;
import cz.geokuk.framework.MySwingWorker0;
import cz.geokuk.framework.NabidkyPoStartu;
import cz.geokuk.util.net.Urls;
import cz.geokuk.util.process.BrowserOpener;
import lombok.extern.slf4j.Slf4j;

@Slf4j
public class ZkontrolovatAktualizaceSwingWorker extends MySwingWorker0<String, Void> {

	/** Jen platné verze (6.3.0, 6.3.0-beta.2), aby z odpovědi serveru nic jiného neskončilo v dialogu ani v porovnání. */
	private static final Pattern TAG_NAME = Pattern.compile("\"tag_name\"\\s*:\\s*\"v?(\\d{1,4}(?:\\.\\d{1,4}){1,3}[a-z]?(?:-[0-9A-Za-z.]{1,24})?)\"");

	private boolean zobrazitDialogPriPosledniVerzi;
	private final NapovedaModel napovedaModel;
	private final boolean betaKanal = Diagnostika.betaKanal();

	public ZkontrolovatAktualizaceSwingWorker(final boolean zobrazitDialogPriPosledniVerzi, final NapovedaModel napovedaModel) {
		this.zobrazitDialogPriPosledniVerzi = zobrazitDialogPriPosledniVerzi;
		this.napovedaModel = napovedaModel;
	}

	/** Ruční kontrola během automatické: výsledek se ukáže i bez nové verze a s nabídkou stabilní verze. */
	void zobrazitDialogPriPosledniVerzi() {
		zobrazitDialogPriPosledniVerzi = true;
	}

	boolean isZobrazitDialogPriPosledniVerzi() {
		return zobrazitDialogPriPosledniVerzi;
	}

	boolean isBetaKanal() {
		return betaKanal;
	}

	/** Beta kanál se během kontroly přepnul, výsledek patří ke starému kanálu. */
	boolean jeZastarala() {
		return betaKanal != Diagnostika.betaKanal();
	}

	/**
	 * Porovná verze po číselných částech, písmena a jiné oddělovače ignoruje.
	 * Testovací verze (s příponou za pomlčkou, např. 6.0.1-beta.2) je starší
	 * než stejná verze bez přípony.
	 */
	static boolean jeNovejsi(final String verze, final String oproti) {
		final String[] a = verze.split("-", 2);
		final String[] b = oproti.split("-", 2);
		final int hlavni = porovnej(cislaVerze(a[0]), cislaVerze(b[0]));
		if (hlavni != 0) {
			return hlavni > 0;
		}
		if (a.length == 1 || b.length == 1) {
			return a.length < b.length;
		}
		return porovnej(cislaVerze(a[1]), cislaVerze(b[1])) > 0;
	}

	private static int porovnej(final int[] a, final int[] b) {
		for (int i = 0; i < Math.max(a.length, b.length); i++) {
			final int x = i < a.length ? a[i] : 0;
			final int y = i < b.length ? b[i] : 0;
			if (x != y) {
				return Integer.compare(x, y);
			}
		}
		return 0;
	}

	/**
	 * Nabídne novější verzi. Při ruční kontrole nabídne testovací verzi bez beta kanálu i přechod na starší
	 * stabilní verzi.
	 */
	static boolean nabidnout(final String posledni, final String pouzivana, final boolean betaKanal, final boolean rucne) {
		return jeNovejsi(posledni, pouzivana) || rucne && jePrechodNaStabilni(posledni, pouzivana, betaKanal);
	}

	static boolean jePrechodNaStabilni(final String posledni, final String pouzivana, final boolean betaKanal) {
		return !betaKanal && pouzivana.contains("-") && !posledni.contains("-") && !jeNovejsi(posledni, pouzivana);
	}

	/** Hláška ruční kontroly, když se nic nenabízí: používaná verze je poslední vydaná, nebo je novější (testovací či vlastní sestavení). */
	static String zpravaBezNabidky(final String posledni, final String pouzivana) {
		if (jeNovejsi(pouzivana, posledni)) {
			return "Používaná verze programu GeoKuk " + pouzivana + " je novější než poslední vydaná verze " + posledni + ".\nPoužíváte testovací verzi.";
		}
		return "Používaná verze programu GeoKuk " + pouzivana + " je poslední distribuovanou verzí.";
	}

	static String nejnovejsiVerze(final String json) {
		String nejnovejsi = null;
		final Matcher matcher = TAG_NAME.matcher(json);
		while (matcher.find()) {
			if (nejnovejsi == null || jeNovejsi(matcher.group(1), nejnovejsi)) {
				nejnovejsi = matcher.group(1);
			}
		}
		return nejnovejsi;
	}

	private static int[] cislaVerze(final String verze) {
		return Arrays.stream(verze.split("\\D+")).filter(s -> !s.isEmpty()).mapToInt(c -> c.length() > 9 ? Integer.MAX_VALUE : Integer.parseInt(c)).toArray();
	}

	@Override
	protected String doInBackground() throws Exception {
		try {
			final URLConnection connection = Urls.of(betaKanal ? FConst.RELEASES_API_URL : FConst.LATEST_RELEASE_API_URL).openConnection();
			connection.setRequestProperty("User-Agent", "Geokuk/" + FConst.VERSION + " (" + FConst.WEB_PAGE_URL + ")");
			connection.setRequestProperty("Accept", "application/vnd.github+json");
			connection.setConnectTimeout(60000);
			connection.setReadTimeout(60000);
			final String json;
			try (Scanner sc = new Scanner(connection.getInputStream(), "UTF-8").useDelimiter("\\A")) {
				json = sc.hasNext() ? sc.next() : "";
			}
			final String lastVersion = nejnovejsiVerze(json);
			log.info("Posledni verze: '" + lastVersion + "' ");
			Diagnostika.zaznamenej("Kontrola aktualizací: poslední verze " + lastVersion + (betaKanal ? " (beta kanál)" : ""));
			return lastVersion;
		} catch (final IOException e) {
			log.error("An error has occurred while retrieving the info!", e);
			Diagnostika.zaznamenej("Kontrola aktualizací selhala: " + e);
			return null;
		}
	}

	@Override
	protected void donex() throws Exception {
		final String lastVersion;
		try {
			lastVersion = get();
		} finally {
			napovedaModel.kontrolaSkoncila(this);
		}
		if (lastVersion != null) {
			napovedaModel.kontrolaProvedena();
		}
		napovedaModel.nabidkaZacina();
		predej(() -> {
			try {
				ukazVysledek(lastVersion);
			} finally {
				napovedaModel.nabidkaSkoncila();
			}
		});
	}

	/** Ruční kontrola ukáže výsledek hned; automatická nepřekryje otevřené okno ani rozběhnutou optimalizaci. */
	void predej(final Runnable ukazani) {
		if (zobrazitDialogPriPosledniVerzi) {
			ukazani.run();
		} else {
			NabidkyPoStartu.ukaz(ukazani);
		}
	}

	private void ukazVysledek(final String lastVersion) {
		if (jeZastarala()) {
			log.info("Kontrola aktualizací pro jiný beta kanál, výsledek se neukáže: " + lastVersion);
		} else if (FConst.I_AM_IN_DEVELOPMENT_ENVIRONMENT) {
			log.info("LAST VERSION: " + lastVersion + " i have no version, i am in development environment");
		} else if (lastVersion == null) {
			if (zobrazitDialogPriPosledniVerzi) {
				Dlg.info("Nepodařilo se zjistit poslední verzi programu GeoKuk.", "Oznámení");
			}
		} else if (!zobrazitDialogPriPosledniVerzi && napovedaModel.jeOdlozena(lastVersion)) {
			log.info("Nabídka verze " + lastVersion + " je odložená");
		} else if (!nabidnout(lastVersion, FConst.VERSION, betaKanal, zobrazitDialogPriPosledniVerzi)) {
			if (zobrazitDialogPriPosledniVerzi) {
				Dlg.info(zpravaBezNabidky(lastVersion, FConst.VERSION), "Oznámení");
			}
		} else {
			final boolean prechod = jePrechodNaStabilni(lastVersion, FConst.VERSION, betaKanal);
			final Object[] options = tlacitka(prechod);
			final String text = prechod
					? "<html>Používáte testovací verzi <b>" + FConst.VERSION + "</b>.<br>Poslední stabilní verze je <b>" + lastVersion + "</b>."
					: "<html>Používaná verze programu GeoKuk je <b>" + FConst.VERSION + "</b>.<br>Nová verze je <b>" + lastVersion + "</b>.";
			final Object zprava = prechod ? text : zpravaSOdkazem(text, lastVersion, betaKanal);
			final int n = JOptionPane.showOptionDialog(Dlg.parentFrame(), zprava, prechod ? "Přechod na stabilní verzi" : "Nová verze programu",
					JOptionPane.YES_NO_CANCEL_OPTION, JOptionPane.QUESTION_MESSAGE, null, options, options[POZDEJI]);
			switch (n) {
			case WEB:
				zobrazitWeb();
				break;
			case AKTUALIZOVAT:
				if (StahnoutAktualizaciSwingWorker.lzeInstalovat()) {
					if (!StahnoutAktualizaciSwingWorker.spust(lastVersion)) {
						Dlg.info("Nová verze se už stahuje.", "Aktualizace");
					}
				} else {
					stahnoutJar(lastVersion);
				}
				break;
			default:
				if (!prechod) {
					napovedaModel.odlozKontroluAktualizaci(lastVersion);
				}
				break;
			}
		}
	}

	/** Text okna nové verze s odkazem na Co je nového; odkaz okno nezavře. */
	static JComponent zpravaSOdkazem(final String text, final String nova, final boolean betaKanal) {
		final JPanel panel = new JPanel(new BorderLayout(0, 8));
		panel.setOpaque(false);
		panel.add(new JLabel(text), BorderLayout.CENTER);
		final JButton odkaz = new JButton("<html><a href=\"#\">Co je nového ve verzi " + nova + "</a></html>");
		odkaz.setBorderPainted(false);
		odkaz.setContentAreaFilled(false);
		odkaz.setHorizontalAlignment(SwingConstants.LEFT);
		odkaz.setBorder(BorderFactory.createEmptyBorder());
		odkaz.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		odkaz.addActionListener(e -> JCoJeNoveho.ukazZGitHubu(SwingUtilities.getWindowAncestor(odkaz), nova, betaKanal));
		panel.add(odkaz, BorderLayout.SOUTH);
		return panel;
	}

	static final int AKTUALIZOVAT = 0;
	static final int WEB = 1;
	static final int POZDEJI = 2;

	/** Tlačítka dialogu nové verze v pořadí indexů AKTUALIZOVAT, WEB, POZDEJI. */
	static Object[] tlacitka(final boolean prechod) {
		return prechod
				? new Object[] { "Přejít na stabilní verzi", "Zobrazit na webu", "Zůstat u testovací verze" }
				: new Object[] { "Aktualizovat", "Zobrazit na webu", "Připomenout za týden" };
	}

	private void stahnoutJar(final String verze) {
		try {
			// Beta kanál nabízí i testovací verze, které na stránce „latest“ nejsou.
			BrowserOpener.displayURL(Urls.of(FConst.RELEASE_TAG_URL + verze));
		} catch (final MalformedURLException e) {
			throw new RuntimeException(e);
		}
	}

	private void zobrazitWeb() {
		try {
			BrowserOpener.displayURL(Urls.of(FConst.WEB_PAGE_URL));
		} catch (final MalformedURLException e) {
			throw new RuntimeException(e);
		}
	}

}
