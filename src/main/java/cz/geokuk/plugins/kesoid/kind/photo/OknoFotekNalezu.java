package cz.geokuk.plugins.kesoid.kind.photo;

import java.awt.Window;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.util.List;

import javax.swing.*;

import cz.geokuk.plugins.kesoid.importek.KatalogFotek.FotkaVKatalogu;

/** Nemodální okénko fotek z nálezu jedné keše; z mapy i z detailu keše se otevírá totéž. Esc ho zavře. */
final class OknoFotekNalezu extends JDialog {

	private static final long serialVersionUID = 1L;

	private final JProhlizecFotekNalezu prohlizec;

	OknoFotekNalezu(final Window vlastnik, final NahledyFotek nahledy) {
		super(vlastnik, ModalityType.MODELESS);
		setDefaultCloseOperation(HIDE_ON_CLOSE);
		prohlizec = new JProhlizecFotekNalezu(nahledy);
		setContentPane(prohlizec);
		getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "zavrit");
		getRootPane().getActionMap().put("zavrit", new AbstractAction() {
			private static final long serialVersionUID = 1L;

			@Override
			public void actionPerformed(final ActionEvent e) {
				setVisible(false);
			}
		});
	}

	void ukaz(final String nazevKese, final List<FotkaVKatalogu> fotky, final int index) {
		setTitle(titulek(nazevKese, fotky.size()));
		prohlizec.ukaz(fotky, index);
		if (!isVisible()) {
			pack();
			setLocationRelativeTo(getOwner());
		}
		setVisible(true);
		toFront();
	}

	static String titulek(final String nazevKese, final int pocet) {
		return "Fotky z nálezu: " + nazevKese + " (" + pocet + ")";
	}
}
