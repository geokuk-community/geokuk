package cz.geokuk.plugins.kesoid.kind.photo;

import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.util.List;

import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;

/** Popis vybrané fotky pod ní: pořadí, soubor tučně a štítky (také u, bez polohy, RAW), pod tím datum a čas pořízení a čas vůči nálezu. */
final class JPopisFotky extends JPanel {

	private static final long serialVersionUID = 1L;
	private static final Color TAKE_U = new Color(230, 126, 34);
	private static final Color SEDA = new Color(127, 140, 141);

	/** Štítek u souboru; {@code takeU} je sousední nález, u kterého je fotka také. */
	record Stitek(String text, String tip, boolean takeU) {}

	private final JLabel poradi = new JLabel();
	private final JLabel soubor = new JLabel();
	private final JPanel stitky = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
	private final JLabel cas = new JLabel(" ", SwingConstants.CENTER);
	private transient List<Stitek> zobrazene = List.of();

	JPopisFotky() {
		super(new GridLayout(2, 1));
		final JPanel horni = new JPanel(new FlowLayout(FlowLayout.CENTER, 8, 0));
		poradi.setForeground(SEDA);
		soubor.setFont(soubor.getFont().deriveFont(Font.BOLD));
		stitky.setOpaque(false);
		horni.add(poradi);
		horni.add(soubor);
		horni.add(stitky);
		add(horni);
		add(cas);
		nastav("", "", "", List.of());
	}

	/** Prázdné texty a žádné štítky, když fotka není. */
	void nastav(final String poradi, final String soubor, final String cas, final List<Stitek> stitky) {
		this.poradi.setText(poradi);
		this.soubor.setText(soubor.isEmpty() ? " " : soubor);
		this.cas.setText(cas.isEmpty() ? " " : cas);
		zobrazene = List.copyOf(stitky);
		this.stitky.removeAll();
		for (final Stitek s : zobrazene) {
			final JLabel l = new JLabel(s.text());
			final Color barva = s.takeU() ? TAKE_U : SEDA;
			l.setForeground(barva);
			l.setToolTipText(s.tip());
			l.setFont(l.getFont().deriveFont(Math.max(9f, l.getFont().getSize2D() - 1)));
			l.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(barva), BorderFactory.createEmptyBorder(0, 4, 0, 4)));
			this.stitky.add(l);
		}
		this.stitky.revalidate();
		this.stitky.repaint();
	}

	/** Jedním řádkem bez štítků, například „2 / 3: f1.jpg, 1. 6. 2026 10:01 · −28 min od nálezu“; mezera bez fotky. */
	String text() {
		if (poradi.getText().isEmpty()) {
			return " ";
		}
		return poradi.getText() + ": " + soubor.getText() + (cas.getText().isBlank() ? "" : ", " + cas.getText());
	}

	List<Stitek> stitky() {
		return zobrazene;
	}

	/** Pro testy: počet štítků v panelu. */
	int stitkuVPanelu() {
		return stitky.getComponentCount();
	}
}
