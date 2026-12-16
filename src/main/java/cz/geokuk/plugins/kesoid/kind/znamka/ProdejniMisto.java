package cz.geokuk.plugins.kesoid.kind.znamka;

import java.util.List;

import javax.swing.Icon;

import cz.geokuk.img.ImageLoader;
import cz.geokuk.plugins.kesoid.EKesVztah;
import cz.geokuk.plugins.kesoid.Kesoid;
import cz.geokuk.plugins.kesoid.Wpt;
import cz.geokuk.plugins.kesoid.data.EKesoidKind;
import cz.geokuk.plugins.kesoid.genetika.Genom;
import cz.geokuk.plugins.kesoid.genetika.Genotyp;
import cz.geokuk.util.lang.FString;
import lombok.Getter;
import lombok.Setter;

/**
 * Prodejní místo turistických známek z feedu. Identifikátor je {@code TZP} a id místa ve feedu. Počty a vztah spočítá procák při načtení, seznam
 * prodávaných známek drží jen pro kartu; v #934 ho nahradí souvislosti.
 */
@Getter
@Setter
public class ProdejniMisto extends Kesoid {

	/** Prefix jména (identifikátoru) prodejního místa; jiný než {@code TZ} známky, aby se jména nepotkala. */
	public static final String PREFIX_JMENA = "TZP";

	private long id;
	/** Web z feedu tak, jak je; karta ukáže jen http a https. */
	private String web;
	/** Kolik známek místo prodává (nastaví procák). */
	private int pocetZnamek;
	/** Kolik z nich uživatel nemá; „byl jsem zde“ bez známky se počítá jako nemám (nastaví procák). */
	private int pocetNemam;
	/** Prodávané známky podle čísla; neměnný seznam jen pro kartu, v #934 zmizí. */
	private List<Znamka> znamky = List.of();

	public void setZnamky(final List<Znamka> znamky) {
		this.znamky = List.copyOf(znamky);
	}

	/** Spočítá počty z prodávaných známek. Genotyp, tooltip a souhrn čtou jen počty, ne seznam. */
	public void spocitejZ(final List<Znamka> prodavane) {
		pocetZnamek = prodavane.size();
		pocetNemam = (int) prodavane.stream().filter(z -> z.getPocetPodob() == 0).count();
	}

	/** „Prodává 1 známku (nemám ji)“, „Prodává 3 známky (nemám 2)“, „Prodává 5 známek (mám všechny)“. */
	public String souhrn() {
		final StringBuilder sb = new StringBuilder("Prodává ").append(pocetZnamek).append(' ').append(slovoZnamek(pocetZnamek));
		if (pocetZnamek == 1) {
			sb.append(pocetNemam == 0 ? " (mám ji)" : " (nemám ji)");
		} else if (pocetNemam == 0) {
			sb.append(" (mám všechny)");
		} else if (pocetNemam == pocetZnamek) {
			sb.append(" (nemám žádnou)");
		} else {
			sb.append(" (nemám ").append(pocetNemam).append(')');
		}
		return sb.toString();
	}

	/** Tvar slova po čísle ve 4. pádě: 1 známku, 2–4 a 22–24… známky, jinak (i 12–14) známek. */
	static String slovoZnamek(final int n) {
		if (n == 1) {
			return "známku";
		}
		final int jednotky = n % 10;
		final int desitky = n % 100;
		return jednotky >= 2 && jednotky <= 4 && (desitky < 12 || desitky > 14) ? "známky" : "známek";
	}

	@Override
	public Genotyp buildGenotyp(final Genotyp genotyp) {
		final Genom genom = genotyp.getGenom();
		return genotyp.with(genom.ALELA_tzp).with(getVztah() == EKesVztah.FOUND ? genom.ALELA_fnd : genom.ALELA_hnf);
	}

	@Override
	public EKesoidKind getKesoidKind() {
		return EKesoidKind.PRODEJNI_MISTO;
	}

	@Override
	public Icon getUrlIcon() {
		return ImageLoader.seekResIcon("turisticke-znamky.png");
	}

	/** Tučně název místa, pod ním souhrn. */
	@Override
	public void prispejDoTooltipu(final StringBuilder sb, final Wpt wpt) {
		sb.append("<b>").append(FString.html(wpt.getNazev())).append("</b><br>").append(FString.html(souhrn()));
	}
}
