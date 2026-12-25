package cz.geokuk.plugins.kesoid;

import java.lang.reflect.Field;

import org.junit.Assert;
import org.junit.Test;

import cz.geokuk.plugins.kesoid.Wpt.EZOrder;
import cz.geokuk.plugins.kesoid.kind.kes.KesPlugin;

public class WptSpolecneTest {

	@Test
	public void najednouStejneJakoPoJednom() throws Exception {
		final KesPlugin plugin = new KesPlugin();
		final Wpt poJednom = new Wpt();
		poJednom.setKepodr(KesPlugin.KESADWPT);
		poJednom.setKesoidPlugin(plugin);
		poJednom.setSym("Virtual Stage");
		poJednom.setZorder(EZOrder.FINAL);
		final Wpt najednou = new Wpt();
		najednou.setSpolecne("Virtual Stage", plugin, KesPlugin.KESADWPT, EZOrder.FINAL);
		Assert.assertEquals("Question to Answer", najednou.getSym());
		Assert.assertEquals(EZOrder.FINAL, najednou.getZorder());
		Assert.assertSame(plugin, najednou.getKesoidPlugin());
		Assert.assertSame(KesPlugin.KESADWPT, najednou.getKepodr());
		final Field spolecne = Wpt.class.getDeclaredField("spolecne");
		spolecne.setAccessible(true);
		Assert.assertSame(spolecne.get(poJednom), spolecne.get(najednou));
	}

	@Test
	public void bezPoradiABezSymbolu() {
		final Wpt wpt = new Wpt();
		wpt.setSpolecne(null, null, null, null);
		Assert.assertEquals("unknown_sym", wpt.getSym());
		Assert.assertEquals(EZOrder.OTHER, wpt.getZorder());
	}
}
