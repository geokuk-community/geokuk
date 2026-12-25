package cz.geokuk.plugins.kesoid.kind.znamka;

import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.font.TextAttribute;
import java.net.MalformedURLException;
import java.net.URL;
import java.util.Map;

import javax.swing.*;

import cz.geokuk.plugins.kesoid.detail.JCitelnyPopisek;
import cz.geokuk.plugins.kesoid.detail.JKesoidDetail0;
import cz.geokuk.util.net.Urls;
import cz.geokuk.util.process.BrowserOpener;

/**
 * Společný základ karet turistických známek a prodejních míst: šířka, barvy, odkazy a řádky.
 * <p>
 * Karta kontejner nerozšiřuje: šířku si nárokuje jen {@link #SIRKA_V_ZNACICH} násobků velikosti písma, delší texty zkrátí a celé je ukáže v tooltipu.
 */
public abstract class JKartaZnamek0 extends JKesoidDetail0 {

	private static final long serialVersionUID = 1L;

	/** Šířka karty jako násobek velikosti písma, zhruba jako karta keše. */
	private static final float SIRKA_V_ZNACICH = 25f;
	/** Odsazení řádků seznamu (místa, známky) zleva. */
	static final int ODSAZENI = 8;
	/** Svislá mezera mezi oddíly karty. */
	static final int MEZERA = 3;

	// Syté odstíny: JCitelnyPopisek je na světlém pozadí ztmaví, na tmavém zůstanou barevné (bledé by zesvětlil skoro do bíla).
	static final Color MAM = Color.GREEN;
	static final Color BYL_JSEM_ZDE = new Color(0xFF, 0x99, 0x00);
	static final Color ODKAZ = new Color(0x33, 0x99, 0xFF);
	static final Color UPOZORNENI = new Color(0xFF, 0x55, 0x00);

	protected JKartaZnamek0() {
		setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
		// Jinak by BoxLayout odvodil zarovnání vlevo z řádků a kontejner, který řádky zarovnává na střed, by se rozšířil.
		setAlignmentX(Component.CENTER_ALIGNMENT);
	}

	@Override
	public Dimension getPreferredSize() {
		final Dimension d = super.getPreferredSize();
		d.width = Math.min(d.width, sirka());
		return d;
	}

	@Override
	public Dimension getMinimumSize() {
		final Dimension d = super.getMinimumSize();
		d.width = Math.min(d.width, sirka());
		return d;
	}

	/** Karta se roztáhne na celou šířku kontejneru, aby byla zarovnaná vlevo s ostatními řádky. */
	@Override
	public Dimension getMaximumSize() {
		final Dimension d = super.getMaximumSize();
		d.width = Integer.MAX_VALUE;
		return d;
	}

	/** Šířka karty: {@link #SIRKA_V_ZNACICH} násobků velikosti písma, v úzkém rohu mapy nejvýš šířka rohu. */
	int sirka() {
		return Math.min(Math.round(getFont().getSize2D() * SIRKA_V_ZNACICH), getNejvetsiSirka());
	}

	/** Odstín stavu známky ve sbírce: zelená mám, oranžová byl jsem zde, jinak výchozí barva textu. */
	static Color odstinStavu(final Znamka z) {
		return z.getPocetPodob() > 0 ? MAM : z.isBylJsemZde() ? BYL_JSEM_ZDE : null;
	}

	/** Zda jde o odkaz na webovou stránku (http nebo https). Jiné odkazy z feedu karta neukazuje ani neotevírá. */
	static boolean jeWebovyOdkaz(final String url) {
		if (url == null || url.isBlank()) {
			return false;
		}
		try {
			final URL u = Urls.of(url);
			return "https".equals(u.getProtocol()) || "http".equals(u.getProtocol());
		} catch (final MalformedURLException ex) {
			return false;
		}
	}

	/** Podtržený popisek v barvě odkazu (čitelné i na tmavém vzhledu), kliknutí otevře adresu v prohlížeči. */
	static JLabel odkazovyPopisek(final String text, final String url) {
		final JCitelnyPopisek l = new JCitelnyPopisek(ODKAZ);
		l.setText(text);
		l.setFont(l.getFont().deriveFont(Font.PLAIN).deriveFont(Map.of(TextAttribute.UNDERLINE, TextAttribute.UNDERLINE_ON)));
		l.setToolTipText(url);
		l.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		l.addMouseListener(new MouseAdapter() {
			@Override
			public void mouseClicked(final MouseEvent e) {
				otevri(url);
			}
		});
		return l;
	}

	private static void otevri(final String url) {
		// Odkaz z feedu se otevře jen jako webová stránka, ne jako soubor nebo jiný protokol.
		if (jeWebovyOdkaz(url)) {
			try {
				BrowserOpener.displayURL(Urls.of(url));
			} catch (final MalformedURLException ex) {
				// Nenastane, jeWebovyOdkaz adresu už přečetl.
			}
		}
	}

	static void normalne(final JComponent c) {
		c.setFont(c.getFont().deriveFont(Font.PLAIN));
	}

	/** Řádek seznamu odsazený zleva. */
	static Box odsazenyRadek(final JComponent obsah) {
		final Box radek = Box.createHorizontalBox();
		radek.setAlignmentX(Component.LEFT_ALIGNMENT);
		radek.add(Box.createHorizontalStrut(ODSAZENI));
		radek.add(obsah);
		return radek;
	}

	/** Popisek, který se v úzkém řádku zkrátí výpustkou, místo aby řádek rozšiřoval. */
	static class JZkratitelnyPopisek extends JLabel {
		private static final long serialVersionUID = 1L;

		@Override
		public Dimension getMinimumSize() {
			return new Dimension(0, getPreferredSize().height);
		}
	}
}
