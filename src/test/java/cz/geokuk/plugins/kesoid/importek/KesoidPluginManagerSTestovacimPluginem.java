package cz.geokuk.plugins.kesoid.importek;

import java.util.*;
import java.util.function.Function;

import cz.geokuk.plugins.kesoid.kind.*;
import cz.geokuk.plugins.kesoid.kind.simplewaypoint.SimpleWaypointGpxWptProcak;
import cz.geokuk.plugins.kesoid.kind.simplewaypoint.SimpleWaypointPlugin;
import cz.geokuk.plugins.kesoid.sestaveni.KesoidyBuilder;
import cz.geokuk.util.procak.Procak;
import cz.geokuk.util.procak.ProcakDispatcher;

/** Pluginy kešoidů jako v programu a před nimi {@link TestovaciPluginSouvislosti}; jeho waypointy patří pluginu obecných waypointů. */
final class KesoidPluginManagerSTestovacimPluginem extends KesoidPluginManager {

	private final boolean pozde;
	private final boolean svazovat;

	KesoidPluginManagerSTestovacimPluginem() {
		this(false, true);
	}

	KesoidPluginManagerSTestovacimPluginem(final boolean pozde, final boolean svazovat) {
		this.pozde = pozde;
		this.svazovat = svazovat;
	}

	@Override
	public ProcakDispatcher<Zaznam> createProcakDispatcher(final GpxToWptContext ctx, final Function<KesoidPlugin, KesoidyBuilder> pohledy) {
		final KesoidPlugin obecne = getPlugins().stream().filter(SimpleWaypointPlugin.class::isInstance).findFirst().orElseThrow();
		final List<Procak<Zaznam>> procaci = new ArrayList<>();
		procaci.add(new TestovaciPluginSouvislosti(pohledy.apply(obecne), pozde, svazovat));
		for (final KesoidPlugin plugin : getPlugins()) {
			final ZaznamProcak procak = plugin.createProcak(ctx, pohledy.apply(plugin));
			if (procak != null) {
				procaci.add(procak);
			}
		}
		return new ProcakDispatcher<>(procaci, new SimpleWaypointGpxWptProcak(pohledy.apply(getPlugins().get(getPlugins().size() - 1))));
	}
}
