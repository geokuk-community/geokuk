package cz.geokuk.plugins.kesoid.kind.photo;

import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import java.awt.BorderLayout;
import java.util.function.Consumer;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;

import cz.geokuk.plugins.kesoid.Wpt;
import cz.geokuk.plugins.kesoid.detail.JKesoidDetail0;

/** Náhled, čas pořízení a soubory RAW vybrané fotky; Otevřít ji ukáže v okénku fotek kolem ní. */
class JPhotoDetail extends JKesoidDetail0 {

	private static final long serialVersionUID = 1L;

	private final transient NahledyFotek nahledy;
	private final transient Runnable poNacteni = this::ukazNahled;
	private final JLabel jFotka = new JLabel();
	private final JButton otevrit = new JButton("Otevřít");
	private transient Photo fotka;

	JPhotoDetail(final NahledyFotek nahledy, final Consumer<Photo> otevri) {
		this.nahledy = nahledy;
		jFotka.setHorizontalTextPosition(SwingConstants.CENTER);
		jFotka.setVerticalTextPosition(SwingConstants.BOTTOM);
		otevrit.setToolTipText("Fotky kolem této fotky (dvojklik na bod nebo Enter)");
		otevrit.addActionListener(e -> {
			if (fotka != null) {
				otevri.accept(fotka);
			}
		});
		final JPanel panel = new JPanel(new BorderLayout(0, 4));
		panel.setOpaque(false);
		panel.add(jFotka, BorderLayout.CENTER);
		final JPanel dole = new JPanel();
		dole.setOpaque(false);
		dole.add(otevrit);
		panel.add(dole, BorderLayout.SOUTH);
		add(panel);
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

	/** Pro testy. */
	JButton otevrit() {
		return otevrit;
	}

	/** Popisek s náhledem a časem (testy). */
	JLabel popisek() {
		return jFotka;
	}
}
