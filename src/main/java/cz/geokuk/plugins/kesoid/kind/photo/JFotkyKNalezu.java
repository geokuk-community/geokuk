package cz.geokuk.plugins.kesoid.kind.photo;

import java.awt.FlowLayout;

import javax.swing.*;

/** Volba „Fotky k nálezu“: podle času nálezu ± interval (bez času celý den), nebo jen den nálezu. */
public class JFotkyKNalezu extends JPanel {

	private static final long serialVersionUID = 1L;

	private final JRadioButton podleCasu = new JRadioButton("podle času nálezu ±");
	private final JComboBox<String> interval = new JComboBox<>();
	private final JRadioButton jenDen = new JRadioButton("jen den nálezu");

	public JFotkyKNalezu() {
		setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
		setBorder(BorderFactory.createTitledBorder("Fotky k nálezu"));
		setToolTipText("Které fotky detail keše a odznak fotek na mapě přiřadí k nálezu keše.");
		for (final int h : NastaveniFotekKNalezu.INTERVALY_HODIN) {
			interval.addItem(h + " h");
		}
		interval.setToolTipText("Fotky pořízené nejvýš tolik hodin před časem nálezu nebo po něm.");
		final ButtonGroup skupina = new ButtonGroup();
		skupina.add(podleCasu);
		skupina.add(jenDen);
		final JPanel radek = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
		radek.add(podleCasu);
		radek.add(interval);
		radek.add(new JLabel(", když zdroj čas nálezu neuvádí, celý den"));
		radek.setAlignmentX(LEFT_ALIGNMENT);
		jenDen.setAlignmentX(LEFT_ALIGNMENT);
		add(radek);
		add(jenDen);
		podleCasu.addItemListener(e -> interval.setEnabled(podleCasu.isSelected()));
		nastav(NastaveniFotekKNalezu.VYCHOZI);
	}

	public void nastav(final NastaveniFotekKNalezu nastaveni) {
		podleCasu.setSelected(nastaveni.podleCasu());
		jenDen.setSelected(!nastaveni.podleCasu());
		for (int i = 0; i < NastaveniFotekKNalezu.INTERVALY_HODIN.length; i++) {
			if (NastaveniFotekKNalezu.INTERVALY_HODIN[i] == nastaveni.hodin()) {
				interval.setSelectedIndex(i);
			}
		}
		interval.setEnabled(nastaveni.podleCasu());
	}

	public NastaveniFotekKNalezu hodnota() {
		return new NastaveniFotekKNalezu(podleCasu.isSelected(), NastaveniFotekKNalezu.INTERVALY_HODIN[interval.getSelectedIndex()]);
	}

	/** Pro testy. */
	JRadioButton jenDen() {
		return jenDen;
	}

	/** Pro testy. */
	JComboBox<String> interval() {
		return interval;
	}
}
