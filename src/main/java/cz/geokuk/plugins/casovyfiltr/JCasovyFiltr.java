package cz.geokuk.plugins.casovyfiltr;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.FontMetrics;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.ActionEvent;
import java.awt.event.MouseWheelEvent;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import javax.swing.*;

import cz.geokuk.plugins.casovyfiltr.CasovyFiltrModel.Rozsah;

/** Řádek časového filtru pod lištou nástrojů: střed posuvníkem a šipkami, okno čipy nebo kolečkem myši nad posuvníkem. Vidět je, jen když filtr filtruje. */
public class JCasovyFiltr extends JPanel {

	private static final long serialVersionUID = 1L;
	private static final DateTimeFormatter DEN = DateTimeFormatter.ofPattern("d. M. yyyy");
	private static final DateTimeFormatter DEN_A_CAS = DateTimeFormatter.ofPattern("d. M. yyyy H:mm");
	private static final DateTimeFormatter DEN_BEZ_ROKU = DateTimeFormatter.ofPattern("d. M.");
	private static final DateTimeFormatter DEN_BEZ_ROKU_A_CAS = DateTimeFormatter.ofPattern("d. M. H:mm");
	private static final DateTimeFormatter CAS = DateTimeFormatter.ofPattern("H:mm");
	/** Středy, u kterých je popis rozsahu nejdelší (dvoumístné dny, měsíce i hodiny, přelom roku). */
	private static final List<LocalDateTime> NEJDELSI = List.of(LocalDateTime.of(2000, 12, 31, 0, 0), LocalDateTime.of(2000, 12, 31, 12, 0),
			LocalDateTime.of(2000, 12, 30, 23, 50), LocalDateTime.of(2000, 12, 31, 23, 50), LocalDateTime.of(2000, 12, 28, 12, 0));

	private transient CasovyFiltrModel model;
	final JCheckBox jZapnuto = new JCheckBox("Čas", true);
	final JButton jZpet = new JButton("◀");
	final JButton jVpred = new JButton("▶");
	final JSlider jStred = new JSlider(0, 0, 0);
	final Map<OknoCasu, JToggleButton> cipy = new EnumMap<>(OknoCasu.class);
	final JLabel jRozsah = new JLabel();
	/** Hodnoty se právě přenášejí z modelu; změna posuvníku pak není volba uživatele. */
	private boolean plnim;

	public JCasovyFiltr() {
		super(new BorderLayout(4, 0));
		setVisible(false);
		final JPanel vlevo = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 1));
		final JPanel vpravo = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 1));
		jZapnuto.setToolTipText(CasovyFiltrAction.CO_DELA + ". Odškrtnutím časový filtr vypnete.");
		jZapnuto.setFocusable(false);
		jZapnuto.addActionListener(e -> model.setZapnuto(jZapnuto.isSelected()));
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
		// Pevná šířka popisu podle nejdelšího možného, aby posuvník při posunu neměnil délku.
		jRozsah.setText(" ");
		jRozsah.setPreferredSize(new Dimension(sirkaPopisu(jRozsah), jRozsah.getPreferredSize().height));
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
		jZapnuto.setSelected(m.isZapnuto());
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

	/** Šířka nejdelšího popisu rozsahu, s nejširší číslicí písma na místě každé číslice. */
	private static int sirkaPopisu(final JLabel popisek) {
		final FontMetrics fm = popisek.getFontMetrics(popisek.getFont());
		char nejsirsi = '0';
		for (char c = '1'; c <= '9'; c++) {
			if (fm.charWidth(c) > fm.charWidth(nejsirsi)) {
				nejsirsi = c;
			}
		}
		int sirka = 0;
		for (final OknoCasu o : OknoCasu.values()) {
			for (final LocalDateTime t : NEJDELSI) {
				sirka = Math.max(sirka, fm.stringWidth(popisRozsahu(t, o).replaceAll("[0-9]", String.valueOf(nejsirsi))));
			}
		}
		final Insets i = popisek.getInsets();
		return sirka + i.left + i.right;
	}

	static String popisRozsahu(final LocalDateTime stred, final OknoCasu okno) {
		if (okno == OknoCasu.VSE) {
			return "vše";
		}
		final LocalDateTime od = stred.minus(okno.okoli());
		final LocalDateTime doCasu = stred.plus(okno.okoli());
		final boolean stejnyRok = od.getYear() == doCasu.getYear();
		if (okno.okoli().toHours() >= 24) {
			return (stejnyRok ? DEN_BEZ_ROKU : DEN).format(od) + " – " + DEN.format(doCasu);
		}
		if (od.toLocalDate().equals(doCasu.toLocalDate())) {
			return DEN_A_CAS.format(od) + " – " + CAS.format(doCasu);
		}
		return (stejnyRok ? DEN_BEZ_ROKU_A_CAS : DEN_A_CAS).format(od) + " – " + DEN_A_CAS.format(doCasu);
	}
}
