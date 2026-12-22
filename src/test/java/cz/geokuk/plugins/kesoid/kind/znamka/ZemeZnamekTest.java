package cz.geokuk.plugins.kesoid.kind.znamka;

import java.awt.Canvas;
import java.awt.Font;
import java.awt.FontMetrics;
import java.util.List;

import org.junit.Assert;
import org.junit.Test;

/** Země známky na kartě česky podle kódu feedu a zalomení popisu na kartě. */
public class ZemeZnamekTest {

	@Test
	public void ceskyNazevPodleKoduFeedu() {
		Assert.assertEquals("Česko", ZemeZnamek.nazev("CZ"));
		Assert.assertEquals("Slovinsko", ZemeZnamek.nazev("SLO"));
		Assert.assertEquals("Velká Británie", ZemeZnamek.nazev("uk"));
		Assert.assertNull(ZemeZnamek.nazev("XX"));
		Assert.assertNull(ZemeZnamek.nazev(null));
		// Český název z exportu a kód feedu se převádějí oběma směry.
		Assert.assertEquals("CZ", ZemeZnamek.kod(ZemeZnamek.nazev("CZ")));
	}

	@Test
	public void neznamyKodUkazeAnglickyNazevZFeedu() {
		final Znamka z = new Znamka();
		z.setKodZeme("SK");
		z.setNazevZeme("Slovakia");
		Assert.assertEquals("Slovensko", z.ceskyNazevZeme());
		z.setKodZeme("XX");
		z.setNazevZeme("Atlantis");
		Assert.assertEquals("Atlantis", z.ceskyNazevZeme());
	}

	@Test
	public void popisSeZalomiDoTriRadkuSVypustkou() {
		final FontMetrics fm = new Canvas().getFontMetrics(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
		final int sirka = 150;
		final String text = "Hrad Karlštejn byl založen roku 1348 českým králem a římským císařem Karlem IV. jako místo pro uložení říšských korunovačních klenotů.";
		final List<String> radky = JZnamkaDetail.zalom(text, fm, sirka, 3);
		Assert.assertEquals(radky.toString(), 3, radky.size());
		for (final String r : radky) {
			Assert.assertTrue(r, fm.stringWidth(r) <= sirka);
		}
		Assert.assertTrue(radky.get(2), radky.get(2).endsWith(" …"));
		Assert.assertEquals(List.of("Krátký popis."), JZnamkaDetail.zalom("Krátký popis.", fm, sirka, 3));
		final List<String> dlouheSlovo = JZnamkaDetail.zalom("x".repeat(100), fm, sirka, 3);
		for (final String r : dlouheSlovo) {
			Assert.assertTrue(r, fm.stringWidth(r) <= sirka);
		}
	}
}
