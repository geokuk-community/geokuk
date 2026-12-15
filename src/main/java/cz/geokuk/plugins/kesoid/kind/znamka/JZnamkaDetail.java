package cz.geokuk.plugins.kesoid.kind.znamka;

import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.net.MalformedURLException;
import java.net.URL;

import javax.swing.*;

import cz.geokuk.plugins.kesoid.Wpt;
import cz.geokuk.plugins.kesoid.detail.JKesoidDetail0;
import cz.geokuk.plugins.kesoid.importek.ZnamkaZFeedu;
import cz.geokuk.util.lang.FString;
import cz.geokuk.util.net.Urls;
import cz.geokuk.util.process.BrowserOpener;

/** Karta turistické známky: země, stav sbírky, popis, odkazy a prodejní místa. Číslo, název a odkaz na oficiální stránky ukazuje společná část karty. */
public class JZnamkaDetail extends JKesoidDetail0 {

	private static final long serialVersionUID = 1L;
	/** Kolik znaků popisu se ukáže, celý je v tooltipu. */
	private static final int DELKA_POPISU = 160;
	private static final int MAX_MIST = 5;

	private final JLabel jZeme = new JLabel();
	private final JLabel jStav = new JLabel();
	private final JLabel jPopis = new JLabel();
	private final Box jOdkazy = Box.createHorizontalBox();
	private final Box jMista = Box.createVerticalBox();

	public JZnamkaDetail() {
		setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
		for (final JComponent c : new JComponent[] { jZeme, jStav, jPopis, jOdkazy, jMista }) {
			c.setAlignmentX(Component.LEFT_ALIGNMENT);
			add(c);
		}
	}

	@Override
	public void napln(final Wpt wpt) {
		final Znamka z = (Znamka) wpt.getKesoid();
		jZeme.setText(z.getNazevZeme());
		jStav.setText("<html><b>" + FString.html(z.stavSbirky()) + "</b>");
		final String popis = z.getPopis();
		if (popis == null) {
			jPopis.setText(null);
			jPopis.setToolTipText(null);
		} else {
			final String kratky = popis.length() > DELKA_POPISU ? popis.substring(0, DELKA_POPISU) + "…" : popis;
			jPopis.setText("<html><div style='width:250px'>" + FString.html(kratky) + "</div>");
			jPopis.setToolTipText("<html><div style='width:400px'>" + FString.html(popis) + "</div>");
		}
		jOdkazy.removeAll();
		odkaz("Web", z.getOdkazWeb());
		odkaz("Wikipedie", z.getOdkazWikipedie());
		odkaz("Facebook", z.getOdkazFacebook());
		jMista.removeAll();
		int n = 0;
		for (final ZnamkaZFeedu.ProdejniMisto m : z.getProdejniMista()) {
			if (n++ == MAX_MIST) {
				jMista.add(new JLabel("… a další prodejní místa (" + z.getProdejniMista().size() + ")"));
				break;
			}
			jMista.add(misto(m));
		}
		revalidate();
		repaint();
	}

	private JComponent misto(final ZnamkaZFeedu.ProdejniMisto m) {
		if (m.systemove()) {
			final JLabel l = new JLabel(m.nazev());
			l.setForeground(new Color(0xB0, 0x40, 0x00));
			return l;
		}
		final JLabel l = new JLabel("<html>Prodej: " + FString.html(m.nazev()) + (m.web() == null ? "" : " — <a href=''>web</a>"));
		if (m.web() != null) {
			naOdkaz(l, m.web());
		}
		return l;
	}

	private void odkaz(final String text, final String url) {
		if (url == null) {
			return;
		}
		if (jOdkazy.getComponentCount() > 0) {
			jOdkazy.add(Box.createHorizontalStrut(8));
		}
		final JLabel l = new JLabel("<html><a href=''>" + text + "</a>");
		naOdkaz(l, url);
		jOdkazy.add(l);
	}

	private static void naOdkaz(final JLabel l, final String url) {
		l.setToolTipText(url);
		l.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		l.addMouseListener(new MouseAdapter() {
			@Override
			public void mouseClicked(final MouseEvent e) {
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
		});
	}
}
