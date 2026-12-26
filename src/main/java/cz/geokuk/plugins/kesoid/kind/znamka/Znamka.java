package cz.geokuk.plugins.kesoid.kind.znamka;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import javax.swing.Icon;

import cz.geokuk.img.ImageLoader;
import cz.geokuk.plugins.kesoid.Kesoid;
import cz.geokuk.plugins.kesoid.Wpt;
import cz.geokuk.plugins.kesoid.data.EKesoidKind;
import cz.geokuk.plugins.kesoid.genetika.Genom;
import cz.geokuk.plugins.kesoid.genetika.Genotyp;
import cz.geokuk.plugins.kesoid.importek.ZnamkaZFeedu;
import cz.geokuk.util.lang.FString;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;

/**
 * Turistická známka z feedu turisticke-znamky.cz se stavem sbírky uživatele z exportu sbírky a z GeoGetu. Identifikátor je {@code TZ} a id známky ve feedu. Vztah (nastaví procák) je
 * „nalezená“, když ji uživatel má; „byl jsem zde“ bez známky nese jen genotyp.
 */
@Getter
@Setter
public class Znamka extends Kesoid {

	private long id;
	private String kodZeme;
	private String nazevZeme;
	private int cislo;
	private String popis;
	private String odkazWeb;
	private String odkazWikipedie;
	private String odkazFacebook;
	private String obrazek;
	private List<ZnamkaZFeedu.MistoZFeedu> prodejniMista = List.of();
	/** Kolik podob známky je ve sbírce; 0 = nemám. */
	private int pocetPodob;
	private boolean bylJsemZde;
	/** Nálezy známky v databázi GeoGetu, po podobách k8. */
	private List<NalezVGeogetu> nalezyVGeogetu = List.of();
	/**
	 * Id prodejních míst známky, která vznikla jako kešoid (jsou na mapě a v oddílu Souvisí). Místo se slučuje ze všech výskytů ve feedu, souřadnice mu stačí
	 * z jednoho, proto se nerozhoduje podle výskytu u této známky.
	 */
	@Getter(AccessLevel.NONE)
	@Setter(AccessLevel.NONE)
	private Set<Long> idMistNaMape = Set.of();

	/** Místo s tímto id vzniklo jako kešoid a známku prodává; volá procák po vytvoření míst. */
	void oznacMistoNaMape(final long idMista) {
		if (idMistNaMape.isEmpty()) {
			idMistNaMape = new HashSet<>();
		}
		idMistNaMape.add(idMista);
	}

	/** Zda je místo s tímto id na mapě jako kešoid. */
	public boolean jeMistoNaMape(final long idMista) {
		return idMistNaMape.contains(idMista);
	}

	/** Uživatel známku má: podle kteréhokoli zdroje (export sbírky, GeoGet). */
	public boolean mam() {
		return pocetPodob > 0 || !nalezyVGeogetu.isEmpty();
	}

	@Override
	public Genotyp buildGenotyp(final Genotyp genotyp) {
		final Genom genom = genotyp.getGenom();
		final Genotyp g = genotyp.with(genom.ALELA_tz);
		if (mam()) {
			return g.with(genom.ALELA_fnd);
		}
		return bylJsemZde ? g.with(genom.ALELA_byl) : g.with(genom.ALELA_hnf);
	}

	@Override
	public EKesoidKind getKesoidKind() {
		return EKesoidKind.ZNAMKA;
	}

	@Override
	public Icon getUrlIcon() {
		return ImageLoader.seekResIcon("turisticke-znamky.png");
	}

	/** Stav sbírky slovy: „Mám 2 podoby“, „Mám“, „Byl jsem zde“, „Nemám“. */
	public String stavSbirky() {
		if (pocetPodob > 1) {
			return "Mám " + pocetPodob + (pocetPodob < 5 ? " podoby" : " podob");
		}
		if (mam()) {
			return "Mám";
		}
		return bylJsemZde ? "Byl jsem zde" : "Nemám";
	}

	/**
	 * Nález v GeoGetu slovy: „GeoGet: nalezeno 5. 1. 2020, podoba ab“, u víc podob „GeoGet: nalezeny podoby ab 5. 1. 2020, ac (datum neznámé)“; null, když ji GeoGet
	 * nalezenou nemá.
	 */
	public String popisNalezuVGeogetu() {
		if (nalezyVGeogetu.isEmpty()) {
			return null;
		}
		if (nalezyVGeogetu.size() == 1) {
			final NalezVGeogetu n = nalezyVGeogetu.get(0);
			return "GeoGet: nalezeno " + (n.datumZname() ? n.datumSlovy() : "(datum neznámé)") + ", podoba " + n.podoba();
		}
		final StringBuilder sb = new StringBuilder("GeoGet: nalezeny podoby ");
		for (int i = 0; i < nalezyVGeogetu.size(); i++) {
			final NalezVGeogetu n = nalezyVGeogetu.get(i);
			sb.append(i == 0 ? "" : ", ").append(n.podoba()).append(' ').append(n.datumZname() ? n.datumSlovy() : "(datum neznámé)");
		}
		return sb.toString();
	}

	/** Název země česky podle kódu feedu; u kódu, který Geokuk nezná, anglický název z feedu. */
	public String ceskyNazevZeme() {
		final String cesky = ZemeZnamek.nazev(kodZeme);
		return cesky != null ? cesky : nazevZeme;
	}

	@Override
	public void prispejDoTooltipu(final StringBuilder sb, final Wpt wpt) {
		sb.append("<b>").append(FString.html(wpt.getNazev())).append("</b>");
		final String zeme = ceskyNazevZeme();
		if (zeme != null) {
			sb.append(" (").append(FString.html(zeme)).append(')');
		}
		sb.append("<br>").append(FString.html(stavSbirky()));
	}
}
