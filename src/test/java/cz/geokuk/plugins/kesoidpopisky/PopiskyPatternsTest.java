package cz.geokuk.plugins.kesoidpopisky;

import static com.google.common.truth.Truth.assertThat;

import java.util.Map;

import org.junit.Test;

import cz.geokuk.plugins.kesoid.Kepodr;
import cz.geokuk.plugins.kesoid.kind.PopiskyDef;
import cz.geokuk.plugins.kesoid.kind.KesoidPluginManager;
import cz.geokuk.plugins.kesoid.kind.znamka.ZnamkaPlugin;

public class PopiskyPatternsTest {

	/** Bez vzoru by se popisek sestavoval z null. */
	@Test
	public void kazdyKepodrMaVzor() {
		final Map<Kepodr, String> vzory = new PopiskyPatterns().asMap();
		final Map<Kepodr, PopiskyDef> defy = new KesoidPluginManager().getPopisekDefMap();
		assertThat(defy).containsKey(ZnamkaPlugin.PRODEJNI_MISTO);
		for (final Kepodr kepodr : defy.keySet()) {
			assertThat(vzory.get(kepodr)).named("vzor " + kepodr).isNotEmpty();
		}
	}

	@Test
	public void vzorMistaJdeZmenit() {
		final PopiskyPatterns p = new PopiskyPatterns();
		p.put(ZnamkaPlugin.PRODEJNI_MISTO, "{wpt}");
		assertThat(p.asMap().get(ZnamkaPlugin.PRODEJNI_MISTO)).isEqualTo("{wpt}");
		assertThat(p.asMap().get(ZnamkaPlugin.ZNAMKA)).isEqualTo("{nazev}");
	}

	@Test
	public void popiskaMista() {
		assertThat(new KesoidPluginManager().getPopisekDefMap().get(ZnamkaPlugin.PRODEJNI_MISTO).getLabel()).isEqualTo("Prodejní místo známek");
		assertThat(new ZnamkaPlugin().getPopiskyDef(ZnamkaPlugin.ZNAMKA).getLabel()).isEqualTo("Turistická známka");
	}
}
