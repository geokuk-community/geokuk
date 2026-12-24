package cz.geokuk.plugins.kesoid.kind.znamka;

import java.awt.Component;
import java.awt.Font;
import java.awt.FontMetrics;
import java.util.ArrayList;
import java.util.List;

import javax.swing.*;

import cz.geokuk.plugins.kesoid.Wpt;
import cz.geokuk.plugins.kesoid.detail.JCitelnyPopisek;
import cz.geokuk.plugins.kesoid.importek.ZnamkaZFeedu;
import cz.geokuk.util.lang.FString;

/**
 * Karta turistické známky: stav sbírky, země, popis, odkazy a prodejní místa, která nejsou na mapě (systémová upozornění jako „Prodej dočasně pozastaven“ a místa
 * bez souřadnic nebo bez id). Místa na mapě jsou kešoidy a ukazuje je oddíl Souvisí detailu keše. Číslo, název a odkaz na oficiální stránky ukazuje společná část
 * karty.
 * <p>
 * Karta kontejner nerozšiřuje (viz {@link JKartaZnamek0}), delší texty zkrátí (popis a názvy prodejních míst s adresou zalomí) a celé je ukáže v
 * tooltipu.
 */
public class JZnamkaDetail extends JKartaZnamek0 {

	private static final long serialVersionUID = 1L;

	private static final int RADKU_POPISU = 3;
	private static final int MAX_MIST = 3;
	/** Název prodejního místa obsahuje adresu; zalomí se nejvýš na tolik řádků. */
	private static final int RADKU_MISTA = 5;
	/** Mezera mezi názvem místa a odkazem „web“. */
	private static final int MEZERA_PRED_WEBEM = 6;

	private final JCitelnyPopisek jStav = new JCitelnyPopisek(null);
	private final JLabel jZeme = new JZkratitelnyPopisek();
	private final JLabel jPopis = new JLabel();
	private final Box jOdkazy = Box.createHorizontalBox();
	private final JLabel jMistaNadpis = new JLabel("Prodejní místa mimo mapu:");
	private final Box jMista = Box.createVerticalBox();
	private final Box jUpozorneni = Box.createVerticalBox();

	public JZnamkaDetail() {
		jStav.setFont(jStav.getFont().deriveFont(Font.BOLD));
		normalne(jZeme);
		normalne(jMistaNadpis);
		jPopis.setFont(jPopis.getFont().deriveFont(Font.PLAIN, jPopis.getFont().getSize2D() - 1));

		final Box radekStavu = Box.createHorizontalBox();
		radekStavu.add(jStav);
		radekStavu.add(Box.createHorizontalStrut(8));
		radekStavu.add(jZeme);

		for (final JComponent c : new JComponent[] { radekStavu, jPopis, jOdkazy, jUpozorneni, jMistaNadpis, jMista }) {
			if (c == jPopis || c == jOdkazy || c == jUpozorneni || c == jMistaNadpis) {
				final Component mezera = Box.createVerticalStrut(MEZERA);
				((JComponent) mezera).setAlignmentX(Component.LEFT_ALIGNMENT);
				add(mezera);
			}
			c.setAlignmentX(Component.LEFT_ALIGNMENT);
			add(c);
		}
	}

	@Override
	public void napln(final Wpt wpt) {
		final Znamka z = (Znamka) wpt.getKesoid();
		jStav.setText(z.stavSbirky());
		jStav.setOdstin(odstinStavu(z));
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

		naplnMista(z);
		revalidate();
		repaint();
	}

	private void naplnMista(final Znamka z) {
		final List<ZnamkaZFeedu.MistoZFeedu> mista = z.getProdejniMista();
		jMista.removeAll();
		jUpozorneni.removeAll();
		final List<ZnamkaZFeedu.MistoZFeedu> mimoMapu = new ArrayList<>();
		for (final ZnamkaZFeedu.MistoZFeedu m : mista) {
			if (m.systemove()) {
				// Systémové místo („Prodej dočasně pozastaven“) je upozornění, patří nahoru.
				final JCitelnyPopisek l = new JCitelnyPopisek(UPOZORNENI);
				normalne(l);
				l.setText(m.nazev());
				l.setToolTipText(m.nazev());
				l.setAlignmentX(Component.LEFT_ALIGNMENT);
				jUpozorneni.add(l);
			} else if (!jeNaMape(z, m)) {
				mimoMapu.add(m);
			}
		}
		for (int i = 0; i < Math.min(MAX_MIST, mimoMapu.size()); i++) {
			jMista.add(misto(mimoMapu.get(i)));
		}
		if (mimoMapu.size() > MAX_MIST) {
			final JLabel dalsi = new JLabel("… a další " + (mimoMapu.size() - MAX_MIST));
			normalne(dalsi);
			jMista.add(odsazenyRadek(dalsi));
		}
		jUpozorneni.setVisible(jUpozorneni.getComponentCount() > 0);
		jMistaNadpis.setVisible(!mimoMapu.isEmpty());
		jMista.setVisible(!mimoMapu.isEmpty());
	}

	/** Místo je na mapě jako kešoid (a v oddílu Souvisí), když místo s jeho id vzniklo jako kešoid; souřadnice mohlo dostat z jiného výskytu. */
	static boolean jeNaMape(final Znamka z, final ZnamkaZFeedu.MistoZFeedu m) {
		return !m.systemove() && m.id() > 0 && z.jeMistoNaMape(m.id());
	}

	/** Řádek prodejního místa. Dlouhý název (s adresou) se zalomí do šířky karty, aby byla adresa vidět celá. */
	private JComponent misto(final ZnamkaZFeedu.MistoZFeedu m) {
		final JLabel nazev = new JLabel();
		normalne(nazev);
		final JLabel web = jeWebovyOdkaz(m.web()) ? odkazovyPopisek("web", m.web()) : null;
		int sirkaNazvu = sirka() - ODSAZENI;
		if (web != null) {
			sirkaNazvu -= MEZERA_PRED_WEBEM + web.getPreferredSize().width;
		}
		nazev.setText(zalomenyText(m.nazev(), nazev.getFontMetrics(nazev.getFont()), sirkaNazvu, RADKU_MISTA));
		nazev.setToolTipText(m.nazev());
		nazev.setAlignmentY(Component.TOP_ALIGNMENT);
		final Box radek = odsazenyRadek(nazev);
		if (web != null) {
			radek.add(Box.createHorizontalStrut(MEZERA_PRED_WEBEM));
			web.setAlignmentY(Component.TOP_ALIGNMENT);
			radek.add(web);
		}
		radek.add(Box.createHorizontalGlue());
		return radek;
	}

	/** Text, který se vejde na řádek, beze změny; delší zalomený po slovech do HTML s řádky oddělenými {@code <br>}. */
	static String zalomenyText(final String text, final FontMetrics fm, final int sirka, final int maxRadku) {
		if (text == null || fm.stringWidth(text) <= sirka) {
			return text;
		}
		final List<String> radky = zalom(text.strip(), fm, sirka, maxRadku);
		final StringBuilder sb = new StringBuilder("<html>");
		for (int i = 0; i < radky.size(); i++) {
			sb.append(i == 0 ? "" : "<br>").append(FString.html(radky.get(i)));
		}
		return sb.toString();
	}

	private void odkaz(final String text, final String url) {
		if (!jeWebovyOdkaz(url)) {
			// Do 6.5.0 se ukazoval i odkaz s jiným protokolem (jen se neotevřel); feed podle dokumentace dává jen http a https.
			return;
		}
		if (jOdkazy.getComponentCount() > 0) {
			jOdkazy.add(Box.createHorizontalStrut(10));
		}
		jOdkazy.add(odkazovyPopisek(text, url));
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
}
