package cz.geokuk.plugins.kesoid.kind.znamka;

import java.awt.Component;
import java.awt.Font;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import javax.swing.*;

import cz.geokuk.plugins.kesoid.Wpt;
import cz.geokuk.plugins.kesoid.detail.JCitelnyPopisek;
import cz.geokuk.util.lang.FString;

/**
 * Karta prodejního místa turistických známek: web a prodávané známky se stavem ve sbírce, nemám nahoře. Název a kód místa ukazuje společná část karty.
 */
public class JProdejniMistoDetail extends JKartaZnamek0 {

	private static final long serialVersionUID = 1L;

	/** Nejvýš tolik řádků známek, zbytek je v tooltipu řádku „… a další“. */
	static final int MAX_ZNAMEK = 6;
	/** Nejvýš tolik řádků v tooltipu se zbylými známkami. */
	private static final int MAX_V_TOOLTIPU = 40;

	private final Box jWeb = Box.createHorizontalBox();
	private final JCitelnyPopisek jSouhrn = new JCitelnyPopisek(null);
	private final Box jZnamky = Box.createVerticalBox();

	public JProdejniMistoDetail() {
		jSouhrn.setFont(jSouhrn.getFont().deriveFont(Font.BOLD));
		for (final JComponent c : new JComponent[] { jWeb, jSouhrn, jZnamky }) {
			if (c != jWeb) {
				final JComponent mezera = (JComponent) Box.createVerticalStrut(MEZERA);
				mezera.setAlignmentX(Component.LEFT_ALIGNMENT);
				add(mezera);
			}
			c.setAlignmentX(Component.LEFT_ALIGNMENT);
			add(c);
		}
	}

	@Override
	public void napln(final Wpt wpt) {
		final ProdejniMisto misto = (ProdejniMisto) wpt.getKesoid();
		jWeb.removeAll();
		if (jeWebovyOdkaz(misto.getWeb())) {
			jWeb.add(odkazovyPopisek("Web", misto.getWeb()));
		}
		jWeb.setVisible(jWeb.getComponentCount() > 0);

		jSouhrn.setText(misto.souhrn() + ":");
		naplnZnamky(poradi(misto.getZnamky()));
		revalidate();
		repaint();
	}

	private void naplnZnamky(final List<Znamka> znamky) {
		jZnamky.removeAll();
		for (int i = 0; i < Math.min(MAX_ZNAMEK, znamky.size()); i++) {
			jZnamky.add(radekZnamky(znamky.get(i)));
		}
		if (znamky.size() > MAX_ZNAMEK) {
			final List<Znamka> zbyle = znamky.subList(MAX_ZNAMEK, znamky.size());
			final long nemam = zbyle.stream().filter(z -> z.getPocetPodob() == 0).count();
			final JLabel dalsi = new JLabel("… a další " + zbyle.size() + (nemam > 0 ? " (nemám " + nemam + ")" : ""));
			normalne(dalsi);
			dalsi.setToolTipText(tooltipZbylych(zbyle));
			jZnamky.add(odsazenyRadek(dalsi));
		}
		jZnamky.setVisible(!znamky.isEmpty());
	}

	private static JComponent radekZnamky(final Znamka z) {
		final JLabel nazev = new JZkratitelnyPopisek();
		normalne(nazev);
		nazev.setText(z.getNazev());
		nazev.setToolTipText(z.getNazev());
		final JCitelnyPopisek stav = new JCitelnyPopisek(odstinStavu(z));
		normalne(stav);
		stav.setText(z.stavSbirky());
		final Box radek = odsazenyRadek(nazev);
		radek.add(Box.createHorizontalStrut(6));
		radek.add(Box.createHorizontalGlue());
		radek.add(stav);
		return radek;
	}

	private static String tooltipZbylych(final List<Znamka> zbyle) {
		final StringBuilder sb = new StringBuilder("<html>");
		for (int i = 0; i < Math.min(MAX_V_TOOLTIPU, zbyle.size()); i++) {
			final Znamka z = zbyle.get(i);
			sb.append(i == 0 ? "" : "<br>").append(FString.html(z.getNazev())).append(" – ").append(FString.html(z.stavSbirky()));
		}
		if (zbyle.size() > MAX_V_TOOLTIPU) {
			sb.append("<br>…");
		}
		return sb.toString();
	}

	/** Pořadí v kartě: nejdřív známky, které nemám (i „byl jsem zde“), pak ty, které mám; uvnitř podle čísla. */
	static List<Znamka> poradi(final List<Znamka> znamky) {
		final List<Znamka> serazene = new ArrayList<>(znamky);
		serazene.sort(Comparator.comparing((Znamka z) -> z.getPocetPodob() > 0).thenComparing(ProdejniMistaZnamek.PODLE_CISLA));
		return serazene;
	}

	/** Jen pro testy. */
	Box getJWeb() {
		return jWeb;
	}

	/** Jen pro testy. */
	Box getJZnamky() {
		return jZnamky;
	}
}
