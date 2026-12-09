package cz.geokuk.plugins.kesoid.kind.munzee;

import java.util.Set;

import com.google.common.collect.ImmutableSet;

import cz.geokuk.plugins.kesoid.EKesVztah;
import cz.geokuk.plugins.kesoid.Kepodr;
import cz.geokuk.plugins.kesoid.Kesoid;
import cz.geokuk.plugins.kesoid.detail.JKesoidDetail0;
import cz.geokuk.plugins.kesoid.kind.*;
import cz.geokuk.plugins.kesoid.sestaveni.KesoidyBuilder;
import cz.geokuk.plugins.kesoid.sestaveni.Nalez;

public class MunzeePlugin implements KesoidPlugin {

	public static final Kepodr MUNZEE = Kepodr.of("munzee");

	@Override
	public GpxWptProcak createGpxWptProcak(final GpxToWptContext ctx, final KesoidyBuilder builder) {
		return new MunzeeGpxWptProcak(ctx, builder);
	}

	/** Munzee nalezená v kterémkoli zdroji je nalezená; datum nálezu munzee nevede. Vlastní se nemění. */
	@Override
	public void prijmiNalezDuplicity(final Kesoid kesoid, final Nalez nalez) {
		if (!(kesoid instanceof final Munzee munzee)) {
			return;
		}
		if (munzee.getVztah() == EKesVztah.NORMAL) {
			munzee.setVztahx(EKesVztah.FOUND);
		}
	}

	@Override
	public JKesoidDetail0 createDetail() {
		return new JMunzeeDetail();
	}

	@Override
	public Set<Kepodr> getKepodrs() {
		return ImmutableSet.of(MUNZEE);
	}

	@Override
	public PopiskyDef getPopiskyDef(final Kepodr kepodr) {
		return new MunzeePopiskyDef().doInit().build();
	}

	@Override
	public int getOrder() {
		return 4000;
	}

}
