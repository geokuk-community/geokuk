package cz.geokuk.plugins.kesoid.kind.photo;

import java.util.List;
import java.util.Set;

import javax.swing.Icon;

import com.google.common.collect.ImmutableSet;

import cz.geokuk.core.program.ZalozkaUmisteniSouboru;
import cz.geokuk.plugins.kesoid.Kepodr;
import cz.geokuk.plugins.kesoid.Wpt;
import cz.geokuk.plugins.kesoid.detail.JKesoidDetail0;
import cz.geokuk.plugins.kesoid.kind.*;
import cz.geokuk.plugins.kesoid.mvc.KesoidUmisteniSouboru;
import cz.geokuk.plugins.kesoid.sestaveni.KesoidyBuilder;

public class PhotoPlugin implements KesoidPlugin {

	public static final Kepodr PHOTO = Kepodr.of("photo");

	private final NahledyFotek nahledy = new NahledyFotek();
	private final FotkyUNalezu fotkyUNalezu = new FotkyUNalezu(nahledy);
	private final FotkyKNalezuModel fotkyKNalezu = new FotkyKNalezuModel();
	private final List<Object> singletony = List.of(new BarvySlozek(),
			(ZalozkaUmisteniSouboru.Tvurce<KesoidUmisteniSouboru>) () -> new JZdrojeFotek(fotkyKNalezu), new PodpanelFotek(), fotkyKNalezu, fotkyUNalezu,
			new OdznakFotek(nahledy, fotkyUNalezu));

	@Override
	public ZaznamProcak createProcak(final GpxToWptContext ctx, final KesoidyBuilder builder) {
		nahledy.zapomen();
		return new PhotoGpxWptProcak(builder);
	}

	@Override
	public JKesoidDetail0 createDetail() {
		return new JPhotoDetail(nahledy, fotkyUNalezu::otevriFotku);
	}

	/** Fotka z mapy se otevře v okénku fotek kolem ní. */
	@Override
	public Runnable otevreni(final Wpt wpt) {
		return wpt.getKesoid() instanceof final Photo fotka ? () -> fotkyUNalezu.otevriFotku(fotka) : null;
	}

	@Override
	public Icon obrazekBubliny(final Wpt wpt, final Runnable poNacteni) {
		return nahledy.najdi((Photo) wpt.getKesoid(), poNacteni);
	}


	@Override
	public List<Object> singletony() {
		return singletony;
	}

	@Override
	public Set<Kepodr> getKepodrs() {
		return ImmutableSet.of(PHOTO);
	}

	@Override
	public PopiskyDef getPopiskyDef(final Kepodr kepodr) {
		return new PhotoPopiskyDef().doInit().build();
	}

	@Override
	public int getOrder() {
		return 5000;
	}

}
