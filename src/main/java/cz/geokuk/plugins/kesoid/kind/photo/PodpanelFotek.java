package cz.geokuk.plugins.kesoid.kind.photo;

import java.awt.*;
import java.io.File;
import java.util.*;
import java.util.List;
import java.util.function.UnaryOperator;

import javax.swing.*;

import cz.geokuk.core.program.Akce;
import cz.geokuk.plugins.kesoid.KesBag;
import cz.geokuk.plugins.kesoid.PodpanelOddilu;
import cz.geokuk.plugins.kesoid.importek.*;
import cz.geokuk.plugins.kesoid.mvc.*;

/**
 * Podpanel Fotky v panelu zdrojů: zdroje fotek se zaškrtávátkem, vzhledem a počtem fotek, pod nimi Vše, Nic a Nastavit zdroje…. Zaškrtávátko zapne či vypne zdroj
 * stejně jako záložka Fotky v Umístění souborů.
 */
public class PodpanelFotek implements PodpanelOddilu {

	static final OddilZdroju ODDIL = new OddilZdroju("Fotky", TypZdroje.FOTKY, "Ukáže na mapě fotky s polohou GPS, z několika složek najednou, každou svou barvou.",
			"Fotky");

	private KesoidModel kesoidModel;
	private Akce akce;
	private List<ZdrojFotek> zdroje = List.of();
	private KesBag posledni;
	/** Počty fotek podle id zdroje k {@link #posledni}; počítají se až pro zobrazený podpanel. */
	private Map<String, Integer> pocty;

	private JPanel obsah;
	private JPanel radky;
	final Map<String, JCheckBox> zaskrtavatka = new LinkedHashMap<>();
	final Map<String, JLabel> poctyPopisky = new LinkedHashMap<>();
	JButton vse;
	JButton nic;
	JButton nastavit;

	@Override
	public OddilZdroju oddil() {
		return ODDIL;
	}

	public void inject(final KesoidModel kesoidModel) {
		this.kesoidModel = kesoidModel;
	}

	public void inject(final Akce akce) {
		this.akce = akce;
	}

	public void onEvent(final KesoidUmisteniSouboruChangedEvent event) {
		zdroje = event.getUmisteniSouboru().getZdrojeFotek();
		pocty = null;
		obnov();
	}

	public void onEvent(final KeskyNactenyEvent event) {
		posledni = event.getVsechny();
		pocty = null;
		obnov();
	}

	@Override
	public JComponent obsah() {
		if (obsah == null) {
			obsah = new JPanel(new BorderLayout(0, 4));
			obsah.setBorder(BorderFactory.createEmptyBorder(4, 6, 2, 6));
			obsah.add(new JLabel("<html><b>Fotky – zdroje</b></html>"), BorderLayout.NORTH);
			radky = new JPanel(new GridBagLayout());
			obsah.add(radky, BorderLayout.CENTER);
			final JPanel tlacitka = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
			vse = new JButton("Vše");
			vse.setToolTipText("Zapnout všechny zdroje fotek");
			vse.addActionListener(e -> nastav(z -> z.sZapnutim(true)));
			nic = new JButton("Nic");
			nic.setToolTipText("Vypnout všechny zdroje fotek");
			nic.addActionListener(e -> nastav(z -> z.sZapnutim(false)));
			nastavit = new JButton("Nastavit zdroje…");
			nastavit.setToolTipText(ODDIL.kdeZapnout());
			nastavit.addActionListener(e -> otevriNastaveni());
			tlacitka.add(vse);
			tlacitka.add(nic);
			tlacitka.add(nastavit);
			obsah.add(tlacitka, BorderLayout.SOUTH);
			obnov();
		}
		return obsah;
	}

	/** Řádky podle zdrojů; jen když podpanel už je. */
	private void obnov() {
		if (obsah == null) {
			return;
		}
		radky.removeAll();
		zaskrtavatka.clear();
		poctyPopisky.clear();
		final Map<String, Integer> p = pocty();
		final GridBagConstraints c = new GridBagConstraints();
		c.gridy = 0;
		c.anchor = GridBagConstraints.WEST;
		for (int i = 0; i < zdroje.size(); i++) {
			final ZdrojFotek z = zdroje.get(i);
			if (!z.maSlozku()) {
				continue;
			}
			final JCheckBox zaskrtavatko = new JCheckBox(z.popis(), z.jeZapnuty());
			zaskrtavatko.setToolTipText(z.koren().getPath());
			zaskrtavatko.addActionListener(e -> nastav(x -> x.id().equals(z.id()) ? x.sZapnutim(zaskrtavatko.isSelected()) : x));
			final JLabel vzhled = new JLabel(new JFiltrFotek.Ctverecek(ZdrojFotek.vzhled(zdroje, i)));
			final Integer n = p.get(z.id());
			final JLabel pocet = new JLabel(n == null ? "" : String.format(Locale.forLanguageTag("cs"), "%,d", n));
			c.gridx = 0;
			c.weightx = 0;
			c.insets = new Insets(0, 0, 0, 2);
			radky.add(vzhled, c);
			c.gridx = 1;
			c.weightx = 1;
			c.fill = GridBagConstraints.HORIZONTAL;
			radky.add(zaskrtavatko, c);
			c.gridx = 2;
			c.weightx = 0;
			c.fill = GridBagConstraints.NONE;
			c.anchor = GridBagConstraints.EAST;
			c.insets = new Insets(0, 12, 0, 0);
			radky.add(pocet, c);
			c.anchor = GridBagConstraints.WEST;
			c.gridy++;
			zaskrtavatka.put(z.id(), zaskrtavatko);
			poctyPopisky.put(z.id(), pocet);
		}
		radky.revalidate();
		radky.repaint();
	}

	/** Počty načtených fotek podle zdroje; fotka patří prvnímu zapnutému zdroji, který ji přijme, jako na mapě. */
	private Map<String, Integer> pocty() {
		if (pocty == null) {
			pocty = posledni == null ? Map.of() : pocty(BarvySlozek.fotky(posledni), zdroje);
		}
		return pocty;
	}

	static Map<String, Integer> pocty(final List<Photo> fotky, final List<ZdrojFotek> zdroje) {
		final Map<String, Integer> vysledek = new HashMap<>();
		if (zdroje.stream().noneMatch(ZdrojFotek::jeZapnuty)) {
			return vysledek;
		}
		for (final Photo f : fotky) {
			final ZdrojFotek z = ZdrojFotek.zdrojFotky(zdroje, new File(f.getIdentifier()));
			if (z != null) {
				vysledek.merge(z.id(), 1, Integer::sum);
			}
		}
		return vysledek;
	}

	/** Změní zdroje fotek v umístění souborů; uloží se a načtou stejně jako z Umístění souborů. */
	void nastav(final UnaryOperator<ZdrojFotek> zmena) {
		if (kesoidModel.getUmisteniSouboru() == null) {
			return;
		}
		final KesoidUmisteniSouboru u = kesoidModel.getUmisteniSouboru().kopie();
		u.setZdrojeFotek(u.getZdrojeFotek().stream().map(zmena).toList());
		kesoidModel.setUmisteniSouboru(u);
	}

	@Override
	public void otevriNastaveni() {
		akce.umisteniSouboruAction.otevriNaZalozce(ODDIL.zalozka());
	}

	@Override
	public void neukazovat() {
		if (kesoidModel.getUmisteniSouboru() == null) {
			return;
		}
		final KesoidUmisteniSouboru u = kesoidModel.getUmisteniSouboru().kopie();
		u.setZapnutiFotek(ZapnutiOddilu.SKRYTO);
		kesoidModel.setUmisteniSouboru(u);
	}
}
