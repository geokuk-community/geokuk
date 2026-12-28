package cz.geokuk.plugins.kesoid.kind.photo;

import java.awt.*;
import java.io.File;
import java.util.*;
import java.util.List;

import javax.swing.*;

import cz.geokuk.core.program.Akce;
import cz.geokuk.plugins.kesoid.importek.*;
import cz.geokuk.plugins.kesoid.mvc.*;

/**
 * Podpanel Fotky v popupu typu Fotky ve stavovém řádku: zdroje fotek se zaškrtávátkem, vzhledem a počtem fotek, pod nimi Vše, Nic a Nastavit zdroje…. Zaškrtávátko
 * zapne či vypne zdroj jako řádek v přehledu zdrojů, bez nového průchodu disku; nastavení zdrojů se nemění.
 */
public class PodpanelFotek implements JPrepinaceZdroju.Podpanel {

	/** Název záložky Fotky v Umístění souborů. */
	static final String ZALOZKA = "Fotky";

	private OvladaniZdroju ovladani;
	private Akce akce;
	private List<ZdrojFotek> zdroje = List.of();
	private StavZdroju stav = StavZdroju.PRAZDNY;

	private JPanel obsah;
	private JPanel radky;
	final Map<String, JCheckBox> zaskrtavatka = new LinkedHashMap<>();
	final Map<String, JLabel> pocty = new LinkedHashMap<>();
	JButton vse;
	JButton nic;
	JButton nastavit;

	@Override
	public TypZdroje typ() {
		return TypZdroje.FOTKY;
	}

	public void inject(final KesoidModel kesoidModel) {
		ovladani = kesoidModel;
	}

	public void inject(final Akce akce) {
		this.akce = akce;
	}

	void setOvladani(final OvladaniZdroju ovladani) {
		this.ovladani = ovladani;
	}

	public void onEvent(final KesoidUmisteniSouboruChangedEvent event) {
		zdroje = event.getUmisteniSouboru().getZdrojeFotek();
		obnov();
	}

	public void onEvent(final StavZdrojuEvent event) {
		setStav(event.getStav());
	}

	void setStav(final StavZdroju novy) {
		stav = novy;
		obnov();
	}

	@Override
	public JComponent obsah() {
		if (obsah == null) {
			obsah = new JPanel(new BorderLayout(0, 4));
			obsah.setBorder(BorderFactory.createEmptyBorder(8, 8, 0, 8));
			obsah.add(new JLabel("<html><b>Fotky – zdroje</b></html>"), BorderLayout.NORTH);
			radky = new JPanel(new GridBagLayout());
			obsah.add(radky, BorderLayout.CENTER);
			final JPanel tlacitka = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
			vse = new JButton("Vše");
			vse.setToolTipText("Zapnout všechny zdroje fotek");
			vse.addActionListener(e -> ovladani.setNacitatVseVTypu(TypZdroje.FOTKY, true));
			nic = new JButton("Nic");
			nic.setToolTipText("Vypnout všechny zdroje fotek");
			nic.addActionListener(e -> ovladani.setNacitatVseVTypu(TypZdroje.FOTKY, false));
			nastavit = new JButton("Nastavit zdroje…");
			nastavit.setToolTipText("Soubor › Umístění souborů › Fotky");
			nastavit.addActionListener(e -> akce.umisteniSouboruAction.otevriNaZalozce(ZALOZKA));
			tlacitka.add(vse);
			tlacitka.add(nic);
			tlacitka.add(nastavit);
			obsah.add(tlacitka, BorderLayout.SOUTH);
			obnov();
		}
		return obsah;
	}

	/** Řádky podle zdrojů a stavu; jen když podpanel už je. */
	private void obnov() {
		if (obsah == null) {
			return;
		}
		radky.removeAll();
		zaskrtavatka.clear();
		pocty.clear();
		final GridBagConstraints c = new GridBagConstraints();
		c.gridy = 0;
		for (int i = 0; i < zdroje.size(); i++) {
			final ZdrojFotek z = zdroje.get(i);
			if (z.slozka() == null || z.slozka().getFile() == null) {
				continue;
			}
			final JCheckBox zaskrtavatko = new JCheckBox(z.popis());
			final JLabel pocet = new JLabel();
			if (z.jeZapnuty()) {
				final File soubor = ZdrojFotek.identita(z, zdroje);
				final StavPolozky polozka = polozka(soubor);
				zaskrtavatko.setSelected(polozka == null || polozka.isZapnuto());
				zaskrtavatko.setToolTipText(z.koren().getPath());
				zaskrtavatko.addActionListener(e -> ovladani.setNacitatPolozku(soubor, zaskrtavatko.isSelected()));
				if (polozka != null && polozka.getWpCelkem() >= 0) {
					pocet.setText(String.format(Locale.forLanguageTag("cs"), "%,d", polozka.getWpCelkem()));
				}
			} else {
				zaskrtavatko.setEnabled(false);
				zaskrtavatko.setToolTipText("Zdroj je vypnutý v Umístění souborů");
			}
			c.gridx = 0;
			c.weightx = 0;
			c.anchor = GridBagConstraints.WEST;
			radky.add(new JLabel(new JFiltrFotek.Ctverecek(ZdrojFotek.vzhled(zdroje, i))), c);
			c.gridx = 1;
			c.weightx = 1;
			radky.add(zaskrtavatko, c);
			c.gridx = 2;
			c.weightx = 0;
			c.anchor = GridBagConstraints.EAST;
			c.insets = new Insets(0, 12, 0, 0);
			radky.add(pocet, c);
			c.insets = new Insets(0, 0, 0, 0);
			c.gridy++;
			zaskrtavatka.put(z.id(), zaskrtavatko);
			pocty.put(z.id(), pocet);
		}
		radky.revalidate();
		radky.repaint();
	}

	private StavPolozky polozka(final File soubor) {
		final File hledany = soubor.getAbsoluteFile();
		for (final StavPolozky p : stav.getPolozky(TypZdroje.FOTKY)) {
			if (p.getSoubor().getAbsoluteFile().equals(hledany)) {
				return p;
			}
		}
		return null;
	}
}
