package cz.geokuk.plugins.kesoid.kind.kes;

import java.util.Set;

import com.google.common.collect.ImmutableSet;

import cz.geokuk.plugins.kesoid.EKesVztah;
import cz.geokuk.plugins.kesoid.Kepodr;
import cz.geokuk.plugins.kesoid.Kesoid;
import cz.geokuk.plugins.kesoid.detail.JKesoidDetail0;
import cz.geokuk.plugins.kesoid.genetika.IndexMap;
import cz.geokuk.plugins.kesoid.kind.*;
import cz.geokuk.plugins.kesoid.sestaveni.KesoidyBuilder;
import cz.geokuk.plugins.kesoid.sestaveni.Nalez;

public class KesPlugin implements KesoidPlugin {

	public static final Kepodr KES = Kepodr.of("kes");
	public static final Kepodr KESADWPT = Kepodr.of("kesadwpt");

	private final IndexMap<Kepodr, PopiskyDefBuilder0> map = new IndexMap<>();
	{
		map.put(KES, new KesPopiskyDef().doInit());
		map.put(KESADWPT, new KesAddWptPopiskyDef().doInit());
	}
	@Override
	public ZaznamProcak createProcak(final GpxToWptContext ctx, final KesoidyBuilder builder) {
		return new KesGpxWptProcak(ctx, builder);
	}

	/** Nenalezená keš se stane nalezenou s datem prohrané kopie, u nalezené zůstane starší datum, vlastní dostane datum nálezu, jen když ho nemá. */
	@Override
	public void prijmiNalezDuplicity(final Kesoid kesoid, final Nalez nalez) {
		if (!(kesoid instanceof final Kes kes)) {
			return;
		}
		if (kes.getVztah() == EKesVztah.NORMAL) {
			kes.setVztahx(EKesVztah.FOUND);
			kes.setFoundTime(nalez.zapis().isEmpty() ? null : nalez.zapis());
		} else if (kes.getVztah() == EKesVztah.FOUND) {
			kes.setFoundTime(Nalez.starsiDatum(kes.getFountTime(), nalez.zapis()));
		} else if (kes.getVztah() == EKesVztah.OWN && !kes.isNalezeny() && !nalez.zapis().isEmpty()) {
			kes.setFoundTime(nalez.zapis());
		}
	}

	@Override
	public JKesoidDetail0 createDetail() {
		return new JKesDetail();
	}

	@Override
	public Set<Kepodr> getKepodrs() {
		return ImmutableSet.of(KES, KESADWPT);
	}

	@Override
	public PopiskyDef getPopiskyDef(final Kepodr kepodr) {
		return map.get(kepodr).build();
	}

	@Override
	public int getOrder() {
		return 2000;
	}

}
