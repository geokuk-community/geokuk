package cz.geokuk.plugins.cesty.akce.soubor;

import java.io.File;
import java.nio.file.Files;
import java.util.List;

import javax.swing.filechooser.FileFilter;

import org.junit.*;
import org.junit.rules.TemporaryFolder;

import cz.geokuk.plugins.cesty.CestyChangedEvent;
import cz.geokuk.plugins.cesty.akce.ProstrediAkciCest;
import cz.geokuk.plugins.cesty.data.Doc;

/** Akce souborů cest: kdy jsou povolené, přípony souborů a uložení do souboru dokumentu. Dialogy ověřuje {@link DialogyCestTest}. */
public class AkceSouboruCestTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private final ProstrediAkciCest p = new ProstrediAkciCest();

	@After
	public void uklid() throws Exception {
		p.close();
	}

	private CestyChangedEvent udalost(final Doc doc) {
		return new CestyChangedEvent(doc, null);
	}

	private void overPovoleni(final Doc doc, final boolean ulozit, final boolean jako, final boolean kopie, final boolean zavrit, final boolean ggt) {
		final UlozAction a1 = new UlozAction();
		a1.onEvent(udalost(doc));
		Assert.assertEquals("Uložit", ulozit, a1.isEnabled());
		final UlozJakoAction a2 = new UlozJakoAction();
		a2.onEvent(udalost(doc));
		Assert.assertEquals("Uložit jako", jako, a2.isEnabled());
		final UlozKopiiAction a3 = new UlozKopiiAction();
		a3.onEvent(udalost(doc));
		Assert.assertEquals("Uložit kopii", kopie, a3.isEnabled());
		final ZavriAction a4 = new ZavriAction();
		a4.onEvent(udalost(doc));
		Assert.assertEquals("Zavřít", zavrit, a4.isEnabled());
		final ExportujDoGgtAction a5 = new ExportujDoGgtAction();
		a5.onEvent(udalost(doc));
		Assert.assertEquals("GGT", ggt, a5.isEnabled());
	}

	@Test
	public void povoleniPodleObsahuAZmen() {
		overPovoleni(null, false, false, false, false, false);
		overPovoleni(p.model.getDoc(), false, false, false, false, false);
		final var cesta = p.cesta("Tam", ProstrediAkciCest.A, ProstrediAkciCest.B);
		overPovoleni(p.model.getDoc(), false, true, true, true, true);
		p.updator.pridejNaKonec(cesta, ProstrediAkciCest.C);
		overPovoleni(p.model.getDoc(), true, true, true, true, true);
		p.updator.remove(cesta);
		// Smazání poslední cesty je změna, kterou jde uložit do souboru.
		overPovoleni(p.model.getDoc(), true, false, true, false, false);
	}

	@Test
	public void priponaSeDoplniJenKdyzChybi() {
		final UlozAction akce = new UlozAction();
		Assert.assertNull(akce.doplnGpxPriponuProUkladani(null));
		Assert.assertNull(akce.doplnGgtPriponuProUkladani(null));
		Assert.assertEquals(new File("slozka", "vylet.gpx"), akce.doplnGpxPriponuProUkladani(new File("slozka", "vylet")));
		Assert.assertEquals(new File("vylet.v2.gpx"), akce.doplnGpxPriponuProUkladani(new File("vylet.v2")));
		Assert.assertEquals(new File("vylet.GPX"), akce.doplnGpxPriponuProUkladani(new File("vylet.GPX")));
		Assert.assertEquals(new File("slozka", "lovim.ggt"), akce.doplnGgtPriponuProUkladani(new File("slozka", "lovim")));
		Assert.assertEquals(new File("lovim.GGT"), akce.doplnGgtPriponuProUkladani(new File("lovim.GGT")));
	}

	@Test
	public void filtryPustiSlozkyASvouPriponu() throws Exception {
		final File slozka = tmp.newFolder("vylety");
		for (final FileFilter filtr : List.of(new GpxFilter(), new GgtFilter())) {
			final String pripona = filtr instanceof GpxFilter ? ".gpx" : ".ggt";
			Assert.assertTrue(filtr.accept(slozka));
			Assert.assertTrue(filtr.accept(new File("vylet" + pripona)));
			Assert.assertTrue(filtr.accept(new File("VYLET" + pripona.toUpperCase())));
			Assert.assertFalse(filtr.accept(new File("vylet.txt")));
			Assert.assertTrue(filtr.getDescription(), filtr.getDescription().contains("*" + pripona));
		}
	}

	@Test
	public void ulozitZapiseDoSouboruDokumentuBezDotazu() throws Exception {
		final File soubor = tmp.newFile("vylet.gpx");
		p.cesta("Tam", ProstrediAkciCest.A, ProstrediAkciCest.B);
		p.model.getDoc().setFile(soubor);
		final UlozAction akce = new UlozAction();
		akce.inject(p.model);
		akce.actionPerformed(null);
		Assert.assertTrue(Files.readString(soubor.toPath()).contains("Tam"));
		Assert.assertFalse(p.model.getDoc().isChanged());
	}

	@Test
	public void zavritBezZmenSeNaNicNepta() {
		p.cesta("Tam", ProstrediAkciCest.A, ProstrediAkciCest.B);
		final ZavriAction akce = new ZavriAction();
		akce.inject(p.model);
		Assert.assertTrue("beze změn je uloženo", akce.ulozitSDotazem());
		akce.actionPerformed(null);
		Assert.assertEquals(List.of(), p.cesty());
	}
}
