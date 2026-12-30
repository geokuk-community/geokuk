package cz.geokuk.plugins.kesoid.kind.photo;

import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.function.Consumer;

import javax.swing.JComponent;

import cz.geokuk.plugins.kesoid.importek.KatalogFotek.CasoveOkno;
import cz.geokuk.plugins.kesoid.importek.KatalogFotek.FotkaVKatalogu;

/** Časová osa nálezu: celý interval, pruh zvoleného zúžení, čárky fotek, nález a sousední nálezy. Klik vybere nejbližší fotku v pruhu. */
final class JOsaNalezu extends JComponent {

	private static final long serialVersionUID = 1L;
	private static final DateTimeFormatter HODINY = DateTimeFormatter.ofPattern("H:mm");
	private static final int OKRAJ = 12;
	private static final Color PRUH = new Color(47, 111, 179, 36);
	private static final Color OBRYS_PRUHU = new Color(47, 111, 179, 115);
	private static final Color FOTKA = new Color(47, 111, 179);
	private static final Color MIMO = new Color(198, 198, 198);
	private static final Color VYBRANA = new Color(230, 126, 34);
	private static final Color NALEZ = new Color(192, 57, 43);
	private static final Color SOUSED = new Color(127, 140, 141);

	private transient ZuzeniFotek.Osa osa;
	private transient List<FotkaVKatalogu> fotky = List.of();
	private transient ZuzeniFotek.Volba volba;
	private transient FotkaVKatalogu vybrana;

	JOsaNalezu(final Consumer<FotkaVKatalogu> priKliku) {
		setPreferredSize(new Dimension(300, 46));
		setToolTipText("Fotky v čase kolem nálezu; klik vybere fotku");
		addMouseListener(new MouseAdapter() {
			@Override
			public void mouseClicked(final MouseEvent e) {
				final FotkaVKatalogu f = fotkaU(e.getX());
				if (f != null) {
					priKliku.accept(f);
				}
			}
		});
	}

	void nastav(final ZuzeniFotek.Osa osa, final List<FotkaVKatalogu> fotky) {
		this.osa = osa;
		this.fotky = List.copyOf(fotky);
		repaint();
	}

	void setVolba(final ZuzeniFotek.Volba volba) {
		this.volba = volba;
		repaint();
	}

	void setVybrana(final FotkaVKatalogu vybrana) {
		this.vybrana = vybrana;
		repaint();
	}

	/** Pro testy. */
	FotkaVKatalogu vybrana() {
		return vybrana;
	}

	/** Nejbližší fotka ve zvoleném zúžení k bodu na ose; null mimo ni nebo bez fotek. */
	FotkaVKatalogu fotkaU(final int x) {
		if (osa == null) {
			return null;
		}
		FotkaVKatalogu nejblizsi = null;
		int nejmene = Integer.MAX_VALUE;
		for (final FotkaVKatalogu f : fotky) {
			if (f.porizeno() != null && (volba == null || volba.obsahuje(f))) {
				final int d = Math.abs(x(f.porizeno()) - x);
				if (d < nejmene) {
					nejmene = d;
					nejblizsi = f;
				}
			}
		}
		return nejblizsi;
	}

	/** Vodorovná poloha času na ose. */
	int x(final LocalDateTime cas) {
		final CasoveOkno r = osa.rozsah();
		final double celkem = Duration.between(r.od(), r.doCasu()).toSeconds();
		final double cast = Duration.between(r.od(), cas).toSeconds() / Math.max(1, celkem);
		return OKRAJ + (int) Math.round(Math.max(0, Math.min(1, cast)) * (getWidth() - 2 * OKRAJ));
	}

	@Override
	protected void paintComponent(final Graphics g0) {
		if (osa == null) {
			return;
		}
		final Graphics2D g = (Graphics2D) g0.create();
		try {
			g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			final int y = 20;
			g.setFont(getFont().deriveFont(Math.max(9f, getFont().getSize2D() - 2)));
			final FontMetrics fm = g.getFontMetrics();
			g.setColor(Color.LIGHT_GRAY);
			g.fillRect(OKRAJ, y, getWidth() - 2 * OKRAJ, 2);
			if (volba != null && volba.okno() != null) {
				final int od = x(max(volba.okno().od(), osa.rozsah().od()));
				final int doX = x(min(volba.okno().doCasu(), osa.rozsah().doCasu()));
				g.setColor(PRUH);
				g.fillRoundRect(od, y - 7, Math.max(2, doX - od), 16, 4, 4);
				g.setColor(OBRYS_PRUHU);
				g.drawRoundRect(od, y - 7, Math.max(2, doX - od), 16, 4, 4);
			}
			for (final ZuzeniFotek.Znacka s : osa.sousede()) {
				znacka(g, s, SOUSED, y, true);
			}
			znacka(g, osa.nalez(), NALEZ, y, false);
			for (final FotkaVKatalogu f : fotky) {
				if (f.porizeno() != null && f != vybrana) {
					g.setColor(volba == null || volba.obsahuje(f) ? FOTKA : MIMO);
					g.fillRect(x(f.porizeno()) - 1, y - 6, 3, 14);
				}
			}
			if (vybrana != null && vybrana.porizeno() != null) {
				g.setColor(VYBRANA);
				g.fillRect(x(vybrana.porizeno()) - 1, y - 8, 3, 18);
			}
			g.setColor(getForeground());
			final CasoveOkno r = osa.rozsah();
			for (final LocalDateTime t : List.of(r.od(), osa.nalez().cas(), r.doCasu().minusSeconds(1))) {
				final String text = HODINY.format(t);
				final int sirka = fm.stringWidth(text);
				g.drawString(text, Math.max(0, Math.min(getWidth() - sirka, x(t) - sirka / 2)), y + 12 + fm.getAscent());
			}
		} finally {
			g.dispose();
		}
	}

	private void znacka(final Graphics2D g, final ZuzeniFotek.Znacka z, final Color barva, final int y, final boolean carkovane) {
		if (z.cas().isBefore(osa.rozsah().od()) || !z.cas().isBefore(osa.rozsah().doCasu())) {
			return;
		}
		final int x = x(z.cas());
		g.setColor(barva);
		final Stroke puvodni = g.getStroke();
		g.setStroke(carkovane ? new BasicStroke(1.5f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10f, new float[] { 3f, 2f }, 0f) : new BasicStroke(2f));
		g.drawLine(x, y - 12, x, y + 12);
		g.setStroke(puvodni);
		g.drawString(z.popis() + " " + HODINY.format(z.cas()), x + 3, y - 12);
	}

	private static LocalDateTime max(final LocalDateTime a, final LocalDateTime b) {
		return a.isAfter(b) ? a : b;
	}

	private static LocalDateTime min(final LocalDateTime a, final LocalDateTime b) {
		return a.isBefore(b) ? a : b;
	}
}
