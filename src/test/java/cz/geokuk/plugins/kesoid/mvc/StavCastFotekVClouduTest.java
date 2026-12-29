package cz.geokuk.plugins.kesoid.mvc;

import java.io.File;

import org.junit.Assert;
import org.junit.Test;

import cz.geokuk.plugins.kesoid.importek.StavPolozky;
import cz.geokuk.plugins.kesoid.importek.StavZdroje;
import cz.geokuk.plugins.kesoid.importek.TypZdroje;

/** Zdroj fotek s částí fotek jen v cloudu má běžnou ikonu a vlastní stav; chyba jiné položky typu má přednost. Bez displeje. */
public class StavCastFotekVClouduTest {

	private static final String POPIS = "Fotky jen v cloudu (1): a.jpg";

	private final StavyZdrojuProTesty data = StavyZdrojuProTesty.vzorek();
	private final File dovolena = data.pridej(TypZdroje.FOTKY, "Dovolená");
	private final File mobil = data.pridej(TypZdroje.FOTKY, "Mobil");

	private StavPolozky polozka(final File soubor) {
		return data.snimek().getPolozky(TypZdroje.FOTKY).stream().filter(p -> p.getSoubor().equals(soubor)).findFirst().get();
	}

	@Test
	public void castFotekVClouduMaBeznouIkonuAStav() {
		data.prepis();
		data.registr.castJenVCloudu(data.registr.getGenerace(), dovolena, 10, 10, POPIS);
		data.registr.hotovo(data.registr.getGenerace(), mobil, 5, 5);

		Assert.assertEquals(StavZdroje.CAST_JEN_V_CLOUDU, polozka(dovolena).getStav());
		Assert.assertEquals(POPIS, polozka(dovolena).getChyba());
		Assert.assertEquals(StavZdroje.CAST_JEN_V_CLOUDU, data.snimek().getStavTypu(TypZdroje.FOTKY));
		Assert.assertSame(IkonyZdroju.pro(StavZdroje.NACTENO), IkonyZdroju.proZdroj(data.snimek(), TypZdroje.FOTKY, polozka(dovolena)));
		Assert.assertSame(IkonyZdroju.pro(StavZdroje.NACTENO), IkonyZdroju.proZdroj(data.snimek(), TypZdroje.FOTKY, null));
		Assert.assertEquals("není mezi chybnými", 0, JTabulkaZdroju.chybne(data.snimek().getPolozky(TypZdroje.FOTKY)).size());
		Assert.assertTrue(JPrepinaceZdroju.tooltipIkony(data.snimek(), TypZdroje.FOTKY, null, 0).contains(POPIS));

		data.prepis();
		Assert.assertEquals("stav zůstane, než se zdroj načte znovu", StavZdroje.CAST_JEN_V_CLOUDU, polozka(dovolena).getStav());
		Assert.assertEquals(POPIS, polozka(dovolena).getChyba());
	}

	@Test
	public void chybaMaPrednost() {
		data.prepis();
		data.registr.castJenVCloudu(data.registr.getGenerace(), dovolena, 10, 10, POPIS);
		data.registr.chybaPoNacteni(data.registr.getGenerace(), mobil, 5, 5, "Nepřečtené fotky (1): b.cr3");

		Assert.assertEquals(StavZdroje.CHYBA, data.snimek().getStavTypu(TypZdroje.FOTKY));
		Assert.assertSame(IkonyZdroju.pro(StavZdroje.CHYBA), IkonyZdroju.proZdroj(data.snimek(), TypZdroje.FOTKY, null));
		Assert.assertSame(IkonyZdroju.pro(StavZdroje.NACTENO), IkonyZdroju.proZdroj(data.snimek(), TypZdroje.FOTKY, polozka(dovolena)));
	}
}
