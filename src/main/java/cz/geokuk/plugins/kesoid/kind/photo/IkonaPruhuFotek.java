package cz.geokuk.plugins.kesoid.kind.photo;

import java.awt.*;
import java.time.format.DateTimeFormatter;
import java.util.List;

import javax.swing.Icon;

import cz.geokuk.plugins.kesoid.importek.KatalogFotek.FotkaVKatalogu;

/** Pruh až šesti malých náhledů fotek s časem nebo „bez polohy“ pod každým a „+N další“; do bubliny odznaku fotek na mapě. */
final class IkonaPruhuFotek implements Icon {

	static final int NEJVIC = 6;
	private static final int MEZERA = 4;
	private static final int POPISEK = 13;
	private static final int DALSI = 56;
	private static final DateTimeFormatter CAS = DateTimeFormatter.ofPattern("H:mm");
	private static final Font PISMO = new Font(Font.SANS_SERIF, Font.PLAIN, 10);

	private final NahledyFotek nahledy;
	private final List<FotkaVKatalogu> fotky;
	private final Runnable poNacteni;

	IkonaPruhuFotek(final NahledyFotek nahledy, final List<FotkaVKatalogu> fotky, final Runnable poNacteni) {
		this.nahledy = nahledy;
		this.fotky = fotky;
		this.poNacteni = poNacteni;
	}

	int ukazanych() {
		return Math.min(NEJVIC, fotky.size());
	}

	int dalsich() {
		return fotky.size() - ukazanych();
	}

	static String popisek(final FotkaVKatalogu fotka) {
		if (fotka.poloha() == null) {
			return "bez polohy";
		}
		return fotka.porizeno() == null ? "" : CAS.format(fotka.porizeno());
	}

	static String textDalsich(final int dalsich) {
		return "+" + dalsich + " další";
	}

	@Override
	public int getIconWidth() {
		return ukazanych() * (NahledyVPruhu.STRANA + MEZERA) + (dalsich() > 0 ? DALSI : 0);
	}

	@Override
	public int getIconHeight() {
		return NahledyVPruhu.STRANA + POPISEK;
	}

	@Override
	public void paintIcon(final Component c, final Graphics g, final int x, final int y) {
		final Graphics2D g2 = (Graphics2D) g.create();
		try {
			g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
			g2.setFont(PISMO);
			final FontMetrics fm = g2.getFontMetrics();
			final int strana = NahledyVPruhu.STRANA;
			for (int i = 0; i < ukazanych(); i++) {
				final FotkaVKatalogu f = fotky.get(i);
				final int x0 = x + i * (strana + MEZERA);
				final Icon nahled = NahledyVPruhu.zmensena(nahledy.najdi(f.cesta(), f.orientace(), poNacteni), strana);
				if (nahled == null) {
					g2.setColor(Color.LIGHT_GRAY);
					g2.fillRect(x0, y, strana, strana);
				} else {
					nahled.paintIcon(c, g2, x0 + (strana - nahled.getIconWidth()) / 2, y + (strana - nahled.getIconHeight()) / 2);
				}
				final String text = popisek(f);
				g2.setColor(Color.DARK_GRAY);
				g2.drawString(text, x0 + (strana - fm.stringWidth(text)) / 2, y + strana + POPISEK - 3);
			}
			if (dalsich() > 0) {
				g2.setColor(Color.DARK_GRAY);
				g2.drawString(textDalsich(dalsich()), x + ukazanych() * (strana + MEZERA) + 2, y + strana / 2 + 4);
			}
		} finally {
			g2.dispose();
		}
	}
}
