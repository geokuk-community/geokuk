package cz.geokuk.plugins.mapy.sprava.gui;

import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Rectangle;
import java.awt.event.ActionEvent;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;

import javax.swing.*;

/**
 * Ovládání správce offline map klávesnicí. Prvky jde projít Tabem a použít mezerníkem nebo Enterem; klik myší jim fokus nedá, takže se popup s myší zavírá jako dosud.
 */
final class KlavesnicePopupu {

	private static final String OVLADATELNY = "geokuk.klavesnice";
	/** Jméno místa v popupu; přestavba prvek vymění, místo zůstane. */
	private static final String MISTO = "geokuk.misto";
	private static final String[] KLAVESY = { "SPACE", "ENTER" };

	private KlavesnicePopupu() {}

	/** Odkaz nebo políčko; mezerník umí Swing sám, Enter přidá tato metoda. */
	static void povol(final AbstractButton b) {
		b.setFocusable(true);
		b.setRequestFocusEnabled(false);
		b.getInputMap().put(KeyStroke.getKeyStroke("ENTER"), "pressed");
		b.getInputMap().put(KeyStroke.getKeyStroke("released ENTER"), "released");
		b.putClientProperty(OVLADATELNY, true);
		b.addFocusListener(new FocusAdapter() {
			@Override
			public void focusGained(final FocusEvent e) {
				ukaz(b);
			}
		});
	}

	/** Popisek, který se chová jako tlačítko; {@code misto} může být null, když ho má předek. Zaostřený má barvu výběru. */
	static void povol(final JLabel popisek, final String misto, final Runnable akce) {
		setMisto(popisek, misto);
		popisek.putClientProperty(OVLADATELNY, true);
		popisek.setFocusable(true);
		for (final String k : KLAVESY) {
			popisek.getInputMap().put(KeyStroke.getKeyStroke(k), OVLADATELNY);
		}
		popisek.getActionMap().put(OVLADATELNY, new AbstractAction() {
			private static final long serialVersionUID = 1L;

			@Override
			public void actionPerformed(final ActionEvent e) {
				akce.run();
			}
		});
		popisek.addFocusListener(new FocusAdapter() {
			private Color barva;

			@Override
			public void focusGained(final FocusEvent e) {
				barva = popisek.getForeground();
				popisek.setOpaque(true);
				popisek.setBackground(UIManager.getColor("List.selectionBackground"));
				popisek.setForeground(UIManager.getColor("List.selectionForeground"));
				ukaz(popisek);
			}

			@Override
			public void focusLost(final FocusEvent e) {
				popisek.setOpaque(false);
				popisek.setBackground(null);
				popisek.setForeground(barva);
				popisek.repaint();
			}
		});
	}

	static void setMisto(final JComponent c, final String misto) {
		c.putClientProperty(MISTO, misto);
	}

	/** Místo prvku: jméno nejvzdálenějšího pojmenovaného předka pod {@code koren}, jinak jeho vlastní; null u nepojmenovaného. */
	static String misto(final Component c, final Container koren) {
		String misto = null;
		for (Component k = c; k != null && k != koren; k = k.getParent()) {
			final Object m = k instanceof JComponent ? ((JComponent) k).getClientProperty(MISTO) : null;
			if (m != null) {
				misto = (String) m;
			}
		}
		return misto;
	}

	/** Prvek na daném místě, který jde ovládat; když tam žádný není, jiný ve stejném řádku mapy, jinak null. */
	static Component najdi(final Container koren, final String misto) {
		final Component presne = prvni(koren, koren, misto, false);
		final int radek = misto.lastIndexOf('|');
		return presne != null || radek < 0 ? presne : prvni(koren, koren, misto.substring(0, radek + 1), true);
	}

	private static Component prvni(final Container kde, final Container koren, final String misto, final boolean zacatek) {
		for (final Component c : kde.getComponents()) {
			if (!c.isVisible()) {
				continue;
			}
			if (c instanceof JComponent && c.isEnabled() && ((JComponent) c).getClientProperty(OVLADATELNY) != null) {
				final String m = misto(c, koren);
				if (m != null && (zacatek ? m.startsWith(misto) : m.equals(misto))) {
					return c;
				}
			}
			final Component v = c instanceof Container ? prvni((Container) c, koren, misto, zacatek) : null;
			if (v != null) {
				return v;
			}
		}
		return null;
	}

	/** Posune seznam, aby byl zaostřený prvek vidět. */
	private static void ukaz(final JComponent c) {
		c.scrollRectToVisible(new Rectangle(0, 0, c.getWidth(), c.getHeight()));
	}
}
