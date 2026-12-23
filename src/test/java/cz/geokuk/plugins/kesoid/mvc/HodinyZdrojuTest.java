package cz.geokuk.plugins.kesoid.mvc;

import java.io.File;
import java.util.HashMap;
import java.util.Map;

import org.junit.Assert;
import org.junit.Test;

import cz.geokuk.plugins.kesoid.importek.StavZdroje;
import cz.geokuk.plugins.kesoid.importek.StavZdroju;
import cz.geokuk.plugins.kesoid.importek.TypZdroje;

/** Hodiny ve stavovém řádku: změna databáze čeká na kontrolu. Bez displeje. */
public class HodinyZdrojuTest {

	private static final long TED = 100_000L;
	private final StavyZdrojuProTesty data = StavyZdrojuProTesty.vzorek();
	private final File cesko = new File("/data/" + TypZdroje.GEOGET + "/Cesko.db3");
	private final File slovensko = new File("/data/" + TypZdroje.GEOGET + "/Slovensko.db3");

	private void zmeny(final Object... souborAKdy) {
		final Map<File, Long> zmeny = new HashMap<>();
		for (int i = 0; i + 1 < souborAKdy.length; i += 2) {
			zmeny.put((File) souborAKdy[i], (Long) souborAKdy[i + 1]);
		}
		data.registr.setZmeny(zmeny);
	}

	@Test
	public void cekajiciZmenaMaHodinySOdpoctem() {
		zmeny(cesko, TED + 12_000);
		Assert.assertSame(IkonyZdroju.hodiny(), IkonyZdroju.proZdroj(data.snimek(), TypZdroje.GEOGET, null));
		Assert.assertSame("ostatní typy beze změny", IkonyZdroju.pro(StavZdroje.NACTENO), IkonyZdroju.proZdroj(data.snimek(), TypZdroje.GSAK, null));
		Assert.assertEquals("<html>Detekována změna: Cesko.db3, kontrola změny za 0:12. Kliknutím načíst hned.",
				JPrepinaceZdroju.tooltipIkony(data.snimek(), TypZdroje.GEOGET, null, TED));
	}

	@Test
	public void viceDatabaziVBubline() {
		zmeny(cesko, TED + 12_000, slovensko, StavZdroju.ZMENA_ZAPIS);
		Assert.assertEquals("<html>Detekována změna: Cesko.db3, čeká na další změněnou databázi; Slovensko.db3, zapisuje jiný program. Kliknutím načíst hned.",
				JPrepinaceZdroju.tooltipIkony(data.snimek(), TypZdroje.GEOGET, null, TED));
	}

	/** Odpočet ukazuje, kdy se změněné databáze opravdu načtou; databáze, které okno už uplynulo, jen čeká. */
	@Test
	public void odpocetZmenenychDatabazi() {
		zmeny(cesko, TED + 12_000, slovensko, TED + 30_000);
		Assert.assertEquals("<html>Detekována změna: Cesko.db3, kontrola změny za 0:30; Slovensko.db3, kontrola změny za 0:30. Kliknutím načíst hned.",
				JPrepinaceZdroju.tooltipIkony(data.snimek(), TypZdroje.GEOGET, null, TED));
		Assert.assertEquals("<html>Detekována změna: Cesko.db3, čeká na další změněnou databázi; Slovensko.db3, kontrola změny za 0:18. Kliknutím načíst hned.",
				JPrepinaceZdroju.tooltipIkony(data.snimek(), TypZdroje.GEOGET, null, TED + 12_000));
	}

	/** Položka v přehledu zdrojů vybírá ikonu stejně jako typ. */
	@Test
	public void ikonaPolozky() {
		zmeny(cesko, TED + 12_000);
		Assert.assertSame(IkonyZdroju.hodiny(), ikonaPolozky(cesko));
		Assert.assertSame(IkonyZdroju.pro(StavZdroje.NACTENO), ikonaPolozky(slovensko));
		zmeny(cesko, StavZdroju.ZMENA_KONTROLA);
		Assert.assertSame(IkonyZdroju.pro(StavZdroje.NACITA_SE), ikonaPolozky(cesko));
		data.registr.chyba(data.registr.getGenerace(), cesko, "Vadná databáze");
		Assert.assertSame(IkonyZdroju.pro(StavZdroje.CHYBA), ikonaPolozky(cesko));
		data.vypnute.add(cesko);
		data.prepisZapnuti();
		Assert.assertSame(IkonyZdroju.prazdna(), ikonaPolozky(cesko));
	}

	private javax.swing.Icon ikonaPolozky(final File soubor) {
		return data.snimek().getPolozky(TypZdroje.GEOGET).stream().filter(p -> p.getSoubor().equals(soubor)).map(p -> IkonyZdroju.proZdroj(data.snimek(), TypZdroje.GEOGET, p)).findFirst().get();
	}

	@Test
	public void behemKontrolyTocitko() {
		zmeny(cesko, StavZdroju.ZMENA_KONTROLA);
		Assert.assertSame(IkonyZdroju.pro(StavZdroje.NACITA_SE), IkonyZdroju.proZdroj(data.snimek(), TypZdroje.GEOGET, null));
		Assert.assertFalse(JPrepinaceZdroju.tooltipIkony(data.snimek(), TypZdroje.GEOGET, null, TED).contains("Detekována"));
	}

	@Test
	public void chybaMaPrednostPredZmenou() {
		data.registr.chyba(data.registr.getGenerace(), cesko, "Vadná databáze");
		zmeny(slovensko, TED + 12_000);
		Assert.assertSame(IkonyZdroju.pro(StavZdroje.CHYBA), IkonyZdroju.proZdroj(data.snimek(), TypZdroje.GEOGET, null));
	}

	@Test
	public void vypnutyTypBezHodin() {
		data.vypnuteTypy.add(TypZdroje.GEOGET);
		data.prepisZapnuti();
		zmeny(cesko, TED + 12_000);
		Assert.assertSame(IkonyZdroju.prazdna(), IkonyZdroju.proZdroj(data.snimek(), TypZdroje.GEOGET, null));
	}
}
