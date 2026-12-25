package cz.geokuk.plugins.kesoid.kind.photo;

import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import javax.swing.JLabel;
import javax.swing.SwingConstants;

import cz.geokuk.plugins.kesoid.Wpt;
import cz.geokuk.plugins.kesoid.detail.JKesoidDetail0;

/** Náhled, čas pořízení a soubory RAW vybrané fotky. */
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
		jFotka.setText(popis(fotka));
		ukazNahled();
	}

	private static String popis(final Photo fotka) {
		final String raw = fotka.getRaw().isEmpty() ? null : "RAW: " + String.join(", ", fotka.getRaw());
		return Stream.of(fotka.casPorizeni(), raw).filter(Objects::nonNull).collect(Collectors.joining(" · "));
	}

	private void ukazNahled() {
		jFotka.setIcon(nahledy.najdi(fotka, poNacteni));
	}

	/** Popisek s náhledem a časem (testy). */
	JLabel popisek() {
		return jFotka;
	}
}
