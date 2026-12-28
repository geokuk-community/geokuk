package cz.geokuk.plugins.kesoid.kind.photo;

import java.awt.*;
import java.util.List;

import javax.swing.*;

import cz.geokuk.plugins.kesoid.importek.KatalogFotek.FotkaVKatalogu;

/** Řádek „Fotky z nálezu (N)…“ v detailu keše; klik otevře okénko fotek. Skrytý, když fotky nejsou. */
final class JFotkyUNalezu extends JPanel {

	private static final long serialVersionUID = 1L;

	private final JButton odkaz = new JButton();
	private transient List<FotkaVKatalogu> fotky = List.of();

	JFotkyUNalezu(final Runnable otevriOkno) {
		setLayout(new FlowLayout(FlowLayout.LEFT, 0, 0));
		setBorder(BorderFactory.createEmptyBorder(4, 0, 0, 0));
		setOpaque(false);
		odkaz.setBorderPainted(false);
		odkaz.setContentAreaFilled(false);
		odkaz.setFocusPainted(false);
		odkaz.setMargin(new Insets(0, 0, 0, 0));
		odkaz.setFont(odkaz.getFont().deriveFont(Font.BOLD));
		odkaz.setForeground(new Color(0x1A5FB4));
		odkaz.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		odkaz.setToolTipText("Otevře okénko s fotkami pořízenými kolem nálezu keše");
		odkaz.addActionListener(e -> otevriOkno.run());
		add(odkaz);
		setVisible(false);
	}

	void ukaz(final List<FotkaVKatalogu> nove) {
		fotky = nove;
		setVisible(!nove.isEmpty());
		odkaz.setText(nadpis(nove.size()));
		revalidate();
		repaint();
	}

	static String nadpis(final int pocet) {
		return "Fotky z nálezu (" + pocet + ")…";
	}

	List<FotkaVKatalogu> fotky() {
		return fotky;
	}

	/** Pro testy. */
	String nadpis() {
		return odkaz.getText();
	}

	/** Pro testy. */
	JButton odkaz() {
		return odkaz;
	}
}
