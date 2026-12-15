package cz.geokuk.plugins.kesoid.kind.znamka;

import java.util.Set;
import java.util.function.Consumer;

import com.google.common.collect.ImmutableSet;

import cz.geokuk.plugins.kesoid.Kepodr;
import cz.geokuk.plugins.kesoid.detail.JKesoidDetail0;
import cz.geokuk.plugins.kesoid.kind.*;
import cz.geokuk.plugins.kesoid.sestaveni.KesoidyBuilder;

/** Turistické známky z feedu turisticke-znamky.cz se stavem sbírky z exportu. */
public class ZnamkaPlugin implements KesoidPlugin {

	public static final Kepodr ZNAMKA = Kepodr.of("znamka");

	/** Kam procák ohlásí výsledek načtení; null bez hlášení (testy). */
	private volatile Consumer<ZnamkaProcak.Vysledek> hlaseni;

	void setHlaseni(final Consumer<ZnamkaProcak.Vysledek> hlaseni) {
		this.hlaseni = hlaseni;
	}

	@Override
	public ZaznamProcak createProcak(final GpxToWptContext ctx, final KesoidyBuilder builder) {
		return new ZnamkaProcak(builder, hlaseni);
	}

	@Override
	public JKesoidDetail0 createDetail() {
		return new JZnamkaDetail();
	}

	@Override
	public Set<Kepodr> getKepodrs() {
		return ImmutableSet.of(ZNAMKA);
	}

	@Override
	public PopiskyDef getPopiskyDef(final Kepodr kepodr) {
		return new ZnamkaPopiskyDef().doInit().build();
	}

	/** Za fotkami, před obecnými waypointy (výlevka musí zůstat poslední). */
	@Override
	public int getOrder() {
		return 5500;
	}
}
