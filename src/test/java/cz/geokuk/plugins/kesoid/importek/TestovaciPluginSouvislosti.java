package cz.geokuk.plugins.kesoid.importek;

import java.util.*;

import cz.geokuk.plugins.kesoid.TypSouvislosti;
import cz.geokuk.plugins.kesoid.kind.ZaznamProcak;
import cz.geokuk.plugins.kesoid.kind.simplewaypoint.SimpleWaypoint;
import cz.geokuk.plugins.kesoid.kind.simplewaypoint.SimpleWaypointPlugin;
import cz.geokuk.plugins.kesoid.sestaveni.KesoidBuilder;
import cz.geokuk.plugins.kesoid.sestaveni.KesoidyBuilder;
import cz.geokuk.plugins.kesoid.sestaveni.Zdroj;
import cz.geokuk.util.procak.EProcakResult;

/**
 * Procák pro testy souvislostí. Waypoint GPX se jménem {@code SV…} je obecný waypoint, který ohlásí souvislosti typu {@link #TYP} ke kódům z {@code cmt} („GC0001
 * GC0002:3“, za dvojtečkou pořadí). Waypoint {@code SD…} kešoid nedává, ohlašuje ze svého zdroje souvislosti kešoidu {@code SV…} z jiného zdroje: první slovo
 * {@code cmt} je jméno toho kešoidu, další jsou kódy druhých konců. Oba druhy záznamů při prvním {@code process} svážou zdroje klíčem {@link #VAZBA} a jménem
 * kešoidu {@code SV…}, jak žádá smlouva {@link KesoidBuilder#souvisi}; {@code SD…} se ke kešoidu, který ještě nevznikl, dostane v dalším kole.
 */
final class TestovaciPluginSouvislosti implements ZaznamProcak {

	static final TypSouvislosti TYP = new TypSouvislosti("test.souvisi", "Ukazuje na", "Ukazuje sem", false);
	static final String VAZBA = "test.souvisi:";

	private final KesoidyBuilder builder;
	/** Ohlásit souvislosti waypointů {@code SV…} až v {@code allDone}. */
	private final boolean pozde;
	/** Svazovat zdroje záznamu {@code SD…} a kešoidu, ke kterému ohlašuje (bez toho test ukáže, proč je vazba třeba). */
	private final boolean svazovat;
	private final Map<String, KesoidBuilder<SimpleWaypoint>> kesoidy = new HashMap<>();
	private final List<Runnable> odlozene = new ArrayList<>();
	private boolean dalsiKolo;

	TestovaciPluginSouvislosti(final KesoidyBuilder builder, final boolean pozde, final boolean svazovat) {
		this.builder = builder;
		this.pozde = pozde;
		this.svazovat = svazovat;
	}

	@Override
	public EProcakResult process(final Zaznam zaznam) {
		if (!(zaznam instanceof final GpxWpt g) || g.name == null) {
			return EProcakResult.NEVER;
		}
		if (g.name.startsWith("SV")) {
			return kesoid(g);
		}
		if (g.name.startsWith("SD")) {
			return zJinehoZdroje(g);
		}
		return EProcakResult.NEVER;
	}

	private EProcakResult kesoid(final GpxWpt g) {
		final Zdroj zdroj = g.bod().zdroj();
		if (svazovat) {
			builder.vazba(zdroj, VAZBA + g.name);
		}
		final SimpleWaypoint sw = new SimpleWaypoint();
		sw.setIdentifier(g.name);
		final KesoidBuilder<SimpleWaypoint> kb = builder.kesoid(sw, SimpleWaypointPlugin.SIMPLEWAYPOINT, g.bod()).sym("Waypoint");
		kb.hotovo();
		kesoidy.put(g.name, kb);
		final List<String> cile = slova(g.cmt);
		if (pozde) {
			odlozene.add(() -> ohlas(kb, cile, zdroj));
		} else {
			ohlas(kb, cile, zdroj);
		}
		return EProcakResult.DONE;
	}

	private EProcakResult zJinehoZdroje(final GpxWpt g) {
		final List<String> slova = slova(g.cmt);
		if (slova.isEmpty()) {
			return EProcakResult.DONE;
		}
		final Zdroj zdroj = g.bod().zdroj();
		if (!dalsiKolo && svazovat) {
			builder.vazba(zdroj, VAZBA + slova.get(0));
		}
		final KesoidBuilder<SimpleWaypoint> kb = kesoidy.get(slova.get(0));
		if (kb == null) {
			return dalsiKolo ? EProcakResult.DONE : EProcakResult.PROBABLY_MY_BUT_NEXT_ROUND;
		}
		ohlas(kb, slova.subList(1, slova.size()), zdroj);
		return EProcakResult.DONE;
	}

	private static void ohlas(final KesoidBuilder<SimpleWaypoint> kb, final List<String> cile, final Zdroj zdroj) {
		for (final String cil : cile) {
			final int dvojtecka = cil.indexOf(':');
			if (dvojtecka < 0) {
				kb.souvisi(TYP, cil, zdroj);
			} else {
				kb.souvisi(TYP, cil.substring(0, dvojtecka), Integer.parseInt(cil.substring(dvojtecka + 1)), zdroj);
			}
		}
	}

	private static List<String> slova(final String text) {
		if (text == null || text.isBlank()) {
			return List.of();
		}
		return Arrays.asList(text.trim().split("\\s+"));
	}

	@Override
	public void roundDone() {
		dalsiKolo = true;
	}

	@Override
	public void allDone() {
		odlozene.forEach(Runnable::run);
	}
}
