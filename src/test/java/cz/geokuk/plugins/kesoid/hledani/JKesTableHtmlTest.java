package cz.geokuk.plugins.kesoid.hledani;

import java.util.Collections;

import org.junit.Assert;
import org.junit.Test;

import cz.geokuk.plugins.kesoid.Wpt;
import cz.geokuk.plugins.kesoid.kind.kes.Kes;

/** Výsledky hledání ukážou text z GPX jako text i ve sloupcích bez shody. */
public class JKesTableHtmlTest {

	@Test
	public void sloupecBezShodyNeniHtml() {
		final Kes kes = new Kes();
		kes.setIdentifier("<html><img src=http://sledovac/kod>");
		kes.setAuthor("<html><img src=http://sledovac/autor>");
		final Wpt wpt = new Wpt();
		wpt.setName("GC1");
		wpt.setNazev("<html><img src=http://sledovac/nazev>");
		wpt.setSym("Geocache|Traditional Cache");
		kes.addWpt(wpt);
		final Nalezenec nal = new Nalezenec();
		nal.setKes(kes);
		nal.setKdeNalezeno("jinde");
		final JKesTable tabulka = new JKesTable();
		tabulka.setKeslist(Collections.singletonList(nal));
		for (final int sloupec : new int[] { 3, 4, 5 }) {
			final String hodnota = String.valueOf(tabulka.tableModel.getValueAt(0, sloupec));
			Assert.assertFalse(hodnota, hodnota.contains("<img"));
			Assert.assertTrue(hodnota, hodnota.startsWith("<html>&lt;html&gt;"));
		}
	}

	@Test
	public void zvyraznenaShodaNeniHtml() {
		final String autor = "<s>A<img src=http://sledovac/shoda>B<u>";
		final Kes kes = new Kes();
		kes.setIdentifier("GC1");
		kes.setAuthor(autor);
		final Wpt wpt = new Wpt();
		wpt.setName("GC1");
		wpt.setNazev("Keš");
		wpt.setSym("Geocache|Traditional Cache");
		kes.addWpt(wpt);
		final Nalezenec nal = new Nalezenec();
		nal.setKes(kes);
		nal.setKdeNalezeno(autor);
		nal.setPoc(4);
		nal.setKon(autor.indexOf('B'));
		final JKesTable tabulka = new JKesTable();
		tabulka.setKeslist(Collections.singletonList(nal));
		final String hodnota = String.valueOf(tabulka.tableModel.getValueAt(0, 5));
		Assert.assertTrue(hodnota, hodnota.contains("<b bgcolor='yellow'>"));
		Assert.assertFalse(hodnota, hodnota.contains("<img"));
		Assert.assertFalse(hodnota, hodnota.contains("<s>"));
		Assert.assertFalse(hodnota, hodnota.contains("<u>"));
	}

	@Test
	public void zvyrazniShoduVNazvu() {
		final Kes kes = kes("GC1ABC", "Stará studánka");
		final Nalezenec nal = new Hledac.Porovnavac("studank", false).porovnej(kes.getNazev());
		nal.setKes(kes);
		final JKesTable tabulka = new JKesTable();
		tabulka.setKeslist(Collections.singletonList(nal));
		Assert.assertEquals("<html>Stará <b bgcolor='yellow'>studánk</b>a</html>", tabulka.tableModel.getValueAt(0, 4));
		Assert.assertFalse(String.valueOf(tabulka.tableModel.getValueAt(0, 3)).contains("<b "));
	}

	@Test
	public void zvyrazniShoduVKodu() {
		final Kes kes = kes("GC1ABC", "Stará studánka");
		final Nalezenec nal = new Hledac.Porovnavac("1ab", false).porovnej(kes.getIdentifier());
		nal.setKes(kes);
		final JKesTable tabulka = new JKesTable();
		tabulka.setKeslist(Collections.singletonList(nal));
		Assert.assertEquals("<html>GC<b bgcolor='yellow'>1AB</b>C</html>", tabulka.tableModel.getValueAt(0, 3));
		Assert.assertFalse(String.valueOf(tabulka.tableModel.getValueAt(0, 4)).contains("<b "));
	}

	@Test
	public void zvyrazniPresnouShoduKodu() {
		final Kes kes = kes("GC1ABC", "Stará studánka");
		final Nalezenec nal = Hledac.presnaShoda("gc1abc", Collections.singletonList(kes));
		final JKesTable tabulka = new JKesTable();
		tabulka.setKeslist(Collections.singletonList(nal));
		Assert.assertEquals("<html><b bgcolor='yellow'>GC1ABC</b></html>", tabulka.tableModel.getValueAt(0, 3));
	}

	private static Kes kes(final String kod, final String nazev) {
		final Kes kes = new Kes();
		kes.setIdentifier(kod);
		final Wpt wpt = new Wpt();
		wpt.setName(kod);
		wpt.setNazev(nazev);
		wpt.setSym("Geocache|Traditional Cache");
		kes.addWpt(wpt);
		return kes;
	}
}
