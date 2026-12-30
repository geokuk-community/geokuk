package cz.geokuk.core.program;

import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.io.File;
import java.util.*;
import java.util.concurrent.ExecutionException;
import java.util.stream.Collectors;

import javax.swing.*;

import cz.geokuk.core.render.*;
import cz.geokuk.framework.Dlg;
import cz.geokuk.framework.MultiInjection;
import cz.geokuk.plugins.kesoid.importek.TypZdroje;
import cz.geokuk.plugins.kesoid.mvc.*;
import cz.geokuk.plugins.mapy.KachleUmisteniSouboru;
import cz.geokuk.plugins.mapy.KachleUmisteniSouboruChangedEvent;
import cz.geokuk.plugins.mapy.kachle.KachleModel;
import cz.geokuk.util.file.Filex;
import cz.geokuk.util.lang.StringUtils;

public class JPrehledSouboru extends JPanel {

	public static class YNejdeTo extends Exception {

		private static final long serialVersionUID = -4020543178329529443L;

		/**
		 * @param aMessage
		 */
		public YNejdeTo(final String aMessage) {
			super(aMessage);
		}
	}

	private static final long serialVersionUID = -2491414463002815835L;
	/** Okno dialogu je ještě otevřené; zavřené během kontroly složek se nic neuloží. */
	java.util.function.BooleanSupplier oknoOtevrene = () -> {
		final java.awt.Window w = SwingUtilities.getWindowAncestor(this);
		return w == null || w.isShowing();
	};
	final JLabel kontroluji = new JLabel("Kontroluji složky…");
	private JJedenSouborPanel jKesDir;
	private JJedenSouborPanel jGeogetDataDir;

	private JJedenSouborPanel jGsakDataDir;
	private JCheckBox jGsakNacitatAzPoVybrani;
	private JTextField jGsakCasNalezu;

	private JJedenSouborPanel jOpensakDataDir;
	private JCheckBox jOpensakNacitatAzPoVybrani;
	private JCheckBox jGeogetNacitatAzPoVybrani;

	/** Záložky z modulů, vložené za Zdroje keší. */
	private final List<Pripojena<?>> pripojene = new ArrayList<>();
	/** Poslední zobrazené umístění podle typu, aby ho dostala i záložka připojená později. */
	private final Map<Class<?>, Object> zobrazena = new HashMap<>();

	private JJedenSouborPanel jOziDir;
	private JJedenSouborPanel jKmzDir;

	private JJedenSouborPanel jPictureDir;

	private JJedenSouborPanel jOfflineMapyDir;

	private KachleModel kachleModel;

	private KesoidModel kesoidModel;

	private RenderModel renderModel;

	private JTabbedPane jTabbedPane;

	private final EnumMap<ESouborPanelName, JJedenSouborPanel> mapaProFokusovani = new EnumMap<>(ESouborPanelName.class);

	public JPrehledSouboru(final Void v) {
		initComponents();
	}

	public void fokusni(final ESouborPanelName panelName) {
		final JJedenSouborPanel panel = mapaProFokusovani.get(panelName);
		if (panel == null) {
			return;
		}
		panel.fokusniSe();
	}

	/** Vybere záložku podle názvu; neznámý název nic nezmění. */
	public void vyberZalozku(final String nazev) {
		final int index = jTabbedPane.indexOfTab(nazev);
		if (index >= 0) {
			jTabbedPane.setSelectedIndex(index);
		}
	}

	public void inject(final KesoidModel kesoidModel) {
		this.kesoidModel = kesoidModel;
	}

	public void inject(final KachleModel kachleModel) {
		this.kachleModel = kachleModel;
	}

	public void inject(final RenderModel renderModel) {
		this.renderModel = renderModel;
	}

	@MultiInjection
	public void inject(final ZalozkaUmisteniSouboru.Tvurce<?> tvurce) {
		pripoj(tvurce.vytvor());
	}

	<U> void pripoj(final ZalozkaUmisteniSouboru<U> zalozka) {
		final Pripojena<U> p = new Pripojena<>(zalozka);
		pripojene.add(p);
		final JComponent tab = createTab();
		zalozka.obsah().setAlignmentX(LEFT_ALIGNMENT);
		tab.add(zalozka.obsah());
		jTabbedPane.insertTab(zalozka.nazev(), null, jenSPosuvnikem(tab), zalozka.popis(), pripojene.size());
		zobrazena.values().forEach(p::nastav);
	}

	/** Záložka modulu; umístění jiného typu, než upravuje, přeskočí. */
	private record Pripojena<U>(ZalozkaUmisteniSouboru<U> zalozka) {
		void nastav(final Object umisteni) {
			if (zalozka.typUmisteni().isInstance(umisteni)) {
				zalozka.nastav(zalozka.typUmisteni().cast(umisteni));
			}
		}

		void zapis(final Object umisteni) {
			if (zalozka.typUmisteni().isInstance(umisteni)) {
				zalozka.zapis(zalozka.typUmisteni().cast(umisteni));
			}
		}

		List<String> chyby(final Object umisteni) throws YNejdeTo {
			return zalozka.typUmisteni().isInstance(umisteni) ? zalozka.chyby(zalozka.typUmisteni().cast(umisteni)) : List.of();
		}

		List<String> upozorneni(final Object umisteni) {
			return zalozka.typUmisteni().isInstance(umisteni) ? zalozka.upozorneni(zalozka.typUmisteni().cast(umisteni)) : List.of();
		}
	}

	private void zobraz(final Object umisteni) {
		zobrazena.put(umisteni.getClass(), umisteni);
		pripojene.forEach(p -> p.nastav(umisteni));
	}

	public void onEvent(final KesoidUmisteniSouboruChangedEvent event) {
		final KesoidUmisteniSouboru u = event.getUmisteniSouboru();
		jKesDir.setFilex(u.getKesDir());
		jGeogetDataDir.setFilex(u.getGeogetDataDir());
		jGsakDataDir.setFilex(u.getGsakDataDir());
		jOpensakDataDir.setFilex(u.getOpensakDataDir());
		zobraz(u);
	}

	public void onEvent(final GsakParametryNacitaniChangedEvent event) {
		final GsakParametryNacitani g = event.getGsakParametryNacitani();
		jGsakCasNalezu.setText(_join(g.getCasNalezu()));
		jGsakNacitatAzPoVybrani.setSelected(!g.isNoveDatabazeHned());
		jOpensakNacitatAzPoVybrani.setSelected(!g.isNoveDatabazeOpensakuHned());
		jGeogetNacitatAzPoVybrani.setSelected(!g.isNoveDatabazeGeogetuHned());
	}

	public void onEvent(final KachleUmisteniSouboruChangedEvent event) {
		jOfflineMapyDir.setFilex(event.getUmisteniSouboru().getOfflineMapyDir());
		zobraz(event.getUmisteniSouboru());
	}

	public void onEvent(final RenderUmisteniSouboruChangedEvent event) {
		final RenderUmisteniSouboru u = event.getUmisteniSouboru();
		jPictureDir.setFilex(u.getPictureDir());
		jKmzDir.setFilex(u.getKmzDir());
		jOziDir.setFilex(u.getOziDir());
		zobraz(u);
	}

	private JComponent createTab() {
		final JComponent tab = new JPanel();
		tab.setLayout(new BoxLayout(tab, BoxLayout.PAGE_AXIS));
		return tab;
	}

	private void initComponents() {
		setLayout(new BoxLayout(this, BoxLayout.PAGE_AXIS));

		final int ho = 8;
		setBorder(BorderFactory.createEmptyBorder(ho, ho, ho, ho));

		jTabbedPane = new JTabbedPane();

		final JComponent tab1 = createTab();
		jTabbedPane.addTab("Zdroje keší", null, jenSPosuvnikem(tab1), "Odkud program načítá keše: GPX, GeoGet, GSAK a OpenSAK; u každého zdroje je jeho klávesová zkratka.");
		final JComponent sekceGpx = vytvorSekci(tab1, TypZdroje.GPX);
		final JComponent sekceGeoget = vytvorSekci(tab1, TypZdroje.GEOGET);
		final JComponent sekceGsak = vytvorSekci(tab1, TypZdroje.GSAK);
		final JComponent sekceOpensak = vytvorSekci(tab1, TypZdroje.OPENSAK);
		final JComponent tab2 = createTab();
		jTabbedPane.addTab("Mapy", null, jenSPosuvnikem(tab2), "Offline mapy v počítači.");
		final JComponent tab3 = createTab();
		jTabbedPane.addTab("Rendr", null, jenSPosuvnikem(tab3), "Výstupní složky pro rendrování.");
		final JComponent tab4 = createTab();
		jTabbedPane.addTab("Program", null, jenSPosuvnikem(tab4), "Složky a soubory programu, všechny jsou ve složce s programem.");
		// tabbedPane.setMnemonicAt(0, KeyEvent.VK_1);

		jKesDir = pridejJednuPolozkuproEdit(null, sekceGpx, "Složka s keškami (GPX) získanými z Geogetu nebo jiného programu.", true, false);
		jGeogetDataDir = pridejJednuPolozkuproEdit(null, sekceGeoget, "Datová složka GeoGetu.", true, true).nezakladat();
		jGeogetNacitatAzPoVybrani = pridejLogickePole(jGeogetDataDir, "Nové databáze načíst až po vybrání",
		        "<html>Databáze GeoGetu, které GeoKuk ještě neviděl, se nenačtou hned, ale zůstanou blokované," //
		                + "<br/>dokud je nevyberete v tabulce zdrojů: najeďte myší na „Zdroje:“ ve stavovém řádku" //
		                + "<br/>nebo otevřete Soubor &gt; Přehled zdrojů." //
		                + "<br/>Po změně datové složky GeoGetu jsou blokované všechny databáze.</html>");
		dorovnejVysku(jGeogetDataDir);

		jGsakDataDir = pridejJednuPolozkuproEdit(null, sekceGsak, "Datová složka GSAK.", true, true).nezakladat();
		jGsakNacitatAzPoVybrani = pridejLogickePole(jGsakDataDir, "Nové databáze načíst až po vybrání",
		        "<html>" //
		                + "Databáze GSAKu, které GeoKuk ještě neviděl, se nenačtou hned, ale zůstanou blokované," //
		                + "<br/>dokud je nevyberete v tabulce zdrojů: najeďte myší na „Zdroje:“ ve stavovém řádku" //
		                + "<br/>nebo otevřete Soubor &gt; Přehled zdrojů." //
		                + "<br/>Po změně datové složky GSAK jsou blokované všechny databáze." //
		                + "</html>");
		jGsakCasNalezu = pridejTextovePole(jGsakDataDir, "Čas nálezu",
		        "<html>" //
		                + "Vestavěné nebo vlastní políčko v GSAK, které obsahuje čas nálezu keše ve tvaru <tt>HH:MM</tt>." //
		                + "<br/>Pokud obsahuje kromě časového údaje i další text, bude použit jen časový údaj." //
		                + "<br/>Můžete uvést více políček, použije se první časový údaj, který bude nalezen." //
		                + "</html>");

		dorovnejVysku(jGsakDataDir);

		jOpensakDataDir = pridejJednuPolozkuproEdit(null, sekceOpensak, "Datová složka OpenSAKu.", true, true).nezakladat();
		jOpensakNacitatAzPoVybrani = pridejLogickePole(jOpensakDataDir, "Nové databáze načíst až po vybrání",
		        "<html>Databáze OpenSAKu, které GeoKuk ještě neviděl, se nenačtou hned, ale zůstanou blokované," //
		                + "<br/>dokud je nevyberete v tabulce zdrojů: najeďte myší na „Zdroje:“ ve stavovém řádku" //
		                + "<br/>nebo otevřete Soubor &gt; Přehled zdrojů." //
		                + "<br/>Po změně datové složky OpenSAKu jsou blokované všechny databáze.</html>");

		dorovnejVysku(jOpensakDataDir);

		jOfflineMapyDir = pridejJednuPolozkuproEdit(null, tab2, "Offline mapy: soubory .map (třeba z osm.paws.cz) a k nim stažená témata (.zip, .xml).", true, false);

		jOziDir = pridejJednuPolozkuproEdit(ESouborPanelName.OZI, tab3, "Složka pro rendrování kalibrovaných map pro OziExplorer", true, false);
		jKmzDir = pridejJednuPolozkuproEdit(ESouborPanelName.KMZ, tab3, "Složka pro rendrování KMZ souborů (Google Earth)", true, false);
		jPictureDir = pridejJednuPolozkuproEdit(ESouborPanelName.PICTURE, tab3, "Složka pro rendrování obrázků map", true, false);

		pridejJednuPolozkuProCteni(null, tab4, "Složka s programem (zde je geokuk.jar)", new Filex(FConst.JAR_DIR, false, true), true);
		pridejJednuPolozkuProCteni(null, tab4, "Data programu: nastavení, cache, cesty, ikony, výlety a logy", new Filex(FConst.DATA_DIR, false, true), true);
		pridejJednuPolozkuProCteni(null, tab4, "Cesty: výchozí složka pro ukládání cest", KesoidUmisteniSouboru.CESTY_DIR, true);
		pridejJednuPolozkuProCteni(null, tab4, "Ikony: vlastní ikony (moje) a ikony od jiných geokolegů (ostatni)", new Filex(KesoidUmisteniSouboru.IKONY_DIR, false, true), true);
		pridejJednuPolozkuProCteni(null, tab4, "Výlety: keše, které jdeme lovit (lovim.ggt) a na které teď nepůjdeme (tedne.ggt)", new Filex(KesoidUmisteniSouboru.VYLETY_DIR, false, true), true);
		pridejJednuPolozkuProCteni(null, tab4, "Cache: dlaždice map a údaje fotek uložené na disk (lze smazat)", KachleUmisteniSouboru.KACHLE_CACHE_DIR, true);
		pridejJednuPolozkuProCteni(null, tab4, "Log a chybová hlášení", new Filex(UmisteniProgramu.log(), false, true), true);
		ukonciPanel(tab1);
		for (final JComponent sekce : new JComponent[] { sekceGpx, sekceGeoget, sekceGsak, sekceOpensak }) {
			sekce.remove(sekce.getComponentCount() - 1); // mezera za poslední položkou
			sekce.setMaximumSize(new Dimension(Integer.MAX_VALUE, sekce.getPreferredSize().height));
		}
		ukonciPanel(tab2);
		ukonciPanel(tab3);
		ukonciPanel(tab4);
		add(jTabbedPane);
		add(Box.createVerticalGlue());

		final Box ulobox = Box.createHorizontalBox();
		final JButton ulozit = new JButton("Uložit");

		kontroluji.setVisible(false);
		ulobox.add(kontroluji);
		ulobox.add(Box.createHorizontalGlue());
		ulobox.add(ulozit);
		ulobox.setAlignmentX(LEFT_ALIGNMENT);
		add(ulobox);

		// jTabbedPane.setSelectedIndex(2);
		// jKmzDir.requestFocus();
		registerEvents(ulozit);
	}

	/** Panel složky dostal další ovládací prvky, jeho nejvyšší výška musí odpovídat nové potřebné výšce. */
	private static void dorovnejVysku(final JComponent panel) {
		panel.setMaximumSize(new Dimension(panel.getMaximumSize().width, panel.getPreferredSize().height));
	}

	/** Záložka s dlouhým obsahem se na malém okně posouvá. */
	private static JComponent jenSPosuvnikem(final JComponent obsah) {
		final JScrollPane posuvnik = new JScrollPane(obsah);
		posuvnik.setBorder(BorderFactory.createEmptyBorder());
		posuvnik.getVerticalScrollBar().setUnitIncrement(16);
		return posuvnik;
	}

	/** Rámeček s nadpisem zdroje a jeho klávesovou zkratkou, třeba „GSAK (Ctrl+3)“. */
	private static JComponent vytvorSekci(final JComponent tab, final TypZdroje typ) {
		final JComponent sekce = new JPanel();
		sekce.setLayout(new BoxLayout(sekce, BoxLayout.PAGE_AXIS));
		sekce.setBorder(ramecekSekce(ZkratkyZdroju.nazevSeZkratkou(typ)));
		sekce.setAlignmentX(LEFT_ALIGNMENT);
		tab.add(sekce);
		tab.add(Box.createRigidArea(new Dimension(0, 8)));
		return sekce;
	}

	/** Rámeček sekce s tučným nadpisem, stejný na všech záložkách. */
	public static javax.swing.border.Border ramecekSekce(final String nadpis) {
		final javax.swing.border.TitledBorder ramecek = BorderFactory.createTitledBorder(nadpis);
		ramecek.setTitleFont(ramecek.getTitleFont() == null ? null : ramecek.getTitleFont().deriveFont(java.awt.Font.BOLD));
		return BorderFactory.createCompoundBorder(ramecek, BorderFactory.createEmptyBorder(2, 6, 4, 6));
	}

	private JJedenSouborPanel pridejJednuPolozkuProCteni(final ESouborPanelName souborPanelName, final JComponent tab, final String label, final Filex hodnota, final boolean jenAdresare) {
		final JJedenSouborPanel panel = new JJedenSouborPanel(souborPanelName, label, jenAdresare, false, false);
		panel.setFilex(hodnota);
		tab.add(panel);
		tab.add(Box.createRigidArea(new Dimension(0, 20)));
		panel.setMaximumSize(new Dimension(1000, 40));
		if (souborPanelName != null) {
			mapaProFokusovani.put(souborPanelName, panel);
		}
		return panel;
	}

	private JJedenSouborPanel pridejJednuPolozkuproEdit(final ESouborPanelName souborPanelName, final JComponent tab, final String label, final boolean jenAdresare, final boolean lzeDeaktivovat) {
		final JJedenSouborPanel panel = new JJedenSouborPanel(souborPanelName, label, jenAdresare, true, lzeDeaktivovat);
		tab.add(panel);
		tab.add(Box.createRigidArea(new Dimension(0, 20)));
		// Zjištěno, že to funguje, pokud je tam i lepidlo
		// panel.setMaximumSize(new Dimension(1000, 40));
		panel.setMaximumSize(new Dimension(panel.getMaximumSize().width, panel.getPreferredSize().height));
		if (souborPanelName != null) {
			mapaProFokusovani.put(souborPanelName, panel);
		}
		return panel;
	}

	private JTextField pridejTextovePole(final JComponent aParent, final String aLabel, final String aHint) {
		final JTextField input = new JTextField();
		input.setToolTipText(aHint);

		final JLabel label = new JLabel(aLabel);
		label.setToolTipText(aHint);
		label.setLabelFor(input);

		aParent.add(label);
		aParent.add(input);

		return input;
	}

	private JCheckBox pridejLogickePole(final JComponent aParent, final String aLabel, final String aHint) {
		final JCheckBox input = new JCheckBox(aLabel);
		input.setToolTipText(aHint);

		aParent.add(input);

		return input;
	}

	private void registerEvents(final JButton ulozit) {
		ulozit.addActionListener(aE -> {
			final Ulozeni ulozeni = priprav();
			final List<String> upozorneni = ulozeni.upozorneni();
			if (!upozorneni.isEmpty() && !Dlg.anone(String.join("\n", upozorneni) + "\n\nUložit přesto?")) {
				return;
			}
			// Prověření složek sahá na disk (síťový disk může dlouho neodpovídat), proto mimo EDT; dialog mezitím ukazuje, že pracuje.
			final Component okno = SwingUtilities.getRoot(this);
			ulozit.setEnabled(false);
			kontroluji.setVisible(true);
			if (okno != null) {
				okno.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
			}
			new SwingWorker<Void, Void>() {
				@Override
				protected Void doInBackground() throws YNejdeTo {
					ulozeni.prover();
					return null;
				}

				@Override
				protected void done() {
					if (okno != null) {
						okno.setCursor(Cursor.getDefaultCursor());
					}
					kontroluji.setVisible(false);
					ulozit.setEnabled(true);
					if (!oknoOtevrene.getAsBoolean()) {
						return; // dialog zavřený křížkem během kontroly = zrušené uložení, ani chyba se už neukazuje
					}
					try {
						get();
						ulozeni.zapis();
						if (okno instanceof JUmisteniSouboruDialog) {
							((JUmisteniSouboruDialog) okno).dispose();
						}
					} catch (final ExecutionException e) {
						Dlg.error(e.getCause() instanceof YNejdeTo ? e.getCause().getMessage() : "Složky nejde prověřit.");
					} catch (final InterruptedException e) {
						Thread.currentThread().interrupt();
					}
				}
			}.execute();
		});
	}

	void uloz() throws YNejdeTo {
		final Ulozeni ulozeni = priprav();
		ulozeni.prover();
		ulozeni.zapis();
	}

	/** Hodnoty z dialogu (EDT), jejich prověření na disku (mimo EDT) a zápis do modelů (EDT). */
	private final class Ulozeni {
		final GsakParametryNacitani g = new GsakParametryNacitani();
		final KesoidUmisteniSouboru u1 = new KesoidUmisteniSouboru();
		final RenderUmisteniSouboru u3 = new RenderUmisteniSouboru();
		final KachleUmisteniSouboru u2 = new KachleUmisteniSouboru();
		final Map<JJedenSouborPanel, Filex> kProvereni = new LinkedHashMap<>();
		final List<Pripojena<?>> zalozky = List.copyOf(pripojene);

		Filex vezmi(final JJedenSouborPanel panel) {
			final Filex f = panel.vezmiSoubor();
			kProvereni.put(panel, f);
			return f;
		}

		List<String> upozorneni() {
			final List<String> upozorneni = new ArrayList<>();
			for (final Pripojena<?> p : zalozky) {
				for (final Object u : List.of(u1, u2, u3)) {
					upozorneni.addAll(p.upozorneni(u));
				}
			}
			return upozorneni;
		}

		/** Ohlásí všechny vadné složky najednou; chybějící zakládá, jen když jsou ostatní v pořádku. */
		void prover() throws YNejdeTo {
			final Map<JJedenSouborPanel, File> kZalozeni = new LinkedHashMap<>();
			final List<String> chyby = new ArrayList<>();
			for (final Pripojena<?> p : zalozky) {
				for (final Object u : List.of(u1, u2, u3)) {
					chyby.addAll(p.chyby(u));
				}
			}
			for (final Map.Entry<JJedenSouborPanel, Filex> e : kProvereni.entrySet()) {
				try {
					final File chybejici = e.getKey().over(e.getValue());
					if (chybejici != null) {
						kZalozeni.put(e.getKey(), chybejici);
					}
				} catch (final YNejdeTo ex) {
					chyby.add(ex.getMessage());
				}
			}
			if (chyby.isEmpty()) {
				for (final Map.Entry<JJedenSouborPanel, File> e : kZalozeni.entrySet()) {
					try {
						e.getKey().zaloz(e.getValue());
					} catch (final YNejdeTo ex) {
						chyby.add(ex.getMessage());
					}
				}
			}
			if (!chyby.isEmpty()) {
				throw new YNejdeTo(String.join("\n", chyby));
			}
		}

		void zapis() {
			// Změna složky GSAK podle volby „Nové databáze načíst až po vybrání“ zakazuje nové databáze, volba proto musí být uložená dřív.
			kesoidModel.setGsakParametryNacitani(g);
			kesoidModel.setUmisteniSouboru(u1);
			renderModel.setUmisteniSouboru(u3);
			kachleModel.setUmisteniSouboru(u2);
		}
	}

	private Ulozeni priprav() {
		final Ulozeni u = new Ulozeni();
		u.g.setCasNalezu(_split(jGsakCasNalezu.getText()));
		u.g.setNoveDatabazeHned(!jGsakNacitatAzPoVybrani.isSelected());
		u.g.setNoveDatabazeOpensakuHned(!jOpensakNacitatAzPoVybrani.isSelected());
		u.g.setNoveDatabazeGeogetuHned(!jGeogetNacitatAzPoVybrani.isSelected());

		u.u1.setKesDir(u.vezmi(jKesDir));
		u.u1.setCestyDir(KesoidUmisteniSouboru.CESTY_DIR);
		u.u1.setGeogetDataDir(u.vezmi(jGeogetDataDir));
		u.u1.setGsakDataDir(u.vezmi(jGsakDataDir));
		u.u1.setOpensakDataDir(u.vezmi(jOpensakDataDir));
		u.u1.setImage3rdPartyDir(KesoidUmisteniSouboru.IMAGE_3RDPARTY_DIR);
		u.u1.setImageMyDir(KesoidUmisteniSouboru.IMAGE_MY_DIR);
		u.u1.setNeGgtFile(KesoidUmisteniSouboru.NE_GGT);
		u.u1.setAnoGgtFile(KesoidUmisteniSouboru.ANO_GGT);

		u.u2.setKachleCacheDir(KachleUmisteniSouboru.KACHLE_CACHE_DIR);
		u.u2.setOfflineMapyDir(u.vezmi(jOfflineMapyDir));

		u.u3.setOziDir(u.vezmi(jOziDir));
		u.u3.setKmzDir(u.vezmi(jKmzDir));
		u.u3.setPictureDir(u.vezmi(jPictureDir));
		for (final Pripojena<?> p : u.zalozky) {
			for (final Object umisteni : List.of(u.u1, u.u2, u.u3)) {
				p.zapis(umisteni);
			}
		}
		return u;
	}

	private String _join(final Collection<String> aValues) {
		return aValues.stream().collect(Collectors.joining(";"));
	}

	private Collection<String> _split(final String text) {
		return Arrays.stream((text == null ? "" : text).split("[;:,]"))//
		        .filter(s -> !StringUtils.isBlank(s))//
		        .map(s -> s.trim())//
		        .collect(Collectors.toList())//
		;
	}

	private void ukonciPanel(final JComponent tab) {
		tab.remove(tab.getComponentCount() - 1); // odstranit mezeru za poslední podtovoru
		tab.add(Box.createVerticalGlue());
	}
}
