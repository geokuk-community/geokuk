package cz.geokuk.plugins.kesoid.mvc;

import java.awt.event.MouseEvent;
import java.io.File;
import java.util.ArrayList;
import java.util.List;

import javax.swing.JTable;

import org.junit.Assert;
import org.junit.Test;

import cz.geokuk.plugins.kesoid.importek.StavPolozky;
import cz.geokuk.plugins.kesoid.importek.StavZdroje;
import cz.geokuk.plugins.kesoid.importek.TypZdroje;

/** Zdroj fotek s částí fotek jen v cloudu: běžná ikona, vlastní stav, krátká bublina a okno s celým seznamem; chyba má přednost. Bez displeje. */
public class StavCastFotekVClouduTest {

	private static final String POPIS = "Fotky jen v cloudu: 2. Nestahují se, načtou se při dalším čtení zdroje, až budou na disku";

	private final StavyZdrojuProTesty data = StavyZdrojuProTesty.vzorek();
	private final File dovolena = data.pridej(TypZdroje.FOTKY, "Dovolená");
	private final File mobil = data.pridej(TypZdroje.FOTKY, "Mobil");
	private final File a = new File(dovolena, "2024/a.jpg");
	private final File b = new File(dovolena, "2025/léto/b.heic");

	private StavPolozky polozka(final File soubor) {
		return data.snimek().getPolozky(TypZdroje.FOTKY).stream().filter(p -> p.getSoubor().equals(soubor)).findFirst().get();
	}

	private void castVCloudu() {
		data.prepis();
		data.registr.castJenVCloudu(data.registr.getGenerace(), dovolena, 10, 10, POPIS, List.of(a, b));
	}

	@Test
	public void castFotekVClouduMaBeznouIkonuAStav() {
		castVCloudu();
		data.registr.hotovo(data.registr.getGenerace(), mobil, 5, 5);

		Assert.assertEquals(StavZdroje.CAST_JEN_V_CLOUDU, polozka(dovolena).getStav());
		Assert.assertEquals(POPIS, polozka(dovolena).getChyba());
		Assert.assertEquals(List.of(a, b), polozka(dovolena).getFotkyVCloudu());
		Assert.assertEquals(StavZdroje.CAST_JEN_V_CLOUDU, data.snimek().getStavTypu(TypZdroje.FOTKY));
		Assert.assertSame(IkonyZdroju.pro(StavZdroje.NACTENO), IkonyZdroju.proZdroj(data.snimek(), TypZdroje.FOTKY, polozka(dovolena)));
		Assert.assertSame(IkonyZdroju.pro(StavZdroje.NACTENO), IkonyZdroju.proZdroj(data.snimek(), TypZdroje.FOTKY, null));
		Assert.assertEquals(List.of(polozka(dovolena)), JTabulkaZdroju.sPodrobnostmi(data.snimek().getPolozky(TypZdroje.FOTKY)));
		Assert.assertTrue(JPrepinaceZdroju.tooltipIkony(data.snimek(), TypZdroje.FOTKY, null, 0).contains(POPIS));

		data.prepis();
		Assert.assertEquals("stav zůstane, než se zdroj načte znovu", StavZdroje.CAST_JEN_V_CLOUDU, polozka(dovolena).getStav());
		Assert.assertEquals(POPIS, polozka(dovolena).getChyba());
		Assert.assertEquals(List.of(a, b), polozka(dovolena).getFotkyVCloudu());

		data.registr.hotovo(data.registr.getGenerace(), dovolena, 12, 12);
		Assert.assertEquals("po načtení bez fotek v cloudu je seznam prázdný", List.of(), polozka(dovolena).getFotkyVCloudu());
	}

	/** Bublina má jen počet a krátkou větu, žádná jména fotek. */
	@Test
	public void bublinaMaJenPocet() {
		castVCloudu();
		final JTabulkaZdroju t = new JTabulkaZdroju(TypZdroje.FOTKY);
		t.obnov(data.snimek());
		final String tip = t.tooltip(t.getRadky().get(radek(t, dovolena)), JTabulkaZdroju.SL_STAV);
		Assert.assertEquals("<html>Fotky jen v cloudu: 2. Nestahují se, načtou se při dalším čtení zdroje, až budou na disku<br><i>" + JTabulkaZdroju.RADA_KLIK + "</i>", tip);
		Assert.assertFalse(tip.contains("a.jpg"));
	}

	/** Klik na stav otevře okno se zdrojem; v okně jsou celé cesty všech fotek jen v cloudu, každá na svém řádku. */
	@Test
	public void klikNaStavOtevreOknoSCelymiCestami() {
		castVCloudu();
		final JTabulkaZdroju t = new JTabulkaZdroju(TypZdroje.FOTKY);
		final List<List<StavPolozky>> okna = new ArrayList<>();
		t.setUkazovacChyb(okna::add);
		t.obnov(data.snimek());
		klikNaStav(t, radek(t, dovolena));
		Assert.assertEquals(List.of(List.of(polozka(dovolena))), okna);

		Assert.assertEquals("Dovolená\n" + dovolena.getPath() + "\n\n" + POPIS + "\n\n" + a.getPath() + "\n" + b.getPath(), JTabulkaZdroju.textPodrobnosti(okna.get(0)));
	}

	@Test
	public void chybaMaPrednost() {
		castVCloudu();
		data.registr.chybaPoNacteni(data.registr.getGenerace(), mobil, 5, 5, "Nepřečtené fotky (1): b.cr3");

		Assert.assertEquals(StavZdroje.CHYBA, data.snimek().getStavTypu(TypZdroje.FOTKY));
		Assert.assertSame(IkonyZdroju.pro(StavZdroje.CHYBA), IkonyZdroju.proZdroj(data.snimek(), TypZdroje.FOTKY, null));
		Assert.assertSame(IkonyZdroju.pro(StavZdroje.NACTENO), IkonyZdroju.proZdroj(data.snimek(), TypZdroje.FOTKY, polozka(dovolena)));
		Assert.assertEquals("okno typu ukáže chybu i fotky v cloudu", 2, JTabulkaZdroju.sPodrobnostmi(data.snimek().getPolozky(TypZdroje.FOTKY)).size());
	}

	/** Chyba je v okně typu nahoře, i když je zdroj s fotkami v cloudu v přehledu před ní. */
	@Test
	public void chybaJeVOknuPrvni() {
		castVCloudu();
		data.registr.chybaPoNacteni(data.registr.getGenerace(), mobil, 5, 5, "Nepřečtené fotky (1): b.cr3");

		final List<StavPolozky> polozky = data.snimek().getPolozky(TypZdroje.FOTKY);
		Assert.assertEquals("v přehledu je zdroj s cloudem první", dovolena, polozky.get(0).getSoubor());
		Assert.assertEquals(List.of(polozka(mobil), polozka(dovolena)), JTabulkaZdroju.sPodrobnostmi(polozky));
		Assert.assertTrue(JTabulkaZdroju.textPodrobnosti(JTabulkaZdroju.sPodrobnostmi(polozky)).startsWith("Mobil\n"));
	}

	/** Chyba spolu s fotkami v cloudu: okno vypíše důvod i celé cesty. */
	@Test
	public void oknoChybySFotkamiVCloudu() {
		data.prepis();
		data.registr.chybaPoNacteni(data.registr.getGenerace(), dovolena, 10, 10, "Nepřečtené fotky (1): c.cr3; " + POPIS, List.of(a));
		Assert.assertEquals("Dovolená\n" + dovolena.getPath() + "\n\nNepřečtené fotky (1): c.cr3; " + POPIS + "\n\n" + a.getPath(),
				JTabulkaZdroju.textPodrobnosti(List.of(polozka(dovolena))));
	}

	private static int radek(final JTabulkaZdroju t, final File soubor) {
		for (int i = 0; i < t.getRadky().size(); i++) {
			final StavPolozky p = t.getRadky().get(i).polozka;
			if (p != null && p.getSoubor().equals(soubor)) {
				return i;
			}
		}
		throw new AssertionError(soubor);
	}

	private static void klikNaStav(final JTabulkaZdroju t, final int r) {
		final JTable tab = t.getTabulka();
		tab.setSize(700, 400);
		tab.doLayout();
		final java.awt.Rectangle bunka = tab.getCellRect(r, tab.convertColumnIndexToView(JTabulkaZdroju.SL_STAV), true);
		final MouseEvent e = new MouseEvent(tab, MouseEvent.MOUSE_CLICKED, 0, 0, bunka.x + 5, bunka.y + 5, 1, false);
		for (final java.awt.event.MouseListener l : tab.getMouseListeners()) {
			l.mouseClicked(e);
		}
	}
}
