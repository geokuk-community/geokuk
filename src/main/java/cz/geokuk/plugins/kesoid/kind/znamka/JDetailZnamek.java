package cz.geokuk.plugins.kesoid.kind.znamka;

import java.awt.Component;
import java.awt.Dimension;

import javax.swing.BoxLayout;

import cz.geokuk.plugins.kesoid.Wpt;
import cz.geokuk.plugins.kesoid.detail.JKesoidDetail0;

/** Detail pluginu známek (jeden na plugin): podle kešoidu ukáže kartu známky, nebo kartu prodejního místa. */
public class JDetailZnamek extends JKesoidDetail0 {

	private static final long serialVersionUID = 1L;

	private final JZnamkaDetail jZnamka = new JZnamkaDetail();
	private final JProdejniMistoDetail jMisto = new JProdejniMistoDetail();

	public JDetailZnamek() {
		setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
		// Jako karty: zarovnání vlevo odvozené z řádků by kontejner rozšířilo.
		setAlignmentX(Component.CENTER_ALIGNMENT);
		add(jZnamka);
		add(jMisto);
		jMisto.setVisible(false);
	}

	@Override
	public void napln(final Wpt wpt) {
		final boolean misto = wpt.getKesoid() instanceof ProdejniMisto;
		jZnamka.setVisible(!misto);
		jMisto.setVisible(misto);
		if (misto) {
			jMisto.napln(wpt);
		} else {
			jZnamka.napln(wpt);
		}
	}

	@Override
	public void setNejvetsiSirka(final int sirka) {
		super.setNejvetsiSirka(sirka);
		jZnamka.setNejvetsiSirka(sirka);
		jMisto.setNejvetsiSirka(sirka);
	}

	/** Roztáhne se na šířku kontejneru jako karty. */
	@Override
	public Dimension getMaximumSize() {
		final Dimension d = super.getMaximumSize();
		d.width = Integer.MAX_VALUE;
		return d;
	}

	/** Jen pro testy. */
	JZnamkaDetail getJZnamka() {
		return jZnamka;
	}

	/** Jen pro testy. */
	JProdejniMistoDetail getJMisto() {
		return jMisto;
	}
}
