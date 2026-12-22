package cz.geokuk.plugins.kesoid.kind.znamka;

import java.awt.Component;
import java.awt.Font;

import javax.swing.*;

import cz.geokuk.plugins.kesoid.Wpt;
import cz.geokuk.plugins.kesoid.detail.JCitelnyPopisek;

/**
 * Karta prodejního místa turistických známek: web a souhrn prodávaných známek („Prodává 3 známky (nemám 2)“). Seznam známek je v oddílu Souvisí detailu keše,
 * název a kód místa ukazuje společná část karty.
 */
public class JProdejniMistoDetail extends JKartaZnamek0 {

	private static final long serialVersionUID = 1L;

	private final Box jWeb = Box.createHorizontalBox();
	private final JCitelnyPopisek jSouhrn = new JCitelnyPopisek(null);

	public JProdejniMistoDetail() {
		jSouhrn.setFont(jSouhrn.getFont().deriveFont(Font.BOLD));
		jWeb.setAlignmentX(Component.LEFT_ALIGNMENT);
		add(jWeb);
		final JComponent mezera = (JComponent) Box.createVerticalStrut(MEZERA);
		mezera.setAlignmentX(Component.LEFT_ALIGNMENT);
		add(mezera);
		jSouhrn.setAlignmentX(Component.LEFT_ALIGNMENT);
		add(jSouhrn);
	}

	@Override
	public void napln(final Wpt wpt) {
		final ProdejniMisto misto = (ProdejniMisto) wpt.getKesoid();
		jWeb.removeAll();
		if (jeWebovyOdkaz(misto.getWeb())) {
			jWeb.add(odkazovyPopisek("Web", misto.getWeb()));
		}
		jWeb.setVisible(jWeb.getComponentCount() > 0);
		jSouhrn.setText(misto.souhrn());
		revalidate();
		repaint();
	}

	/** Jen pro testy. */
	Box getJWeb() {
		return jWeb;
	}

	/** Jen pro testy. */
	JLabel getJSouhrn() {
		return jSouhrn;
	}
}
