package cz.geokuk.plugins.kesoid.mvc;

import java.awt.event.MouseEvent;
import java.io.File;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import javax.swing.*;

import org.junit.Assert;
import org.junit.Test;

import cz.geokuk.plugins.kesoid.importek.StavPolozky;
import cz.geokuk.plugins.kesoid.importek.StavZdroje;
import cz.geokuk.plugins.kesoid.importek.StavZdroju;
import cz.geokuk.plugins.kesoid.importek.TypZdroje;

/** Tabulka zdrojů: řádky, texty, třístavový typ a akce, které klik vyvolá. */
public class JTabulkaZdrojuTest {

	private final StavyZdrojuProTesty data = StavyZdrojuProTesty.vzorek();
	private final StavyZdrojuProTesty.Zaznam ovladani = new StavyZdrojuProTesty.Zaznam();

	private JTabulkaZdroju tabulka(final TypZdroje typ) {
		final JTabulkaZdroju t = new JTabulkaZdroju(typ);
		t.setOvladani(ovladani);
		t.obnov(data.snimek());
		return t;
	}

	private int radek(final JTabulkaZdroju t, final TypZdroje typ, final String nazev) {
		for (int i = 0; i < t.getRadky().size(); i++) {
			final JTabulkaZdroju.Radek r = t.getRadky().get(i);
			if (r.typ == typ && (nazev == null ? r.polozka == null : r.polozka != null && r.polozka.getNazev().equals(nazev))) {
				return i;
			}
		}
		throw new AssertionError(typ + " " + nazev);
	}

	private String text(final JTabulkaZdroju t, final TypZdroje typ, final String nazev, final int sloupec) {
		return t.text(t.getRadky().get(radek(t, typ, nazev)), sloupec);
	}

	private void klikNaNacist(final JTabulkaZdroju t, final int r) {
		klikNaNacist(t, r, 0);
	}

	private void klikNaNacist(final JTabulkaZdroju t, final int r, final int modifikatory) {
		klik(t, r, 0, modifikatory);
	}

	private void klik(final JTabulkaZdroju t, final int r, final int sloupec, final int modifikatory) {
		final JTable tab = t.getTabulka();
		tab.setSize(700, 400);
		tab.doLayout();
		final java.awt.Rectangle bunka = tab.getCellRect(r, sloupec, true);
		final MouseEvent e = new MouseEvent(tab, MouseEvent.MOUSE_CLICKED, 0, modifikatory, bunka.x + 5, bunka.y + 5, 1, false);
		for (final java.awt.event.MouseListener l : tab.getMouseListeners()) {
			l.mouseClicked(e);
		}
	}

	private static StavyZdrojuProTesty mnohoPolozek(final int pocet) {
		final StavyZdrojuProTesty s = new StavyZdrojuProTesty();
		for (int i = 0; i < pocet; i++) {
			s.pridej(TypZdroje.GPX, "trasa" + i + ".gpx");
		}
		return s.prepis();
	}

	/** Změněná databáze ukazuje stav kontroly změny s bublinou; Načíst hned je vidět, jen dokud kontrola nezačala. */
	@Test
	public void zmenenaDatabazeUkazujeKontroluZmenyANacistHned() {
		final JTabulkaZdroju t = tabulka(null);
		Assert.assertFalse(t.nabiziNacistHned());
		Assert.assertFalse("oddělovač jen s odkazem", t.ukazujeOddelovacNactiHned());
		final File cesko = new File("/data/" + TypZdroje.GEOGET + "/Cesko.db3");
		final File domov = new File("/data/" + TypZdroje.GSAK + "/Domov.db3");
		final File os = new File("/data/" + TypZdroje.OPENSAK + "/opensak.db");
		final Map<File, Long> zmeny = new HashMap<>();
		zmeny.put(cesko, 100_000L + 12_000);
		zmeny.put(os, StavZdroju.ZMENA_KONTROLA);
		data.registr.setZmeny(zmeny);
		t.hodiny = () -> 100_000L;
		t.obnov(data.snimek());
		Assert.assertEquals("Kontrola změny za 0:12", text(t, TypZdroje.GEOGET, "Cesko.db3", JTabulkaZdroju.SL_STAV));
		Assert.assertEquals("Databáze se změnila. Za 0:12 se zkontroluje, a pokud se liší obsah, načte se znovu. Kliknutím načíst hned.", tooltip(t, TypZdroje.GEOGET, "Cesko.db3"));
		Assert.assertEquals("Kontrola změny", text(t, TypZdroje.OPENSAK, "opensak.db", JTabulkaZdroju.SL_STAV));
		Assert.assertEquals("Čte se jen tato databáze a porovnává se s minulým načtením.", tooltip(t, TypZdroje.OPENSAK, "opensak.db"));
		Assert.assertEquals("Načteno", text(t, TypZdroje.GEOGET, "Slovensko.db3", JTabulkaZdroju.SL_STAV));
		t.hodiny = () -> 100_000L + 75_500;
		Assert.assertEquals("Kontrola změny za 0:00", text(t, TypZdroje.GEOGET, "Cesko.db3", JTabulkaZdroju.SL_STAV));

		zmeny.put(domov, StavZdroju.ZMENA_ZAPIS);
		data.registr.setZmeny(zmeny);
		t.hodiny = () -> 100_000L;
		t.obnov(data.snimek());
		Assert.assertEquals("Detekována změna", text(t, TypZdroje.GSAK, "Domov.db3", JTabulkaZdroju.SL_STAV));
		Assert.assertEquals("Do databáze teď zapisuje jiný program. Po skončení zápisu se změna zkontroluje. Kliknutím načíst hned.", tooltip(t, TypZdroje.GSAK, "Domov.db3"));
		Assert.assertEquals("Čeká na další změněnou databázi", text(t, TypZdroje.GEOGET, "Cesko.db3", JTabulkaZdroju.SL_STAV));
		Assert.assertEquals("Databáze se změnila. Zkontroluje se spolu s ostatními změněnými databázemi. Kliknutím načíst hned.", tooltip(t, TypZdroje.GEOGET, "Cesko.db3"));
		Assert.assertTrue(t.nabiziNacistHned());
		Assert.assertTrue(t.ukazujeOddelovacNactiHned());
		t.klikNaNacistHned();
		Assert.assertEquals(Collections.singletonList("nactiHned"), ovladani.volani);

		data.registr.setZmeny(Collections.singletonMap(os, StavZdroju.ZMENA_KONTROLA));
		t.obnov(data.snimek());
		Assert.assertFalse("během kontroly se Načíst hned nenabízí", t.nabiziNacistHned());
		Assert.assertFalse(t.ukazujeOddelovacNactiHned());

		data.registr.setZmeny(Collections.<File, Long>emptyMap());
		t.obnov(data.snimek());
		Assert.assertEquals("Načteno", text(t, TypZdroje.GEOGET, "Cesko.db3", JTabulkaZdroju.SL_STAV));
		Assert.assertFalse(t.nabiziNacistHned());
	}

	/** Klik na stav s hodinami načte změny hned, u databáze i u jejího typu; stav bez čekající změny na klik nereaguje. */
	@Test
	public void klikNaStavSHodinamiNacteHned() {
		final JTabulkaZdroju t = tabulka(null);
		data.registr.setZmeny(Collections.singletonMap(new File("/data/" + TypZdroje.GEOGET + "/Cesko.db3"), System.currentTimeMillis() + 75_000L));
		t.obnov(data.snimek());
		klik(t, radek(t, TypZdroje.GEOGET, "Slovensko.db3"), JTabulkaZdroju.SL_STAV, 0);
		klik(t, radek(t, TypZdroje.GEOGET, "Cesko.db3"), JTabulkaZdroju.SL_ZDROJ, 0);
		Assert.assertEquals(Collections.emptyList(), ovladani.volani);
		klik(t, radek(t, TypZdroje.GEOGET, "Cesko.db3"), JTabulkaZdroju.SL_STAV, 0);
		Assert.assertEquals(Collections.singletonList("nactiHned"), ovladani.volani);
		klik(t, radek(t, TypZdroje.GEOGET, null), JTabulkaZdroju.SL_STAV, 0);
		Assert.assertEquals(Arrays.asList("nactiHned", "nactiHned"), ovladani.volani);
	}

	/** Buňka Stav kreslí stejnou ikonu jako stavový řádek, ruka je jen nad hodinami. */
	@Test
	public void bunkaStavKresliIkonuZdrojeARukuJenNadHodinami() {
		final JTabulkaZdroju t = tabulka(null);
		final Map<File, Long> zmeny = new HashMap<>();
		zmeny.put(new File("/data/" + TypZdroje.GEOGET + "/Cesko.db3"), System.currentTimeMillis() + 75_000L);
		zmeny.put(new File("/data/" + TypZdroje.OPENSAK + "/opensak.db"), StavZdroju.ZMENA_KONTROLA);
		data.registr.setZmeny(zmeny);
		data.registr.setProblemySlozek(data.registr.getGenerace(), Collections.singletonMap(TypZdroje.GSAK, "Ve složce nejsou databáze .db3."));
		t.obnov(data.snimek());
		Assert.assertSame(IkonyZdroju.hodiny(), ikonaStavu(t, TypZdroje.GEOGET, null));
		Assert.assertSame(IkonyZdroju.hodiny(), ikonaStavu(t, TypZdroje.GEOGET, "Cesko.db3"));
		Assert.assertSame(IkonyZdroju.pro(StavZdroje.NACTENO), ikonaStavu(t, TypZdroje.GEOGET, "Slovensko.db3"));
		Assert.assertSame(IkonyZdroju.pro(StavZdroje.NACITA_SE), ikonaStavu(t, TypZdroje.OPENSAK, "opensak.db"));
		Assert.assertSame(IkonyZdroju.pro(StavZdroje.CHYBA), ikonaStavu(t, TypZdroje.GSAK, null));

		Assert.assertEquals(java.awt.Cursor.HAND_CURSOR, kurzor(t, radek(t, TypZdroje.GEOGET, "Cesko.db3"), JTabulkaZdroju.SL_STAV));
		Assert.assertEquals(java.awt.Cursor.DEFAULT_CURSOR, kurzor(t, radek(t, TypZdroje.GEOGET, "Cesko.db3"), JTabulkaZdroju.SL_ZDROJ));
		Assert.assertEquals(java.awt.Cursor.HAND_CURSOR, kurzor(t, radek(t, TypZdroje.GEOGET, null), JTabulkaZdroju.SL_STAV));
		Assert.assertEquals(java.awt.Cursor.DEFAULT_CURSOR, kurzor(t, radek(t, TypZdroje.GEOGET, "Slovensko.db3"), JTabulkaZdroju.SL_STAV));
	}

	private Icon ikonaStavu(final JTabulkaZdroju t, final TypZdroje typ, final String nazev) {
		final JTable tab = t.getTabulka();
		final int r = radek(t, typ, nazev);
		final int c = tab.convertColumnIndexToView(JTabulkaZdroju.SL_STAV);
		return ((JLabel) tab.prepareRenderer(tab.getCellRenderer(r, c), r, c)).getIcon();
	}

	private static int kurzor(final JTabulkaZdroju t, final int r, final int sloupec) {
		final JTable tab = t.getTabulka();
		tab.setSize(700, 400);
		tab.doLayout();
		final java.awt.Rectangle bunka = tab.getCellRect(r, tab.convertColumnIndexToView(sloupec), true);
		final MouseEvent e = new MouseEvent(tab, MouseEvent.MOUSE_MOVED, 0, 0, bunka.x + 5, bunka.y + 5, 0, false);
		for (final java.awt.event.MouseMotionListener l : tab.getMouseMotionListeners()) {
			l.mouseMoved(e);
		}
		return tab.getCursor().getType();
	}

	@Test
	public void odpocetVMinutach() {
		final JTabulkaZdroju t = tabulka(TypZdroje.GEOGET);
		data.registr.setZmeny(Collections.singletonMap(new File("/data/" + TypZdroje.GEOGET + "/Cesko.db3"), 75_000L));
		t.hodiny = () -> 0L;
		t.obnov(data.snimek());
		Assert.assertEquals("Kontrola změny za 1:15", text(t, TypZdroje.GEOGET, "Cesko.db3", JTabulkaZdroju.SL_STAV));
	}

	private String tooltip(final JTabulkaZdroju t, final TypZdroje typ, final String nazev) {
		return t.tooltip(t.getRadky().get(radek(t, typ, nazev)), JTabulkaZdroju.SL_STAV);
	}

	@Test
	public void vyskaPodlePoctuRadkuAzKDostupneVysce() {
		final JTabulkaZdroju t = new JTabulkaZdroju(TypZdroje.GPX);
		t.obnov(mnohoPolozek(40).snimek());
		Assert.assertTrue(t.getPreferredSize().height > 41 * JTabulkaZdroju.VYSKA_RADKU);
		t.nastavDostupnouVysku(500);
		Assert.assertEquals(500, t.getPreferredSize().height);
		t.nastavDostupnouVysku(5000);
		Assert.assertTrue(t.getPreferredSize().height < 5000);
		Assert.assertTrue(t.getPreferredSize().height > 41 * JTabulkaZdroju.VYSKA_RADKU);
	}

	private java.awt.Color pozadi(final JTabulkaZdroju t, final int r) {
		final JTable tab = t.getTabulka();
		return tab.prepareRenderer(tab.getCellRenderer(r, JTabulkaZdroju.SL_ZDROJ), r, JTabulkaZdroju.SL_ZDROJ).getBackground();
	}

	@Test
	public void radkyStridavePodbarvene() {
		final JTabulkaZdroju t = tabulka(null);
		final int typ = radek(t, TypZdroje.GEOGET, null);
		final java.awt.Color prvni = pozadi(t, typ + 1);
		final java.awt.Color druha = pozadi(t, typ + 2);
		Assert.assertNotEquals(prvni, druha);
		Assert.assertNotEquals(pozadi(t, typ), prvni);
		Assert.assertNotEquals(pozadi(t, typ), druha);
		Assert.assertEquals("každá skupina začíná stejně", prvni, pozadi(t, radek(t, TypZdroje.GSAK, null) + 1));
	}

	@Test
	public void uplnaMaVsechnyTypyAPolozky() {
		final JTabulkaZdroju t = tabulka(null);
		Assert.assertEquals(TypZdroje.values().length + 5, t.getRadky().size());
		Assert.assertEquals("Cesko.db3", text(t, TypZdroje.GEOGET, "Cesko.db3", JTabulkaZdroju.SL_ZDROJ));
	}

	@Test
	public void radekTypuUkazujeZkratku() {
		final JTabulkaZdroju t = tabulka(null);
		Assert.assertEquals("GPX (Ctrl+1)", text(t, TypZdroje.GPX, null, JTabulkaZdroju.SL_ZDROJ));
		Assert.assertEquals("GSAK (Ctrl+3)", text(t, TypZdroje.GSAK, null, JTabulkaZdroju.SL_ZDROJ));
		Assert.assertEquals("OpenSAK (Ctrl+4)", text(t, TypZdroje.OPENSAK, null, JTabulkaZdroju.SL_ZDROJ));
	}

	@Test
	public void detailMaJenSvujTyp() {
		final JTabulkaZdroju t = tabulka(TypZdroje.GEOGET);
		Assert.assertEquals(3, t.getRadky().size());
		Assert.assertNull(t.getRadky().get(0).polozka);
	}

	@Test
	public void duplicityANeznamyPocet() {
		final JTabulkaZdroju t = tabulka(null);
		Assert.assertEquals("38 204 z 40 100  ≠", text(t, TypZdroje.GEOGET, "Cesko.db3", JTabulkaZdroju.SL_WP).replace(' ', ' '));
		Assert.assertEquals("42 715 z 44 611  ≠", text(t, TypZdroje.GEOGET, null, JTabulkaZdroju.SL_WP).replace(' ', ' '));
		Assert.assertEquals("1 240", text(t, TypZdroje.GPX, "praha.gpx", JTabulkaZdroju.SL_WP).replace(' ', ' '));
		Assert.assertEquals("–", JTabulkaZdroju.wp(0, StavPolozky.NEZNAMO));
		Assert.assertTrue(JTabulkaZdroju.textDuplicit(1896).contains("ve více zdrojích"));
	}

	@Test
	public void nikdyNenactenaPolozkaMaPomlcku() {
		final StavyZdrojuProTesty s = new StavyZdrojuProTesty();
		s.pridej(TypZdroje.GSAK, "novy.db3");
		s.prepis();
		final JTabulkaZdroju t = new JTabulkaZdroju(null);
		t.obnov(s.snimek());
		Assert.assertEquals("–", text(t, TypZdroje.GSAK, "novy.db3", JTabulkaZdroju.SL_WP));
		Assert.assertEquals("–", text(t, TypZdroje.GSAK, null, JTabulkaZdroju.SL_WP));
		Assert.assertEquals("–", text(t, TypZdroje.OPENSAK, null, JTabulkaZdroju.SL_WP));
	}

	/** Zdroj fotek, který se čte poprvé, má ve stavu počet přečtených fotek místo procenta; postup zdroje ho nepřepíše. */
	@Test
	public void prvniCteniFotekUkazujePocet() {
		final StavyZdrojuProTesty s = new StavyZdrojuProTesty();
		final File fotky = s.pridej(TypZdroje.FOTKY, "Fotky");
		s.prepis();
		s.registr.zacina(s.registr.getGenerace(), fotky);
		s.registr.postupFotek(s.registr.getGenerace(), fotky, 1234, 41225);
		s.registr.postup(s.registr.getGenerace(), fotky, 3);
		final JTabulkaZdroju t = new JTabulkaZdroju(null);
		t.obnov(s.snimek());
		Assert.assertEquals("Načítá se 1 234 z 41 225 fotek", text(t, TypZdroje.FOTKY, "Fotky", JTabulkaZdroju.SL_STAV).replace('\u00a0', ' ').replace('\u202f', ' '));

		s.registr.hotovo(s.registr.getGenerace(), fotky, 41225, 41225);
		t.obnov(s.snimek());
		Assert.assertEquals("Načteno", text(t, TypZdroje.FOTKY, "Fotky", JTabulkaZdroju.SL_STAV));
	}

	@Test
	public void stavyTextem() {
		final File gsak = data.snimek().getPolozky(TypZdroje.GSAK).get(0).getSoubor();
		data.registr.cekaNaZapis(data.registr.getGenerace(), gsak);
		final File gg = data.snimek().getPolozky(TypZdroje.GEOGET).get(0).getSoubor();
		data.registr.zacina(data.registr.getGenerace(), gg);
		data.registr.postup(data.registr.getGenerace(), gg, 40);
		final JTabulkaZdroju t = tabulka(null);
		Assert.assertEquals("Zamčeno", text(t, TypZdroje.GSAK, "Domov.db3", JTabulkaZdroju.SL_STAV));
		Assert.assertEquals("Zamčeno", text(t, TypZdroje.GSAK, null, JTabulkaZdroju.SL_STAV));
		Assert.assertEquals("Načítá se 40 %", text(t, TypZdroje.GEOGET, "Cesko.db3", JTabulkaZdroju.SL_STAV));
		Assert.assertEquals("Načítá se 70 %", text(t, TypZdroje.GEOGET, null, JTabulkaZdroju.SL_STAV));
	}

	/** Řádek typu váží postup velikostí na disku: velký rozečtený zdroj a malý čekající nedají polovinu; přehled i bublina ve stavovém řádku stejně. */
	@Test
	public void postupTypuPodleVelikosti() {
		final StavyZdrojuProTesty s = new StavyZdrojuProTesty();
		final File fotky = s.pridej(TypZdroje.FOTKY, "Fotky");
		final File mobil = s.pridej(TypZdroje.FOTKY, "Fotky z mobilu");
		s.velikosti.put(fotky, 2_511_550_000_000L);
		s.velikosti.put(mobil, 5_680_000_000L);
		s.prepis();
		s.registr.zacina(s.registr.getGenerace(), fotky);
		s.registr.postup(s.registr.getGenerace(), fotky, 19);

		Assert.assertEquals(19, s.snimek().getPostupTypu(TypZdroje.FOTKY));
		final JTabulkaZdroju t = new JTabulkaZdroju(null);
		t.obnov(s.snimek());
		Assert.assertEquals("Načítá se 19 %", text(t, TypZdroje.FOTKY, null, JTabulkaZdroju.SL_STAV));
		Assert.assertTrue(JPrepinaceZdroju.tooltipIkony(s.snimek(), TypZdroje.FOTKY).contains("Načítá se 19 %"));

		s.registr.hotovo(s.registr.getGenerace(), fotky, 10, 10);
		Assert.assertEquals("čtená malá položka nedá 100 %", 99, s.snimek().getPostupTypu(TypZdroje.FOTKY));

		s.velikosti.clear();
		s.prepis();
		s.registr.zacina(s.registr.getGenerace(), fotky);
		s.registr.postup(s.registr.getGenerace(), fotky, 19);
		Assert.assertEquals("stejně velké zdroje dají průměr", 10, s.snimek().getPostupTypu(TypZdroje.FOTKY));
	}

	@Test
	public void vypnutyTypMaPolozkySeZachovanouVolbouKlikZapneJenTuto() {
		data.vypnuteTypy.add(TypZdroje.GEOGET);
		data.prepisZapnuti();
		final JTabulkaZdroju t = tabulka(null);
		Assert.assertEquals("Vypnuto", text(t, TypZdroje.GEOGET, "Cesko.db3", JTabulkaZdroju.SL_STAV));
		Assert.assertTrue(t.getRadky().get(radek(t, TypZdroje.GEOGET, "Cesko.db3")).polozka.isZapnuto());
		Assert.assertEquals("Zapnout GeoGet jen s tímto souborem", t.tooltip(t.getRadky().get(radek(t, TypZdroje.GEOGET, "Slovensko.db3")), JTabulkaZdroju.SL_NACIST));
		klikNaNacist(t, radek(t, TypZdroje.GEOGET, "Slovensko.db3"));
		Assert.assertEquals(Arrays.asList("jenPolozka GEOGET Slovensko.db3"), ovladani.volani);
	}

	@Test
	public void klikNaPolozkuJiPrepne() {
		final JTabulkaZdroju t = tabulka(null);
		klikNaNacist(t, radek(t, TypZdroje.GEOGET, "Cesko.db3"));
		Assert.assertEquals(Arrays.asList("polozka Cesko.db3 false"), ovladani.volani);
	}

	@Test
	public void ctrlKlikVybereJenPolozkuNeboTyp() {
		final JTabulkaZdroju t = tabulka(null);
		Assert.assertEquals(JTabulkaZdroju.KLAVESA_JEN + "+klik: načítat jen tento soubor", t.tooltip(t.getRadky().get(radek(t, TypZdroje.GEOGET, "Cesko.db3")), JTabulkaZdroju.SL_NACIST));
		klikNaNacist(t, radek(t, TypZdroje.GEOGET, "Cesko.db3"), JTabulkaZdroju.MASKA_JEN);
		klikNaNacist(t, radek(t, TypZdroje.GEOGET, null), JTabulkaZdroju.MASKA_JEN);
		Assert.assertEquals(Arrays.asList("jenPolozka GEOGET Cesko.db3", "jenTyp GEOGET"), ovladani.volani);
	}

	@Test
	public void kontextoveMenuRadku() {
		final JTabulkaZdroju t = tabulka(null);
		final javax.swing.JPopupMenu menu = t.menu(t.getRadky().get(radek(t, TypZdroje.GEOGET, "Cesko.db3")));
		Assert.assertEquals(3, menu.getComponentCount());
		for (final java.awt.Component c : menu.getComponents()) {
			((javax.swing.JMenuItem) c).doClick();
		}
		final javax.swing.JPopupMenu menuTypu = t.menu(t.getRadky().get(radek(t, TypZdroje.GEOGET, null)));
		((javax.swing.JMenuItem) menuTypu.getComponent(0)).doClick();
		Assert.assertEquals(Arrays.asList("jenPolozka GEOGET Cesko.db3", "vseVTypu GEOGET true", "polozka Cesko.db3 false", "jenTyp GEOGET"), ovladani.volani);
	}

	@Test
	public void trojstavovyTyp() {
		// zapnuto → vypnout typ
		JTabulkaZdroju.klikTyp(data.snimek(), TypZdroje.GEOGET, ovladani);
		// částečně → vypnout typ
		data.vypnute.add(data.snimek().getPolozky(TypZdroje.GEOGET).get(0).getSoubor());
		data.prepisZapnuti();
		JTabulkaZdroju.klikTyp(data.snimek(), TypZdroje.GEOGET, ovladani);
		// vypnutý typ s výběrem → zapnout typ (vrátí výběr)
		data.vypnuteTypy.add(TypZdroje.GEOGET);
		data.prepisZapnuti();
		JTabulkaZdroju.klikTyp(data.snimek(), TypZdroje.GEOGET, ovladani);
		// bez vybrané položky → zapnout vše v typu
		data.vypnute.add(data.snimek().getPolozky(TypZdroje.GEOGET).get(1).getSoubor());
		data.prepisZapnuti();
		JTabulkaZdroju.klikTyp(data.snimek(), TypZdroje.GEOGET, ovladani);
		Assert.assertEquals(Arrays.asList("typ GEOGET false", "typ GEOGET false", "typ GEOGET true", "vseVTypu GEOGET true"), ovladani.volani);
	}

	/** Bez vybrané databáze a s volbou „Nové databáze načíst až po vybrání“ klik na typ všechny databáze nezapne. */
	@Test
	public void typBezVyberuSVolbouAzPoVybraniNezapneVse() {
		ovladani.azPoVybrani.add(TypZdroje.GEOGET);
		data.vypnute.add(data.snimek().getPolozky(TypZdroje.GEOGET).get(0).getSoubor());
		data.vypnute.add(data.snimek().getPolozky(TypZdroje.GEOGET).get(1).getSoubor());
		data.vypnuteTypy.add(TypZdroje.GEOGET);
		data.prepisZapnuti();
		Assert.assertFalse(JTabulkaZdroju.klikTyp(data.snimek(), TypZdroje.GEOGET, ovladani));
		Assert.assertEquals(Arrays.asList("zadnaVybrana GEOGET"), ovladani.volani);
	}

	@Test
	public void vseZapnoutAVypnout() {
		final JTabulkaZdroju uplna = tabulka(null);
		final JTabulkaZdroju detail = tabulka(TypZdroje.GSAK);
		odkazy(uplna)[0].doClick();
		odkazy(uplna)[1].doClick();
		odkazy(detail)[1].doClick();
		Assert.assertEquals(Arrays.asList("vse true", "vse false", "vseVTypu GSAK false"), ovladani.volani);
	}

	private static JButton[] odkazy(final JTabulkaZdroju t) {
		final JPanel panel = (JPanel) t.getComponent(0);
		return new JButton[] { (JButton) panel.getComponent(0), (JButton) panel.getComponent(2) };
	}

	@Test
	public void vUzkemOkneBezVelikosti() {
		final JTabulkaZdroju t = tabulka(null);
		Assert.assertEquals(5, t.getTabulka().getColumnCount());
		t.nastavDostupnouSirku(800);
		Assert.assertEquals(4, t.getTabulka().getColumnCount());
		Assert.assertTrue(t.getPreferredSize().width <= 800);
		t.nastavDostupnouSirku(1400);
		Assert.assertEquals(5, t.getTabulka().getColumnCount());
		Assert.assertEquals(JTabulkaZdroju.SL_VELIKOST, t.getTabulka().convertColumnIndexToModel(2));
	}

	@Test
	public void velikost() {
		Assert.assertEquals("1,5 MB", JTabulkaZdroju.velikost(1_500_000));
		Assert.assertEquals("0 kB", JTabulkaZdroju.velikost(0));
	}

	@Test
	public void problemSlozkyVRadkuTypu() {
		data.registr.setProblemySlozek(data.registr.getGenerace(), java.util.Collections.singletonMap(TypZdroje.GSAK, "Ve složce nejsou databáze .db3."));
		final JTabulkaZdroju t = tabulka(null);
		Assert.assertEquals("Ve složce nejsou databáze .db3.", text(t, TypZdroje.GSAK, null, JTabulkaZdroju.SL_STAV));
		Assert.assertEquals("Načteno", text(t, TypZdroje.GEOGET, null, JTabulkaZdroju.SL_STAV));
	}

	@Test
	public void radekTypuUkazeSlozkuZkracenouDoSloupce() throws Exception {
		final JTabulkaZdroju t = tabulka(null);
		final File slozka = new File(new File(System.getProperty("java.io.tmpdir")), "velmi dlouhý název složky s daty z GeoGetu na OneDrivu/a ještě jedna podsložka/data");
		t.setSlozky(Collections.singletonMap(TypZdroje.GEOGET, slozka));
		final JTable tab = t.getTabulka();
		tab.setSize(700, 400);
		tab.doLayout();
		final int r = radek(t, TypZdroje.GEOGET, null);
		final int sirkaSloupce = tab.getColumnModel().getColumn(JTabulkaZdroju.SL_ZDROJ).getWidth();
		final java.awt.Component bunka = tab.prepareRenderer(tab.getCellRenderer(r, JTabulkaZdroju.SL_ZDROJ), r, JTabulkaZdroju.SL_ZDROJ);
		Assert.assertTrue(bunka instanceof JTabulkaZdroju.BunkaTypu);
		final JTabulkaZdroju.BunkaTypu b = (JTabulkaZdroju.BunkaTypu) bunka;
		Assert.assertEquals(JTabulkaZdroju.nazevTypuSeZkratkou(TypZdroje.GEOGET), b.nazev.getText());
		Assert.assertTrue(b.cesta.getText(), b.cesta.getText().contains("…") && b.cesta.getText().endsWith("data"));
		Assert.assertTrue("dlouhá cesta nesmí rozšířit sloupec: " + b.getPreferredSize().width + " > " + sirkaSloupce, b.getPreferredSize().width <= sirkaSloupce);
		Assert.assertEquals("text řádku typu (a tím šířka sloupce) se nemění", JTabulkaZdroju.nazevTypuSeZkratkou(TypZdroje.GEOGET), text(t, TypZdroje.GEOGET, null, JTabulkaZdroju.SL_ZDROJ));
		final String tip = t.tooltip(t.getRadky().get(r), JTabulkaZdroju.SL_ZDROJ);
		Assert.assertTrue(tip, tip.contains("a ještě jedna podsložka"));
		Assert.assertTrue("bez problému složky z posledního skenu rada otevřít: " + tip, tip.contains(JTabulkaZdroju.RADA_OTEVRIT));
		final int rGpx = radek(t, TypZdroje.GPX, null);
		Assert.assertFalse("typ bez složky má obyčejnou buňku", tab.prepareRenderer(tab.getCellRenderer(rGpx, JTabulkaZdroju.SL_ZDROJ), rGpx, JTabulkaZdroju.SL_ZDROJ) instanceof JTabulkaZdroju.BunkaTypu);
	}

	@Test
	public void bublinaZalomiDlouhouCestuZaOddelovacem() {
		final StringBuilder cesta = new StringBuilder();
		for (int i = 0; i < 12; i++) {
			cesta.append(File.separator).append("slozka-cislo-").append(i);
		}
		final String html = JTabulkaZdroju.htmlCesty(new File(cesta.toString()));
		final String[] radky = html.split("<br>");
		Assert.assertTrue(html, radky.length > 2);
		for (int i = 0; i < radky.length - 1; i++) {
			Assert.assertTrue(radky[i], radky[i].endsWith(File.separator));
			Assert.assertTrue(radky[i], radky[i].length() <= JTabulkaZdroju.RADEK_BUBLINY + 20);
		}
		Assert.assertEquals("celá cesta se zachová", cesta.toString(), String.join("", radky));
	}

	@Test
	public void klikNaNazevTypuUkazeChybyNaCestuOtevreSlozku() {
		final JTabulkaZdroju t = tabulka(null);
		t.setSlozky(Collections.singletonMap(TypZdroje.GEOGET, new File(System.getProperty("java.io.tmpdir"))));
		final JTable tab = t.getTabulka();
		tab.setSize(700, 400);
		tab.doLayout();
		final int r = radek(t, TypZdroje.GEOGET, null);
		final java.awt.Rectangle bunka = tab.getCellRect(r, JTabulkaZdroju.SL_ZDROJ, true);
		Assert.assertFalse("název typu není cesta", t.jeNaCeste(new java.awt.Point(bunka.x + 10, bunka.y + 5)));
		final JTabulkaZdroju.BunkaTypu b = (JTabulkaZdroju.BunkaTypu) tab.prepareRenderer(tab.getCellRenderer(r, JTabulkaZdroju.SL_ZDROJ), r, JTabulkaZdroju.SL_ZDROJ);
		Assert.assertTrue("šedá cesta za názvem", t.jeNaCeste(new java.awt.Point(bunka.x + b.zacatekCesty() + 2, bunka.y + 5)));
		Assert.assertFalse("za koncem krátké cesty už cesta není", b.cesta.getFontMetrics(b.cesta.getFont()).stringWidth(b.cesta.getText()) + b.zacatekCesty() + 20 < bunka.width
				&& t.jeNaCeste(new java.awt.Point(bunka.x + bunka.width - 2, bunka.y + 5)));
		Assert.assertNull("nad názvem typu bublina cesty není", tab.getToolTipText(new MouseEvent(tab, MouseEvent.MOUSE_MOVED, 0, 0, bunka.x + 10, bunka.y + 5, 0, false)));
	}

	@Test
	public void nabidkaTypuOtevreSlozkuAUmisteniSouboru() throws Exception {
		final JTabulkaZdroju t = tabulka(null);
		final File slozka = new File(System.getProperty("java.io.tmpdir"));
		final boolean[] umisteni = { false };
		t.setSlozky(Collections.singletonMap(TypZdroje.GEOGET, slozka));
		t.setUmisteniSouboru(() -> umisteni[0] = true);
		final JPopupMenu menu = t.menu(t.getRadky().get(radek(t, TypZdroje.GEOGET, null)));
		final java.util.List<String> texty = new java.util.ArrayList<>();
		for (final java.awt.Component c : menu.getComponents()) {
			if (c instanceof JMenuItem) {
				texty.add(((JMenuItem) c).getText());
			}
		}
		Assert.assertTrue(texty.toString(), texty.containsAll(Arrays.asList("Otevřít složku", "Kopírovat cestu ke složce", "Umístění souborů...")));
		for (final java.awt.Component c : menu.getComponents()) {
			if (c instanceof JMenuItem && ((JMenuItem) c).getText().equals("Umístění souborů...")) {
				((JMenuItem) c).doClick();
			}
		}
		Assert.assertTrue(umisteni[0]);
		Assert.assertFalse("položka souboru složku nenabízí", t.menu(t.getRadky().get(radek(t, TypZdroje.GEOGET, "Cesko.db3"))).getComponentCount() > 3);
	}
}
