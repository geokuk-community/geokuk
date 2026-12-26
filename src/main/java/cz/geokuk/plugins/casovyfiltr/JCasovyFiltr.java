package cz.geokuk.plugins.casovyfiltr;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.ActionEvent;
import java.awt.event.MouseWheelEvent;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.EnumMap;
import java.util.Map;

import javax.swing.*;

import cz.geokuk.plugins.casovyfiltr.CasovyFiltrModel.Rozsah;

/** Řádek časového filtru pod lištou nástrojů: střed posuvníkem a šipkami, okno čipy nebo kolečkem myši nad posuvníkem. Vidět je, jen když filtr filtruje. */
public class JCasovyFiltr extends JPanel {

	private static final long serialVersionUID = 1L;
	private static final DateTimeFormatter DEN = DateTimeFormatter.ofPattern("d. M. yyyy");
	private static final DateTimeFormatter DEN_A_CAS = DateTimeFormatter.ofPattern("d. M. yyyy H:mm");

	private transient CasovyFiltrModel model;
	private final JCheckBox jZapnuto = new JCheckBox("Čas", true);
	final JButton jZpet = new JButton("◀");
	final JButton jVpred = new JButton("▶");
	final JSlider jStred = new JSlider(0, 0, 0);
	final Map<OknoCasu, JToggleButton> cipy = new EnumMap<>(OknoCasu.class);
	private final JLabel jRozsah = new JLabel();
	/** Hodnoty se právě přenášejí z modelu; změna posuvníku pak není volba uživatele. */
	private boolean plnim;

	public JCasovyFiltr() {
		super(new BorderLayout(4, 0));
		setVisible(false);
		final JPanel vlevo = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 1));
		final JPanel vpravo = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 1));
		jZapnuto.setToolTipText("Vypnout časový filtr fotek a nálezů");
		jZapnuto.setFocusable(false);
		jZapnuto.addActionListener(e -> model.setZapnuto(false));
		vlevo.add(jZapnuto);
		pripravSipku(jZpet, "Posunout o šířku okna zpět (Shift = o desetinu)", -1);
		pripravSipku(jVpred, "Posunout o šířku okna dopředu (Shift = o desetinu)", 1);
		jStred.setFocusable(false);
		jStred.setToolTipText("Střed okna. Kolečko myši: šířka okna, Shift + kolečko: posun času");
		jStred.addChangeListener(e -> {
			if (!plnim) {
				final Rozsah r = model.getRozsah();
				if (r != null) {
					model.setStred(r.od().plusMinutes(jStred.getValue()));
				}
			}
		});
		jStred.addMouseWheelListener(this::kolecko);
		vlevo.add(jZpet);
		vpravo.add(jVpred);
		vpravo.add(new JLabel("±"));
		final ButtonGroup skupina = new ButtonGroup();
		for (final OknoCasu o : OknoCasu.values()) {
			final JToggleButton cip = new JToggleButton(o.popis());
			cip.setMargin(new Insets(1, 4, 1, 4));
			cip.setFocusable(false);
			cip.addActionListener(e -> model.setOkno(o));
			skupina.add(cip);
			cipy.put(o, cip);
			vpravo.add(cip);
		}
		// Pevná šířka popisu, aby posuvník při posunu neměnil délku.
		jRozsah.setText(popisRozsahu(LocalDateTime.of(2000, 12, 28, 23, 59), OknoCasu.MIN15));
		jRozsah.setPreferredSize(new Dimension(jRozsah.getPreferredSize().width, jRozsah.getPreferredSize().height));
		jRozsah.setText("");
		vpravo.add(jRozsah);
		add(vlevo, BorderLayout.WEST);
		final JPanel stred = new JPanel(new GridBagLayout());
		final GridBagConstraints gbc = new GridBagConstraints();
		gbc.fill = GridBagConstraints.HORIZONTAL;
		gbc.weightx = 1;
		stred.add(jStred, gbc);
		add(stred, BorderLayout.CENTER);
		add(vpravo, BorderLayout.EAST);
	}

	private void pripravSipku(final JButton sipka, final String popis, final int smer) {
		sipka.setToolTipText(popis);
		sipka.setFocusable(false);
		sipka.setMargin(new Insets(1, 4, 1, 4));
		sipka.addActionListener(e -> model.posun(smer, (e.getModifiers() & ActionEvent.SHIFT_MASK) != 0));
	}

	void kolecko(final MouseWheelEvent e) {
		final int smer = e.getWheelRotation();
		if (smer == 0) {
			return;
		}
		if (e.isShiftDown()) {
			model.posun(smer > 0 ? 1 : -1, false);
		} else {
			model.setOkno(smer < 0 ? model.getOkno().sirsi() : model.getOkno().uzsi());
		}
	}

	public void inject(final CasovyFiltrModel model) {
		this.model = model;
	}

	public void onEvent(final CasovyFiltrZmenenEvent event) {
		final CasovyFiltrModel m = event.getModel();
		setVisible(m.isZapnuto());
		plnim = true;
		try {
			final Rozsah r = m.getRozsah();
			final LocalDateTime stred = m.getStred();
			jStred.setEnabled(r != null);
			jZpet.setEnabled(r != null);
			jVpred.setEnabled(r != null);
			if (r != null) {
				final int max = (int) Math.min(Integer.MAX_VALUE, ChronoUnit.MINUTES.between(r.od(), r.doCasu()));
				jStred.setMaximum(max);
				jStred.setValue((int) Math.max(0, Math.min(max, ChronoUnit.MINUTES.between(r.od(), stred))));
			}
			cipy.get(m.getOkno()).setSelected(true);
			jRozsah.setText(popisRozsahu(stred, m.getOkno()));
		} finally {
			plnim = false;
		}
	}

	static String popisRozsahu(final LocalDateTime stred, final OknoCasu okno) {
		if (okno == OknoCasu.VSE) {
			return "vše";
		}
		final DateTimeFormatter f = okno.okoli().toHours() < 24 ? DEN_A_CAS : DEN;
		return f.format(stred.minus(okno.okoli())) + " – " + f.format(stred.plus(okno.okoli()));
	}
}
