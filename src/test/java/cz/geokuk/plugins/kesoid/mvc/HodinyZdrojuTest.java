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
		Assert.assertSame(IkonyZdroju.hodiny(), JPrepinaceZdroju.ikonaTypu(data.snimek(), TypZdroje.GEOGET));
		Assert.assertSame("ostatní typy beze změny", IkonyZdroju.pro(StavZdroje.NACTENO), JPrepinaceZdroju.ikonaTypu(data.snimek(), TypZdroje.GSAK));
		Assert.assertEquals("<html>Detekována změna: Cesko.db3, kontrola změny za 0:12. Kliknutím načíst hned.",
				JPrepinaceZdroju.tooltipIkony(data.snimek(), TypZdroje.GEOGET, null, TED));
	}

	@Test
	public void viceDatabaziVBubline() {
		zmeny(cesko, TED + 12_000, slovensko, StavZdroju.ZMENA_ZAPIS);
		Assert.assertEquals("<html>Detekována změna: Cesko.db3, kontrola změny za 0:12; Slovensko.db3, zapisuje jiný program. Kliknutím načíst hned.",
				JPrepinaceZdroju.tooltipIkony(data.snimek(), TypZdroje.GEOGET, null, TED));
	}

	@Test
	public void behemKontrolyTocitko() {
		zmeny(cesko, StavZdroju.ZMENA_KONTROLA);
		Assert.assertSame(IkonyZdroju.pro(StavZdroje.NACITA_SE), JPrepinaceZdroju.ikonaTypu(data.snimek(), TypZdroje.GEOGET));
		Assert.assertFalse(JPrepinaceZdroju.tooltipIkony(data.snimek(), TypZdroje.GEOGET, null, TED).contains("Detekována"));
	}

	@Test
	public void chybaMaPrednostPredZmenou() {
		data.registr.chyba(data.registr.getGenerace(), cesko, "Vadná databáze");
		zmeny(slovensko, TED + 12_000);
		Assert.assertSame(IkonyZdroju.pro(StavZdroje.CHYBA), JPrepinaceZdroju.ikonaTypu(data.snimek(), TypZdroje.GEOGET));
	}

	@Test
	public void vypnutyTypBezHodin() {
		data.vypnuteTypy.add(TypZdroje.GEOGET);
		data.prepisZapnuti();
		zmeny(cesko, TED + 12_000);
		Assert.assertSame(IkonyZdroju.prazdna(), JPrepinaceZdroju.ikonaTypu(data.snimek(), TypZdroje.GEOGET));
	}
}
