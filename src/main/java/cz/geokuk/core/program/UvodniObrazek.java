package cz.geokuk.core.program;

import java.awt.*;
import java.awt.event.AWTEventListener;
import java.awt.event.WindowEvent;
import java.awt.image.BufferedImage;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;

import javax.imageio.ImageIO;
import javax.swing.*;

import cz.geokuk.core.napoveda.Diagnostika;
import cz.geokuk.framework.MyPreferences;
import cz.geokuk.start.Start;
import lombok.extern.slf4j.Slf4j;

/**
 * Úvodní obrázek na vedlejším monitoru. Obrázek z manifestu kreslí Java vždy na hlavním monitoru, proto ho spouštěč vypne a program ukáže vlastní, když se okno naposledy otevřelo jinde.
 */
@Slf4j
final class UvodniObrazek {

	private static final String OBRAZEK = "img/geokuk400.jpg";
	/** Naposledy uložená hodnota; okno se při tažení hlásí mnohokrát za sekundu. */
	static String ulozeno;
	private static final long NEJDELSI_CEKANI_MS = 500;
	private static volatile Thread priprava;

	private UvodniObrazek() {}

	/** Zapíše pro příští start monitor, na kterém okno leží. */
	static void zapamatujMonitor(final Frame okno) {
		if (!okno.isShowing() || (okno.getExtendedState() & Frame.ICONIFIED) != 0) {
			return;
		}
		final Rectangle hlavni = GraphicsEnvironment.getLocalGraphicsEnvironment().getDefaultScreenDevice().getDefaultConfiguration().getBounds();
		final String hodnota = hodnota(okno.getGraphicsConfiguration().getBounds(), hlavni);
		if (!hodnota.equals(ulozeno)) {
			ulozeno = hodnota;
			MyPreferences.current().node(FPref.VSEOBECNE_node).put(Start.UVOD_KLIC, hodnota);
		}
	}

	/** Střed vedlejšího monitoru „x,y“, u hlavního prázdný text. */
	static String hodnota(final Rectangle monitor, final Rectangle hlavni) {
		return monitor.equals(hlavni) ? "" : (int) monitor.getCenterX() + "," + (int) monitor.getCenterY();
	}

	/** Poloha obrázku uprostřed monitoru s daným bodem; když ten monitor už není nebo je poloha vadná, uprostřed prvního (hlavního). */
	static Rectangle umisteni(final String stred, final List<Rectangle> monitory, final Dimension obrazek) {
		final Point bod = bod(stred);
		final Rectangle m = monitory.stream().filter(r -> bod != null && r.contains(bod)).findFirst().orElse(monitory.get(0));
		return new Rectangle(m.x + (m.width - obrazek.width) / 2, m.y + (m.height - obrazek.height) / 2, obrazek.width, obrazek.height);
	}

	private static Point bod(final String stred) {
		final String[] xy = stred.split(",");
		try {
			return xy.length == 2 ? new Point(Integer.parseInt(xy[0]), Integer.parseInt(xy[1])) : null;
		} catch (final NumberFormatException e) {
			return null; // vlastnost zadaná ručně, spouštěč předává jen dvě celá čísla
		}
	}

	/** Ukáže obrázek, když o něj spouštěč požádal; zavře se s prvním dalším oknem, stejně jako obrázek z manifestu. */
	static void ukaz() {
		final String stred = System.getProperty(Start.UVOD);
		if (stred == null || GraphicsEnvironment.isHeadless()) {
			return;
		}
		final Thread vlakno = new Thread(() -> {
			try {
				final URL url = UvodniObrazek.class.getClassLoader().getResource(OBRAZEK);
				final BufferedImage obrazek = ImageIO.read(url);
				final List<Rectangle> monitory = monitory();
				SwingUtilities.invokeLater(() -> otevri(obrazek, umisteni(stred, monitory, new Dimension(obrazek.getWidth(), obrazek.getHeight()))));
			} catch (final Exception e) {
				log.debug("Úvodní obrázek nejde ukázat: {}", e.toString());
			}
		}, "Úvodní obrázek");
		vlakno.setDaemon(true);
		priprava = vlakno;
		vlakno.start();
	}

	/** Volá se před zařazením stavby okna na EDT: obrázek musí být ve frontě dřív, jinak by se ukázal až po ní. */
	static void pockejNaZarazeni() {
		final Thread vlakno = priprava;
		if (vlakno != null) {
			try {
				vlakno.join(NEJDELSI_CEKANI_MS);
			} catch (final InterruptedException e) {
				Thread.currentThread().interrupt();
			}
		}
	}

	private static List<Rectangle> monitory() {
		final GraphicsEnvironment ge = GraphicsEnvironment.getLocalGraphicsEnvironment();
		final List<Rectangle> monitory = new ArrayList<>();
		monitory.add(ge.getDefaultScreenDevice().getDefaultConfiguration().getBounds());
		for (final GraphicsDevice gd : ge.getScreenDevices()) {
			monitory.add(gd.getDefaultConfiguration().getBounds());
		}
		return monitory;
	}

	static Window otevri(final Image obrazek, final Rectangle umisteni) {
		final Window okno = new Window(null) {
			private static final long serialVersionUID = 1L;

			@Override
			public void paint(final Graphics g) {
				g.drawImage(obrazek, 0, 0, null);
			}
		};
		// Hlavní okno už může být otevřené, když se obrázek načítal dlouho.
		for (final Window w : Window.getWindows()) {
			if (w != okno && w.isShowing()) {
				okno.dispose();
				return okno;
			}
		}
		okno.setFocusableWindowState(false);
		okno.setBounds(umisteni);
		Toolkit.getDefaultToolkit().addAWTEventListener(new AWTEventListener() {
			@Override
			public void eventDispatched(final AWTEvent e) {
				if (e.getID() == WindowEvent.WINDOW_OPENED && e.getSource() != okno) {
					Toolkit.getDefaultToolkit().removeAWTEventListener(this);
					okno.dispose();
				}
			}
		}, AWTEvent.WINDOW_EVENT_MASK);
		okno.setVisible(true);
		// Překreslení by čekalo ve frontě za stavbou okna.
		final Graphics g = okno.getGraphics();
		if (g != null) {
			okno.paint(g);
			g.dispose();
			Toolkit.getDefaultToolkit().sync();
		}
		Diagnostika.znackaStartu("úvodní obrázek ukázán");
		return okno;
	}
}
