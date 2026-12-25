package cz.geokuk.plugins.kesoid;

import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import cz.geokuk.core.coordinates.*;
import cz.geokuk.plugins.kesoid.data.EKesoidKind;
import cz.geokuk.plugins.kesoid.genetika.Genom;
import cz.geokuk.plugins.kesoid.genetika.Genotyp;
import cz.geokuk.plugins.kesoid.kind.KesoidPlugin;
import cz.geokuk.plugins.kesoid.kind.kes.EKesWptType;
import cz.geokuk.plugins.kesoid.mapicon.Sklivec;
import cz.geokuk.util.lang.CompactText;

public class Wpt extends Weikoid0 implements Uchopenec {

	public static enum EZOrder {
		OTHER, KESWPT, FIRST, FINAL,
	}

	/**
	 * Pořadí kreslení ikon waypointů: vrstvy podle {@link EZOrder}, uvnitř vrstvy v pořadí proudu indexu (viz {@code JKesoidySlide.kresli}). S
	 * {@code Indexator.locateNearestTopmost} vybírá waypoint, který je na mapě vidět nahoře.
	 */
	public static final Comparator<Wpt> PORADI_KRESLENI = Comparator.comparing(Wpt::getZorder);

	public static final String TRADITIONAL_CACHE = "Traditional Cache";

	private static Map<String, String> wptMapping = new HashMap<>();

	static {
		wptMapping.put("Virtual Stage", "Question to Answer");
		wptMapping.put("Physical Stage", "Stages of a Multicache");
	}

	private static int currentSklivecValidityCode;

	/**
	 * Jmené vejpointu, z GPS tag name; {@link CompactText}
	 */
	private Object name;

	/** Nadmořská výška, která se čte z databáze až při prvním dotazu. */
	public static final int VYSKA_NENACTENA = Integer.MIN_VALUE;

	/**
	 * Sožadnice
	 */
	private int elevation;
	/** Výška se přečetla až při zobrazení, ne při načtení. */
	private boolean vyskaDotazena;

	// private String prefix;

	private boolean rucnePridany;
	/**
	 * Název waypointu, je to nějaký delší název z GPS to bud <cmt> nebo <desc>, podle toho, co tam je; {@link CompactText}
	 */
	private Object nazev;

	// Podpora vykreslování
	private Sklivec sklivec;

	private int sklivecValidityCode;
	public double lat;

	public double lon;
	private int xx = -1;

	private int yy = -1;

	private Genotyp genotyp;

	private Spolecne spolecne = Spolecne.VYCHOZI;

	/**
	 * Údaje, které mají v celém bagu jen desítky různých kombinací, waypoint proto drží jen odkaz na společnou instanci.
	 *
	 * @param sym
	 *            symbol waypointu, zároveň je jeho typem, určuje, co se zobrazí na mapě, není to přímo <sym>
	 * @param kesoidPlugin
	 *            plugin, pomocí něhož byl waypoint stvořen, pro polymorfismus chování různých kešoidů
	 * @param kepodr
	 *            druh popisky
	 */
	private record Spolecne(String sym, EZOrder zorder, KesoidPlugin kesoidPlugin, Kepodr kepodr) {
		private static final Map<Spolecne, Spolecne> INSTANCE = new ConcurrentHashMap<>();
		private static final Spolecne VYCHOZI = new Spolecne(null, EZOrder.OTHER, null, null);

		Spolecne sdilena() {
			final Spolecne znama = INSTANCE.putIfAbsent(this, this);
			return znama == null ? this : znama;
		}
	}

	public static void invalidateAllSklivec() {
		currentSklivecValidityCode++;
	}

	/**
	 *
	 */
	public Wpt() {}

	/**
	 * @return the elevation
	 */
	public int getElevation() {
		if (elevation == VYSKA_NENACTENA) {
			final int nactena = getKesoid().nactiNadmorskouVysku();
			if (nactena == VYSKA_NENACTENA) {
				return 0;
			}
			elevation = nactena;
			vyskaDotazena = true;
		}
		return elevation;
	}

	/** Výška přečtená až při zobrazení se při příštím zobrazení přečte znovu. */
	public void zapomenDotazenouVysku() {
		if (vyskaDotazena) {
			elevation = VYSKA_NENACTENA;
			vyskaDotazena = false;
		}
	}

	public Genotyp getGenotyp() {
		if (genotyp == null) {
			throw new IllegalStateException("Prázdný genotyp waypointu: " + this);
		}
		return genotyp;
	}

	/**
	 * Pokud neexistuje gentotyp vypočte ho a schová.
	 * @param genom
	 */
	private void computeGenotypIfNotExists(final Genom genom) {
		if (genotyp == null) {
			final GenotypBuilderWpt genotypBuilder = new GenotypBuilderWpt(genom);
			final Genotyp g = genom.UNIVERZALNI_DRUH.genotypVychozi();
			genotyp = getKesoid().doBuildGenotyp(genotypBuilder.build(this, g));
			assert genotyp != null;
		}
	}

	/**
	 * Pokud neexistuje gentotyp vypočte ho a schová.
	 * @param genom
	 */
	public void computeGenotypIfNotExistsForAllRing(final Genom genom) {
		Weikoid0 weikoid = this;
		do {
			if (weikoid instanceof Wpt) {
				final Wpt wpt = (Wpt) weikoid;
				wpt.computeGenotypIfNotExists(genom);
			}
			weikoid = weikoid.next;
		} while (weikoid != this);
	}

	public Kesoid getKesoid() {
		for (Weikoid0 weik = next;; weik = weik.next) {
			if (weik instanceof Kesoid) {
				return (Kesoid) weik;
			}
		}
	}

	@Override
	public Mou getMou() {
		if (yy == -1) { // testovat yy, protože se nastavuje později
			final Mou mou = getWgs().toMou();
			xx = mou.xx;
			yy = mou.yy;
			return mou;
		} else {
			// System.out.println("kesnuto " + xx + " " + yy);
			return new Mou(xx, yy);
		}
	}

	public String getName() {
		return CompactText.unpack(name);
	}

	public String getNazev() {
		return CompactText.unpack(nazev);
	}

	public Sklivec getSklivec() {
		if (sklivecValidityCode != currentSklivecValidityCode) {
			sklivec = null;
		}
		return sklivec;
	}

	public String getSym() {
		return spolecne.sym;
	}

	// private Genotyp __;

	public EKesWptType getType() {
		return EKesWptType.decode(spolecne.sym);
	}

	/**
	 * @return the wgs
	 */
	public Wgs getWgs() {
		return new Wgs(lat, lon);
	}

	/**
	 * @return the zorder
	 */
	public EZOrder getZorder() {
		return spolecne.zorder;
	}

	public boolean hasEmptyCoords() {
		return getMou().xx == 0 && getMou().yy == 0;
	}

	/**
	 *
	 */
	public void invalidate() {
		setSklivec(null);
	}

	public boolean isMainWpt() {
		return getKesoid().getMainWpt() == this;
	}

	/**
	 * @return the rucnePridany
	 */
	public boolean isRucnePridany() {
		return rucnePridany;
	}

	public boolean nutnyKLusteni() {
		return isMainWpt() || getType() == EKesWptType.QUESTION_TO_ANSWER || getType() == EKesWptType.STAGES_OF_A_MULTICACHE;
	}

	public boolean obsazujeOblast() {
		if (getKesoid().getStatus() == EKesStatus.ARCHIVED) {
			return false;
		}
		final EKesWptType type = getType();
		// pravidlo 161 m je pravidlo geocaching.com, tradiční keš jiného systému ve výlevce oblast neobsazuje
		return type == EKesWptType.FINAL_LOCATION || type == EKesWptType.STAGES_OF_A_MULTICACHE || TRADITIONAL_CACHE.equals(spolecne.sym) && getKesoid().getKesoidKind() == EKesoidKind.KES;
	}

	/**
	 * @param aElevation
	 *            the elevation to set
	 */
	public void setElevation(final int aElevation) {
		elevation = aElevation;
	}

	public void setName(final String name) {
		this.name = CompactText.pack(name);
	}

	public void setNazev(final String aNazev) {
		// Je tam strašne moc krátkých názvů jako TrB nebo ZhB
		nazev = aNazev.length() >= 5 ? CompactText.pack(aNazev) : aNazev.intern();
	}

	/** Jako {@link #setNazev(String)}, stejný název se ale v paměti drží jen jednou. */
	public void setNazev(final String aNazev, final Map<String, Object> nazvy) {
		nazev = nazvy.computeIfAbsent(aNazev, n -> n.length() >= 5 ? CompactText.pack(n) : n.intern());
	}

	/**
	 * @param aRucnePridany
	 *            the rucnePridany to set
	 */
	public void setRucnePridany(final boolean aRucnePridany) {
		rucnePridany = aRucnePridany;
	}

	public void setSklivec(final Sklivec sklivec) {
		this.sklivec = sklivec;
		sklivecValidityCode = currentSklivecValidityCode;
	}

	public void setSym(final String sym) {
		spolecne = new Spolecne(upravSym(sym), spolecne.zorder, spolecne.kesoidPlugin, spolecne.kepodr).sdilena();
	}

	/** Symbol, plugin a druh popisky naráz, se zorder null beze změny pořadí; při načítání se tak společná instance hledá jednou, ne pro každý údaj. */
	public void setSpolecne(final String sym, final KesoidPlugin kesoidPlugin, final Kepodr kepodr, final EZOrder zorder) {
		spolecne = new Spolecne(upravSym(sym), zorder == null ? spolecne.zorder : zorder, kesoidPlugin, kepodr).sdilena();
	}

	private static String upravSym(final String sym) {
		String adjustedSym = wptMapping.get(sym);
		if (adjustedSym == null) {
			adjustedSym = sym;
		}
		return adjustedSym == null ? "unknown_sym" : adjustedSym.intern();
	}

	/**
	 * @param aWgs
	 *            the wgs to set
	 */
	public void setWgs(final Wgs aWgs) {
		lat = aWgs.lat;
		lon = aWgs.lon;
	}

	/**
	 * @param zorder
	 *            the zorder to set
	 */
	public void setZorder(final EZOrder zorder) {
		spolecne = new Spolecne(spolecne.sym, zorder, spolecne.kesoidPlugin, spolecne.kepodr).sdilena();
	}

	public String textToolTipu() {
		final Wpt wpt = this;
		final StringBuilder sb = new StringBuilder();
		sb.append("<html>");

		getKesoid().prispejDoTooltipu(sb, wpt);

		return sb.toString();
	}

	/*
	 * (non-Javadoc)
	 *
	 * @see java.lang.Object#toString()
	 */
	@Override
	public String toString() {
		return "Wpt [name=" + getNazev() + ", type=" + getType() + ", wgs=" + getWgs() + "] " + getKesoid().getIdentifier();
	}

	/**
	 * Odstranění seve z kruhu waipointů. Je to divná metoda, použije se pokud má waypoint prázdné souřadnice.
	 * Vůbewc by neměl takový waypoint v kruhu být.
	 */
	public void removeMeFromRing() {
		Weikoid0 weikoid = this;
		while (weikoid.next != this) { // najít v kruhu ten ukazující na mě
			weikoid = weikoid.next;
		}
		// vynechat mě, když vím, že ukazuje na mě. Pokud jsme byl v kruhu sám, nestalo se nic.
		weikoid.next = weikoid.next.next;
	}

	/** Plugin, nebo null, když ho waypoint nemá (testy, rozestavěný waypoint). */
	public KesoidPlugin getKesoidPluginNeboNull() {
		return spolecne.kesoidPlugin;
	}

	public void setKesoidPlugin(final KesoidPlugin kesoidPlugin) {
		spolecne = new Spolecne(spolecne.sym, spolecne.zorder, kesoidPlugin, spolecne.kepodr).sdilena();
	}

	public Kepodr getKepodr() {
		return spolecne.kepodr;
	}

	public void setKepodr(final Kepodr kepodr) {
		spolecne = new Spolecne(spolecne.sym, spolecne.zorder, spolecne.kesoidPlugin, kepodr).sdilena();
	}

	public KesoidPlugin getKesoidPlugin() {
		if (spolecne.kesoidPlugin == null) {
			throw new NullPointerException(this.getNazev() + " nemá kesoidPlugin");
		}
		return spolecne.kesoidPlugin;
	}


}
