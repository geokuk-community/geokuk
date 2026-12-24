package cz.geokuk.plugins.kesoid.hledani;

import static org.junit.Assert.*;

import java.util.*;
import java.util.stream.*;

import javax.swing.JTable;

import org.junit.Test;

import cz.geokuk.plugins.kesoid.EKesStatus;
import cz.geokuk.plugins.kesoid.Wpt;
import cz.geokuk.plugins.kesoid.kind.kes.Kes;

/** Sloupec Stav a řazení výsledků hledání klikem na záhlaví. */
public class JKesTableRazeniTest {

	private static final int VZDALENOST = 1;
	private static final int JMENO = 4;
	private static final int STAV = 6;

	private static Nalezenec nalezenec(final String kod, final String nazev, final double vzdalenost, final EKesStatus stav) {
		final Kes kes = new Kes();
		kes.setIdentifier(kod);
		kes.setAuthor("autor");
		kes.setStatus(stav);
		final Wpt wpt = new Wpt();
		wpt.setName(kod);
		wpt.setNazev(nazev);
		wpt.setSym("Geocache|Traditional Cache");
		kes.addWpt(wpt);
		final Nalezenec nal = new Nalezenec();
		nal.setKes(kes);
		nal.setVzdalenost(vzdalenost);
		return nal;
	}

	private static List<Nalezenec> data() {
		return Arrays.asList(nalezenec("GC1", "Zámek", 200, EKesStatus.ACTIVE), nalezenec("GC2", "Čáp", 1000, EKesStatus.ARCHIVED), nalezenec("GC3", "Dub", 30, EKesStatus.DISABLED),
				nalezenec("GC4", "Cesta", 90, EKesStatus.ACTIVE));
	}

	private static String poradi(final JKesTable tabulka) {
		final JTable t = tabulka.getTable();
		return IntStream.range(0, t.getRowCount()).mapToObj(i -> String.valueOf(t.getValueAt(i, 3))).collect(Collectors.joining(" "));
	}

	@Test
	public void sloupecStavRozlisujeNedostupneAArchivovane() {
		final JKesTable tabulka = new JKesTable();
		tabulka.setKeslist(data());
		assertEquals("", tabulka.getTable().getValueAt(0, STAV));
		assertEquals("archivovaná", tabulka.getTable().getValueAt(1, STAV));
		assertEquals("nedostupná", tabulka.getTable().getValueAt(2, STAV));
	}

	@Test
	public void bezKlikuZustavaPoradiHledani() {
		final JKesTable tabulka = new JKesTable();
		tabulka.setKeslist(data());
		assertEquals("GC1 GC2 GC3 GC4", poradi(tabulka));
	}

	@Test
	public void vzdalenostSeRadiCiselneAJmenoCesky() {
		final JKesTable tabulka = new JKesTable();
		tabulka.setKeslist(data());
		tabulka.getTable().getRowSorter().toggleSortOrder(VZDALENOST);
		assertEquals("GC3 GC4 GC1 GC2", poradi(tabulka));
		tabulka.getTable().getRowSorter().toggleSortOrder(JMENO);
		assertEquals("Č je za C a před D", "GC4 GC2 GC3 GC1", poradi(tabulka));
	}

	@Test
	public void tretiKlikVratiPoradiHledani() {
		final JKesTable tabulka = new JKesTable();
		tabulka.setKeslist(data());
		for (int i = 0; i < 3; i++) {
			tabulka.getTable().getRowSorter().toggleSortOrder(VZDALENOST);
		}
		assertEquals("GC1 GC2 GC3 GC4", poradi(tabulka));
	}

	/** Centrovat se musí na keš, kterou uživatel v seřazené tabulce vybral, a výběr i řazení přežijí nové hledání. */
	@Test
	public void vyberPlatiProSerazenouTabulku() {
		final JKesTable tabulka = new JKesTable();
		final List<Nalezenec> data = data();
		tabulka.setKeslist(data);
		tabulka.getTable().getRowSorter().toggleSortOrder(VZDALENOST);
		tabulka.getTable().getSelectionModel().setSelectionInterval(0, 0);
		assertEquals("GC3", tabulka.getCurrent().getKes().getIdentifier());
		tabulka.setKeslist(new ArrayList<>(data.subList(1, 4)));
		assertEquals("řazení zůstalo", "GC3 GC4 GC2", poradi(tabulka));
		assertEquals("GC3", tabulka.getCurrent().getKes().getIdentifier());
		assertEquals(0, tabulka.getTable().getSelectedRow());
	}

	/** Nové hledání se řadí podle svých textů, ne podle pořadí z minulých výsledků. */
	@Test
	public void dalsiHledaniSeSeradiPodleNovychTextu() {
		final JKesTable tabulka = new JKesTable();
		tabulka.setKeslist(data().subList(0, 2));
		tabulka.getTable().getRowSorter().toggleSortOrder(JMENO);
		assertEquals("GC2 GC1", poradi(tabulka));
		tabulka.setKeslist(Arrays.asList(nalezenec("GC5", "Alej", 1, EKesStatus.ACTIVE), nalezenec("GC6", "Žába", 2, EKesStatus.ACTIVE), nalezenec("GC7", "Mlýn", 3, EKesStatus.ACTIVE)));
		assertEquals("GC5 GC7 GC6", poradi(tabulka));
	}

	@Test
	public void prazdnyVysledekJdeRadit() {
		final JKesTable tabulka = new JKesTable();
		tabulka.setKeslist(new ArrayList<>());
		tabulka.getTable().getRowSorter().toggleSortOrder(JMENO);
		assertNull(tabulka.getCurrent());
	}

	/** Řazení běží na EDT i při každém dalším hledání, desetitisíce výsledků ho nesmí zdržet. */
	@Test
	public void desetitisiceVysledkuSeSeradiRychle() {
		final Random nahoda = new Random(1);
		final List<Nalezenec> data = IntStream.range(0, 50_000)
				.mapToObj(i -> nalezenec("GC" + i, "Příliš žluťoučký kůň " + nahoda.nextInt(1_000_000), i, EKesStatus.ACTIVE)).collect(Collectors.toList());
		final JKesTable tabulka = new JKesTable();
		tabulka.setKeslist(data);
		final long od = System.nanoTime();
		tabulka.getTable().getRowSorter().toggleSortOrder(JMENO);
		tabulka.setKeslist(new ArrayList<>(data));
		final long ms = (System.nanoTime() - od) / 1_000_000;
		System.out.println("Seřazení 50 000 výsledků a další hledání: " + ms + " ms");
		assertTrue("řazení a další hledání trvalo " + ms + " ms", ms < 4000);
	}
}
