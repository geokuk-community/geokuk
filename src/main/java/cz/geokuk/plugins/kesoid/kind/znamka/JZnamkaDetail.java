package cz.geokuk.plugins.kesoid.kind.znamka;

import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.font.TextAttribute;
import java.net.MalformedURLException;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import javax.swing.*;

import cz.geokuk.plugins.kesoid.Wpt;
import cz.geokuk.plugins.kesoid.detail.JCitelnyPopisek;
import cz.geokuk.plugins.kesoid.detail.JKesoidDetail0;
import cz.geokuk.plugins.kesoid.importek.ZnamkaZFeedu;
import cz.geokuk.util.lang.FString;
import cz.geokuk.util.net.Urls;
import cz.geokuk.util.process.BrowserOpener;

/**
 * Karta turistické známky: stav sbírky, země, popis, odkazy a prodejní místa. Číslo, název a odkaz na oficiální stránky ukazuje společná část karty.
 * <p>
 * Karta kontejner nerozšiřuje: šířku si nárokuje jen {@link #SIRKA_V_ZNACICH} násobků velikosti písma, delší texty zkrátí (popis zalomí) a celé je ukáže v
 * tooltipu.
 */
public class JZnamkaDetail extends JKesoidDetail0 {

	private static final long serialVersionUID = 1L;

	/** Šířka karty jako násobek velikosti písma, zhruba jako karta keše. */
	private static final float SIRKA_V_ZNACICH = 25f;
	private static final int RADKU_POPISU = 3;
	private static final int MAX_MIST = 3;
	private static final int ODSAZENI_MIST = 8;
	/** Svislá mezera mezi oddíly karty. */
	private static final int MEZERA = 3;

	// Syté odstíny: JCitelnyPopisek je na světlém pozadí ztmaví, na tmavém zůstanou barevné (bledé by zesvětlil skoro do bíla).
	private static final Color MAM = Color.GREEN;
	private static final Color BYL_JSEM_ZDE = new Color(0xFF, 0x99, 0x00);
	private static final Color ODKAZ = new Color(0x33, 0x99, 0xFF);
	private static final Color UPOZORNENI = new Color(0xFF, 0x55, 0x00);

	private final JCitelnyPopisek jStav = new JCitelnyPopisek(null);
	private final JLabel jZeme = new JZkratitelnyPopisek();
	private final JLabel jPopis = new JLabel();
	private final Box jOdkazy = Box.createHorizontalBox();
	private final JLabel jMistaNadpis = new JLabel("Prodejní místa:");
	private final Box jMista = Box.createVerticalBox();

	public JZnamkaDetail() {
		setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
		// Jinak by BoxLayout odvodil zarovnání vlevo z řádků a kontejner, který řádky zarovnává na střed, by se rozšířil.
		setAlignmentX(Component.CENTER_ALIGNMENT);
		jStav.setFont(jStav.getFont().deriveFont(Font.BOLD));
		normalne(jZeme);
		normalne(jMistaNadpis);
		jPopis.setFont(jPopis.getFont().deriveFont(Font.PLAIN, jPopis.getFont().getSize2D() - 1));

		final Box radekStavu = Box.createHorizontalBox();
		radekStavu.add(jStav);
		radekStavu.add(Box.createHorizontalStrut(8));
		radekStavu.add(jZeme);

		for (final JComponent c : new JComponent[] { radekStavu, jPopis, jOdkazy, jMistaNadpis, jMista }) {
			if (c == jPopis || c == jOdkazy || c == jMistaNadpis) {
				final Component mezera = Box.createVerticalStrut(MEZERA);
				((JComponent) mezera).setAlignmentX(Component.LEFT_ALIGNMENT);
				add(mezera);
			}
			c.setAlignmentX(Component.LEFT_ALIGNMENT);
			add(c);
		}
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

	private int sirka() {
		return Math.round(getFont().getSize2D() * SIRKA_V_ZNACICH);
	}

	@Override
	public void napln(final Wpt wpt) {
		final Znamka z = (Znamka) wpt.getKesoid();
		jStav.setText(z.stavSbirky());
		jStav.setOdstin(z.getPocetPodob() > 0 ? MAM : z.isBylJsemZde() ? BYL_JSEM_ZDE : null);
		final String zeme = z.ceskyNazevZeme();
		jZeme.setText(zeme);
		jZeme.setToolTipText(zeme);

		final String popis = z.getPopis();
		if (popis == null || popis.isBlank()) {
			jPopis.setText(null);
			jPopis.setToolTipText(null);
			jPopis.setVisible(false);
		} else {
			final FontMetrics fm = jPopis.getFontMetrics(jPopis.getFont());
			final List<String> radky = zalom(popis.strip(), fm, sirka(), RADKU_POPISU);
			final StringBuilder sb = new StringBuilder("<html>");
			for (int i = 0; i < radky.size(); i++) {
				sb.append(i == 0 ? "" : "<br>").append(FString.html(radky.get(i)));
			}
			jPopis.setText(sb.toString());
			jPopis.setToolTipText("<html><div style='width:400px'>" + FString.html(popis) + "</div>");
			jPopis.setVisible(true);
		}

		jOdkazy.removeAll();
		odkaz("Web", z.getOdkazWeb());
		odkaz("Wikipedie", z.getOdkazWikipedie());
		odkaz("Facebook", z.getOdkazFacebook());
		jOdkazy.setVisible(jOdkazy.getComponentCount() > 0);

		naplnMista(z.getProdejniMista());
		revalidate();
		repaint();
	}

	private void naplnMista(final List<ZnamkaZFeedu.ProdejniMisto> mista) {
		jMista.removeAll();
		final List<ZnamkaZFeedu.ProdejniMisto> bezne = new ArrayList<>();
		for (final ZnamkaZFeedu.ProdejniMisto m : mista) {
			if (m.systemove()) {
				// Systémové místo („Prodej dočasně pozastaven“) je upozornění, patří nahoru.
				final JCitelnyPopisek l = new JCitelnyPopisek(UPOZORNENI);
				normalne(l);
				l.setText(m.nazev());
				l.setToolTipText(m.nazev());
				jMista.add(radekMista(l));
			} else {
				bezne.add(m);
			}
		}
		for (int i = 0; i < Math.min(MAX_MIST, bezne.size()); i++) {
			jMista.add(misto(bezne.get(i)));
		}
		if (bezne.size() > MAX_MIST) {
			final JLabel dalsi = new JLabel("… a další " + (bezne.size() - MAX_MIST));
			normalne(dalsi);
			jMista.add(radekMista(dalsi));
		}
		jMistaNadpis.setVisible(!mista.isEmpty());
		jMista.setVisible(!mista.isEmpty());
	}

	private static JComponent misto(final ZnamkaZFeedu.ProdejniMisto m) {
		final JLabel nazev = new JZkratitelnyPopisek();
		normalne(nazev);
		nazev.setText(m.nazev());
		nazev.setToolTipText(m.nazev());
		final Box radek = radekMista(nazev);
		if (m.web() != null) {
			radek.add(Box.createHorizontalStrut(6));
			radek.add(odkazovyPopisek("web", m.web()));
		}
		return radek;
	}

	private static Box radekMista(final JComponent obsah) {
		final Box radek = Box.createHorizontalBox();
		radek.setAlignmentX(Component.LEFT_ALIGNMENT);
		radek.add(Box.createHorizontalStrut(ODSAZENI_MIST));
		radek.add(obsah);
		return radek;
	}

	private void odkaz(final String text, final String url) {
		if (url == null) {
			return;
		}
		if (jOdkazy.getComponentCount() > 0) {
			jOdkazy.add(Box.createHorizontalStrut(10));
		}
		jOdkazy.add(odkazovyPopisek(text, url));
	}

	/** Podtržený popisek v barvě odkazu (čitelné i na tmavém vzhledu), kliknutí otevře adresu v prohlížeči. */
	private static JLabel odkazovyPopisek(final String text, final String url) {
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
		try {
			final URL u = Urls.of(url);
			// Odkaz z feedu se otevře jen jako webová stránka, ne jako soubor nebo jiný protokol.
			if ("https".equals(u.getProtocol()) || "http".equals(u.getProtocol())) {
				BrowserOpener.displayURL(u);
			}
		} catch (final MalformedURLException ex) {
			// Feed dal neplatný odkaz, není co otevřít.
		}
	}

	private static void normalne(final JComponent c) {
		c.setFont(c.getFont().deriveFont(Font.PLAIN));
	}

	/**
	 * Text zalomený po slovech do nejvýš {@code maxRadku} řádků širokých nejvýš {@code sirka} pixelů. Co se nevejde, nahradí výpustka na konci posledního
	 * řádku. Slovo delší než řádek se rozdělí.
	 */
	static List<String> zalom(final String text, final FontMetrics fm, final int sirka, final int maxRadku) {
		final List<String> radky = new ArrayList<>();
		final String[] slova = text.split("\\s+");
		String radek = "";
		int i = 0;
		while (i < slova.length && radky.size() < maxRadku) {
			final String slovo = slova[i];
			final String zkusmo = radek.isEmpty() ? slovo : radek + " " + slovo;
			if (fm.stringWidth(zkusmo) <= sirka) {
				radek = zkusmo;
				i++;
			} else if (radek.isEmpty()) {
				// Slovo samo je delší než řádek: na řádek se vejde jen jeho začátek.
				int n = slovo.length() - 1;
				while (n > 1 && fm.stringWidth(slovo.substring(0, n)) > sirka) {
					n--;
				}
				radky.add(slovo.substring(0, n));
				slova[i] = slovo.substring(n);
			} else {
				radky.add(radek);
				radek = "";
			}
		}
		if (!radek.isEmpty()) {
			radky.add(radek);
		}
		if (i < slova.length) {
			// Zbyl text: poslední řádek zkrátit tak, aby se za něj vešla výpustka.
			String posledni = radky.get(radky.size() - 1);
			while (!posledni.isEmpty() && fm.stringWidth(posledni + " …") > sirka) {
				posledni = posledni.substring(0, posledni.length() - 1);
			}
			radky.set(radky.size() - 1, posledni.stripTrailing() + " …");
		}
		return radky;
	}

	/** Popisek, který se v úzkém řádku zkrátí výpustkou, místo aby řádek rozšiřoval. */
	private static class JZkratitelnyPopisek extends JLabel {
		private static final long serialVersionUID = 1L;

		@Override
		public Dimension getMinimumSize() {
			return new Dimension(0, getPreferredSize().height);
		}
	}
}
