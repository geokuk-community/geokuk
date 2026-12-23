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
 * Ovládání správce offline map klávesnicí. Prvky jde projít Tabem a použít mezerníkem nebo Enterem; klik myší jim fokus nedá, aby se popup zavřel po odjetí myši.
 */
final class KlavesnicePopupu {

	private static final String OVLADATELNY = "geokuk.klavesnice";
	/** Označení prvku; přestavba prvek vymění, nový má stejné označení. */
	private static final String OZNACENI = "geokuk.oznaceni";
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

	/** Popisek, který se chová jako tlačítko; {@code oznaceni} může být null, když ho má předek. Zaostřený má barvu výběru. */
	static void povol(final JLabel popisek, final String oznaceni, final Runnable akce) {
		setOznaceni(popisek, oznaceni);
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

	static void setOznaceni(final JComponent c, final String oznaceni) {
		c.putClientProperty(OZNACENI, oznaceni);
	}

	/** Označení nejvzdálenějšího označeného předka pod {@code koren}, jinak vlastní; null u neoznačeného prvku. */
	static String oznaceni(final Component c, final Container koren) {
		String oznaceni = null;
		for (Component k = c; k != null && k != koren; k = k.getParent()) {
			final Object m = k instanceof JComponent ? ((JComponent) k).getClientProperty(OZNACENI) : null;
			if (m != null) {
				oznaceni = (String) m;
			}
		}
		return oznaceni;
	}

	/** Prvek s daným označením, který jde ovládat; když žádný není, jiný ve stejném řádku mapy, jinak null. */
	static Component najdi(final Container koren, final String oznaceni) {
		final Component presne = prvni(koren, koren, oznaceni, false);
		final int radek = oznaceni.lastIndexOf('|');
		return presne != null || radek < 0 ? presne : prvni(koren, koren, oznaceni.substring(0, radek + 1), true);
	}

	private static Component prvni(final Container kde, final Container koren, final String oznaceni, final boolean zacatek) {
		for (final Component c : kde.getComponents()) {
			if (!c.isVisible()) {
				continue;
			}
			if (c instanceof JComponent && c.isEnabled() && ((JComponent) c).getClientProperty(OVLADATELNY) != null) {
				final String m = oznaceni(c, koren);
				if (m != null && (zacatek ? m.startsWith(oznaceni) : m.equals(oznaceni))) {
					return c;
				}
			}
			final Component v = c instanceof Container ? prvni((Container) c, koren, oznaceni, zacatek) : null;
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
