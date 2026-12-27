package cz.geokuk.plugins.kesoid;

import java.awt.*;
import java.awt.font.FontRenderContext;
import java.awt.geom.RoundRectangle2D;

/** Odznak s fotoaparátem a počtem vpravo dole od ikony kešoidu, a prstýnek kolem tečky kešoidu s odznakem. */
public final class KresleniOdznaku {

	/** Odsazení levého horního rohu odznaku od středu ikony při měřítku ikon 1. */
	static final int POSUN_X = 5;
	static final int POSUN_Y = 4;
	static final int VYSKA = 13;
	/** Nejmenší průměr tečky, u které se kreslí prstýnek. */
	public static final int NEJMENSI_TECKA = 8;
	/** Kolik pixelů za střed ikony odznak může sahat při měřítku ikon 1 (pro oblast kreslení). */
	private static final int PRESAH = 48;
	private static final Color VYPLN = new Color(0x1E2A38);
	private static final Font PISMO = new Font(Font.SANS_SERIF, Font.BOLD, 10);
	private static final FontRenderContext FRC = new FontRenderContext(null, true, true);

	private KresleniOdznaku() {}

	/** Text počtu: nad 99 jen „99+“. */
	public static String text(final int pocet) {
		return pocet > 99 ? "99+" : Integer.toString(pocet);
	}

	/** Kolik pixelů vpravo a dolů od středu ikony odznak může sahat. */
	static int presah(final double meritko) {
		return (int) Math.ceil(PRESAH * Math.max(1, meritko));
	}

	/** Šířka odznaku při měřítku 1. */
	private static int sirka(final int pocet) {
		return 14 + (int) Math.ceil(PISMO.getStringBounds(text(pocet), FRC).getWidth()) + 3;
	}

	/** Obdélník odznaku u ikony se středem {@code stred}; odznak roste s ikonami. */
	public static Rectangle obdelnik(final Point stred, final int pocet, final double meritko) {
		return new Rectangle(stred.x + (int) Math.round(POSUN_X * meritko), stred.y + (int) Math.round(POSUN_Y * meritko), (int) Math.ceil(sirka(pocet) * meritko),
				(int) Math.ceil(VYSKA * meritko));
	}

	public static void kresli(final Graphics2D g, final Point stred, final int pocet, final double meritko) {
		final Rectangle o = obdelnik(stred, pocet, meritko);
		final Rectangle r = new Rectangle(0, 0, sirka(pocet), VYSKA);
		final Graphics2D g2 = (Graphics2D) g.create();
		try {
			g2.clip(o);
			g2.translate(o.x, o.y);
			g2.scale(meritko, meritko);
			g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
			final RoundRectangle2D tvar = new RoundRectangle2D.Double(r.x + 0.5, r.y + 0.5, r.width - 1.0, r.height - 1.0, 6, 6);
			g2.setColor(VYPLN);
			g2.fill(tvar);
			g2.setColor(Color.WHITE);
			g2.setStroke(new BasicStroke(1f));
			g2.draw(tvar);
			// Fotoaparát: tělo, hledáček a objektiv.
			g2.fillRect(r.x + 3, r.y + 4, 9, 6);
			g2.fillRect(r.x + 5, r.y + 3, 3, 1);
			g2.setColor(VYPLN);
			g2.fillOval(r.x + 5, r.y + 5, 4, 4);
			g2.setColor(Color.WHITE);
			g2.setFont(PISMO);
			g2.drawString(text(pocet), r.x + 14, r.y + 10);
		} finally {
			g2.dispose();
		}
	}

	/** Bílý prstýnek s tmavým obrysem kolem tečky o průměru {@code prumer}. */
	public static void prstynek(final Graphics2D g, final Point stred, final int prumer) {
		final Graphics2D g2 = (Graphics2D) g.create();
		try {
			g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			final double r = prumer / 2.0 + 2;
			g2.setStroke(new BasicStroke(3f));
			g2.setColor(VYPLN);
			g2.draw(new java.awt.geom.Ellipse2D.Double(stred.x - r, stred.y - r, 2 * r, 2 * r));
			g2.setStroke(new BasicStroke(1.5f));
			g2.setColor(Color.WHITE);
			g2.draw(new java.awt.geom.Ellipse2D.Double(stred.x - r, stred.y - r, 2 * r, 2 * r));
		} finally {
			g2.dispose();
		}
	}
}
