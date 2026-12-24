package cz.geokuk.plugins.kesoid.kind.photo;

import javax.swing.JLabel;
import javax.swing.SwingConstants;

import cz.geokuk.plugins.kesoid.Wpt;
import cz.geokuk.plugins.kesoid.detail.JKesoidDetail0;

/** Náhled a čas pořízení vybrané fotky. */
class JPhotoDetail extends JKesoidDetail0 {

	private static final long serialVersionUID = 1L;

	private final transient NahledyFotek nahledy;
	private final transient Runnable poNacteni = this::ukazNahled;
	private final JLabel jFotka = new JLabel();
	private transient Photo fotka;

	JPhotoDetail(final NahledyFotek nahledy) {
		this.nahledy = nahledy;
		jFotka.setHorizontalTextPosition(SwingConstants.CENTER);
		jFotka.setVerticalTextPosition(SwingConstants.BOTTOM);
		add(jFotka);
	}

	@Override
	public void napln(final Wpt wpt) {
		fotka = (Photo) wpt.getKesoid();
		jFotka.setText(fotka.casPorizeni());
		ukazNahled();
	}

	private void ukazNahled() {
		jFotka.setIcon(nahledy.najdi(fotka, poNacteni));
	}

	/** Popisek s náhledem a časem (testy). */
	JLabel popisek() {
		return jFotka;
	}
}
