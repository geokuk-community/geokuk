package cz.geokuk.plugins.kesoid.kind.znamka;

import java.util.*;

import cz.geokuk.core.coordinates.Mou;
import cz.geokuk.core.coordinates.Wgs;
import cz.geokuk.plugins.kesoid.importek.ZnamkaZFeedu;
import cz.geokuk.plugins.kesoid.sestaveni.BodZdroje;
import cz.geokuk.plugins.kesoid.sestaveni.Zdroj;

/**
 * Sloučí výskyty prodejních míst ve feedu podle id: místo → známky, které prodává. Vynechá systémová místa, místa bez id a místa bez platných souřadnic.
 * Ze sebraných míst vzniknou kešoidy míst a jejich souvislosti se známkami ({@link ZnamkaPlugin#PRODEJ}).
 */
final class ProdejniMistaZnamek {

	/** Podle čísla známky, známky bez čísla (0) a se stejným číslem podle id ve feedu. */
	static final Comparator<Znamka> PODLE_CISLA = Comparator.comparingInt(Znamka::getCislo).thenComparingLong(Znamka::getId);

	/** Místo sebrané ze všech výskytů, připravené pro kešoid. Název není null, známky jsou seřazené podle čísla. */
	record SebraneMisto(long id, String nazev, Wgs wgs, String web, Zdroj zdroj, List<Znamka> znamky) {}

	private final Map<Long, Sber> podleId = new LinkedHashMap<>();
	private int systemovych;
	private int bezId;

	/** Přidá místa jedné známky; známka už má stav sbírky. */
	void pridej(final ZnamkaZFeedu z, final Znamka znamka) {
		for (final ZnamkaZFeedu.MistoZFeedu m : z.prodejniMista()) {
			if (m.systemove()) {
				systemovych++;
				continue;
			}
			if (m.id() <= 0) {
				// Načítač dá 0 chybějícímu i vadnému id, sloučení podle něj by spojilo nesouvisející místa.
				bezId++;
				continue;
			}
			final Sber s = podleId.computeIfAbsent(m.id(), id -> new Sber());
			if (s.wgs == null && maSouradnice(m.wgs())) {
				s.nazev = m.nazev() == null ? "" : m.nazev();
				s.wgs = m.wgs();
				s.web = m.web();
				s.zdroj = z.bod().zdroj();
			}
			if (!s.znamky.contains(znamka)) {
				s.znamky.add(znamka);
			}
		}
	}

	/**
	 * Zda výskyt místa má souřadnice pro mapu: platné a ne prázdné. Feed dává 0/0 místo chybějících souřadnic a {@code KesBag} by waypoint, jehož Mou je 0/0,
	 * zahodil ({@code Wpt.hasEmptyCoords}); místo by pak mělo souvislosti, ale na mapě by nebylo. Proto stejný test na Mou.
	 */
	static boolean maSouradnice(final Wgs wgs) {
		if (!BodZdroje.platneSouradnice(wgs)) {
			return false;
		}
		final Mou mou = wgs.toMou();
		return !(mou.xx == 0 && mou.yy == 0);
	}

	/** Místa s platnými souřadnicemi v pořadí prvního výskytu ve feedu. */
	List<SebraneMisto> mista() {
		final List<SebraneMisto> mista = new ArrayList<>(podleId.size());
		for (final Map.Entry<Long, Sber> e : podleId.entrySet()) {
			final Sber s = e.getValue();
			if (s.wgs != null) {
				final List<Znamka> znamky = new ArrayList<>(s.znamky);
				znamky.sort(PODLE_CISLA);
				mista.add(new SebraneMisto(e.getKey(), s.nazev, s.wgs, s.web, s.zdroj, List.copyOf(znamky)));
			}
		}
		return mista;
	}

	/** Počet různých míst bez platných souřadnic (do logu). */
	int bezSouradnic() {
		return (int) podleId.values().stream().filter(s -> s.wgs == null).count();
	}

	/** Počet vynechaných výskytů systémových míst (do logu). */
	int systemovych() {
		return systemovych;
	}

	/** Počet vynechaných výskytů míst bez id (do logu). */
	int bezId() {
		return bezId;
	}

	private static final class Sber {
		String nazev;
		Wgs wgs;
		String web;
		Zdroj zdroj;
		final List<Znamka> znamky = new ArrayList<>(2);
	}
}
