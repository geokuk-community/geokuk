package cz.geokuk.util.gui;

import java.awt.*;
import java.awt.image.BufferedImage;

import javax.swing.*;

import cz.geokuk.framework.Action0;

/** Přepínač jen s ikonou: zapnutý má jemný podklad v barvě výběru vzhledu, vypnutý vybledlou ikonu. */
public class JIconCheckBox extends JCheckBox {
	/** Ikona s podkladem a rámečkem podle stavu; barvy se berou při kreslení, takže sedí i po změně vzhledu. */
	private class StavovaIkona implements Icon {
		private final boolean zapnuto;
		private final boolean podMysi;

		StavovaIkona(final boolean zapnuto, final boolean podMysi) {
			this.zapnuto = zapnuto;
			this.podMysi = podMysi;
		}

		@Override
		public int getIconHeight() {
			return icon.getIconHeight();
		}

		@Override
		public int getIconWidth() {
			return icon.getIconWidth();
		}

		@Override
		public void paintIcon(final Component c, final Graphics g0, final int x, final int y) {
			final Graphics2D g = (Graphics2D) g0.create();
			try {
				g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
				final int sirka = getIconWidth() + 2 * PRESAH;
				final int vyska = getIconHeight() + 2 * PRESAH;
				if (zapnuto) {
					g.setColor(smichej(getBackground(), barvaVyberu(), 0.45));
					g.fillRoundRect(x - PRESAH, y - PRESAH, sirka, vyska, ZAOBLENI, ZAOBLENI);
				}
				if (zapnuto || podMysi) {
					g.setColor(smichej(getBackground(), getForeground(), podMysi ? 0.7 : 0.35));
					g.drawRoundRect(x - PRESAH, y - PRESAH, sirka - 1, vyska - 1, ZAOBLENI, ZAOBLENI);
				}
				if (!zapnuto) {
					g.setComposite(AlphaComposite.SrcOver.derive(KRYTI_VYPNUTE));
				}
				icon.paintIcon(c, g, x, y);
			} finally {
				g.dispose();
			}
		}
	}

	/** O kolik bodů podklad a rámeček přesahují ikonu. */
	private static final int PRESAH = 3;
	private static final int ZAOBLENI = 6;
	/** Vypnutá ikona je vybledlá; stav je tak vidět i u neprůhledných obrázků ze sady ikon, které podklad zakryjí. */
	private static final float KRYTI_VYPNUTE = 0.35f;

	private static final long serialVersionUID = 1L;

	private Icon icon;

	private int maxVyskaIkony;

	{
		// Pevný okraj, ať se podklad a rámeček vejdou v každém vzhledu (Nimbus by okolo ikony nenechal nic).
		setBorder(BorderFactory.createEmptyBorder(PRESAH + 1, PRESAH + 1, PRESAH + 1, PRESAH + 1));
	}

	public JIconCheckBox() {}

	public JIconCheckBox(final Action0 action) {
		super(action);
		setIcon(action.getIcon());
	}

	public JIconCheckBox(final Icon icon) {
		super(icon);
	}

	/** Vyšší ikony se zmenší na tuto výšku, 0 = bez omezení. */
	public void setMaxVyskaIkony(final int maxVyskaIkony) {
		this.maxVyskaIkony = maxVyskaIkony;
	}

	@Override
	public void setIcon(final Icon defaultIcon) {
		final Icon ikona = zmensi(defaultIcon, maxVyskaIkony);
		icon = ikona;
		if (ikona == null) {
			super.setIcon(null);
			setRolloverIcon(null);
			setSelectedIcon(null);
			setRolloverSelectedIcon(null);
			return;
		}
		super.setIcon(new StavovaIkona(false, false));
		setRolloverIcon(new StavovaIkona(false, true));
		setSelectedIcon(new StavovaIkona(true, false));
		setRolloverSelectedIcon(new StavovaIkona(true, true));
	}

	private static Color barvaVyberu() {
		final Color barva = UIManager.getColor("List.selectionBackground");
		return barva != null ? barva : new Color(0xB8, 0xCF, 0xE5);
	}

	/** Barva mezi {@code a} a {@code b}; podíl 0 je {@code a}, 1 je {@code b}. */
	static Color smichej(final Color a, final Color b, final double podil) {
		return new Color(slozka(a.getRed(), b.getRed(), podil), slozka(a.getGreen(), b.getGreen(), podil), slozka(a.getBlue(), b.getBlue(), podil));
	}

	private static int slozka(final int a, final int b, final double podil) {
		return (int) Math.round(a + (b - a) * podil);
	}

	static Icon zmensi(final Icon ikona, final int maxVyska) {
		if (ikona == null || maxVyska <= 0 || ikona.getIconHeight() <= maxVyska) {
			return ikona;
		}
		final BufferedImage obr = new BufferedImage(ikona.getIconWidth(), ikona.getIconHeight(), BufferedImage.TYPE_INT_ARGB);
		final Graphics2D g = obr.createGraphics();
		ikona.paintIcon(null, g, 0, 0);
		g.dispose();
		final int sirka = Math.max(1, ikona.getIconWidth() * maxVyska / ikona.getIconHeight());
		return new ImageIcon(obr.getScaledInstance(sirka, maxVyska, Image.SCALE_SMOOTH));
	}
}
